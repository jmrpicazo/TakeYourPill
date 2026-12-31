package com.takeyourpill.app.notifications

import android.Manifest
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

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Recordatorios de toma",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos puntuales cuando toca tomar un medicamento"
            }

            val warningChannel = NotificationChannel(
                CHANNEL_WARNINGS,
                "Alertas de tomas sin confirmar",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas tras 15 minutos sin confirmar una toma"
            }

            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(warningChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showDoseNotification(
        context: Context,
        dose: DoseLogEntity,
        isWarning: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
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
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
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

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun cancelDoseNotification(context: Context, doseId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdFor(doseId))
    }

    fun notificationIdFor(doseId: Long): Int = (10_000 + (doseId % 50_000)).toInt()
}
