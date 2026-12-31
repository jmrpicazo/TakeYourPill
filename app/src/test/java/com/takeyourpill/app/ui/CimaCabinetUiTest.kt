package com.takeyourpill.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
import com.takeyourpill.app.data.cima.CimaMedicationResult
import com.takeyourpill.app.data.cima.CimaPhotoOption
import com.takeyourpill.app.data.cima.CimaPhotoType
import com.takeyourpill.app.data.cima.CimaRepository
import com.takeyourpill.app.data.cima.CimaResult
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.ImageStorageManager
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.ThemeMode
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h820dp-xxhdpi")
class CimaCabinetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: TakeYourPillDatabase
    private lateinit var configFile: File
    private lateinit var repository: TakeYourPillRepository
    private lateinit var fakeCima: FakeCimaRepository
    private lateinit var viewModel: MainViewModel

    private val clock = FixedClockProvider(
        date = LocalDate.of(2026, 12, 31),
        time = LocalTime.of(14, 0)
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, TakeYourPillDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configFile = File.createTempFile("takeyourpill_cima_ui", ".json")
        val store = ConfigStore(configFile)
        store.update { AppConfig(onboardingCompletado = true, temaModo = ThemeMode.DAY) }
        repository = TakeYourPillRepository(database, store, clock)
        runBlocking { repository.seedSampleData() }

        fakeCima = FakeCimaRepository()
        viewModel = MainViewModel(
            repository = repository,
            clockProvider = clock,
            cimaRepository = fakeCima,
            saveImageBytes = { bytes -> ImageStorageManager.saveFromBytes(context, bytes) }
        )
    }

    @After
    fun tearDown() {
        database.close()
        configFile.delete()
    }

    @Test
    fun cimaSearchAutofillsFormSelectsBoxByDefaultAllowsSwitchingToPillAndSavesLocally() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Botiquín and inline form
        composeRule.onNodeWithText("Botiquín").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("+ Añadir medicamento").performClick()
        composeRule.waitForIdle()

        // Open CIMA search panel and query "Enantyum"
        composeRule.onNodeWithText("Buscar en CIMA").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Nombre o Código Nacional").performTextInput("Enantyum")
        composeRule.onNodeWithText("Buscar").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Enantyum 25 mg Comprimidos").fetchSemanticsNodes().isNotEmpty()
        }

        // Select CIMA result -> auto-fills fields and loads Caja + Pastilla thumbnails
        composeRule.onNodeWithText("Enantyum 25 mg Comprimidos").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Código Nacional (CN): 654321").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Scroll the outer vertical form so the entire CIMA photo thumbnail strip is visible
        composeRule.onNodeWithContentDescription("Indicación").performScrollTo()
        composeRule.waitForIdle()

        // Verify Caja is selected by default and Pastilla is available
        composeRule.onNodeWithContentDescription("Foto CIMA Caja").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithContentDescription("Foto CIMA Pastilla").assertIsDisplayed().assertIsNotSelected()

        // Capture Roborazzi snapshot showing CIMA autofilled photo selector (Caja selected + Pastilla + Foto propia + Sin foto)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/botiquin_cima_form_day.png")

        // User prefers recognizing the pill -> tap Pastilla thumbnail and set Cada 8 h (3 doses/day)
        composeRule.onNodeWithContentDescription("Foto CIMA Pastilla").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Foto CIMA Pastilla").assertIsSelected()
        composeRule.onNodeWithContentDescription("Foto CIMA Caja").assertIsNotSelected()

        composeRule.onNodeWithText("Cada 8 h").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("3 tomas al día").performScrollTo().assertIsDisplayed()

        // Save and verify Room entity + local JPEG file persisted on disk
        composeRule.onNodeWithText("Guardar").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Enantyum 25 mg Comprimidos añadido (3 tomas/día)").fetchSemanticsNodes().isNotEmpty()
        }

        val saved = runBlocking {
            repository.observeTreatments().first().firstOrNull {
                it.treatment.nationalCode == "654321"
            }
        }
        assertNotNull(saved)
        assertEquals("Dexketoprofeno", saved!!.treatment.activeIngredient)
        assertEquals("Laboratorios Menarini S.A.", saved.treatment.manufacturer)
        assertEquals("Comprimido", saved.treatment.pharmaceuticalForm)
        assertEquals("25 mg", saved.treatment.dose)
        assertEquals(3, saved.schedules.size)
        assertTrue("Expected chosen CIMA photo to be saved locally", saved.treatment.imageLocalPath.isNotBlank())
        assertTrue("Expected saved local JPEG file to exist", File(saved.treatment.imageLocalPath).exists())
    }

    private class FakeCimaRepository : CimaRepository {
        private val boxUrl = "https://cima.aemps.es/cima/fotos/thumbnails/materialas/99999/box.jpg"
        private val pillUrl = "https://cima.aemps.es/cima/fotos/thumbnails/formafarmac/99999/pill.jpg"

        private val sampleMed = CimaMedicationResult(
            nationalCode = "654321",
            registrationNumber = "99999",
            name = "Enantyum 25 mg Comprimidos",
            activeIngredient = "Dexketoprofeno",
            manufacturer = "Laboratorios Menarini S.A.",
            pharmaceuticalForm = "Comprimido",
            doseAmount = "25",
            doseUnit = "mg",
            photos = listOf(
                CimaPhotoOption(url = boxUrl, type = CimaPhotoType.BOX, label = "Caja"),
                CimaPhotoOption(url = pillUrl, type = CimaPhotoType.PILL, label = "Pastilla")
            )
        )

        private val boxBytes = createSyntheticBoxImage()
        private val pillBytes = createSyntheticPillImage()

        override suspend fun lookupByNationalCode(cn6: String): CimaResult<CimaMedicationResult> =
            CimaResult.Success(sampleMed.copy(nationalCode = cn6))

        override suspend fun lookupByRegistrationNumber(nregistro: String): CimaResult<CimaMedicationResult> =
            CimaResult.Success(sampleMed)

        override suspend fun searchByName(query: String): CimaResult<List<CimaMedicationResult>> =
            CimaResult.Success(listOf(sampleMed))

        override suspend fun downloadImageBytes(url: String): ByteArray? = when (url) {
            boxUrl -> boxBytes
            pillUrl -> pillBytes
            else -> null
        }

        private fun createSyntheticBoxImage(): ByteArray {
            val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.rgb(235, 244, 248))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.rgb(24, 118, 146)
            canvas.drawRoundRect(24f, 34f, 136f, 126f, 16f, 16f, paint)
            paint.color = Color.WHITE
            canvas.drawRect(36f, 52f, 124f, 82f, paint)
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
            return out.toByteArray()
        }

        private fun createSyntheticPillImage(): ByteArray {
            val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.rgb(246, 244, 238))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.WHITE
            canvas.drawCircle(80f, 80f, 44f, paint)
            paint.color = Color.rgb(200, 212, 218)
            paint.strokeWidth = 4f
            canvas.drawLine(46f, 80f, 114f, 80f, paint)
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
            return out.toByteArray()
        }
    }
}
