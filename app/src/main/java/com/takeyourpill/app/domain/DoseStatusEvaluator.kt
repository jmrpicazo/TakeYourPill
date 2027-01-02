package com.takeyourpill.app.domain

import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.model.DoseStatus

enum class CalendarDayIndicator {
    NONE,
    COMPLETE,
    WARNING,
    OMITTED,
    TODAY
}

object DoseStatusEvaluator {

    const val DEFAULT_GRACE_MINUTES = 15

    fun effectiveStatus(
        dose: DoseLogEntity,
        todayKey: String,
        currentTimeHhmm: String,
        graceMinutes: Int = DEFAULT_GRACE_MINUTES
    ): DoseStatus {
        if (dose.status != DoseStatus.PENDING) return dose.status
        if (dose.dateKey < todayKey) return DoseStatus.WARNING
        if (dose.dateKey == todayKey) {
            val nowMin = TimeUtils.parseHhmmToMinutes(currentTimeHhmm)
            val scheduledMin = TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
            if (nowMin - scheduledMin > graceMinutes) {
                return DoseStatus.WARNING
            }
        }
        return DoseStatus.PENDING
    }

    fun isFutureDose(
        dose: DoseLogEntity,
        todayKey: String,
        currentTimeHhmm: String
    ): Boolean {
        if (dose.status != DoseStatus.PENDING) return false
        if (dose.dateKey > todayKey) return true
        if (dose.dateKey < todayKey) return false
        val nowMin = TimeUtils.parseHhmmToMinutes(currentTimeHhmm)
        val scheduledMin = TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
        return nowMin < scheduledMin
    }

    fun minutesUntilDose(
        dose: DoseLogEntity,
        todayKey: String,
        currentTimeHhmm: String
    ): Int {
        if (!isFutureDose(dose, todayKey, currentTimeHhmm)) return 0
        if (dose.dateKey > todayKey) return 24 * 60
        val nowMin = TimeUtils.parseHhmmToMinutes(currentTimeHhmm)
        val scheduledMin = TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
        return (scheduledMin - nowMin).coerceAtLeast(0)
    }

    fun formatCountdownSpanish(minutes: Int): String {
        val safe = minutes.coerceAtLeast(1)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours == 0 -> "En $mins min"
            mins == 0 -> "En $hours h"
            else -> "En $hours h $mins min"
        }
    }

    fun selectFocusDose(
        todayDoses: List<DoseLogEntity>,
        todayKey: String,
        currentTimeHhmm: String,
        graceMinutes: Int = DEFAULT_GRACE_MINUTES
    ): DoseLogEntity? {
        val sorted = todayDoses.sortedBy { TimeUtils.parseHhmmToMinutes(it.scheduledTime) }
        val firstPending = sorted.firstOrNull {
            effectiveStatus(it, todayKey, currentTimeHhmm, graceMinutes) == DoseStatus.PENDING
        }
        if (firstPending != null) return firstPending
        return sorted.firstOrNull {
            effectiveStatus(it, todayKey, currentTimeHhmm, graceMinutes) == DoseStatus.WARNING
        }
    }

    fun countTotalWarnings(
        allLogs: List<DoseLogEntity>,
        todayKey: String,
        currentTimeHhmm: String,
        graceMinutes: Int = DEFAULT_GRACE_MINUTES
    ): Int = allLogs.count {
        it.dateKey <= todayKey &&
            effectiveStatus(it, todayKey, currentTimeHhmm, graceMinutes) == DoseStatus.WARNING
    }

    fun warningDateKeysDescending(
        allLogs: List<DoseLogEntity>,
        todayKey: String,
        currentTimeHhmm: String,
        graceMinutes: Int = DEFAULT_GRACE_MINUTES
    ): List<String> = allLogs
        .filter {
            it.dateKey <= todayKey &&
                effectiveStatus(it, todayKey, currentTimeHhmm, graceMinutes) == DoseStatus.WARNING
        }
        .map { it.dateKey }
        .distinct()
        .sortedDescending()

    fun dayIndicator(
        dateKey: String,
        dayDoses: List<DoseLogEntity>,
        todayKey: String,
        currentTimeHhmm: String,
        graceMinutes: Int = DEFAULT_GRACE_MINUTES
    ): CalendarDayIndicator {
        if (dateKey > todayKey || dayDoses.isEmpty()) return CalendarDayIndicator.NONE
        val statuses = dayDoses.map { effectiveStatus(it, todayKey, currentTimeHhmm, graceMinutes) }
        return when {
            statuses.any { it == DoseStatus.WARNING } -> CalendarDayIndicator.WARNING
            statuses.all { it == DoseStatus.COMPLETED } -> CalendarDayIndicator.COMPLETE
            statuses.any { it == DoseStatus.IGNORED || it == DoseStatus.OMITTED } -> CalendarDayIndicator.OMITTED
            dateKey == todayKey -> CalendarDayIndicator.TODAY
            else -> CalendarDayIndicator.NONE
        }
    }
}
