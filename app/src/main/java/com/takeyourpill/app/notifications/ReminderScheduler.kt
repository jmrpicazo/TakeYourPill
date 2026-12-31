package com.takeyourpill.app.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.takeyourpill.app.data.model.AppConfig
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    const val PERIODIC_WORK_NAME = "tomaclara_periodic_dose_check"
    const val IMMEDIATE_WORK_TAG = "tomaclara_immediate_dose_check"

    fun syncWithConfig(context: Context, config: AppConfig) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (config.permisos.segundoPlano) {
            DoseNotificationHelper.ensureChannels(context)
            val periodic = PeriodicWorkRequestBuilder<DoseReminderWorker>(
                15,
                TimeUnit.MINUTES
            ).build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodic
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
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
