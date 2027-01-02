package com.takeyourpill.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.takeyourpill.app.MainActivity
import com.takeyourpill.app.R
import com.takeyourpill.app.data.local.entity.DoseLogEntity

object DoseNotificationHelper {

    const val CHANNEL_REMINDERS = "tomaclara_dose_reminders"
    const val CHANNEL_WARNINGS = "tomaclara_dose_warnings"

    const val EXTRA_DOSE_ID = "extra_dose_id"
    const val EXTRA_IS_LATE = "extra_is_late"

    private const val PREFS_NOTIFIED = "takeyourpill_notified_doses"
    private const val KEY_NOTIFIED_SET = "notified_keys"
    private const val TEST_NOTIFICATION_ID = 99_001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Recordatorios de toma",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos puntuales cuando toca tomar un medicamento"
                enableVibration(true)
                enableLights(true)
            }

            val warningChannel = NotificationChannel(
                CHANNEL_WARNINGS,
                "Alertas de tomas sin confirmar",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas tras 15 minutos sin confirmar una toma"
                enableVibration(true)
                enableLights(true)
            }

            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(warningChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }
    }

    fun notificationDedupKey(dose: DoseLogEntity, isWarning: Boolean): String {
        val stage = if (isWarning) "warn" else "rem"
        return "${dose.dateKey}|${dose.id}|${dose.scheduledTime}|$stage"
    }

    fun wasNotified(context: Context, dose: DoseLogEntity, isWarning: Boolean): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_NOTIFIED_SET, emptySet()).orEmpty()
        return notificationDedupKey(dose, isWarning) in existing
    }

    fun markNotified(context: Context, dose: DoseLogEntity, isWarning: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
        val prefix = "${dose.dateKey}|"
        val current = prefs.getStringSet(KEY_NOTIFIED_SET, emptySet()).orEmpty()
            .filter { it.startsWith(prefix) }
            .toMutableSet()
        current.add(notificationDedupKey(dose, isWarning))
        prefs.edit().putStringSet(KEY_NOTIFIED_SET, current).apply()
    }

    fun showDoseNotification(
        context: Context,
        dose: DoseLogEntity,
        isWarning: Boolean
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val notificationId = notificationIdFor(dose.id)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val confirmIntent = Intent(context, DoseActionReceiver::class.java).apply {
            action = DoseActionReceiver.ACTION_CONFIRM_DOSE
            putExtra(EXTRA_DOSE_ID, dose.id)
            putExtra(EXTRA_IS_LATE, isWarning)
        }
        val confirmPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val postponeIntent = Intent(context, DoseActionReceiver::class.java).apply {
            action = DoseActionReceiver.ACTION_POSTPONE_DOSE
            putExtra(EXTRA_DOSE_ID, dose.id)
        }
        val postponePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 2,
            postponeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isWarning) {
            "Toma sin confirmar: ${dose.treatmentName}"
        } else {
            "Hora de tomar ${dose.treatmentName}"
        }
        val text = if (isWarning) {
            "${dose.dose} · Programada a las ${dose.scheduledTime}"
        } else {
            "${dose.dose} · ${dose.scheduledTime}${if (dose.note.isNotBlank()) " · ${dose.note}" else ""}"
        }

        val builder = NotificationCompat.Builder(
            context,
            if (isWarning) CHANNEL_WARNINGS else CHANNEL_REMINDERS
        )
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                if (isWarning) "La tomé" else "Confirmar toma",
                confirmPendingIntent
            )
            .addAction(
                0,
                "Posponer 15 min",
                postponePendingIntent
            )

        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)

        if (posted) {
            markNotified(context, dose, isWarning)
        }
        return posted
    }

    fun showTestNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setContentTitle("Prueba de aviso · Take Your Pill")
            .setContentText("Las alertas puntuales de tus tomas están activas y funcionan correctamente.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Las alertas puntuales de tus tomas están activas y funcionan correctamente."
                )
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        return runCatching {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, builder.build())
            true
        }.getOrDefault(false)
    }

    fun cancelDoseNotification(context: Context, doseId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(doseId))
    }

    fun notificationIdFor(doseId: Long): Int = (10_000 + (doseId % 50_000)).toInt()
}
