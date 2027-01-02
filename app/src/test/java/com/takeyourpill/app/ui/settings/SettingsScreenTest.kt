package com.takeyourpill.app.ui.settings

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.takeyourpill.app.data.backup.BackupManager
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.model.ThemeMode
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
import com.takeyourpill.app.ui.MainViewModel
import com.takeyourpill.app.ui.TakeYourPillApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h820dp-xxhdpi")
class SettingsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: TakeYourPillDatabase
    private lateinit var configStore: ConfigStore
    private lateinit var clock: FixedClockProvider
    private lateinit var repository: TakeYourPillRepository
    private lateinit var backupManager: BackupManager
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TakeYourPillDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = ConfigStore(File(tempFolder.root, "config.json"))
        configStore.update {
            it.copy(
                onboardingCompletado = true,
                ultimaCopia = "Hoy, 11:20"
            )
        }
        clock = FixedClockProvider(
            date = LocalDate.of(2026, 12, 30),
            time = LocalTime.of(12, 54)
        )
        repository = TakeYourPillRepository(db, configStore, clock)
        runBlocking { repository.seedSampleData() }
        backupManager = BackupManager(
            repository = repository,
            configStore = configStore,
            clockProvider = clock,
            localBackupsDir = File(tempFolder.root, "backups")
        )
        viewModel = MainViewModel(repository, clock, backupManager)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun settingsStrictGroupOrderControlsBackupsJsonAndSnapshots() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Ajustes").performClick()
        composeRule.waitForIdle()

        // Verify strict 3-group order (1 -> 2 -> 3) and absence of JSON config section
        val y1 = composeRule.onNodeWithText("APARIENCIA Y TEMA").fetchSemanticsNode().positionInRoot.y
        val y2 = composeRule.onNodeWithText("COPIA DE SEGURIDAD Y SINCRONIZACIÓN").fetchSemanticsNode().positionInRoot.y
        val y3 = composeRule.onNodeWithText("PERMISOS E INTEGRACIÓN").fetchSemanticsNode().positionInRoot.y
        assertTrue("Settings groups must follow 1 -> 2 -> 3 order ($y1, $y2, $y3)", y1 < y2 && y2 < y3)
        assertTrue(
            "JSON section must not appear in Settings",
            composeRule.onAllNodesWithText("CONFIGURACIÓN JSON (CONFIG.JSON)").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Copiar JSON button must not appear in Settings",
            composeRule.onAllNodesWithText("Copiar JSON").fetchSemanticsNodes().isEmpty()
        )

        // Top controls visible & capture Day snapshot
        composeRule.onNodeWithText("Automático").assertIsDisplayed()
        composeRule.onNodeWithText("Tamaño de texto").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Grande").performClick()
        composeRule.waitForIdle()
        assertTrue(repository.config.value.escalaTexto == com.takeyourpill.app.data.model.TextScaleMode.LARGE)
        composeRule.onNodeWithText("Normal").performClick()
        composeRule.waitForIdle()

        // Scroll back to top for clean Ajustes Day & Night snapshots
        composeRule.onNodeWithText("APARIENCIA Y TEMA").performScrollTo().assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/ajustes_day.png")

        // Switch to Night mode and capture Night snapshot
        composeRule.onNodeWithText("Noche").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/ajustes_night.png")

        // Back to Auto
        composeRule.onNodeWithText("Automático").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("100% local · Sin cuentas ni nube").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Exportar 2026.csv").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Crear copia .ZIP").performScrollTo().assertIsDisplayed()

        // Scroll to bottom section (Permissions & Voice) and capture snapshot
        composeRule.onNodeWithText("Volver a ver introducción (Onboarding)").performScrollTo().assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/ajustes_bottom_day.png")

        // Create local ZIP backup -> toast appears and ultima_copia updates
        composeRule.onNodeWithText("Crear copia .ZIP").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Copia .ZIP creada localmente").fetchSemanticsNodes().isNotEmpty()
        }

        // Stage a restore file and verify inline confirmation box
        val zipBytes = runBlocking { backupManager.buildZipBackupBytes() }
        viewModel.stageRestorePayload("takeyourpill_test.zip", zipBytes)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("¿Restaurar desde takeyourpill_test.zip?").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Confirmar").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Copia restaurada desde takeyourpill_test.zip").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify camera permission, notification/voice testers, pin shortcut button, and Assistant setup guide in Group 3
        composeRule.onNodeWithText("Cámara (escáner de cajas)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Probar notificación").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Probar comando de voz").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Fijar acceso directo en inicio").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cómo activar «Ok Google, registra la toma»").performScrollTo().assertIsDisplayed()

        // Verify relaunching Onboarding from Settings works (scroll fully to bottom clearance above the floating toast)
        composeRule.onNodeWithText("Volver a ver introducción (Onboarding)").performScrollTo()
        composeRule.onRoot().performTouchInput { swipeUp(startY = centerY, endY = top) }
        composeRule.onNodeWithText("Volver a ver introducción (Onboarding)").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Bienvenido a Take Your Pill").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Bienvenido a Take Your Pill").assertIsDisplayed()
    }
}
