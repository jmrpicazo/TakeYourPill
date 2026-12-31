package com.takeyourpill.app.domain

import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.ThemeMode

object ThemeResolver {

    /**
     * Resolves Day/Night theme strictly from user mode or time-of-day thresholds.
     * MVP rule: no ambient light sensor and no GPS/location solar calculations.
     */
    fun isDarkTheme(config: AppConfig, currentTimeHhmm: String): Boolean {
        return when (config.temaModo) {
            ThemeMode.NIGHT -> true
            ThemeMode.DAY -> false
            ThemeMode.AUTO -> {
                val now = TimeUtils.parseHhmmToMinutes(currentTimeHhmm)
                val nightStart = TimeUtils.parseHhmmToMinutes(config.inicioModoNoche)
                val dayStart = TimeUtils.parseHhmmToMinutes(config.inicioModoDia)
                if (nightStart >= dayStart) {
                    now >= nightStart || now < dayStart
                } else {
                    now in nightStart until dayStart
                }
            }
        }
    }

    fun statusSummary(config: AppConfig, currentTimeHhmm: String): String {
        val dark = isDarkTheme(config, currentTimeHhmm)
        val label = if (dark) "Noche" else "Día"
        return when (config.temaModo) {
            ThemeMode.AUTO -> "Activo: Modo $label · según horario ($currentTimeHhmm)"
            ThemeMode.DAY, ThemeMode.NIGHT -> "Activo: Modo $label · selección manual"
        }
    }
}
