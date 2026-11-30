package com.tianji.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tianji.app.engine.BaziEngine
import com.tianji.app.engine.FengshuiEngine
import com.tianji.app.engine.MarriageEngine
import com.tianji.app.engine.TarotEngine
import com.tianji.app.engine.ZiweiEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.resultStore: DataStore<Preferences> by preferencesDataStore(name = "result_snapshots")
internal const val RESULT_ENGINE_VERSION = 1

@Serializable
sealed class ResultPayload {
    @Serializable
    @SerialName("bazi")
    data class Bazi(val result: BaziEngine.BaziResult) : ResultPayload()

    @Serializable
    @SerialName("ziwei")
    data class Ziwei(val result: ZiweiEngine.ZiweiChart) : ResultPayload()

    @Serializable
    @SerialName("match")
    data class Match(
        val a: BaziEngine.BaziResult,
        val b: BaziEngine.BaziResult,
        val result: MarriageEngine.MatchResult,
    ) : ResultPayload()

    @Serializable
    @SerialName("stick")
    data class Stick(val result: MarriageEngine.Stick) : ResultPayload()

    @Serializable
    @SerialName("tarot")
    data class Tarot(val result: TarotEngine.DrawResult) : ResultPayload()

    @Serializable
    @SerialName("fengshui")
    data class Fengshui(
        val sittingMountain: String?,
        val result: FengshuiEngine.BazhaiResult,
    ) : ResultPayload()
}

@Serializable
data class ResultSnapshot(
    val module: String,
    val inputKey: String,
    val savedAt: Long,
    val engineVersion: Int = RESULT_ENGINE_VERSION,
    val payload: ResultPayload,
)

@Serializable
data class ResultBundle(val version: Int, val entries: Map<String, ResultSnapshot>)

object ResultSnapshotStore {
    private val KEY = stringPreferencesKey("bundle")
    private val json = Json { ignoreUnknownKeys = true }
    private const val VERSION = 1
    const val ENGINE_VERSION = RESULT_ENGINE_VERSION

    fun flow(context: Context): Flow<Result<ResultBundle>> =
        context.resultStore.data
            .map { p -> runCatching { decode(p[KEY]) } }
            .catch { emit(Result.failure(it)) }

    suspend fun save(context: Context, snapshot: ResultSnapshot): Boolean {
        var saved = false
        context.resultStore.edit { p ->
            val current = runCatching { decode(p[KEY]) }.getOrNull() ?: return@edit
            val bundle = current.copy(entries = current.entries + (snapshot.module to snapshot))
            p[KEY] = json.encodeToString(bundle)
            saved = true
        }
        return saved
    }

    suspend fun clear(context: Context) {
        context.resultStore.edit { it.remove(KEY) }
    }

    internal fun decode(raw: String?): ResultBundle {
        if (raw.isNullOrBlank()) return ResultBundle(VERSION, emptyMap())
        val bundle = json.decodeFromString<ResultBundle>(raw)
        require(bundle.version == VERSION) { "Unsupported snapshot version" }
        require(bundle.entries.all { (key, value) -> key == value.module }) { "Snapshot key mismatch" }
        require(bundle.entries.values.all { it.engineVersion == ENGINE_VERSION }) { "Unsupported engine snapshot version" }
        return bundle
    }
}
