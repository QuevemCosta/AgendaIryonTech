package com.iryontech.agenda.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupCryptoManager @Inject constructor() {

    companion object {
        private val MAGIC_HEADER = "IRYONBAK1".toByteArray(Charsets.US_ASCII)
        private const val SALT_SIZE = 16
        private const val IV_SIZE = 12
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val GCM_TAG_BITS = 128
    }

    private val secureRandom = SecureRandom()

    fun encrypt(plainBytes: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "A senha não pode estar vazia." }

        val salt = ByteArray(SALT_SIZE).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_SIZE).also { secureRandom.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainBytes)

        val buffer = ByteBuffer.allocate(MAGIC_HEADER.size + SALT_SIZE + IV_SIZE + cipherText.size)
        buffer.put(MAGIC_HEADER)
        buffer.put(salt)
        buffer.put(iv)
        buffer.put(cipherText)
        return buffer.array()
    }

    fun isValidBackupHeader(bytes: ByteArray): Boolean {
        if (bytes.size <= MAGIC_HEADER.size + SALT_SIZE + IV_SIZE) return false
        return bytes.copyOfRange(0, MAGIC_HEADER.size).contentEquals(MAGIC_HEADER)
    }

    fun decrypt(encryptedBytes: ByteArray, password: String): ByteArray {
        require(isValidBackupHeader(encryptedBytes)) { "Arquivo de backup inválido ou corrompido." }
        require(password.isNotEmpty()) { "Informe a senha do backup." }

        val buffer = ByteBuffer.wrap(encryptedBytes)
        val header = ByteArray(MAGIC_HEADER.size)
        buffer.get(header)

        val salt = ByteArray(SALT_SIZE)
        buffer.get(salt)

        val iv = ByteArray(IV_SIZE)
        buffer.get(iv)

        val cipherText = ByteArray(buffer.remaining())
        buffer.get(cipherText)

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
