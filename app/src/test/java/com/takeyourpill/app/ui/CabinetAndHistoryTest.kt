package com.takeyourpill.app.ui

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.model.ThemeMode
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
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
class CabinetAndHistoryTest {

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
    fun cabinetDisplaysTreatmentsSupportsAddDeleteUndoAndCapturesSnapshots() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Botiquín").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("+ Añadir medicamento").assertIsDisplayed()
        composeRule.onNodeWithText("Vitamina D").assertIsDisplayed()
        composeRule.onNodeWithText("Paracetamol").assertIsDisplayed()
        composeRule.onNodeWithText("Ibuprofeno").assertIsDisplayed()
        composeRule.onNodeWithText("Magnesio").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage("src/test/snapshots/botiquin_day.png")

        // Open inline add form and capture snapshot
        composeRule.onNodeWithText("+ Añadir medicamento").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cerrar formulario").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/botiquin_form_day.png")

        // Add Omeprazol
        composeRule.onNodeWithContentDescription("Nombre *").performTextInput("Omeprazol")
        composeRule.onNodeWithContentDescription("Dosis *").performTextInput("20 mg")
        composeRule.onNodeWithContentDescription("Indicación").performTextInput("En ayunas")
        composeRule.onNodeWithText("Guardar").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Omeprazol añadido a las 16:00").assertIsDisplayed()

        // Delete Omeprazol and Undo
        composeRule.onNodeWithContentDescription("Eliminar Omeprazol").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol eliminado").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Deshacer").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun historyCalendarHasNoBackupBlockReviewsWarningsAndCapturesSnapshots() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("5").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Historial").performClick()
        composeRule.waitForIdle()

        // Verify strict SPEC §4.3 controls & absence of backup/export block
        composeRule.onNodeWithText("5 tomas sin confirmar").assertIsDisplayed()
        composeRule.onNodeWithText("Diciembre 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Miércoles, 30 de diciembre").assertIsDisplayed()
        composeRule.onNodeWithText("Completa").assertIsDisplayed()
        composeRule.onNodeWithText("Con omisiones").assertIsDisplayed()
        composeRule.onAllNodesWithText("Crear copia .ZIP").assertCountEquals(0)
        composeRule.onAllNodesWithText("Exportar 2026.csv").assertCountEquals(0)

        composeRule.onRoot().captureRoboImage("src/test/snapshots/historial_day.png")

        // Capture Night snapshot too
        viewModel.setThemeMode(ThemeMode.NIGHT)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/historial_night.png")
        viewModel.setThemeMode(ThemeMode.DAY)
        composeRule.waitForIdle()

        // Click "Revisar" -> jumps from Dec 30 to previous warning day Dec 29
        composeRule.onNodeWithText("Revisar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Martes, 29 de diciembre").fetchSemanticsNodes().isNotEmpty()
        }

        // Resolve warning on Dec 29 (20:00 Magnesio, below fold) with "La tomé" -> drops from 5 to 4
        composeRule.onNodeWithText("La tomé").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("4 tomas sin confirmar").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Registro tardío").performScrollTo().assertIsDisplayed()

        // Undo brings back 5 warnings
        composeRule.onNodeWithText("Deshacer").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("5 tomas sin confirmar").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
