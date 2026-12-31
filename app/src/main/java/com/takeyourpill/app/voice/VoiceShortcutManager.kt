package com.takeyourpill.app.voice

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.takeyourpill.app.MainActivity
import com.takeyourpill.app.R

/**
 * Publishes dynamic Android shortcuts donated via `androidx.core:core-google-shortcuts`
 * so Google Assistant / launcher surfaces can discover «Registrar toma» even on
 * sideloaded builds, and supports pinning a 1-tap home screen shortcut.
 */
object VoiceShortcutManager {

    const val SHORTCUT_ID_LOG_DOSE = "dynamic_log_dose"
    private const val CAPABILITY_CREATE_THING = "actions.intent.CREATE_THING"

    fun syncDynamicShortcuts(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        if (enabled) {
            runCatching {
                ShortcutManagerCompat.pushDynamicShortcut(
                    appContext,
                    buildLogDoseShortcut(appContext)
                )
            }
        } else {
            runCatching {
                ShortcutManagerCompat.removeDynamicShortcuts(
                    appContext,
                    listOf(SHORTCUT_ID_LOG_DOSE)
                )
            }
        }
    }

    fun reportDoseLoggedShortcutUsed(context: Context) {
        runCatching {
            ShortcutManagerCompat.reportShortcutUsed(
                context.applicationContext,
                SHORTCUT_ID_LOG_DOSE
            )
        }
    }

    fun requestPinLogDoseShortcut(context: Context): Boolean {
        val appContext = context.applicationContext
        return runCatching {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) {
                return false
            }
            val shortcut = buildLogDoseShortcut(appContext)
            ShortcutManagerCompat.requestPinShortcut(appContext, shortcut, null)
        }.getOrDefault(false)
    }

    private fun buildLogDoseShortcut(context: Context): ShortcutInfoCompat {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_VOICE_LOG_DOSE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return ShortcutInfoCompat.Builder(context, SHORTCUT_ID_LOG_DOSE)
            .setShortLabel(context.getString(R.string.shortcut_log_dose_short))
            .setLongLabel(context.getString(R.string.shortcut_log_dose_long))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_launcher_foreground))
            .setIntent(intent)
            .addCapabilityBinding(CAPABILITY_CREATE_THING)
            .build()
    }
}
