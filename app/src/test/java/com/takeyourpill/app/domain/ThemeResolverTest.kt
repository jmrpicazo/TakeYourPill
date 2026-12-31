package com.takeyourpill.app.domain

import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.ThemeMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResolverTest {

    @Test
    fun manualModesAlwaysOverrideTimeThresholds() {
        val dayCfg = AppConfig(temaModo = ThemeMode.DAY, inicioModoNoche = "20:00", inicioModoDia = "07:30")
        val nightCfg = AppConfig(temaModo = ThemeMode.NIGHT, inicioModoNoche = "20:00", inicioModoDia = "07:30")

        assertFalse(ThemeResolver.isDarkTheme(dayCfg, "23:00"))
        assertTrue(ThemeResolver.isDarkTheme(nightCfg, "12:00"))
    }

    @Test
    fun autoModeUsesTimeThresholdsStrictlyAcrossMidnight() {
        val autoCfg = AppConfig(
            temaModo = ThemeMode.AUTO,
            inicioModoNoche = "20:00",
            inicioModoDia = "07:30"
        )

        assertTrue(ThemeResolver.isDarkTheme(autoCfg, "00:00"))
        assertTrue(ThemeResolver.isDarkTheme(autoCfg, "07:29"))
        assertFalse(ThemeResolver.isDarkTheme(autoCfg, "07:30"))
        assertFalse(ThemeResolver.isDarkTheme(autoCfg, "12:54"))
        assertFalse(ThemeResolver.isDarkTheme(autoCfg, "19:59"))
        assertTrue(ThemeResolver.isDarkTheme(autoCfg, "20:00"))
        assertTrue(ThemeResolver.isDarkTheme(autoCfg, "23:59"))
    }

    @Test
    fun statusSummaryExplainsManualVsScheduledMode() {
        val autoCfg = AppConfig(temaModo = ThemeMode.AUTO)
        val manualCfg = AppConfig(temaModo = ThemeMode.NIGHT)

        assertTrue(ThemeResolver.statusSummary(autoCfg, "12:54").contains("Modo Día"))
        assertTrue(ThemeResolver.statusSummary(autoCfg, "12:54").contains("12:54"))
        assertTrue(ThemeResolver.statusSummary(manualCfg, "12:54").contains("Modo Noche"))
        assertTrue(ThemeResolver.statusSummary(manualCfg, "12:54").contains("selección manual"))
    }
}
