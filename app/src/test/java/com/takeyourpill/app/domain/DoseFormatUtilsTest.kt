package com.takeyourpill.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DoseFormatUtilsTest {

    @Test
    fun parseDoseSplitsAmountAndCanonicalUnit() {
        assertEquals("400" to "mg", DoseFormatUtils.parseDose("400 mg"))
        assertEquals("1000" to "UI", DoseFormatUtils.parseDose("1000 UI"))
        assertEquals("1" to "g", DoseFormatUtils.parseDose("1 g"))
        assertEquals("5" to "ml", DoseFormatUtils.parseDose("5 ml"))
        assertEquals("2" to "comprimido", DoseFormatUtils.parseDose("2 comprimidos"))
        assertEquals("1.5" to "cápsula", DoseFormatUtils.parseDose("1,5 cápsulas"))
    }

    @Test
    fun formatDosePluralizesCountUnitsCleanly() {
        assertEquals("20 mg", DoseFormatUtils.formatDose("20", "mg"))
        assertEquals("1 comprimido", DoseFormatUtils.formatDose("1", "comprimido"))
        assertEquals("2 comprimidos", DoseFormatUtils.formatDose("2", "comprimido"))
        assertEquals("1 cápsula", DoseFormatUtils.formatDose("1", "cápsula"))
        assertEquals("3 cápsulas", DoseFormatUtils.formatDose("3", "cápsula"))
        assertEquals("5 ml", DoseFormatUtils.formatDose("5", "ml"))
    }

    @Test
    fun generateIntervalTimesBuildsSortedDailySchedules() {
        assertEquals(
            listOf("00:00", "08:00", "16:00"),
            DoseFormatUtils.generateIntervalTimes(8, 0, 8)
        )
        assertEquals(
            listOf("04:15", "16:15"),
            DoseFormatUtils.generateIntervalTimes(16, 15, 12)
        )
        assertEquals(
            listOf("08:30", "20:30"),
            DoseFormatUtils.generateIntervalTimes(8, 30, 12)
        )
    }
}
