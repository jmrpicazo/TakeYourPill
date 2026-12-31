package com.takeyourpill.app.domain

object DoseFormatUtils {

    val DOSE_UNITS: List<String> = listOf(
        "mg",
        "g",
        "ml",
        "mcg",
        "UI",
        "comprimido",
        "cápsula",
        "sobre",
        "gotas",
        "pulsaciones"
    )

    private val DOSE_REGEX = Regex("^\\s*([0-9]+(?:[.,][0-9]+)?)\\s*(.*)$")

    /**
     * Splits a stored dose string like "400 mg", "1000 UI", "1 g", "5 ml", "2 comprimidos"
     * into (amount, canonicalUnit).
     */
    fun parseDose(rawDose: String): Pair<String, String> {
        val trimmed = rawDose.trim()
        if (trimmed.isEmpty()) return "" to "mg"
        val match = DOSE_REGEX.matchEntire(trimmed) ?: return trimmed to "mg"
        val amount = match.groupValues[1].replace(',', '.')
        val rawUnit = match.groupValues[2].trim()
        val matchedUnit = matchCanonicalUnit(rawUnit)
        return amount to matchedUnit
    }

    fun matchCanonicalUnit(rawUnit: String): String {
        val lower = rawUnit.trim().lowercase()
        return when {
            lower.isEmpty() -> "mg"
            lower == "mg" || lower.startsWith("mg/") || lower.contains("miligramo") -> "mg"
            lower == "g" || lower == "gr" || lower.contains("gramo") && !lower.contains("mili") && !lower.contains("micro") -> "g"
            lower == "ml" || lower.contains("mililitro") -> "ml"
            lower == "mcg" || lower == "µg" || lower == "ug" || lower.contains("microgramo") -> "mcg"
            lower == "ui" || lower == "u.i." || lower == "iu" -> "UI"
            lower.startsWith("comprimid") -> "comprimido"
            lower.startsWith("cápsul") || lower.startsWith("capsul") -> "cápsula"
            lower.startsWith("sobre") -> "sobre"
            lower.startsWith("gota") -> "gotas"
            lower.startsWith("pulsaci") || lower.startsWith("inhalaci") -> "pulsaciones"
            else -> DOSE_UNITS.firstOrNull { it.equals(rawUnit, ignoreCase = true) } ?: "mg"
        }
    }

    /**
     * Formats amount + canonical unit cleanly, pluralizing count-based units when amount != 1.
     */
    fun formatDose(amount: String, unit: String): String {
        val cleanAmount = amount.trim().replace(',', '.')
        val cleanUnit = unit.trim().ifEmpty { "mg" }
        if (cleanAmount.isEmpty()) return ""
        val numeric = cleanAmount.toDoubleOrNull()
        val isPlural = numeric != null && numeric != 1.0
        val displayUnit = when {
            isPlural && cleanUnit == "comprimido" -> "comprimidos"
            isPlural && cleanUnit == "cápsula" -> "cápsulas"
            isPlural && cleanUnit == "sobre" -> "sobres"
            else -> cleanUnit
        }
        return "$cleanAmount $displayUnit"
    }

    /**
     * Generates sorted unique daily times spaced by [intervalHours] (e.g. 8h -> 3 doses/day,
     * 12h -> 2 doses/day) starting from [startHour]:[startMinute].
     */
    fun generateIntervalTimes(
        startHour: Int,
        startMinute: Int,
        intervalHours: Int
    ): List<String> {
        val safeInterval = intervalHours.coerceIn(1, 24)
        val count = (24 / safeInterval).coerceAtLeast(1)
        val startTotal = (startHour.coerceIn(0, 23) * 60) + startMinute.coerceIn(0, 59)
        return (0 until count)
            .map { step ->
                val mins = (startTotal + step * safeInterval * 60) % (24 * 60)
                String.format(java.util.Locale.US, "%02d:%02d", mins / 60, mins % 60)
            }
            .distinct()
            .sortedBy { TimeUtils.parseHhmmToMinutes(it) }
    }

    fun normalizeTimesList(times: List<String>): List<String> {
        return times
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { TimeUtils.parseHhmmToMinutes(it) }
    }
}
