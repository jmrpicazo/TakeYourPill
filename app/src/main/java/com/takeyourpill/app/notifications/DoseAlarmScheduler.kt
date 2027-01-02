package com.takeyourpill.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.TimeUtils
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules exact `AlarmManager` wakeups for every upcoming pending medication dose today
 * (both at exact `scheduledTime` and at `scheduledTime + margenAlertaMin` for the warning alert)
 * plus a daily `00:01` rollover alarm so next-day doses are scheduled automatically overnight.
 */
object DoseAlarmScheduler {

    const val ACTION_DOSE_ALARM = "com.takeyourpill.app.action.DOSE_ALARM"
    const val ACTION_DAILY_ROLLOVER = "com.takeyourpill.app.action.DAILY_ROLLOVER"
    const val EXTRA_SCHEDULED_TIME = "extra_scheduled_time"

    private const val PREFS_ALARMS = "takeyourpill_scheduled_alarms"
    private const val KEY_REQUEST_CODES = "scheduled_request_codes"
    private const val ROLLOVER_REQUEST_CODE = 900_001
    private val scheduleMutex = Mutex()

    data class ScheduleSummary(
        val doseAlarmsScheduled: Int,
        val rolloverScheduled: Boolean
    )

    suspend fun rescheduleAll(
        context: Context,
        repository: TakeYourPillRepository,
        clockProvider: ClockProvider,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScheduleSummary = scheduleMutex.withLock {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return@withLock ScheduleSummary(0, false)

        cancelAll(appContext)

        val config = repository.config.value
        if (!config.permisos.notificaciones || !config.permisos.segundoPlano) {
            return@withLock ScheduleSummary(0, false)
        }

        DoseNotificationHelper.ensureChannels(appContext)
        repository.ensureTodayDosesGenerated()

        val todayDate = clockProvider.todayDate()
        val todayKey = clockProvider.todayKey()
        val nowMillis = clockProvider.nowEpochMillis()
        val graceMinutes = config.margenAlertaMin.coerceAtLeast(1)

        val todayPending = repository.getDoseLogsByDate(todayKey)
            .filter { it.status == DoseStatus.PENDING }

        val scheduledEntries = mutableSetOf<String>()
        var doseAlarmsCount = 0

        for (dose in todayPending) {
            val minutes = TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
            val doseTime = LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
            val reminderMillis = todayDate
                .atTime(doseTime)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
            val warningMillis = reminderMillis + graceMinutes * 60_000L

            if (reminderMillis > nowMillis) {
                val reqCode = reminderRequestCode(dose.id)
                val pi = buildDoseAlarmPendingIntent(
                    context = appContext,
                    requestCode = reqCode,
                    doseId = dose.id,
                    scheduledTime = dose.scheduledTime,
                    isWarning = false
                )
                scheduleExactOrFallback(appContext, alarmManager, reminderMillis, pi)
                scheduledEntries.add("$reqCode:$ACTION_DOSE_ALARM")
                doseAlarmsCount++
            }

            if (warningMillis > nowMillis) {
                val reqCode = warningRequestCode(dose.id)
                val pi = buildDoseAlarmPendingIntent(
                    context = appContext,
                    requestCode = reqCode,
                    doseId = dose.id,
                    scheduledTime = dose.scheduledTime,
                    isWarning = true
                )
                scheduleExactOrFallback(appContext, alarmManager, warningMillis, pi)
                scheduledEntries.add("$reqCode:$ACTION_DOSE_ALARM")
                doseAlarmsCount++
            }
        }

        // Schedule midnight + 1 min rollover to generate & schedule tomorrow's exact alarms
        val nextRolloverMillis = todayDate
            .plusDays(1)
            .atTime(0, 1)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        val rolloverPi = buildRolloverPendingIntent(appContext)
        scheduleExactOrFallback(appContext, alarmManager, nextRolloverMillis, rolloverPi)
        scheduledEntries.add("$ROLLOVER_REQUEST_CODE:$ACTION_DAILY_ROLLOVER")

        appContext.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_REQUEST_CODES, scheduledEntries)
            .apply()

        return ScheduleSummary(
            doseAlarmsScheduled = doseAlarmsCount,
            rolloverScheduled = true
        )
    }

    fun cancelAll(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = appContext.getSharedPreferences(PREFS_ALARMS, Context.MODE_PRIVATE)
        val stored = prefs.getStringSet(KEY_REQUEST_CODES, emptySet()).orEmpty()

        for (entry in stored) {
            val parts = entry.split(":", limit = 2)
            val reqCode = parts.getOrNull(0)?.toIntOrNull() ?: continue
            val action = parts.getOrNull(1) ?: ACTION_DOSE_ALARM
            val intent = Intent(appContext, DoseAlarmReceiver::class.java).apply {
                this.action = action
            }
            val existing = PendingIntent.getBroadcast(
                appContext,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (existing != null) {
                alarmManager.cancel(existing)
                existing.cancel()
            }
        }
        // Also cancel rollover defensively even if not yet stored
        val rolloverExisting = PendingIntent.getBroadcast(
            appContext,
            ROLLOVER_REQUEST_CODE,
            Intent(appContext, DoseAlarmReceiver::class.java).apply { action = ACTION_DAILY_ROLLOVER },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (rolloverExisting != null) {
            alarmManager.cancel(rolloverExisting)
            rolloverExisting.cancel()
        }

        prefs.edit().remove(KEY_REQUEST_CODES).apply()
    }

    private fun scheduleExactOrFallback(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        operation: PendingIntent
    ) {
        val canExact = DoseNotificationHelper.canScheduleExactAlarms(context)
        val scheduledExact = if (canExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    operation
                )
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!scheduledExact) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        operation
                    )
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                }
            }
        }
    }

    private fun buildDoseAlarmPendingIntent(
        context: Context,
        requestCode: Int,
        doseId: Long,
        scheduledTime: String,
        isWarning: Boolean
    ): PendingIntent {
        val intent = Intent(context, DoseAlarmReceiver::class.java).apply {
            action = ACTION_DOSE_ALARM
            putExtra(DoseNotificationHelper.EXTRA_DOSE_ID, doseId)
            putExtra(DoseNotificationHelper.EXTRA_IS_LATE, isWarning)
            putExtra(EXTRA_SCHEDULED_TIME, scheduledTime)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildRolloverPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DoseAlarmReceiver::class.java).apply {
            action = ACTION_DAILY_ROLLOVER
        }
        return PendingIntent.getBroadcast(
            context,
            ROLLOVER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun reminderRequestCode(doseId: Long): Int = (20_000 + (doseId % 40_000) * 2).toInt()
    internal fun warningRequestCode(doseId: Long): Int = (20_000 + (doseId % 40_000) * 2 + 1).toInt()
}
