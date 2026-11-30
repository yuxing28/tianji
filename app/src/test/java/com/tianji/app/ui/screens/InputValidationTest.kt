package com.tianji.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime

class InputValidationTest {
    @Test
    fun longitudeAllowsBlankAndValidValues() {
        assertNull(parseLongitudeOrNull(""))
        assertEquals(116.4, parseLongitudeOrNull(" 116.4 ")!!, 0.0)
        assertEquals(-180.0, parseLongitudeOrNull("-180")!!, 0.0)
        assertEquals(180.0, parseLongitudeOrNull("180")!!, 0.0)
    }

    @Test
    fun longitudeRejectsMalformedAndOutOfRangeValues() {
        listOf("abc", "NaN", "Infinity", "180.1", "-181").forEach { value ->
            assertThrows(IllegalArgumentException::class.java) { parseLongitudeOrNull(value) }
        }
    }

    @Test
    fun compassDegreesNormalizeFullTurn() {
        assertNull(parseCompassDegreesOrNull(""))
        assertEquals(182.5, parseCompassDegreesOrNull("182.5")!!, 0.0)
        assertEquals(0.0, parseCompassDegreesOrNull("360")!!, 0.0)
        assertThrows(IllegalArgumentException::class.java) { parseCompassDegreesOrNull("-0.1") }
        assertThrows(IllegalArgumentException::class.java) { parseCompassDegreesOrNull("360.1") }
    }

    @Test
    fun moveInYearUsesSupportedRange() {
        assertNull(parseMoveInYearOrNull(""))
        assertEquals(2018, parseMoveInYearOrNull("2018"))
        assertThrows(IllegalArgumentException::class.java) { parseMoveInYearOrNull("1863") }
        assertThrows(IllegalArgumentException::class.java) { parseMoveInYearOrNull("2101") }
        assertThrows(IllegalArgumentException::class.java) { parseMoveInYearOrNull("abc") }
    }

    @Test
    fun dailyContentIsStableWithinDayAndChangesAcrossDays() {
        val values = listOf("a", "b", "c")
        val day = LocalDate.of(2026, 11, 30)
        assertEquals(dailyPick(values, day), dailyPick(values, day))
        assertEquals("b", dailyPick(values, LocalDate.of(1970, 1, 2)))
    }

    @Test
    fun nextRefreshTargetsMidnight() {
        val zone = java.time.ZoneId.of("Asia/Shanghai")
        val late = ZonedDateTime.of(2026, 11, 30, 23, 59, 30, 0, zone)
        val noon = ZonedDateTime.of(2026, 11, 30, 12, 0, 0, 0, zone)
        assertEquals(31_000L, nextDayRefreshDelayMillis(late))
        assertEquals(43_201_000L, nextDayRefreshDelayMillis(noon))
    }
}
