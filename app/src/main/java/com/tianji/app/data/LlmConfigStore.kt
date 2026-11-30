package com.tianji.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.net.URI

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "llm_config")

data class LlmConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val provider: String = "",
) {
    val isConfigured: Boolean get() = validationError() == null
    val isAnthropic: Boolean get() = provider == "anthropic"

    fun validationError(): String? {
        baseUrlValidationError()?.let { return it }
        if (apiKey.isBlank()) return "请先填写 API Key"
        if (model.isBlank()) return "请先填写模型名"
        return null
    }

    fun baseUrlValidationError(): String? {
        if (baseUrl.isBlank()) return "请先填写 API 地址"
        val uri = runCatching { URI(baseUrl.trim()) }.getOrNull() ?: return "API 地址格式不正确"
        if (uri.scheme?.lowercase() !in setOf("https", "http")) return "API 地址只支持 http 或 https"
        if (uri.host.isNullOrBlank()) return "API 地址缺少有效域名"
        if (!uri.userInfo.isNullOrBlank()) return "API 地址不应包含账号信息"
        if (uri.rawQuery != null || uri.rawFragment != null) return "API 地址不应包含查询参数或片段"
        return null
    }
}

object LlmConfigStore {
    private val KEY_BASE_URL = stringPreferencesKey("base_url")
    private val KEY_API_KEY = stringPreferencesKey("api_key")
    private val KEY_API_KEY_CIPHER = stringPreferencesKey("api_key_cipher")
    private val KEY_API_KEY_IV = stringPreferencesKey("api_key_iv")
    private val KEY_MODEL = stringPreferencesKey("model")
    private val KEY_PROVIDER = stringPreferencesKey("provider")

    fun flow(context: Context): Flow<LlmConfig> =
        context.dataStore.data.map { p ->
            val legacyKey = p[KEY_API_KEY]
            val ciphertext = p[KEY_API_KEY_CIPHER]
            val iv = p[KEY_API_KEY_IV]
            val apiKey = when {
                legacyKey != null -> legacyKey
                ciphertext != null && iv != null -> runCatching {
                    ApiKeyVault.decrypt(EncryptedSecret(ciphertext, iv))
                }.getOrDefault("")
                else -> ""
            }
            LlmConfig(
                baseUrl = p[KEY_BASE_URL] ?: "",
                apiKey = apiKey,
                model = p[KEY_MODEL] ?: "",
                provider = p[KEY_PROVIDER] ?: "",
            )
        }

    suspend fun migrateLegacyKey(context: Context) {
        context.dataStore.edit { p ->
            val legacyKey = p[KEY_API_KEY] ?: return@edit
            if (legacyKey.isNotEmpty()) {
                val secret = ApiKeyVault.encrypt(legacyKey)
                p[KEY_API_KEY_CIPHER] = secret.ciphertext
                p[KEY_API_KEY_IV] = secret.iv
            }
            p.remove(KEY_API_KEY)
        }
    }

    suspend fun save(context: Context, config: LlmConfig) {
        val apiKey = config.apiKey.trim()
        val secret = if (apiKey.isEmpty()) null else ApiKeyVault.encrypt(apiKey)
        context.dataStore.edit { p ->
            p[KEY_BASE_URL] = config.baseUrl.trim()
            p[KEY_MODEL] = config.model.trim()
            p[KEY_PROVIDER] = config.provider.trim()
            p.remove(KEY_API_KEY)
            if (secret == null) {
                p.remove(KEY_API_KEY_CIPHER)
                p.remove(KEY_API_KEY_IV)
            } else {
                p[KEY_API_KEY_CIPHER] = secret.ciphertext
                p[KEY_API_KEY_IV] = secret.iv
            }
        }
    }

    suspend fun clearApiKey(context: Context) {
        context.dataStore.edit { p ->
            p.remove(KEY_API_KEY)
            p.remove(KEY_API_KEY_CIPHER)
            p.remove(KEY_API_KEY_IV)
        }
        ApiKeyVault.clear()
    }

    suspend fun clearAll(context: Context) {
        context.dataStore.edit { p ->
            listOf(
                KEY_BASE_URL, KEY_API_KEY, KEY_API_KEY_CIPHER, KEY_API_KEY_IV, KEY_MODEL, KEY_PROVIDER,
            ).forEach { p.remove(it) }
        }
    }
}

object AppSettingsStore {
    data class Appearance(val themeMode: String, val dynamicColor: Boolean)

    private val KEY_THEME = stringPreferencesKey("theme_mode")
    private val KEY_DYNAMIC_COLOR = androidx.datastore.preferences.core.booleanPreferencesKey("dynamic_color")
    private val KEY_DISCLAIMER_ACK = androidx.datastore.preferences.core.booleanPreferencesKey("disclaimer_ack")

    fun flow(context: Context): Flow<String> =
        context.dataStore.data.map { p -> p[KEY_THEME] ?: "dark" }

    fun appearanceFlow(context: Context): Flow<Appearance> =
        context.dataStore.data.map { p ->
            Appearance(p[KEY_THEME] ?: "dark", p[KEY_DYNAMIC_COLOR] ?: false)
        }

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

    suspend fun clearAll(context: Context) {
        context.dataStore.edit { p ->
            p.asMap().keys.filter { it.name.startsWith("memo_") }.forEach { p.remove(it) }
        }
    }
}
