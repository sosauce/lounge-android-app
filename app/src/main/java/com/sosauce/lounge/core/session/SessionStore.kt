package com.sosauce.lounge.core.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

private val SERVER_URL = stringPreferencesKey("server_url")
private val ENCRYPTED_TOKEN = stringPreferencesKey("encrypted_token")

class SessionStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
    scope: CoroutineScope
) {
    val session: Flow<Session?> = dataStore.data
        .map { it[SERVER_URL] to it[ENCRYPTED_TOKEN] }
        .distinctUntilChanged()
        .map { (serverUrl, encryptedToken) ->
            val token = encryptedToken?.let(cipher::decrypt)
            if (serverUrl != null && token != null) Session(serverUrl, token) else null
        }
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    suspend fun lastServerUrl(): String? = dataStore.data.first()[SERVER_URL]

    suspend fun save(serverUrl: String, token: String) {
        val encryptedToken = cipher.encrypt(token)
        dataStore.edit {
            it[SERVER_URL] = serverUrl
            it[ENCRYPTED_TOKEN] = encryptedToken
        }
    }

    suspend fun expire(token: String) {
        if (session.first()?.token == token) clear()
    }

    suspend fun clear() {
        dataStore.edit { it.remove(ENCRYPTED_TOKEN) }
    }
}
