package com.takeyourpill.app.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.PermissionsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReminderSchedulerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun syncWithConfigSchedulesAndCancelsPeriodicReminderWork() {
        val enabledCfg = AppConfig(permisos = PermissionsConfig(notificaciones = true, segundoPlano = true))
        ReminderScheduler.syncWithConfig(context, enabledCfg)

        val wm = WorkManager.getInstance(context)
        val scheduled = wm.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_WORK_NAME).get()
        assertEquals(1, scheduled.size)
        val activeState = scheduled.first().state
        assertTrue(
            "Expected active work (ENQUEUED or RUNNING), was $activeState",
            activeState == WorkInfo.State.ENQUEUED || activeState == WorkInfo.State.RUNNING
        )

        val disabledCfg = AppConfig(permisos = PermissionsConfig(notificaciones = true, segundoPlano = false))
        ReminderScheduler.syncWithConfig(context, disabledCfg)

        val cancelled = wm.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_WORK_NAME).get()
        assertTrue(cancelled.isEmpty() || cancelled.all { it.state == WorkInfo.State.CANCELLED })
    }
}
