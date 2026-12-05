package io.github.benderblog.tianjinradio.repository

import io.github.benderblog.tianjinradio.model.RadioStation
import io.github.benderblog.tianjinradio.model.Program
import io.github.benderblog.tianjinradio.model.ProgramResponse
import io.ktor.client.HttpClient
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.post
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.parameters
import io.ktor.util.appendIfNameAbsent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlin.random.Random

class RadioApi() {
    companion object {
        const val API = "https://jyapi2.wisetv.com.cn:8684"
        const val PKG = "cn.com.enorth.jinyun"
        val OUTER_KEY = "298826ae269c0ba92bc6b7fb".encodeToByteArray()
        private val client = HttpClient {
            expectSuccess = true
            defaultRequest {
                headers.appendIfNameAbsent("x-appcode", "1")
                headers.appendIfNameAbsent("x-appversion", "1.0")
                headers.appendIfNameAbsent("x-sysver", "11")
                headers.appendIfNameAbsent("x-deviceid", "7f8b25b6c4497f30")
                headers.appendIfNameAbsent("x-platform", "Android")
                headers.appendIfNameAbsent("x-phonever", "Android SDK built for arm64")
                headers.appendIfNameAbsent("ak", "HyQuy347BBv9En+0VZ8ToA==")
                headers.appendIfNameAbsent("sk", "CQNRW8hsdrKKwHr1ofFgdw==")
                headers.appendIfNameAbsent("imei", "7f8b25b6c4497f30")
                headers.appendIfNameAbsent("Cache-Control", "no-cache")
                headers.appendIfNameAbsent("User-Agent", "okhttp/3.11.0")
            }
        }
        private val TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        private val programJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
    }

    suspend fun fetchCurrentProgram(station: RadioStation, date: LocalDate): Result<Program?> {
        return runCatching {
            val response = client.get("$API/v3/radio/programs/show/$date/$date/${station.channelId}/timestamp=0") {
                expectSuccess = false
            }
            if (response.status.value == 400) return@runCatching null
            check(response.status.value in 200..299) { "Program request failed: ${response.status}" }
            val result = programJson.decodeFromString<ProgramResponse>(response.bodyAsText())
            if (result.code != 200) return@runCatching null
            val now = LocalDateTime.now()
            result.programsList?.data?.asSequence()?.flatMap { it.programs.asSequence() }
                ?.firstOrNull { program ->
                    try {
                        val start = LocalDateTime.parse(program.startTime, TIME_FMT)
                        val end = LocalDateTime.parse(program.endTime, TIME_FMT)
                        !now.isBefore(start) && now.isBefore(end)
                    } catch (_: DateTimeParseException) {
                        false
                    }
                }
        }.onFailure { error ->
            if (error is CancellationException) throw error
        }
    }

    suspend fun fetchPlayUrl(station: RadioStation) : Result<String> {
        return runCatching {
            // Fetch the RSA Key
            val keyResponse = client.post("$API/v3/fdl/crypt/getWise4PK")
            val json = Json.parseToJsonElement(keyResponse.bodyAsText())
            val pem = requireNotNull(
                json.jsonObject["data"]?.jsonPrimitive?.contentOrNull?.trim()
            ) {
                "Public Key Fetched Failed"
            }
            val der = Base64.decode(
                pem.lineSequence()
                    .filterNot { it.trimStart().startsWith("-----") }
                    .joinToString("")
            )
            val pubKey = KeyFactory.getInstance("RSA")
                .generatePublic(X509EncodedKeySpec(der))

            // Generate 3DES Key
            val desKeyHex = Random.nextBytes(4).toHexString()

            // Encrypt body
            val plain = "$PKG|$desKeyHex|${station.channelId}"
            val rsaEncryptedData = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply {
                init(Cipher.ENCRYPT_MODE, pubKey)
            }.doFinal(plain.toByteArray(Charsets.UTF_8))
            val threeDESEncryptedData = Cipher.getInstance("DESede/ECB/PKCS5Padding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(OUTER_KEY,"DESede"))
            }.doFinal(Base64.encode(rsaEncryptedData).toByteArray(Charsets.UTF_8)).toHexString()
            if (threeDESEncryptedData.length <= 4) {
                throw IllegalStateException("It ain't right that encrypted data is below 4 len")
            }
            val body = threeDESEncryptedData.substring(4) + threeDESEncryptedData.substring(0,4)

            // Fetch Play URL
            val urlResponse = client.submitForm(
                "$API/v3/fdl/crypt/getWise4Url",
                formParameters = parameters { append("wise4ParaBody", body) }
            )
            val urlResponseJson = Json.parseToJsonElement(urlResponse.bodyAsText()).jsonObject
            val data = requireNotNull(urlResponseJson["data"]?.jsonObject) {
                "Parse Play URL data failed"
            }
            val state = requireNotNull(data["status"]?.jsonPrimitive?.contentOrNull) {
                "Fetch Play URL data status failed"
            }
            if (state != "0") {
                throw IllegalStateException("Fetch Play URL failed with message: ")
            }
            val encryptedData = requireNotNull(data["url"]?.jsonPrimitive?.contentOrNull) {
                "Fetch Play URL encrypted data failed"
            }

            // Decrypt Play encrypted URL data
            val len = encryptedData.length
            if (len < 4) {
                throw IllegalArgumentException("It ain't right, fetched Play URL encrypted data's length is smaller than 4")
            }
            val rotated = encryptedData.substring(len - 4) + encryptedData.substring(0, len - 4)
            val inner = Cipher.getInstance("DESede/ECB/PKCS5Padding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(OUTER_KEY,"DESede"))
            }.doFinal(rotated.hexToByteArray())
            val innerHex = inner.decodeToString()
            val innerCiphertext = innerHex.hexToByteArray()
            val innerKey = "$desKeyHex$desKeyHex$desKeyHex".encodeToByteArray()
            val url = Cipher.getInstance("DESede/ECB/PKCS5Padding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(innerKey,"DESede"))
            }.doFinal(innerCiphertext)

            // Play URL
            url.decodeToString()

        }.onFailure { error ->
            if (error is CancellationException) throw error
        }
    }
}
