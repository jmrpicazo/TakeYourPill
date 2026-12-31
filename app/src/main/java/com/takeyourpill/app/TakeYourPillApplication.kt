package com.takeyourpill.app

import android.app.Application
import com.takeyourpill.app.data.backup.BackupManager
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.SystemClockProvider
import com.takeyourpill.app.notifications.DoseNotificationHelper
import com.takeyourpill.app.notifications.ReminderScheduler
import com.takeyourpill.app.voice.VoiceDoseHandler
import java.io.File

class TakeYourPillApplication : Application() {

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
            clockProvider = clockProvider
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

    override fun onCreate() {
        super.onCreate()
        DoseNotificationHelper.ensureChannels(this)
        runCatching {
            ReminderScheduler.syncWithConfig(this, configStore.current)
        }
        com.takeyourpill.app.voice.VoiceShortcutManager.syncDynamicShortcuts(
            context = this,
            enabled = configStore.current.permisos.appActionsVoz
        )
    }
}
