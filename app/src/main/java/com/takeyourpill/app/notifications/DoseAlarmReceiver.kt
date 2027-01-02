package com.takeyourpill.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.takeyourpill.app.TakeYourPillApplication
import com.takeyourpill.app.data.model.DoseStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fires punctual medication reminders and +15 min warning alerts triggered by [DoseAlarmScheduler],
 * and handles the daily `00:01` rollover to schedule the new day's alarms automatically.
 */
class DoseAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? TakeYourPillApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    DoseAlarmScheduler.ACTION_DOSE_ALARM -> {
                        val doseId = intent.getLongExtra(DoseNotificationHelper.EXTRA_DOSE_ID, -1L)
                        val isWarning = intent.getBooleanExtra(DoseNotificationHelper.EXTRA_IS_LATE, false)
                        val expectedTime = intent.getStringExtra(DoseAlarmScheduler.EXTRA_SCHEDULED_TIME)
                        if (doseId <= 0L) return@launch

                        val config = app.configStore.current
                        if (!config.permisos.notificaciones || !config.permisos.segundoPlano) {
                            return@launch
                        }

                        val dose = app.repository.getDoseLogById(doseId) ?: return@launch
                        if (dose.status != DoseStatus.PENDING) return@launch
                        if (dose.dateKey != app.clockProvider.todayKey()) return@launch
                        if (!expectedTime.isNullOrBlank() && dose.scheduledTime != expectedTime) {
                            // Dose was rescheduled or postponed to a different time
                            return@launch
                        }

                        if (!DoseNotificationHelper.wasNotified(context, dose, isWarning)) {
                            DoseNotificationHelper.showDoseNotification(
                                context = context,
                                dose = dose,
                                isWarning = isWarning
                            )
                        }
                    }

                    DoseAlarmScheduler.ACTION_DAILY_ROLLOVER -> {
                        DoseAlarmScheduler.rescheduleAll(
                            context = context,
                            repository = app.repository,
                            clockProvider = app.clockProvider
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
