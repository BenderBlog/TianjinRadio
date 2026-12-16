package io.github.benderblog.tianjinradio.repository

import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

internal object JvmRadioCrypto {
    fun encryptRsa(publicKey: ByteArray, data: ByteArray): ByteArray {
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(publicKey))
        return Cipher.getInstance("RSA/ECB/PKCS1Padding").apply {
            init(Cipher.ENCRYPT_MODE, key)
        }.doFinal(data)
    }

    fun encryptTripleDes(key: ByteArray, data: ByteArray): ByteArray =
        tripleDes(Cipher.ENCRYPT_MODE, key, data)

    fun decryptTripleDes(key: ByteArray, data: ByteArray): ByteArray =
        tripleDes(Cipher.DECRYPT_MODE, key, data)

    private fun tripleDes(mode: Int, key: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("DESede/ECB/PKCS5Padding").apply {
            init(mode, SecretKeySpec(key, "DESede"))
        }.doFinal(data)
}
