package com.takeyourpill.app.ui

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
import com.takeyourpill.app.data.model.PermissionsConfig
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
import com.takeyourpill.app.ui.onboarding.OnboardingOverlay
import com.takeyourpill.app.ui.theme.TomaClaraTheme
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
class OnboardingAndShellTest {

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
        clock = FixedClockProvider(
            date = LocalDate.of(2026, 12, 30),
            time = LocalTime.of(12, 54)
        )
        repository = TakeYourPillRepository(db, configStore, clock)
        viewModel = MainViewModel(repository, clock)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun onboardingFourStepsFlowAndBottomNavigationWorkEndToEnd() {
        composeRule.setContent {
            TakeYourPillApp(viewModel = viewModel)
        }

        // Step 1: Welcome
        composeRule.onNodeWithText("Bienvenido a Take Your Pill").assertIsDisplayed()
        composeRule.onNodeWithText("1/4").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/onboarding_step1_day.png")

        // Step 2: Essential permissions (Notifications, Background, Voice Gemini/Assistant, optional Camera; NO location!)
        composeRule.onNodeWithText("Siguiente").performClick()
        composeRule.onNodeWithText("Permisos esenciales").assertIsDisplayed()
        composeRule.onNodeWithText("Voz (Gemini / Asistente)").assertIsDisplayed()
        composeRule.onNodeWithText("Cámara (opcional)").assertIsDisplayed()
        composeRule.onNodeWithText("2/4").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/onboarding_step2_day.png")

        // Step 3: Initial data choice
        composeRule.onNodeWithText("Siguiente").performClick()
        composeRule.onNodeWithText("Carga inicial").assertIsDisplayed()
        composeRule.onNodeWithText("Usar datos de ejemplo").assertIsDisplayed()
        composeRule.onNodeWithText("Añadir mi primera toma").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/onboarding_step3_day.png")

        // Step 4: Done
        composeRule.onNodeWithText("Siguiente").performClick()
        composeRule.onNodeWithText("¡Todo listo!").assertIsDisplayed()
        composeRule.onNodeWithText("Empezar").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/onboarding_step4_day.png")

        // Finish onboarding -> lands on Hoy with sample data & 5 warnings badge on Historial
        composeRule.onNodeWithText("Empezar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("5").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Hoy, 30 dic").assertIsDisplayed()
        composeRule.onNodeWithText("5").assertIsDisplayed()

        // Navigate through tabs and Settings + Back
        composeRule.onNodeWithText("Botiquín").performClick()
        composeRule.onNodeWithText("+ Añadir medicamento").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Ajustes").performClick()
        composeRule.onNodeWithText("APARIENCIA Y TEMA").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.onNodeWithText("+ Añadir medicamento").assertIsDisplayed()
    }

    @Test
    fun onboardingStep1RendersInNightTheme() {
        composeRule.setContent {
            TomaClaraTheme(darkTheme = true) {
                OnboardingOverlay(
                    step = 1,
                    permissions = PermissionsConfig(),
                    dataChoice = OnboardingDataChoice.SAMPLE,
                    onToggleNotifications = {},
                    onToggleBackground = {},
                    onToggleAppActions = {},
                    onToggleCamera = {},
                    onSelectDataChoice = {},
                    onPrev = {},
                    onNext = {},
                    onSkip = {},
                    onFinish = {}
                )
            }
        }
        composeRule.onNodeWithText("Bienvenido a Take Your Pill").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/onboarding_step1_night.png")
    }
}
