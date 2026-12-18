package com.xenoorigin.xenion.cloud

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the account's refresh token on this phone, encrypted with AES-GCM under a key that lives in
 * the Android Keystore (it never leaves the phone's secure hardware). File: filesDir/account.session,
 * laid out as the 12-byte IV then the ciphertext. If the key is gone (app data cleared, phone reset)
 * the file can't be read, so it is thrown away and the player just signs in again.
 */
object SessionStore : Cloud.Store {
    private const val ALIAS = "aqualis_session"
    private const val FILE = "account.session"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    override fun save(filesDir: File, refresh: String) {
        runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
            val out = c.iv + c.doFinal(refresh.toByteArray(Charsets.UTF_8))
            val f = File(filesDir, FILE)
            val tmp = File(filesDir, "$FILE.tmp")
            tmp.writeBytes(out)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    override fun load(filesDir: File): String? {
        val f = File(filesDir, FILE).takeIf { it.isFile } ?: return null
        return runCatching {
            val b = f.readBytes()
            require(b.size > 12 + 16)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12))
            String(c.doFinal(b, 12, b.size - 12), Charsets.UTF_8)
        }.getOrElse { f.delete(); null }
    }

    override fun clear(filesDir: File) {
        File(filesDir, FILE).delete()
    }
}
