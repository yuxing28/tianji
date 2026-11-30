package com.tianji.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "llm_config")

data class LlmConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val provider: String = "",
) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()
    val isAnthropic: Boolean get() = provider == "anthropic"
}

object LlmConfigStore {
    private val KEY_BASE_URL = stringPreferencesKey("base_url")
    private val KEY_API_KEY = stringPreferencesKey("api_key")
    private val KEY_MODEL = stringPreferencesKey("model")
    private val KEY_PROVIDER = stringPreferencesKey("provider")

    fun flow(context: Context): Flow<LlmConfig> =
        context.dataStore.data.map { p ->
            LlmConfig(
                baseUrl = p[KEY_BASE_URL] ?: "",
                apiKey = p[KEY_API_KEY] ?: "",
                model = p[KEY_MODEL] ?: "",
                provider = p[KEY_PROVIDER] ?: "",
            )
        }

    suspend fun save(context: Context, config: LlmConfig) {
        context.dataStore.edit { p ->
            p[KEY_BASE_URL] = config.baseUrl.trim()
            p[KEY_API_KEY] = config.apiKey.trim()
            p[KEY_MODEL] = config.model.trim()
            p[KEY_PROVIDER] = config.provider.trim()
        }
    }
}

object AppSettingsStore {
    private val KEY_THEME = stringPreferencesKey("theme_mode")
    private val KEY_DYNAMIC_COLOR = androidx.datastore.preferences.core.booleanPreferencesKey("dynamic_color")
    private val KEY_DISCLAIMER_ACK = androidx.datastore.preferences.core.booleanPreferencesKey("disclaimer_ack")

    fun flow(context: Context): Flow<String> =
        context.dataStore.data.map { p -> p[KEY_THEME] ?: "dark" }

    suspend fun save(context: Context, mode: String) {
        context.dataStore.edit { p -> p[KEY_THEME] = mode }
    }

    /** Material You 动态取色开关（Android 12+ 生效），默认关闭以保留品牌配色。 */
    fun dynamicColorFlow(context: Context): Flow<Boolean> =
        context.dataStore.data.map { p -> p[KEY_DYNAMIC_COLOR] ?: false }

    suspend fun saveDynamicColor(context: Context, enabled: Boolean) {
        context.dataStore.edit { p -> p[KEY_DYNAMIC_COLOR] = enabled }
    }

    /** 免责声明是否已确认（PRD：首次启动展示一次）。默认 false = 未确认。 */
    fun disclaimerAckFlow(context: Context): Flow<Boolean> =
        context.dataStore.data.map { p -> p[KEY_DISCLAIMER_ACK] ?: false }

    suspend fun saveDisclaimerAck(context: Context) {
        context.dataStore.edit { p -> p[KEY_DISCLAIMER_ACK] = true }
    }
}

/**
 * 输入记忆：各模块的表单输入（生日/时辰/性别/坐山等）按 key 存本机，
 * 用户重进 App 自动回填，不用天天重输。key 约定见 AGENTS.md「输入记忆」。
 * UI 层回填模式：编辑态用可空 state，null = 用户未动过 → 回退到已存值 → 再回退默认占位。
 */
object InputMemoryStore {
    private fun key(raw: String) = stringPreferencesKey("memo_$raw")

    fun flow(context: Context, field: String): Flow<String?> =
        context.dataStore.data.map { p -> p[key(field)] }

    suspend fun save(context: Context, field: String, value: String) {
        context.dataStore.edit { p ->
            if (value.isBlank()) p.remove(key(field)) else p[key(field)] = value
        }
    }
}
