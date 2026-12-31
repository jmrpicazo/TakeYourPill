package com.takeyourpill.app.ui

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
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
    fun cabinetDisplaysTreatmentsSupportsWheelPickerEditActiveIngredientDeleteUndoAndSnapshots() {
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
        composeRule.onNodeWithText("Principio activo: Colecalciferol").assertIsDisplayed()
        composeRule.onNodeWithText("Paracetamol").assertIsDisplayed()
        composeRule.onNodeWithText("Ibuprofeno").assertIsDisplayed()
        composeRule.onNodeWithText("Magnesio").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage("src/test/snapshots/botiquin_day.png")

        // Open inline add form and verify wheel picker (quarter-hour minutes) + capture snapshot
        composeRule.onNodeWithText("+ Añadir medicamento").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cerrar formulario").assertIsDisplayed()
        composeRule.onNodeWithText("Nuevo medicamento").assertIsDisplayed()
        composeRule.onNodeWithText("Horas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Minutos").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nuevo medicamento").performScrollTo()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/botiquin_form_day.png")

        // Add Omeprazol with active ingredient, structured dose (20 mg), laboratory, and quarter-hour minute 15 via wheel
        composeRule.onNodeWithContentDescription("Nombre *").performScrollTo().performTextInput("Omeprazol")
        composeRule.onNodeWithContentDescription("Principio activo").performScrollTo().performTextInput("Omeprazol magnésico")
        composeRule.onNodeWithContentDescription("Cantidad *").performScrollTo().performTextInput("20")
        composeRule.onNodeWithContentDescription("Laboratorio").performScrollTo().performTextInput("Cinfa")
        composeRule.onNodeWithText("Cada 12 h").performScrollTo()
        composeRule.onNodeWithContentDescription("Minuto 15").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Indicación").performScrollTo().performTextInput("En ayunas")
        composeRule.onNodeWithText("Guardar").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol añadido a las 16:15").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Omeprazol añadido a las 16:15").assertIsDisplayed()
        composeRule.onNodeWithText("Principio activo: Omeprazol magnésico").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cinfa").performScrollTo().assertIsDisplayed()

        // Edit Omeprazol -> switch to Cada 12 h (2 doses/day: 04:15 & 16:15) and save
        composeRule.onNodeWithContentDescription("Editar Omeprazol").performScrollTo()
        composeRule.onRoot().performTouchInput { swipeUp(startY = centerY, endY = top) }
        composeRule.onNodeWithContentDescription("Editar Omeprazol").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Editar medicamento").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Indicación").performScrollTo()
        composeRule.onNodeWithText("Cada 12 h").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 tomas al día").performScrollTo().assertIsDisplayed()
        // Scroll the first card below the form into view so "Guardar cambios" sits in the middle, above the toast
        composeRule.onNodeWithText("Vitamina D").performScrollTo()
        composeRule.onNodeWithText("Guardar cambios").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol actualizado").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("20 mg · 04:15 · 16:15 · En ayunas").performScrollTo().assertIsDisplayed()

        // Delete Omeprazol -> verify confirmation pop-up ("No" cancels, "Sí" deletes) and Undo
        composeRule.onNodeWithContentDescription("Eliminar Omeprazol").performScrollTo()
        composeRule.onRoot().performTouchInput { swipeUp(startY = centerY, endY = top) }
        composeRule.onNodeWithContentDescription("Eliminar Omeprazol").performClick()
        composeRule.onNodeWithText("¿Está usted seguro que desea eliminar?").assertIsDisplayed()
        composeRule.onNodeWithText("Medicamento: Omeprazol").assertIsDisplayed()
        composeRule.onNode(isDialog()).captureRoboImage("src/test/snapshots/delete_confirm_dialog_day.png")

        // Tap "No" -> dialog closes and Omeprazol remains
        composeRule.onNodeWithText("No").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("¿Está usted seguro que desea eliminar?").assertCountEquals(0)
        composeRule.onNodeWithText("Omeprazol").performScrollTo().assertIsDisplayed()

        // Tap delete again and confirm with "Sí" -> deletes and supports Undo
        composeRule.onNodeWithContentDescription("Eliminar Omeprazol").performScrollTo()
        composeRule.onRoot().performTouchInput { swipeUp(startY = centerY, endY = top) }
        composeRule.onNodeWithContentDescription("Eliminar Omeprazol").performClick()
        composeRule.onNodeWithText("¿Está usted seguro que desea eliminar?").assertIsDisplayed()
        composeRule.onNodeWithText("Sí").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol eliminado").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Deshacer").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Omeprazol").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun historyCalendarHasNoBackupBlockReviewsWarningsSupportsSwipeDeleteAndCapturesSnapshots() {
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
        composeRule.onNodeWithText("Desliza un registro a la izquierda para borrarlo").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Completa").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Con omisiones").assertIsDisplayed()
        composeRule.onAllNodesWithText("Crear copia .ZIP").assertCountEquals(0)
        composeRule.onAllNodesWithText("Exportar 2026.csv").assertCountEquals(0)

        composeRule.onNodeWithText("5 tomas sin confirmar").performScrollTo()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/historial_day.png")

        // Capture Night snapshot too
        viewModel.setThemeMode(ThemeMode.NIGHT)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/historial_night.png")
        viewModel.setThemeMode(ThemeMode.DAY)
        composeRule.waitForIdle()

        // Scroll doses cleanly into view, swipe left on Vitamina D (08:00), capture snapshot
        composeRule.onNodeWithText("Magnesio").performScrollTo()
        composeRule.onNodeWithText("Vitamina D").performScrollTo()
        composeRule.onNodeWithText("Vitamina D").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/historial_swipe_delete_day.png")

        // Tap red delete button -> confirmation pop-up appears -> "No" keeps record
        composeRule.onNodeWithContentDescription("Eliminar registro Vitamina D 08:00").performClick()
        composeRule.onNodeWithText("¿Está usted seguro que desea eliminar?").assertIsDisplayed()
        composeRule.onNodeWithText("Registro: Vitamina D · 08:00").assertIsDisplayed()
        composeRule.onNodeWithText("No").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Vitamina D").assertIsDisplayed()

        // Swipe left again -> tap delete -> confirm "Sí" -> deletes & Undo restores
        composeRule.onNodeWithText("Vitamina D").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Eliminar registro Vitamina D 08:00").performClick()
        composeRule.onNodeWithText("¿Está usted seguro que desea eliminar?").assertIsDisplayed()
        composeRule.onNodeWithText("Sí").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Registro de Vitamina D eliminado").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Vitamina D").assertCountEquals(0)

        // Undo restores deleted history entry
        composeRule.onNodeWithText("Deshacer").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Vitamina D").fetchSemanticsNodes().isNotEmpty()
        }

        // Click "Revisar" -> jumps from Dec 30 to previous warning day Dec 29
        composeRule.onNodeWithText("Revisar").performScrollTo().performClick()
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
