package com.takeyourpill.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.takeyourpill.app.TakeYourPillApplication
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.domain.TimeUtils

/**
 * Resilient periodic safety-net worker:
 * 1. Ensures today's doses are generated and refreshes exact AlarmManager wakeups.
 * 2. Delivers any due reminder or warning notification that has not already been posted today
 *    (deduplicated via [DoseNotificationHelper.wasNotified]), protecting against OEM alarm kills.
 */
class DoseReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? TakeYourPillApplication ?: return Result.success()
        val config = app.configStore.current
        if (!config.permisos.segundoPlano) {
            return Result.success()
        }

        val repository = app.repository
        val clock = app.clockProvider

        repository.ensureTodayDosesGenerated()

        if (!config.permisos.notificaciones) {
            return Result.success()
        }

        // Keep exact AlarmManager schedule fresh on every periodic wake
        DoseAlarmScheduler.rescheduleAll(
            context = applicationContext,
            repository = repository,
            clockProvider = clock
        )

        val todayKey = clock.todayKey()
        val nowHhmm = clock.currentTimeHhmm()
        val nowMin = TimeUtils.parseHhmmToMinutes(nowHhmm)
        val graceMin = config.margenAlertaMin

        val todayLogs = repository.getDoseLogsByDate(todayKey)
        for (dose in todayLogs) {
            if (dose.status != DoseStatus.PENDING) continue
            val schedMin = TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
            val delta = nowMin - schedMin
            if (delta < 0) continue

            val effective = DoseStatusEvaluator.effectiveStatus(
                dose = dose,
                todayKey = todayKey,
                currentTimeHhmm = nowHhmm,
                graceMinutes = graceMin
            )
            when {
                effective == DoseStatus.WARNING -> {
                    if (!DoseNotificationHelper.wasNotified(applicationContext, dose, isWarning = true)) {
                        DoseNotificationHelper.showDoseNotification(
                            context = applicationContext,
                            dose = dose,
                            isWarning = true
                        )
                    }
                }
                effective == DoseStatus.PENDING && delta in 0..graceMin -> {
                    if (!DoseNotificationHelper.wasNotified(applicationContext, dose, isWarning = false)) {
                        DoseNotificationHelper.showDoseNotification(
                            context = applicationContext,
                            dose = dose,
                            isWarning = false
                        )
                    }
                }
            }
        }

        return Result.success()
    }
}
