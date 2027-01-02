package com.takeyourpill.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.takeyourpill.app.TakeYourPillApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return
        val app = context.applicationContext as? TakeYourPillApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val cfg = app.configStore.current
                ReminderScheduler.syncWithConfig(context, cfg)
                DoseAlarmScheduler.rescheduleAll(
                    context = context,
                    repository = app.repository,
                    clockProvider = app.clockProvider
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
