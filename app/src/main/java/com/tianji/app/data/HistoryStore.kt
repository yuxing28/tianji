package com.tianji.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.historyStore: DataStore<Preferences> by preferencesDataStore(name = "history")

@Serializable
data class HistoryEntry(
    val id: String = "",
    val time: Long,
    val module: String,
    val input: String,
    val result: String,
)

sealed interface HistoryState {
    data class Ready(val entries: List<HistoryEntry>) : HistoryState
    data object Corrupt : HistoryState
}

@Serializable
internal data class HistoryEnvelope(val version: Int, val entries: List<HistoryEntry>)

object HistoryStore {
    private val KEY = stringPreferencesKey("entries")
    private val json = Json { ignoreUnknownKeys = true }
    private const val VERSION = 1
    private const val MAX = 50

    fun flow(context: Context): Flow<HistoryState> =
        context.historyStore.data
            .map { p -> decodeState(p[KEY]) }
            .catch { emit(HistoryState.Corrupt) }

    suspend fun add(context: Context, entry: HistoryEntry): Boolean {
        var added = false
        context.historyStore.edit { p ->
            val current = decodeState(p[KEY])
            if (current is HistoryState.Corrupt) return@edit
            val entries = (current as HistoryState.Ready).entries
            val saved = entry.copy(id = entry.id.ifBlank { UUID.randomUUID().toString() })
            p[KEY] = json.encodeToString(HistoryEnvelope(VERSION, (listOf(saved) + entries).take(MAX)))
            added = true
        }
        return added
    }

    suspend fun delete(context: Context, id: String) {
        context.historyStore.edit { p ->
            val current = decodeState(p[KEY])
            if (current !is HistoryState.Ready) return@edit
            p[KEY] = json.encodeToString(HistoryEnvelope(VERSION, current.entries.filterNot { it.id == id }))
        }
    }

    suspend fun clear(context: Context) {
        context.historyStore.edit { it.remove(KEY) }
    }

    internal fun decodeState(raw: String?): HistoryState {
        if (raw.isNullOrBlank()) return HistoryState.Ready(emptyList())
        return runCatching {
            val envelope = runCatching { json.decodeFromString<HistoryEnvelope>(raw) }.getOrNull()
            val legacy = envelope == null
            val entries = envelope?.entries ?: json.decodeFromString<List<HistoryEntry>>(raw)
            if (envelope != null && envelope.version > VERSION) return HistoryState.Corrupt
            HistoryState.Ready(entries.mapIndexed { index, entry -> entry.normalize(legacy, index) }.distinctBy { it.id }.take(MAX))
        }.getOrDefault(HistoryState.Corrupt)
    }

    private fun HistoryEntry.normalize(legacy: Boolean, index: Int): HistoryEntry =
        if (id.isNotBlank() && !legacy) this else copy(id = "legacy-$time-$module-$index")
}
