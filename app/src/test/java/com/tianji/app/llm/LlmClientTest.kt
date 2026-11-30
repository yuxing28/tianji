package com.tianji.app.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmClientTest {
    @Test
    fun authAndEndpointErrorsAreNotRetryable() {
        assertFalse(LlmErrorKind.AUTH.retryable)
        assertFalse(LlmErrorKind.ENDPOINT.retryable)
        assertFalse(LlmErrorKind.CONFIG.retryable)
        assertFalse(LlmErrorKind.PROTOCOL.retryable)
    }

    @Test
    fun transientErrorsAreRetryable() {
        assertTrue(LlmErrorKind.TRANSIENT.retryable)
        assertTrue(LlmErrorKind.RATE_LIMIT.retryable)
        assertTrue(LlmErrorKind.UPSTREAM.retryable)
    }

    @Test
    fun timeoutIsRetryableAndHasActionableMessage() {
        assertTrue(LlmErrorKind.TIMEOUT.retryable)
        assertEquals(
            "请求超时，请检查网络或稍后重试",
            LlmClient.friendlyError(LlmException(LlmErrorKind.TIMEOUT, "deadline")),
        )
        assertEquals(60_000L, LlmClient.TOTAL_TIMEOUT_MS)
        assertEquals(30_000L, LlmClient.FIRST_EVENT_TIMEOUT_MS)
    }

    @Test
    fun friendlyErrorsAreActionableAndDoNotExposeProviderBody() {
        assertEquals("密钥无效或无权限，请检查 API Key", LlmClient.friendlyError(LlmException(LlmErrorKind.AUTH, "HTTP 401 secret")))
        assertEquals(
            "接口地址不存在，请检查 API 地址是否含版本路径（如 /v1）",
            LlmClient.friendlyError(LlmException(LlmErrorKind.ENDPOINT, "HTTP 404 secret")),
        )
        assertEquals(
            "模型服务暂时不可用，请稍后再试",
            LlmClient.friendlyError(LlmException(LlmErrorKind.TRANSIENT, "HTTP 503 secret")),
        )
    }
}
