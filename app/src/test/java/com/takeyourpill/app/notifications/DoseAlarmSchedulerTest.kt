package com.takeyourpill.app.notifications

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.data.model.PermissionsConfig
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DoseAlarmSchedulerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: TakeYourPillDatabase
    private lateinit var configStore: ConfigStore
    private lateinit var clock: FixedClockProvider
    private lateinit var repository: TakeYourPillRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TakeYourPillDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = ConfigStore(File(tempFolder.root, "config.json"))
        configStore.update {
            AppConfig(
                onboardingCompletado = true,
                margenAlertaMin = 15,
                permisos = PermissionsConfig(notificaciones = true, segundoPlano = true)
            )
        }
        val testDate = LocalDate.of(2027, 1, 2)
        val testTime = LocalTime.of(10, 0)
        clock = FixedClockProvider(
            date = testDate,
            time = testTime,
            epochMillis = testDate.atTime(testTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )
        repository = TakeYourPillRepository(db, configStore, clock)
    }

    @After
    fun tearDown() {
        DoseAlarmScheduler.cancelAll(context)
        db.close()
    }

    @Test
    fun schedulesExactReminderWarningAndRolloverAlarmsForUpcomingDoses() = runBlocking {
        // Past dose (08:00 -> reminder 08:00 and warning 08:15 both in past relative to 10:00)
        repository.addTreatment(
            name = "Vitamina D",
            dose = "1000 UI",
            timesHhmm = listOf("08:00"),
            note = "Desayuno"
        )
        // Upcoming multi-dose treatment (14:00 & 20:00 -> 2 reminders + 2 warnings = 4 dose alarms)
        repository.addTreatment(
            name = "Ibuprofeno",
            dose = "600 mg",
            timesHhmm = listOf("14:00", "20:00"),
            note = "Con comida"
        )

        val zone = ZoneId.systemDefault()
        val summary = DoseAlarmScheduler.rescheduleAll(context, repository, clock, zoneId = zone)

        assertEquals(4, summary.doseAlarmsScheduled)
        assertTrue(summary.rolloverScheduled)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val scheduled = Shadows.shadowOf(alarmManager).scheduledAlarms
        // 4 dose alarms + 1 midnight rollover = 5 alarms total
        assertEquals(5, scheduled.size)

        // Verify disabling notifications cancels all scheduled alarms cleanly
        configStore.update { it.copy(permisos = it.permisos.copy(notificaciones = false)) }
        val disabledSummary = DoseAlarmScheduler.rescheduleAll(context, repository, clock, zoneId = zone)
        assertEquals(0, disabledSummary.doseAlarmsScheduled)
        assertFalse(disabledSummary.rolloverScheduled)
        assertEquals(0, Shadows.shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun notificationDedupTracksStageAndResetsWhenPostponedToNewTime() {
        val dose = DoseLogEntity(
            id = 42L,
            treatmentId = 1L,
            scheduleId = 1L,
            dateKey = "2027-01-02",
            scheduledTime = "14:00",
            treatmentName = "Paracetamol",
            dose = "1 g",
            note = "Con agua",
            status = DoseStatus.PENDING
        )

        assertFalse(DoseNotificationHelper.wasNotified(context, dose, isWarning = false))
        DoseNotificationHelper.markNotified(context, dose, isWarning = false)
        assertTrue(DoseNotificationHelper.wasNotified(context, dose, isWarning = false))
        assertFalse(DoseNotificationHelper.wasNotified(context, dose, isWarning = true))

        // Postponing changes scheduledTime -> must allow notifying at the new time
        val postponed = dose.copy(scheduledTime = "14:15")
        assertFalse(DoseNotificationHelper.wasNotified(context, postponed, isWarning = false))
    }
}
