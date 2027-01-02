package com.takeyourpill.app.ui.today

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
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
class TodayScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: TakeYourPillDatabase
    private lateinit var configStore: ConfigStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TakeYourPillDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = ConfigStore(File(tempFolder.root, "config.json"))
        configStore.update { it.copy(onboardingCompletado = true) }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createViewModelAt(time: LocalTime): MainViewModel {
        val clock = FixedClockProvider(
            date = LocalDate.of(2026, 12, 30),
            time = time
        )
        val repository = TakeYourPillRepository(db, configStore, clock)
        runBlocking { repository.seedSampleData() }
        return MainViewModel(repository, clock)
    }

    @Test
    fun futureDoseBlocksConfirmationDisablesActionButtonsShowsProminentTimeAndNavOrder() {
        // 12:54 -> Ibuprofeno (14:00) and Magnesio (20:00) are future doses
        val viewModel = createViewModelAt(LocalTime.of(12, 54))
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify bottom navigation order: Hoy (1st) -> Registro (2nd) -> Botiquín (3rd)
        val xHoy = composeRule.onNodeWithText("Hoy").fetchSemanticsNode().positionInRoot.x
        val xRegistro = composeRule.onNodeWithText("Registro").fetchSemanticsNode().positionInRoot.x
        val xBotiquin = composeRule.onNodeWithText("Botiquín").fetchSemanticsNode().positionInRoot.x
        assertTrue(
            "Expected Hoy < Registro < Botiquín ($xHoy, $xRegistro, $xBotiquin)",
            xHoy < xRegistro && xRegistro < xBotiquin
        )

        // Verify future-dose Esfera controls: prominent 14:00, countdown, NO Confirmar toma, disabled actions
        composeRule.onNodeWithText("Hoy, 30 dic").assertIsDisplayed()
        composeRule.onNodeWithText("1 toma sin confirmar hoy · Paracetamol 12:00").assertIsDisplayed()
        composeRule.onNodeWithText("1 de 4 tomas").assertIsDisplayed()
        composeRule.onNodeWithText("14:00").assertIsDisplayed()
        composeRule.onNodeWithText("Ibuprofeno").assertIsDisplayed()
        composeRule.onNodeWithText("400 mg").assertIsDisplayed()
        composeRule.onNodeWithText("En 1 h 6 min").assertIsDisplayed()
        composeRule.onAllNodesWithText("Confirmar toma").assertCountEquals(0)
        composeRule.onNodeWithText("Posponer 15 min").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("Omitir").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("SIGUIENTE").assertIsDisplayed()
        composeRule.onNodeWithText("Magnesio · 20:00").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_esfera_day.png")

        // Switch to Night mode via quick toggle
        composeRule.onNodeWithContentDescription("Cambiar tema").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_esfera_night.png")

        // Switch back to Day mode and open Timeline view -> future doses show "Programada" (no Confirmar)
        composeRule.onNodeWithContentDescription("Cambiar tema").performClick()
        composeRule.onNodeWithContentDescription("Vista Línea temporal").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Progreso diario · 25%").assertIsDisplayed()
        composeRule.onNodeWithText("Vitamina D").assertIsDisplayed()
        composeRule.onNodeWithText("Completada").assertIsDisplayed()
        composeRule.onNodeWithText("Sin confirmar").assertIsDisplayed()
        composeRule.onNodeWithText("Ignorar alerta").assertIsDisplayed()
        composeRule.onAllNodesWithText("Programada").assertCountEquals(2)
        composeRule.onAllNodesWithText("Confirmar").assertCountEquals(0)

        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_timeline_day.png")
    }

    @Test
    fun dueDoseUnlocksAtExactTimeSupportsConfirmUndoPostponeAndDayCompletion() {
        // 14:00 exact -> Ibuprofeno (14:00) is unlocked; Magnesio (20:00) is still future
        val viewModel = createViewModelAt(LocalTime.of(14, 0))
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Confirmar toma").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("14:00").assertIsDisplayed()
        composeRule.onNodeWithText("Ibuprofeno").assertIsDisplayed()
        composeRule.onNodeWithText("Confirmar toma").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Posponer 15 min").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Omitir").assertIsDisplayed().assertIsEnabled()

        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_esfera_due_day.png")

        // Confirm Ibuprofeno -> counter advances to 2 de 4, focus moves to Magnesio (20:00 -> future!)
        composeRule.onNodeWithText("Confirmar toma").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("2 de 4 tomas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Ibuprofeno confirmada").assertIsDisplayed()
        composeRule.onNodeWithText("Magnesio").assertIsDisplayed()
        composeRule.onNodeWithText("En 6 h").assertIsDisplayed()
        composeRule.onAllNodesWithText("Confirmar toma").assertCountEquals(0)
        composeRule.onNodeWithText("Posponer 15 min").assertIsNotEnabled()

        // Undo restores Ibuprofeno at 14:00 (due again)
        composeRule.onNodeWithText("Deshacer").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Confirmar toma").fetchSemanticsNodes().isNotEmpty()
        }

        // Postpone 15 min shifts 14:00 -> 14:15 (now future at 14:00 -> locks buttons again!)
        composeRule.onNodeWithText("Posponer 15 min").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("14:15").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("En 15 min").assertIsDisplayed()
        composeRule.onNodeWithText("Posponer 15 min").assertIsNotEnabled()
    }

    @Test
    fun allDosesCompletedShowsCompletionStateSnapshot() {
        // 20:05 -> Ibuprofeno (14:00, warning), Paracetamol (12:00, warning), Magnesio (20:00, due)
        val viewModel = createViewModelAt(LocalTime.of(20, 5))
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Magnesio").fetchSemanticsNodes().isNotEmpty()
        }

        // Confirm Magnesio (20:00), then remaining 2 warnings (Paracetamol & Ibuprofeno)
        composeRule.onNodeWithText("Confirmar toma").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("2 de 4 tomas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Confirmar toma").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("3 de 4 tomas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Confirmar toma").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("¡Día completado!").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("MAÑANA").assertIsDisplayed()
        composeRule.onNodeWithText("Vitamina D · 08:00").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_completed_day.png")
    }
}
