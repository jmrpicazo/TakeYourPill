package com.takeyourpill.app

import android.app.Application
import com.takeyourpill.app.data.backup.BackupManager
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.SystemClockProvider
import com.takeyourpill.app.notifications.DoseAlarmScheduler
import com.takeyourpill.app.notifications.DoseNotificationHelper
import com.takeyourpill.app.notifications.ReminderScheduler
import com.takeyourpill.app.voice.VoiceDoseHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class TakeYourPillApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var alarmResyncJob: Job? = null

    val clockProvider: ClockProvider by lazy { SystemClockProvider() }

    val database: TakeYourPillDatabase by lazy {
        TakeYourPillDatabase.create(this)
    }

    val configStore: ConfigStore by lazy {
        ConfigStore(File(filesDir, ConfigStore.FILE_NAME))
    }

    val repository: TakeYourPillRepository by lazy {
        TakeYourPillRepository(
            database = database,
            configStore = configStore,
            clockProvider = clockProvider,
            onDataChanged = { scheduleAlarmResync() }
        )
    }

    val backupManager: BackupManager by lazy {
        BackupManager(
            repository = repository,
            configStore = configStore,
            clockProvider = clockProvider,
            localBackupsDir = File(filesDir, "backups")
        )
    }

    val voiceDoseHandler: VoiceDoseHandler by lazy {
        VoiceDoseHandler(
            repository = repository,
            clockProvider = clockProvider
        )
    }

    val cimaRepository: com.takeyourpill.app.data.cima.CimaRepository by lazy {
        com.takeyourpill.app.data.cima.CimaApiClient()
    }

    fun scheduleAlarmResync() {
        alarmResyncJob?.cancel()
        alarmResyncJob = appScope.launch {
            delay(150L)
            runCatching {
                DoseAlarmScheduler.rescheduleAll(
                    context = this@TakeYourPillApplication,
                    repository = repository,
                    clockProvider = clockProvider
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        DoseNotificationHelper.ensureChannels(this)
        runCatching {
            ReminderScheduler.syncWithConfig(this, configStore.current)
        }
        scheduleAlarmResync()
        com.takeyourpill.app.voice.VoiceShortcutManager.syncDynamicShortcuts(
            context = this,
            enabled = configStore.current.permisos.appActionsVoz
        )
    }
}
