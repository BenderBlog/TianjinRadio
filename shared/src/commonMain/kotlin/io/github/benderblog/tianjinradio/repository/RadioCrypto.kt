package io.github.benderblog.tianjinradio.repository

internal expect fun encryptRsa(publicKey: ByteArray, data: ByteArray): ByteArray
internal expect fun encryptTripleDes(key: ByteArray, data: ByteArray): ByteArray
internal expect fun decryptTripleDes(key: ByteArray, data: ByteArray): ByteArray
