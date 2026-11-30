package com.tianji.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmConfigTest {
    private val valid = LlmConfig(
        baseUrl = "https://api.example.com/v1",
        apiKey = "test-key",
        model = "test-model",
    )

    @Test
    fun acceptsHttpsEndpoint() {
        assertNull(valid.validationError())
    }

    @Test
    fun acceptsHttpEndpointForLocalDevelopment() {
        assertNull(valid.copy(baseUrl = "http://localhost:8080/v1").validationError())
    }

    @Test
    fun rejectsUnsupportedSchemeAndMissingHost() {
        assertEquals("API 地址只支持 http 或 https", valid.copy(baseUrl = "ftp://example.com/v1").validationError())
        assertEquals("API 地址缺少有效域名", valid.copy(baseUrl = "https:///v1").validationError())
    }

    @Test
    fun rejectsEmbeddedCredentials() {
        assertEquals(
            "API 地址不应包含账号信息",
            valid.copy(baseUrl = "https://user:pass@example.com/v1").validationError(),
        )
    }

    @Test
    fun rejectsQueryAndFragment() {
        assertEquals(
            "API 地址不应包含查询参数或片段",
            valid.copy(baseUrl = "https://api.example.com/v1?token=test").validationError(),
        )
        assertEquals(
            "API 地址不应包含查询参数或片段",
            valid.copy(baseUrl = "https://api.example.com/v1#chat").validationError(),
        )
    }

    @Test
    fun acceptsUppercaseSchemeAndUsesFullValidationForConfiguredState() {
        assertNull(valid.copy(baseUrl = "HTTPS://api.example.com/v1").validationError())
        assertTrue(valid.isConfigured)
        assertFalse(valid.copy(apiKey = "").isConfigured)
    }

    @Test
    fun requiresAllConnectionFields() {
        assertEquals("请先填写 API 地址", valid.copy(baseUrl = " ").validationError())
        assertEquals("请先填写 API Key", valid.copy(apiKey = "").validationError())
        assertEquals("请先填写模型名", valid.copy(model = "").validationError())
    }
}
