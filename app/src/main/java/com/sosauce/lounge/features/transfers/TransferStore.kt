package com.sosauce.lounge.features.transfers

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

private object TransfersSerializer : Serializer<List<Transfer>> {
    override val defaultValue: List<Transfer> = emptyList()

    override suspend fun readFrom(input: InputStream): List<Transfer> = try {
        Json.decodeFromString(input.readBytes().decodeToString())
    } catch (exception: SerializationException) {
        throw CorruptionException("Unreadable transfers", exception)
    }

    override suspend fun writeTo(t: List<Transfer>, output: OutputStream) {
        output.write(Json.encodeToString(t).encodeToByteArray())
    }
}

private val Context.transfersDataStore: DataStore<List<Transfer>> by dataStore(
    fileName = "transfers.json",
    serializer = TransfersSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyList() }
)

class TransferStore(context: Context) {
    private val dataStore = context.transfersDataStore

    val transfers: Flow<List<Transfer>> = dataStore.data

    suspend fun all(): List<Transfer> = transfers.first()

    suspend fun find(id: String): Transfer? = all().find { it.id == id }

    suspend fun add(transfers: List<Transfer>) {
        dataStore.updateData { it + transfers }
    }

    suspend fun update(id: String, change: (Transfer) -> Transfer) {
        dataStore.updateData { transfers ->
            transfers.map { if (it.id == id) change(it) else it }
        }
    }

    suspend fun remove(ids: Set<String>) {
        dataStore.updateData { transfers -> transfers.filterNot { it.id in ids } }
    }
}
