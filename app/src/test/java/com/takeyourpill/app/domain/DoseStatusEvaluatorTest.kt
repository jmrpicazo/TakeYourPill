package com.takeyourpill.app.domain

import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.model.DoseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoseStatusEvaluatorTest {

    private val today = "2026-12-30"

    private fun log(
        id: Long = 1L,
        dateKey: String = today,
        time: String = "12:00",
        status: DoseStatus = DoseStatus.PENDING
    ) = DoseLogEntity(
        id = id,
        treatmentId = 1L,
        scheduleId = 1L,
        dateKey = dateKey,
        scheduledTime = time,
        treatmentName = "Paracetamol",
        dose = "1 g",
        note = "Con agua",
        status = status
    )

    @Test
    fun pendingDoseWithin15MinuteGraceStaysPending() {
        val dose = log(time = "12:00", status = DoseStatus.PENDING)
        assertEquals(
            DoseStatus.PENDING,
            DoseStatusEvaluator.effectiveStatus(dose, today, "12:15", graceMinutes = 15)
        )
    }

    @Test
    fun pendingDoseAfter15MinuteGraceBecomesWarning() {
        val dose = log(time = "12:00", status = DoseStatus.PENDING)
        assertEquals(
            DoseStatus.WARNING,
            DoseStatusEvaluator.effectiveStatus(dose, today, "12:16", graceMinutes = 15)
        )
    }

    @Test
    fun pastDayPendingDoseAlwaysBecomesWarning() {
        val dose = log(dateKey = "2026-12-29", time = "20:00", status = DoseStatus.PENDING)
        assertEquals(
            DoseStatus.WARNING,
            DoseStatusEvaluator.effectiveStatus(dose, today, "08:00")
        )
    }

    @Test
    fun selectFocusDosePrefersPendingBeforeWarning() {
        val doses = listOf(
            log(id = 1, time = "08:00", status = DoseStatus.COMPLETED),
            log(id = 2, time = "12:00", status = DoseStatus.PENDING), // warning at 12:54
            log(id = 3, time = "14:00", status = DoseStatus.PENDING),
            log(id = 4, time = "20:00", status = DoseStatus.PENDING)
        )
        val focus = DoseStatusEvaluator.selectFocusDose(doses, today, "12:54")
        assertEquals(3L, focus?.id)
    }

    @Test
    fun selectFocusDoseFallsBackToWarningWhenNoPendingLeft() {
        val doses = listOf(
            log(id = 1, time = "08:00", status = DoseStatus.COMPLETED),
            log(id = 2, time = "12:00", status = DoseStatus.PENDING)
        )
        val focus = DoseStatusEvaluator.selectFocusDose(doses, today, "12:54")
        assertEquals(2L, focus?.id)
    }

    @Test
    fun selectFocusDoseReturnsNullWhenAllResolved() {
        val doses = listOf(
            log(id = 1, time = "08:00", status = DoseStatus.COMPLETED),
            log(id = 2, time = "12:00", status = DoseStatus.OMITTED)
        )
        assertNull(DoseStatusEvaluator.selectFocusDose(doses, today, "12:54"))
    }

    @Test
    fun dayIndicatorPrioritizesWarningThenCompleteThenOmittedThenToday() {
        assertEquals(
            CalendarDayIndicator.WARNING,
            DoseStatusEvaluator.dayIndicator(
                today,
                listOf(log(time = "08:00", status = DoseStatus.COMPLETED), log(time = "12:00", status = DoseStatus.PENDING)),
                today,
                "12:54"
            )
        )
        assertEquals(
            CalendarDayIndicator.COMPLETE,
            DoseStatusEvaluator.dayIndicator(
                "2026-12-28",
                listOf(log(dateKey = "2026-12-28", status = DoseStatus.COMPLETED)),
                today,
                "12:54"
            )
        )
        assertEquals(
            CalendarDayIndicator.OMITTED,
            DoseStatusEvaluator.dayIndicator(
                "2026-12-26",
                listOf(
                    log(dateKey = "2026-12-26", status = DoseStatus.COMPLETED),
                    log(dateKey = "2026-12-26", status = DoseStatus.IGNORED)
                ),
                today,
                "12:54"
            )
        )
        assertEquals(
            CalendarDayIndicator.TODAY,
            DoseStatusEvaluator.dayIndicator(
                today,
                listOf(log(time = "14:00", status = DoseStatus.PENDING)),
                today,
                "12:54"
            )
        )
        assertEquals(
            CalendarDayIndicator.NONE,
            DoseStatusEvaluator.dayIndicator(
                "2026-12-31",
                listOf(log(dateKey = "2026-12-31", status = DoseStatus.PENDING)),
                today,
                "12:54"
            )
        )
    }

    @Test
    fun futureDoseStrictExactBoundaryAndCountdownFormatting() {
        val dose = log(time = "09:00", status = DoseStatus.PENDING)
        assertTrue(DoseStatusEvaluator.isFutureDose(dose, today, "08:59"))
        assertEquals(1, DoseStatusEvaluator.minutesUntilDose(dose, today, "08:59"))
        assertFalse(DoseStatusEvaluator.isFutureDose(dose, today, "09:00"))
        assertEquals(0, DoseStatusEvaluator.minutesUntilDose(dose, today, "09:00"))
        assertFalse(DoseStatusEvaluator.isFutureDose(dose, today, "09:05"))

        val completed = log(time = "09:00", status = DoseStatus.COMPLETED)
        assertFalse(DoseStatusEvaluator.isFutureDose(completed, today, "08:00"))

        assertEquals("En 45 min", DoseStatusEvaluator.formatCountdownSpanish(45))
        assertEquals("En 1 h", DoseStatusEvaluator.formatCountdownSpanish(60))
        assertEquals("En 1 h 6 min", DoseStatusEvaluator.formatCountdownSpanish(66))
    }
}
