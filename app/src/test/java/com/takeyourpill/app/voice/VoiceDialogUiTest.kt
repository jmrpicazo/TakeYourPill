package com.takeyourpill.app.voice

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
class VoiceDialogUiTest {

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

    @Test
    fun voiceDisambiguationDialogAllowsUserToPickDoseWithoutGuessing() {
        val clock = FixedClockProvider(LocalDate.of(2026, 12, 30), LocalTime.of(14, 5))
        val repo = TakeYourPillRepository(db, configStore, clock)
        runBlocking {
            repo.addTreatment("Paracetamol", "1 g", "12:00", "Con agua")
            repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")
        }
        val vm = MainViewModel(repo, clock)

        composeRule.setContent {
            TakeYourPillApp(viewModel = vm)
        }

        vm.handleVoiceLogDoseCommand()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Registrar toma por voz").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(
            androidx.compose.ui.test.hasText("Paracetamol · 12:00") and
                androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())
        ).assertIsDisplayed()
        composeRule.onNode(
            androidx.compose.ui.test.hasText("Ibuprofeno · 14:00") and
                androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())
        ).assertIsDisplayed().performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ibuprofeno confirmada").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun voiceEarlyConfirmationDialogAsksBeforeAdvancingFutureDose() {
        val clock = FixedClockProvider(LocalDate.of(2026, 12, 30), LocalTime.of(10, 0))
        val repo = TakeYourPillRepository(db, configStore, clock)
        runBlocking {
            repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")
        }
        val vm = MainViewModel(repo, clock)

        composeRule.setContent {
            TakeYourPillApp(viewModel = vm)
        }

        vm.handleVoiceLogDoseCommand()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("¿Adelantar toma?").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.waitForIdle()
        // Dose was not registered when cancelled
        composeRule.onNodeWithText("0 de 1 tomas").assertIsDisplayed()
    }
}
