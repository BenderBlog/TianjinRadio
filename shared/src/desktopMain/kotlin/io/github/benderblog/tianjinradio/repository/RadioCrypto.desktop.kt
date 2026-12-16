package io.github.benderblog.tianjinradio.repository

internal actual fun encryptRsa(publicKey: ByteArray, data: ByteArray): ByteArray =
    JvmRadioCrypto.encryptRsa(publicKey, data)

internal actual fun encryptTripleDes(key: ByteArray, data: ByteArray): ByteArray =
    JvmRadioCrypto.encryptTripleDes(key, data)

internal actual fun decryptTripleDes(key: ByteArray, data: ByteArray): ByteArray =
    JvmRadioCrypto.decryptTripleDes(key, data)
