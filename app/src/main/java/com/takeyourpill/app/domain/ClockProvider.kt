package com.takeyourpill.app.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

interface ClockProvider {
    fun todayDate(): LocalDate
    fun currentTime(): LocalTime
    fun nowEpochMillis(): Long

    fun todayKey(): String = todayDate().format(DATE_KEY_FORMATTER)
    fun currentTimeHhmm(): String = currentTime().format(TIME_HHMM_FORMATTER)

    companion object {
        val DATE_KEY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val TIME_HHMM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

class SystemClockProvider : ClockProvider {
    override fun todayDate(): LocalDate = LocalDate.now()
    override fun currentTime(): LocalTime = LocalTime.now()
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}

class FixedClockProvider(
    private val date: LocalDate,
    private val time: LocalTime,
    private val epochMillis: Long = 1_798_635_240_000L
) : ClockProvider {
    override fun todayDate(): LocalDate = date
    override fun currentTime(): LocalTime = time
    override fun nowEpochMillis(): Long = epochMillis
}

object TimeUtils {
    private val MONTHS_FULL = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )
    private val MONTHS_SHORT = listOf(
        "ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"
    )
    private val DAYS_OF_WEEK_ES = mapOf(
        java.time.DayOfWeek.MONDAY to "Lunes",
        java.time.DayOfWeek.TUESDAY to "Martes",
        java.time.DayOfWeek.WEDNESDAY to "Miércoles",
        java.time.DayOfWeek.THURSDAY to "Jueves",
        java.time.DayOfWeek.FRIDAY to "Viernes",
        java.time.DayOfWeek.SATURDAY to "Sábado",
        java.time.DayOfWeek.SUNDAY to "Domingo"
    )

    fun parseHhmmToMinutes(hhmm: String): Int {
        val parts = hhmm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h * 60 + m
    }

    fun formatMinutesToHhmm(totalMinutes: Int): String {
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        val h = normalized / 60
        val m = normalized % 60
        return "%02d:%02d".format(h, m)
    }

    fun addMinutes(hhmm: String, deltaMinutes: Int): String =
        formatMinutesToHhmm(parseHhmmToMinutes(hhmm) + deltaMinutes)

    fun formatTodayHeader(date: LocalDate): String =
        "Hoy, ${date.dayOfMonth} ${MONTHS_SHORT[date.monthValue - 1]}"

    fun formatMonthYear(year: Int, month1Based: Int): String =
        "${MONTHS_FULL[(month1Based - 1).coerceIn(0, 11)]} $year"

    fun formatLongSpanishDate(dateKey: String): String {
        val date = runCatching { LocalDate.parse(dateKey, ClockProvider.DATE_KEY_FORMATTER) }
            .getOrElse { return dateKey }
        val dayName = DAYS_OF_WEEK_ES[date.dayOfWeek].orEmpty()
        val monthLower = MONTHS_FULL[date.monthValue - 1].lowercase()
        return "$dayName, ${date.dayOfMonth} de $monthLower"
    }
}
