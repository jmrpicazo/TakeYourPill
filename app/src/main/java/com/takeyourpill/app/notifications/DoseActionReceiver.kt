package com.takeyourpill.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.takeyourpill.app.TakeYourPillApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DoseActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val doseId = intent.getLongExtra(DoseNotificationHelper.EXTRA_DOSE_ID, -1L)
        if (doseId <= 0L) return

        val app = context.applicationContext as? TakeYourPillApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_CONFIRM_DOSE -> {
                        val isLate = intent.getBooleanExtra(DoseNotificationHelper.EXTRA_IS_LATE, false)
                        app.repository.confirmDose(doseId, isLate = isLate)
                        DoseNotificationHelper.cancelDoseNotification(context, doseId)
                        DoseAlarmScheduler.rescheduleAll(context, app.repository, app.clockProvider)
                    }
                    ACTION_POSTPONE_DOSE -> {
                        app.repository.postponeDose(doseId)
                        DoseNotificationHelper.cancelDoseNotification(context, doseId)
                        DoseAlarmScheduler.rescheduleAll(context, app.repository, app.clockProvider)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM_DOSE = "com.takeyourpill.app.action.CONFIRM_DOSE"
        const val ACTION_POSTPONE_DOSE = "com.takeyourpill.app.action.POSTPONE_DOSE"
    }
}
