package com.takeyourpill.app

import android.app.Application
import com.takeyourpill.app.data.backup.BackupManager
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.SystemClockProvider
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
}
