package com.takeyourpill.app.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.takeyourpill.app.TakeYourPillApplication
import com.takeyourpill.app.data.model.AppConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    const val PERIODIC_WORK_NAME = "tomaclara_periodic_dose_check"
    const val IMMEDIATE_WORK_TAG = "tomaclara_immediate_dose_check"

    fun syncWithConfig(context: Context, config: AppConfig) {
        val appContext = context.applicationContext
        val workManager = WorkManager.getInstance(appContext)
        if (config.permisos.segundoPlano) {
            DoseNotificationHelper.ensureChannels(appContext)
            val periodic = PeriodicWorkRequestBuilder<DoseReminderWorker>(
                15,
                TimeUnit.MINUTES
            ).build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodic
            )
            if (config.permisos.notificaciones) {
                val app = appContext as? TakeYourPillApplication
                if (app != null) {
                    CoroutineScope(Dispatchers.IO).launch {
                        DoseAlarmScheduler.rescheduleAll(
                            context = appContext,
                            repository = app.repository,
                            clockProvider = app.clockProvider
                        )
                    }
                }
            } else {
                DoseAlarmScheduler.cancelAll(appContext)
            }
        } else {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            DoseAlarmScheduler.cancelAll(appContext)
        }
    }

    fun triggerImmediateCheck(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<DoseReminderWorker>()
            .addTag(IMMEDIATE_WORK_TAG)
            .build()
        workManager.enqueue(request)
    }
}
