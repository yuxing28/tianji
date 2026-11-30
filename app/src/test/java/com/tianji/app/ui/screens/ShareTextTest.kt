package com.tianji.app.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTextTest {
    @Test
    fun defaultShareExcludesSensitiveInput() {
        val text = buildShareText("八字", "解读正文", "1990-05-15 · 张三 · 事业", false)

        assertFalse(text.contains("1990-05-15"))
        assertFalse(text.contains("张三"))
        assertTrue(text.contains("解读正文"))
    }

    @Test
    fun inputIsSharedOnlyWhenExplicitlyIncluded() {
        val text = buildShareText("八字", "解读正文", "测算摘要", true)

        assertTrue(text.contains("测算摘要"))
        assertTrue(text.contains("解读正文"))
    }
}
