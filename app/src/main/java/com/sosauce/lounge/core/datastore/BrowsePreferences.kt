package com.sosauce.lounge.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sosauce.lounge.core.network.SortField
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

val Context.preferences: DataStore<Preferences> by preferencesDataStore("lounge")

private val IS_GRID = booleanPreferencesKey("is_grid")
private val SORT_FIELD = stringPreferencesKey("sort_field")
private val SORT_DESCENDING = booleanPreferencesKey("sort_descending")

data class Sorting(val field: SortField = SortField.Name, val isDescending: Boolean = false)

class BrowsePreferences(private val dataStore: DataStore<Preferences>) {

    val isGrid: Flow<Boolean> = dataStore.data
        .map { it[IS_GRID] ?: true }
        .distinctUntilChanged()

    val sorting: Flow<Sorting> = dataStore.data
        .map { preferences ->
            Sorting(
                field = SortField.entries.find { it.name == preferences[SORT_FIELD] } ?: SortField.Name,
                isDescending = preferences[SORT_DESCENDING] ?: false
            )
        }
        .distinctUntilChanged()

    suspend fun setGrid(isGrid: Boolean) {
        dataStore.edit { it[IS_GRID] = isGrid }
    }

    suspend fun setSorting(sorting: Sorting) {
        dataStore.edit {
            it[SORT_FIELD] = sorting.field.name
            it[SORT_DESCENDING] = sorting.isDescending
        }
    }
}
