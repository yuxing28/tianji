package com.tianji.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * 锚点由 BaziEngine 已验证的日柱锚点推算：1990-05-15 = 庚辰(16)。
 * 1990-05-16 = 辛巳（巳月巳日 → 建，受死日）；1990-05-22 = 丁亥（巳月亥日 → 月破）；
 * 1990-05-23 = 戊子（庚午年 → 岁破日，冲午煞南，危日）。
 */
class AlmanacEngineTest {

    @Test
    fun `月支锚点 1990-05-15 所在节气月为巳`() {
        assertEquals("巳", BaziEngine.monthZhiAt(LocalDate.of(1990, 5, 15)))
    }

    @Test
    fun `1990-05-16 辛巳日 巳月巳日为建 受死日 煞东`() {
        val i = AlmanacEngine.dayInfo(LocalDate.of(1990, 5, 16))
        assertEquals("辛巳", i.dayGz)
        assertEquals("建", i.jianchu)
        assertTrue(i.flags.isEmpty())
        // 受死表：巳月受死在巳日
        assertTrue("受死应在俗忌中", "受死" in i.suji)
        assertEquals("冲猪(亥)", i.chong)
        // 巳日属巳酉丑组，煞东
        assertEquals("煞东", i.sha)
    }

    @Test
    fun `1990-05-22 丁亥日 巳月亥日为月破`() {
        val i = AlmanacEngine.dayInfo(LocalDate.of(1990, 5, 22))
        assertEquals("丁亥", i.dayGz)
        assertEquals("破", i.jianchu)
        assertTrue("月破应在大忌中", "月破" in i.flags)
        // 亥(11)-巳(5)=6 → 破；亥日组煞西；庚午年岁破为子日，非亥日
        assertEquals("煞西", i.sha)
        assertFalse("岁破日" in i.suji)
    }

    @Test
    fun `1990-05-23 戊子日 庚午年为岁破日 冲午煞南`() {
        val i = AlmanacEngine.dayInfo(LocalDate.of(1990, 5, 23))
        assertEquals("戊子", i.dayGz)
        // 子(0)-巳(5) → 7 → 危
        assertEquals("危", i.jianchu)
        assertTrue("岁破日应在俗忌中", "岁破日" in i.suji)
        assertEquals("冲马(午)", i.chong)
        // 子日属申子辰组，煞南
        assertEquals("煞南", i.sha)
        // 巳月正四废为壬子/癸亥，戊子不在其中
        assertFalse("正四废" in i.flags)
    }
}
