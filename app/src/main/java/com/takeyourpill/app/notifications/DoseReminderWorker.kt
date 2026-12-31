package com.takeyourpill.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.takeyourpill.app.TakeYourPillApplication
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.domain.TimeUtils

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

        val todayKey = clock.todayKey()
        val nowHhmm = clock.currentTimeHhmm()
        val nowMin = TimeUtils.parseHhmmToMinutes(nowHhmm)
        val graceMin = config.margenAlertaMin

        val todayLogs = repository.getAllDoseLogsSnapshot().filter { it.dateKey == todayKey }
        for (dose in todayLogs) {
            if (dose.status != DoseStatus.PENDING) continue
            val schedMin = TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
            val delta = nowMin - schedMin
            val effective = DoseStatusEvaluator.effectiveStatus(
                dose = dose,
                todayKey = todayKey,
                currentTimeHhmm = nowHhmm,
                graceMinutes = graceMin
            )
            when {
                effective == DoseStatus.WARNING && delta in (graceMin + 1)..(graceMin + 30) -> {
                    DoseNotificationHelper.showDoseNotification(
                        context = applicationContext,
                        dose = dose,
                        isWarning = true
                    )
                }
                effective == DoseStatus.PENDING && delta in 0..graceMin -> {
                    DoseNotificationHelper.showDoseNotification(
                        context = applicationContext,
                        dose = dose,
                        isWarning = false
                    )
                }
            }
        }

        return Result.success()
    }
}
