package com.takeyourpill.app.ui.today

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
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
    private lateinit var clock: FixedClockProvider
    private lateinit var repository: TakeYourPillRepository
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TakeYourPillDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = ConfigStore(File(tempFolder.root, "config.json"))
        configStore.update { it.copy(onboardingCompletado = true) }
        clock = FixedClockProvider(
            date = LocalDate.of(2026, 12, 30),
            time = LocalTime.of(12, 54)
        )
        repository = TakeYourPillRepository(db, configStore, clock)
        runBlocking { repository.seedSampleData() }
        viewModel = MainViewModel(repository, clock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun sphereDayNightAndTimelineRenderAndMatchMockupControls() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify Esfera Day controls matching index.html
        composeRule.onNodeWithText("Hoy, 30 dic").assertIsDisplayed()
        composeRule.onNodeWithText("1 toma sin confirmar hoy · Paracetamol 12:00").assertIsDisplayed()
        composeRule.onNodeWithText("1 de 4 tomas").assertIsDisplayed()
        composeRule.onNodeWithText("Ibuprofeno").assertIsDisplayed()
        composeRule.onNodeWithText("400 mg · 14:00").assertIsDisplayed()
        composeRule.onNodeWithText("Confirmar toma").assertIsDisplayed()
        composeRule.onNodeWithText("Posponer 15 min").assertIsDisplayed()
        composeRule.onNodeWithText("Omitir").assertIsDisplayed()
        composeRule.onNodeWithText("SIGUIENTE").assertIsDisplayed()
        composeRule.onNodeWithText("Magnesio · 20:00").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_esfera_day.png")

        // Switch to Night mode via quick toggle
        composeRule.onNodeWithContentDescription("Cambiar tema").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_esfera_night.png")

        // Switch back to Day mode and open Timeline view
        composeRule.onNodeWithContentDescription("Cambiar tema").performClick()
        composeRule.onNodeWithContentDescription("Vista Línea temporal").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Progreso diario · 25%").assertIsDisplayed()
        composeRule.onNodeWithText("Vitamina D").assertIsDisplayed()
        composeRule.onNodeWithText("Completada").assertIsDisplayed()
        composeRule.onNodeWithText("Sin confirmar").assertIsDisplayed()
        composeRule.onNodeWithText("Ignorar alerta").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage("src/test/snapshots/hoy_timeline_day.png")
    }

    @Test
    fun confirmUndoPostponeAndWarningBannerActionsWork() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno").fetchSemanticsNodes().isNotEmpty()
        }

        // Confirm Ibuprofeno -> counter advances to 2 de 4, focus moves to Magnesio, Undo toast appears
        composeRule.onNodeWithText("Confirmar toma").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("2 de 4 tomas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Ibuprofeno confirmada").assertIsDisplayed()
        composeRule.onNodeWithText("Deshacer").assertIsDisplayed()
        composeRule.onNodeWithText("Magnesio").assertIsDisplayed()

        // Undo restores Ibuprofeno as active focus and 1 de 4 tomas
        composeRule.onNodeWithText("Deshacer").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("1 de 4 tomas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Ibuprofeno").assertIsDisplayed()

        // Postpone 15 min shifts 14:00 -> 14:15
        composeRule.onNodeWithText("Posponer 15 min").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("400 mg · 14:15").fetchSemanticsNodes().isNotEmpty()
        }

        // Resolve today's warning via banner "La tomé" -> badge drops from 5 to 4
        composeRule.onNodeWithText("La tomé").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("4").fetchSemanticsNodes().isNotEmpty()
        }

        // Confirm remaining 2 doses -> Day completed screen!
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
