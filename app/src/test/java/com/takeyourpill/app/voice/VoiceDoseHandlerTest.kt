package com.takeyourpill.app.voice

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class VoiceDoseHandlerTest {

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
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createEnv(hour: Int, minute: Int): Pair<TakeYourPillRepository, VoiceDoseHandler> {
        val clock = FixedClockProvider(
            date = LocalDate.of(2026, 12, 30),
            time = LocalTime.of(hour, minute)
        )
        val repo = TakeYourPillRepository(db, configStore, clock)
        return repo to VoiceDoseHandler(repo, clock)
    }

    @Test
    fun returnsDisabledWhenVoiceAppActionsTurnedOff() = runTest {
        configStore.update { it.copy(permisos = it.permisos.copy(appActionsVoz = false)) }
        val (repo, handler) = createEnv(14, 5)
        repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")

        val outcome = handler.handleLogDoseCommand()
        assertTrue(outcome is VoiceActionOutcome.Disabled)
    }

    @Test
    fun singleDueDoseRegistersImmediatelyAsOnTimeWithUndo() = runTest {
        val (repo, handler) = createEnv(14, 5)
        repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")

        val outcome = handler.handleLogDoseCommand()
        assertTrue(outcome is VoiceActionOutcome.Registered)
        val reg = outcome as VoiceActionOutcome.Registered
        assertEquals("Ibuprofeno", reg.dose.treatmentName)
        assertFalse(reg.isLate)
        assertEquals(DoseStatus.COMPLETED, repo.observeDoseLogsByDate("2026-12-30").first().first().status)

        // Undo reverts it cleanly
        assertTrue(repo.undoLastAction())
        assertEquals(DoseStatus.PENDING, repo.observeDoseLogsByDate("2026-12-30").first().first().status)
    }

    @Test
    fun singleWarningDoseRegistersImmediatelyAsLate() = runTest {
        val (repo, handler) = createEnv(12, 54)
        repo.addTreatment("Paracetamol", "1 g", "12:00", "Con agua")
        repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")

        val outcome = handler.handleLogDoseCommand()
        assertTrue(outcome is VoiceActionOutcome.Registered)
        val reg = outcome as VoiceActionOutcome.Registered
        assertEquals("Paracetamol", reg.dose.treatmentName)
        assertTrue(reg.isLate)
    }

    @Test
    fun multipleActionableDosesNeverGuessAndRequestDisambiguation() = runTest {
        val (repo, handler) = createEnv(14, 5)
        repo.addTreatment("Paracetamol", "1 g", "12:00", "Con agua") // warning
        repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida") // due now

        val outcome = handler.handleLogDoseCommand()
        assertTrue(outcome is VoiceActionOutcome.NeedsDisambiguation)
        val disamb = outcome as VoiceActionOutcome.NeedsDisambiguation
        assertEquals(2, disamb.candidates.size)

        // Neither dose should be saved before user chooses
        val logs = repo.observeDoseLogsByDate("2026-12-30").first()
        assertTrue(logs.all { it.status == DoseStatus.PENDING })
    }

    @Test
    fun onlyFutureDoseRequestsExplicitEarlyConfirmation() = runTest {
        val (repo, handler) = createEnv(10, 0)
        repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")

        val outcome = handler.handleLogDoseCommand()
        assertTrue(outcome is VoiceActionOutcome.NeedsEarlyConfirmation)
        val early = outcome as VoiceActionOutcome.NeedsEarlyConfirmation
        assertEquals("Ibuprofeno", early.nextFutureDose.treatmentName)

        // Must remain pending until user confirms
        assertEquals(DoseStatus.PENDING, repo.observeDoseLogsByDate("2026-12-30").first().first().status)
    }

    @Test
    fun allCompletedReturnsNothingToRegister() = runTest {
        val (repo, handler) = createEnv(14, 5)
        repo.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")
        val id = repo.observeDoseLogsByDate("2026-12-30").first().first().id
        repo.confirmDose(id)

        val outcome = handler.handleLogDoseCommand()
        assertTrue(outcome is VoiceActionOutcome.NothingToRegister)
    }
}
