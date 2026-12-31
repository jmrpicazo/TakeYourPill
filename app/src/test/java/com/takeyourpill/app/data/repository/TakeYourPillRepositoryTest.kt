package com.takeyourpill.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.domain.FixedClockProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class TakeYourPillRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: TakeYourPillDatabase
    private lateinit var configStore: ConfigStore
    private lateinit var clock: FixedClockProvider
    private lateinit var repository: TakeYourPillRepository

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
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seedSampleDataMatchesMockupFiveTotalWarningsAt1254() = runTest {
        repository.seedSampleData()

        val treatments = repository.observeTreatments().first()
        val allLogs = repository.observeAllDoseLogs().first()
        val totalWarnings = DoseStatusEvaluator.countTotalWarnings(
            allLogs = allLogs,
            todayKey = clock.todayKey(),
            currentTimeHhmm = clock.currentTimeHhmm()
        )

        assertEquals(4, treatments.size)
        assertEquals(5, totalWarnings)
    }

    @Test
    fun addToggleAndDeleteTreatmentSyncsTodaysDosesAndSupportsUndo() = runTest {
        val id = repository.addTreatment(
            name = "Omeprazol",
            dose = "20 mg",
            timeHhmm = "16:00",
            note = "En ayunas"
        )

        val todayLogs = repository.observeDoseLogsByDate(clock.todayKey()).first()
        assertEquals(1, todayLogs.size)
        assertEquals("Omeprazol", todayLogs.first().treatmentName)

        // Pause removes today's pending dose
        val nowActive = repository.toggleTreatmentActive(id)
        assertEquals(false, nowActive)
        assertTrue(repository.observeDoseLogsByDate(clock.todayKey()).first().isEmpty())

        // Re-enable restores today's pending dose
        val reactivated = repository.toggleTreatmentActive(id)
        assertEquals(true, reactivated)
        assertEquals(1, repository.observeDoseLogsByDate(clock.todayKey()).first().size)

        // Delete removes treatment and supports Undo
        val deletedName = repository.deleteTreatment(id)
        assertEquals("Omeprazol", deletedName)
        assertTrue(repository.observeTreatments().first().isEmpty())

        assertTrue(repository.undoLastAction())
        assertEquals(1, repository.observeTreatments().first().size)
        assertEquals(1, repository.observeDoseLogsByDate(clock.todayKey()).first().size)
    }

    @Test
    fun confirmPostponeOmitAndUndoWorkAsExpected() = runTest {
        repository.addTreatment("Ibuprofeno", "400 mg", "14:00", "Con comida")
        val initialDose = repository.observeDoseLogsByDate(clock.todayKey()).first().first()

        // Postpone 15 minutes
        val postponed = repository.postponeDose(initialDose.id, 15)
        assertNotNull(postponed)
        assertEquals("14:15", postponed?.scheduledTime)

        // Confirm dose
        val confirmed = repository.confirmDose(initialDose.id, isLate = false)
        assertEquals(DoseStatus.COMPLETED, confirmed?.status)
        assertEquals("12:54", confirmed?.registeredAt)
        assertFalse(confirmed!!.isLate)

        // Undo reverts to postponed pending state
        assertTrue(repository.undoLastAction())
        val reverted = repository.observeDoseLogsByDate(clock.todayKey()).first().first()
        assertEquals(DoseStatus.PENDING, reverted.status)
        assertEquals("14:15", reverted.scheduledTime)

        // Omit dose
        val omitted = repository.omitDose(reverted.id)
        assertEquals(DoseStatus.OMITTED, omitted?.status)
    }

    @Test
    fun deleteTreatmentPreservesHistoricalLogsAndRemovesOnlyTodaysPendingDose() = runTest {
        repository.seedSampleData()
        // Treatment 3 is Ibuprofeno (14:00, pending today, plus 42 days of historical logs)
        val allBefore = repository.observeAllDoseLogs().first()
        val ibuHistoryBefore = allBefore.filter { it.treatmentName == "Ibuprofeno" && it.dateKey < clock.todayKey() }
        assertTrue(ibuHistoryBefore.isNotEmpty())
        assertTrue(allBefore.any { it.treatmentName == "Ibuprofeno" && it.dateKey == clock.todayKey() && it.status == DoseStatus.PENDING })

        val deletedName = repository.deleteTreatment(3L)
        assertEquals("Ibuprofeno", deletedName)

        val allAfter = repository.observeAllDoseLogs().first()
        val ibuTodayAfter = allAfter.filter { it.treatmentName == "Ibuprofeno" && it.dateKey == clock.todayKey() }
        val ibuHistoryAfter = allAfter.filter { it.treatmentName == "Ibuprofeno" && it.dateKey < clock.todayKey() }

        // Today's pending dose removed; historical logs preserved with treatmentId = null
        assertTrue(ibuTodayAfter.isEmpty())
        assertEquals(ibuHistoryBefore.size, ibuHistoryAfter.size)
        assertTrue(ibuHistoryAfter.all { it.treatmentId == null })

        // Undo restores treatment and today's pending dose
        assertTrue(repository.undoLastAction())
        val allRestored = repository.observeAllDoseLogs().first()
        assertEquals(allBefore.size, allRestored.size)
        assertTrue(repository.observeTreatments().first().any { it.treatment.id == 3L })
    }

    @Test
    fun addTreatmentRespectsDaysOfWeekMaskForToday() = runTest {
        // 2026-12-30 is Wednesday (index 2 in Monday=0..Sunday=6)
        repository.addTreatment(
            name = "Vitamina B12",
            dose = "1000 mcg",
            timeHhmm = "09:00",
            note = "Solo lunes",
            daysOfWeek = "1000000"
        )
        assertTrue(repository.observeDoseLogsByDate(clock.todayKey()).first().isEmpty())
    }
}
