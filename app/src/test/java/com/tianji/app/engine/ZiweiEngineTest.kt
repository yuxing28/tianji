package com.tianji.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 金标准盘：2000-08-16 寅时 女（期望值取自 iztro 官方测试 astro.test.ts 的 bySolar('2000-8-16', 2, '女')）。
 * 命宫壬午 / 身宫丙戌 / 木三局 / 命主破军 / 身主文昌 / 父母宫无主星有陀罗。
 */
class ZiweiEngineTest {

    private val chart = ZiweiEngine.compute(LocalDate.of(2000, 8, 16), "寅", "女")

    @Test
    fun `金标准盘 命宫身宫与五行局`() {
        assertEquals("午", chart.palaceByName("命宫")!!.branch)
        assertEquals("壬", chart.palaceByName("命宫")!!.ganzhi.first().toString())
        assertEquals("戌", chart.palaces.first { it.isShenGong }.branch)
        assertEquals(3, chart.ju)
        assertEquals("木三局", chart.juText)
    }

    @Test
    fun `金标准盘 命主身主与年干支`() {
        assertEquals("破军", chart.mingZhu)
        assertEquals("文昌", chart.shenZhu)
        assertEquals("庚辰", chart.yearGanzhi)
        assertEquals("阳女", chart.yinYangGender)
    }

    @Test
    fun `金标准盘 紫微坐命午宫 父母宫空宫带陀罗`() {
        val ming = chart.palaceByName("命宫")!!
        assertTrue("命宫应有紫微", ming.stars.any { it.name == "紫微" && it.type == "major" })
        // 破军是命主星（按命宫支查表），不在命宫：天府系顺行其破军落在申宫
        val parents = chart.palaceByName("父母")!!
        assertTrue("父母宫应无主星", parents.isEmpty)
        assertTrue("父母宫应有陀罗", parents.stars.any { it.name == "陀罗" })
        assertFalse("父母宫不应有文昌", parents.stars.any { it.name == "文昌" })
    }

    @Test
    fun `十二宫齐备且宫名唯一`() {
        assertEquals(12, chart.palaces.size)
        assertEquals(12, chart.palaces.map { it.name }.toSet().size)
        assertEquals(1, chart.palaces.count { it.isShenGong })
        assertEquals(1, chart.palaces.count { it.name == "命宫" })
    }

    @Test
    fun `大限每宫十年且首限等于局数`() {
        val ming = chart.palaceByName("命宫")!!
        // 阳女逆行：命宫起限 3-12（木三局），本宫即首限
        assertEquals(3, ming.daXianStart)
        // 全盘大限起点 = 3 + 10*i 的某个排列，且必须覆盖 3
        val starts = chart.palaces.map { it.daXianStart }.toSet()
        assertTrue(starts.contains(3))
        assertTrue("12 宫应有 12 个不同限起点", starts.size == 12)
    }

    @Test
    fun `丙年四化 同机昌廉`() {
        // 2000-08-16 庚辰年：庚 → 阳武阴同
        val all = chart.palaces.flatMap { it.stars }
        assertEquals("太阳", all.first { it.siHua == "禄" }.name)
        assertEquals("武曲", all.first { it.siHua == "权" }.name)
        assertEquals("太阴", all.first { it.siHua == "科" }.name)
        assertEquals("天同", all.first { it.siHua == "忌" }.name)
    }

    @Test
    fun `无时辰时拒绝排盘`() {
        val ex = runCatching { ZiweiEngine.compute(LocalDate.of(2000, 8, 16), "未知", "女") }
        assertTrue(ex.isFailure)
    }

    @Test
    fun `五行局锚点 纳音口径`() {
        // 甲子=海中金→金四局；丙寅=炉中火→火六局；壬午（金标准盘命宫）=杨柳木→木三局
        assertEquals(4, ZiweiEngine.juOf(0, 0))   // 甲(0)子(0)
        assertEquals(6, ZiweiEngine.juOf(2, 2))   // 丙(2)寅(2)
        assertEquals(3, ZiweiEngine.juOf(8, 6))   // 壬(8)午(6)
    }

    @Test
    fun `阳女逆行 兄弟宫大限为第二段`() {
        // 庚（阳）年女命：逆行。命宫 3-12（木三局），兄弟宫（命宫逆走一步）13-22
        val brothers = chart.palaceByName("兄弟")!!
        assertEquals(13, brothers.daXianStart)
    }

    @Test
    fun `真太阳时校正跨时辰 全盘重排`() {
        // 2000-08-16 寅时中点 04:00，经度 96（约 -101 分钟）→ 约 02:19 = 丑时
        val corrected = ZiweiEngine.compute(LocalDate.of(2000, 8, 16), "寅", "女", 96.0)
        assertEquals("丑", corrected.shichen)
        assertTrue(corrected.warnings.any { it.contains("校正后时辰由 寅 变为 丑") })
        // 无经度时无警告
        assertTrue(chart.warnings.isEmpty())
    }

    @Test
    fun `人话层 主星释义与宫位释义齐备`() {
        ZiweiEngine.STAR_GLOSS.forEach { (name, gloss) ->
            assertTrue("主星 $name 释义过短：$gloss", gloss.length >= 8)
        }
        assertEquals(14, ZiweiEngine.STAR_GLOSS.size)
        assertEquals(12, ZiweiEngine.PALACE_GLOSS.size)
    }
}
