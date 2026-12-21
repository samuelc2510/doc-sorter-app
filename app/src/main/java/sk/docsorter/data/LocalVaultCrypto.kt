package sk.docsorter.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Lokálne šifrovanie citlivých dát v súkromnom úložisku aplikácie (Android Keystore + AES/GCM). */
object LocalVaultCrypto {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "docsorter_local_vault_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_LEN = 12
    private val MAGIC = byteArrayOf('D'.code.toByte(), 'S'.code.toByte(), 'E'.code.toByte(), '1'.code.toByte())

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain)
        return ByteBuffer.allocate(MAGIC.size + IV_LEN + ct.size)
            .put(MAGIC)
            .put(iv)
            .put(ct)
            .array()
    }

    fun decrypt(blob: ByteArray): ByteArray {
        if (blob.size <= MAGIC.size + IV_LEN || !blob.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            return blob // spätná kompatibilita so starším nešifrovaným súborom pri migrácii
        }
        val iv = blob.copyOfRange(MAGIC.size, MAGIC.size + IV_LEN)
        val ct = blob.copyOfRange(MAGIC.size + IV_LEN, blob.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ct)
    }

    fun writeEncryptedText(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(encrypt(text.toByteArray(Charsets.UTF_8)))
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    fun readDecryptedText(file: File): String? {
        if (!file.exists()) return null
        return runCatching { decrypt(file.readBytes()).toString(Charsets.UTF_8) }.getOrNull()
    }
}
