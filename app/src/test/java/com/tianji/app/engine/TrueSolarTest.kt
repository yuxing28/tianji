package com.tianji.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 真太阳时锚点（NOAA 均时差公式特征值）：
 * 2 月中旬均时差约 -14 分钟（全年最负）、11 月初约 +16 分钟（全年最正）、5 月中旬约 +3.6 分钟。
 * 经度修正 = (经度 − 120) × 4 分钟。移植自 ziwei-doushu true-solar-time.ts（MIT）。
 */
class TrueSolarTest {

    @Test
    fun `均时差 2月中旬约负14分钟`() {
        val eot = BaziEngine.equationOfTimeMinutes(2026, 2, 11)
        assertTrue("实际 $eot", eot in -15.5..-13.0)
    }

    @Test
    fun `均时差 11月初约正16分钟`() {
        val eot = BaziEngine.equationOfTimeMinutes(2026, 11, 3)
        assertTrue("实际 $eot", eot in 15.0..17.5)
    }

    @Test
    fun `北京经度116点4 中午校正约负11分钟 不跨日`() {
        val (total, dayOffset) = BaziEngine.trueSolarCorrection(2026, 5, 15, 12, 0, 116.4)
        // 经度修正 -14.4 + 均时差约 +3.6 ≈ -10.8
        assertTrue("实际 $total", total in -12.5..-9.0)
        assertEquals(0, dayOffset)
    }

    @Test
    fun `高经度深夜校正跨日`() {
        // 经度 130：+40 分钟；11 月初均时差约 +16 → 23:58 后跨到次日
        val (_, dayOffset) = BaziEngine.trueSolarCorrection(2026, 11, 3, 23, 58, 130.0)
        assertEquals(1, dayOffset)
    }

    @Test
    fun `校正后时辰跨界的排盘警告`() {
        // 午时中点 12:00，经度 96（修正 -96 分钟）→ 校正到约 10:24 = 巳时 → 时辰变更警告 + 按巳时排盘
        val r = BaziEngine.compute(LocalDate.of(2026, 5, 15), shichenIn = "午", sex = "男", longitude = 96.0)
        assertTrue(r.warnings.any { it.contains("校正后时辰由 午 变为 巳") })
        assertTrue(r.shichenText.startsWith("巳"))
    }
}
