package com.takeyourpill.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.takeyourpill.app.TakeYourPillApplication

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? TakeYourPillApplication ?: return
        ReminderScheduler.syncWithConfig(context, app.configStore.current)
    }
}
