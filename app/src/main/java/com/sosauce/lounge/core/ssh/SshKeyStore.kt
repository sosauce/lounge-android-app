package com.sosauce.lounge.core.ssh

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.KeyPair
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "lounge_ssh_key"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val TAG_BITS = 128
private const val KEY_COMMENT = "lounge"

private val PUBLIC_KEY = stringPreferencesKey("ssh_public_key")
private val ENCRYPTED_PRIVATE_KEY = stringPreferencesKey("ssh_encrypted_private_key")
private val TRUSTED_HOST = stringPreferencesKey("ssh_trusted_host")

class SshKeyStore(private val dataStore: DataStore<Preferences>) {
    val publicKey: Flow<String?> = dataStore.data.map { it[PUBLIC_KEY] }.distinctUntilChanged()

    suspend fun lockedEncryptionCipher(): Cipher = withContext(Dispatchers.IO) {
        Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, generateBiometricKey()) }
    }

    suspend fun lockedDecryptionCipher(): Cipher? = withContext(Dispatchers.IO) {
        val secretKey = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: return@withContext null
        val iv = GCMParameterSpec(TAG_BITS, encryptedPrivateKey(), 0, IV_BYTES)
        try {
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, secretKey, iv) }
        } catch (_: KeyPermanentlyInvalidatedException) {
            null
        }
    }

    suspend fun createKeyPair(unlockedCipher: Cipher) = withContext(Dispatchers.IO) {
        val keyPair = SshKeys.generate()
        val encrypted = unlockedCipher.iv + unlockedCipher.doFinal(keyPair.private.encoded)
        dataStore.edit {
            it[PUBLIC_KEY] = "${keyPair.public.toOpenSsh()} $KEY_COMMENT"
            it[ENCRYPTED_PRIVATE_KEY] = Base64.getEncoder().encodeToString(encrypted)
        }
    }

    suspend fun keyPair(unlockedCipher: Cipher): KeyPair = withContext(Dispatchers.IO) {
        val encrypted = encryptedPrivateKey()
        val privateKey = unlockedCipher.doFinal(encrypted, IV_BYTES, encrypted.size - IV_BYTES)
        SshKeys.restore(privateKey, checkNotNull(publicKey.first()))
    }

    suspend fun trustedKeyOf(host: String): String? =
        dataStore.data.first()[TRUSTED_HOST]
            ?.takeIf { it.startsWith("$host ") }
            ?.removePrefix("$host ")

    suspend fun trust(host: String, key: HostKey) {
        dataStore.edit { it[TRUSTED_HOST] = "$host ${key.text}" }
    }

    suspend fun forgetTrustedHost() {
        dataStore.edit { it.remove(TRUSTED_HOST) }
    }

    suspend fun deleteKeyPair() = withContext(Dispatchers.IO) {
        dataStore.edit {
            it.remove(PUBLIC_KEY)
            it.remove(ENCRYPTED_PRIVATE_KEY)
        }
        keyStore().deleteEntry(KEY_ALIAS)
    }

    private suspend fun encryptedPrivateKey(): ByteArray =
        Base64.getDecoder().decode(dataStore.data.first()[ENCRYPTED_PRIVATE_KEY].orEmpty())

    private fun keyStore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun generateBiometricKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }
}
