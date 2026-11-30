package com.tianji.app.llm

import com.tianji.app.data.LlmConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Serializable
data class ChatMessage(val role: String, val content: String)

@Serializable
private data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val stream: Boolean = true,
)

@Serializable
private data class AnthroRequest(
    val model: String,
    @SerialName("max_tokens") val maxTokens: Int,
    val system: String? = null,
    val messages: List<ChatMessage>,
    val stream: Boolean = true,
)

@Serializable
private data class StreamChunk(val choices: List<StreamChoice> = emptyList())

@Serializable
private data class StreamChoice(val delta: StreamDelta = StreamDelta())

@Serializable
private data class StreamDelta(
    val content: String? = null,
    @SerialName("reasoning_content") val reasoningContent: String? = null,
)

@Serializable
private data class AnthroEvent(
    val type: String = "",
    val delta: AnthroDelta? = null,
)

@Serializable
private data class AnthroDelta(
    val type: String? = null,
    val text: String? = null,
    val thinking: String? = null,
)

@Serializable
private data class ChatResponse(val choices: List<ChatRespChoice> = emptyList())

@Serializable
private data class ChatRespChoice(val message: ChatMessage? = null)

@Serializable
private data class AnthroResponse(val content: List<AnthroBlock> = emptyList())

@Serializable
private data class AnthroBlock(val type: String? = null, val text: String? = null)

enum class LlmErrorKind {
    CONFIG,
    AUTH,
    ENDPOINT,
    RATE_LIMIT,
    TRANSIENT,
    UPSTREAM,
    PROTOCOL,
    EMPTY,
    TIMEOUT,
    CANCELLED,
}

class LlmException(
    val kind: LlmErrorKind,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

internal val LlmErrorKind.retryable: Boolean
    get() = this == LlmErrorKind.TRANSIENT || this == LlmErrorKind.RATE_LIMIT ||
        this == LlmErrorKind.UPSTREAM || this == LlmErrorKind.TIMEOUT

object LlmClient {
    internal const val FIRST_EVENT_TIMEOUT_MS = 30_000L
    internal const val TOTAL_TIMEOUT_MS = 60_000L
    internal const val TEST_TIMEOUT_MS = 30_000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(FIRST_EVENT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(TOTAL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        // 部分网关对 HTTP/2 的 SSE 流式响应支持不佳（连接被提前正常关闭），强制 1.1
        .protocols(listOf(Protocol.HTTP_1_1))
        .build()

    // encodeDefaults 必须为 true，否则 stream=true 这类默认值不会序列化，服务端会退回非流式响应
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mediaType = "application/json".toMediaType()

    /**
     * 流式调用。OpenAI 兼容走 /chat/completions（baseUrl 需含 /v1 或类似版本路径）；
     * Anthropic 走 /messages（baseUrl 需含 /v1）。
     * 仅在尚未吐出正文且错误可重试时重发一次，避免断流后重复内容。
     */
    suspend fun stream(
        config: LlmConfig,
        system: String,
        prompt: String,
        onDelta: suspend (String) -> Unit,
        onReasoning: suspend (String) -> Unit = {},
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            withTimeout(TOTAL_TIMEOUT_MS) {
                var delivered = false
                val countedOnDelta: suspend (String) -> Unit = {
                    delivered = true
                    onDelta(it)
                }
                suspend fun attempt(): Result<String> = try {
                    config.validationError()?.let { throw LlmException(LlmErrorKind.CONFIG, it) }
                    val output = if (config.isAnthropic) {
                        streamAnthropic(config, system, prompt, countedOnDelta, onReasoning)
                    } else {
                        streamOpenAI(config, system, prompt, countedOnDelta, onReasoning)
                    }
                    if (output.isBlank()) throw LlmException(LlmErrorKind.EMPTY, "模型未返回正文")
                    Result.success(output)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: LlmException) {
                    Result.failure(e)
                } catch (e: Exception) {
                    Result.failure(e)
                }

                val first = attempt()
                val error = first.exceptionOrNull()
                val shouldRetry = when (error) {
                    is LlmException -> error.kind.retryable
                    is IOException -> true
                    else -> false
                }
                if (first.isSuccess || delivered || !shouldRetry) first else {
                    delay(500)
                    attempt()
                }
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(LlmException(LlmErrorKind.TIMEOUT, "解读超过 60 秒，请稍后重试"))
        }
    }

    /** 探活：发一条极小请求，成功返回耗时毫秒。 */
    suspend fun test(config: LlmConfig): Result<Long> = withContext(Dispatchers.IO) {
        try {
            withTimeout(TEST_TIMEOUT_MS) {
                config.validationError()?.let { throw LlmException(LlmErrorKind.CONFIG, it) }
                val t0 = System.currentTimeMillis()
                val content = if (config.isAnthropic) {
                    val body = json.encodeToString(
                        AnthroRequest(
                            model = config.model.trim(),
                            maxTokens = 64,
                            messages = listOf(ChatMessage("user", "回复：OK")),
                            stream = false,
                        ),
                    )
                    val request = Request.Builder()
                        .url(config.baseUrl.trimEnd('/') + "/messages")
                        .header("x-api-key", config.apiKey.trim())
                        .header("anthropic-version", "2023-06-01")
                        .post(body.toRequestBody(mediaType))
                        .build()
                    val resp = execute(request)
                    json.decodeFromString<AnthroResponse>(resp)
                        .content.firstOrNull { it.type == "text" }?.text.orEmpty()
                } else {
                    val body = json.encodeToString(
                        ChatRequest(
                            model = config.model.trim(),
                            messages = listOf(ChatMessage("user", "回复：OK")),
                            stream = false,
                        ),
                    )
                    val request = Request.Builder()
                        .url(config.baseUrl.trimEnd('/') + "/chat/completions")
                        .header("Authorization", "Bearer ${config.apiKey.trim()}")
                        .post(body.toRequestBody(mediaType))
                        .build()
                    val resp = execute(request)
                    json.decodeFromString<ChatResponse>(resp)
                        .choices.firstOrNull()?.message?.content.orEmpty()
                }
                if (content.isBlank()) throw LlmException(LlmErrorKind.EMPTY, "模型未返回内容，请检查模型名")
                Result.success(System.currentTimeMillis() - t0)
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(LlmException(LlmErrorKind.TIMEOUT, "连接测试超过 30 秒，请稍后重试"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: LlmException) {
            Result.failure(e)
        } catch (e: SerializationException) {
            Result.failure(LlmException(LlmErrorKind.PROTOCOL, "模型返回格式异常，请检查接口是否兼容", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun execute(request: Request): String =
        client.newCall(request).await().use { response ->
            checkResponse(response)
            response.body?.string()?.takeIf { it.isNotBlank() }
                ?: throw LlmException(LlmErrorKind.PROTOCOL, "模型返回了空响应")
        }

    private suspend fun streamOpenAI(
        config: LlmConfig,
        system: String,
        prompt: String,
        onDelta: suspend (String) -> Unit,
        onReasoning: suspend (String) -> Unit,
    ): String {
        val body = json.encodeToString(
            ChatRequest(
                model = config.model.trim(),
                messages = listOf(
                    ChatMessage("system", system),
                    ChatMessage("user", prompt),
                ),
            ),
        )
        val request = Request.Builder()
            .url(config.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .post(body.toRequestBody(mediaType))
            .build()

        client.newCall(request).await().use { response ->
            checkResponse(response)
            val source = response.body?.source()
                ?: throw LlmException(LlmErrorKind.PROTOCOL, "模型返回了空响应")
            val full = StringBuilder()
            val startedAt = System.nanoTime()
            var receivedFirstEvent = false
            while (true) {
                val line = source.readUtf8Line() ?: break
                ensureFirstEvent(startedAt, receivedFirstEvent)
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                if (data.isEmpty()) continue
                val delta = try {
                    json.decodeFromString<StreamChunk>(data).choices.firstOrNull()?.delta
                } catch (e: SerializationException) {
                    throw LlmException(LlmErrorKind.PROTOCOL, "模型返回内容格式异常", e)
                }
                if (!delta?.content.isNullOrEmpty()) {
                    receivedFirstEvent = true
                    full.append(delta!!.content)
                    onDelta(delta.content)
                } else if (!delta?.reasoningContent.isNullOrEmpty()) {
                    receivedFirstEvent = true
                    onReasoning(delta!!.reasoningContent)
                }
            }
            return full.toString()
        }
    }

    private suspend fun streamAnthropic(
        config: LlmConfig,
        system: String,
        prompt: String,
        onDelta: suspend (String) -> Unit,
        onReasoning: suspend (String) -> Unit,
    ): String {
        val body = json.encodeToString(
            AnthroRequest(
                model = config.model.trim(),
                maxTokens = 8192,
                system = system,
                messages = listOf(ChatMessage("user", prompt)),
            ),
        )
        val request = Request.Builder()
            .url(config.baseUrl.trimEnd('/') + "/messages")
            .header("x-api-key", config.apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .post(body.toRequestBody(mediaType))
            .build()

        client.newCall(request).await().use { response ->
            checkResponse(response)
            val source = response.body?.source()
                ?: throw LlmException(LlmErrorKind.PROTOCOL, "模型返回了空响应")
            val full = StringBuilder()
            val startedAt = System.nanoTime()
            var receivedFirstEvent = false
            while (true) {
                val line = source.readUtf8Line() ?: break
                ensureFirstEvent(startedAt, receivedFirstEvent)
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data.isEmpty()) continue
                val event = try {
                    json.decodeFromString<AnthroEvent>(data)
                } catch (e: SerializationException) {
                    throw LlmException(LlmErrorKind.PROTOCOL, "模型返回内容格式异常", e)
                }
                when (event.type) {
                    "content_block_delta" -> {
                        val d = event.delta
                        if (!d?.text.isNullOrEmpty()) {
                            receivedFirstEvent = true
                            full.append(d!!.text)
                            onDelta(d.text)
                        } else if (!d?.thinking.isNullOrEmpty()) {
                            receivedFirstEvent = true
                            onReasoning(d!!.thinking)
                        }
                    }
                    "message_stop" -> return full.toString()
                    "error" -> throw LlmException(LlmErrorKind.UPSTREAM, "模型服务返回错误，请稍后重试")
                }
            }
            return full.toString()
        }
    }

    private fun ensureFirstEvent(startedAt: Long, received: Boolean) {
        if (!received && TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt) >= FIRST_EVENT_TIMEOUT_MS) {
            throw LlmException(LlmErrorKind.TIMEOUT, "模型 30 秒内未返回内容，请稍后重试")
        }
    }

    private fun checkResponse(response: Response) {
        if (response.isSuccessful) return
        val kind = when (response.code) {
            401, 403 -> LlmErrorKind.AUTH
            404 -> LlmErrorKind.ENDPOINT
            429 -> LlmErrorKind.RATE_LIMIT
            in 500..599 -> LlmErrorKind.TRANSIENT
            else -> LlmErrorKind.UPSTREAM
        }
        throw LlmException(kind, "HTTP ${response.code}")
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) {
                if (continuation.isCancelled) response.close() else continuation.resume(response)
            }

            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) continuation.resumeWithException(e)
            }
        })
    }

    fun friendlyError(t: Throwable): String = when (t) {
        is LlmException -> when (t.kind) {
            LlmErrorKind.CONFIG -> t.message?.takeIf { it.isNotBlank() } ?: "请检查模型配置"
            LlmErrorKind.AUTH -> "密钥无效或无权限，请检查 API Key"
            LlmErrorKind.ENDPOINT -> "接口地址不存在，请检查 API 地址是否含版本路径（如 /v1）"
            LlmErrorKind.RATE_LIMIT -> "请求太频繁或额度不足，请稍后再试"
            LlmErrorKind.TRANSIENT -> "模型服务暂时不可用，请稍后再试"
            LlmErrorKind.UPSTREAM -> "模型服务返回错误，请稍后重试"
            LlmErrorKind.PROTOCOL -> "模型返回格式异常，请检查接口是否兼容"
            LlmErrorKind.EMPTY -> "模型未返回正文，请重试或更换模型"
            LlmErrorKind.TIMEOUT -> "请求超时，请检查网络或稍后重试"
            LlmErrorKind.CANCELLED -> "已停止生成，已生成内容会保留"
        }
        is CancellationException -> "已停止生成"
        is SocketTimeoutException -> "连接超时，请检查网络或稍后再试"
        is UnknownHostException -> "无法连接模型服务，请检查地址与网络"
        is SerializationException -> "模型返回格式异常，请检查接口是否兼容"
        is IOException -> "网络异常，请检查网络后重试"
        else -> "请求未完成，请稍后重试"
    }
}
