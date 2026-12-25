package com.sosauce.lounge.core.mac

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sosauce.lounge.core.session.TokenCipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

private val HOST = stringPreferencesKey("mac_host")
private val SHARE = stringPreferencesKey("mac_share")
private val USERNAME = stringPreferencesKey("mac_username")
private val ENCRYPTED_PASSWORD = stringPreferencesKey("mac_encrypted_password")

class MacDetails(val host: String, val share: String, val username: String)

class MacStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
    scope: CoroutineScope
) {
    val connection: Flow<MacConnection?> = dataStore.data
        .map { listOf(it[HOST], it[SHARE], it[USERNAME], it[ENCRYPTED_PASSWORD]) }
        .distinctUntilChanged()
        .map { (host, share, username, encryptedPassword) ->
            val password = encryptedPassword?.let(cipher::decrypt)
            if (host != null && share != null && username != null && password != null) {
                MacConnection(host, share, username, password)
            } else {
                null
            }
        }
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    suspend fun lastDetails(): MacDetails {
        val preferences = dataStore.data.first()
        return MacDetails(
            host = preferences[HOST].orEmpty(),
            share = preferences[SHARE].orEmpty(),
            username = preferences[USERNAME].orEmpty()
        )
    }

    suspend fun save(connection: MacConnection) {
        val encryptedPassword = cipher.encrypt(connection.password)
        dataStore.edit {
            it[HOST] = connection.host
            it[SHARE] = connection.share
            it[USERNAME] = connection.username
            it[ENCRYPTED_PASSWORD] = encryptedPassword
        }
    }

    suspend fun clearPassword() {
        dataStore.edit { it.remove(ENCRYPTED_PASSWORD) }
    }
}
