package com.takeyourpill.app.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.data.model.ThemeMode
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.FixedClockProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: TakeYourPillDatabase
    private lateinit var configStore: ConfigStore
    private lateinit var clock: FixedClockProvider
    private lateinit var repository: TakeYourPillRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TakeYourPillDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        configStore = ConfigStore(File(tempFolder.root, "config.json"))
        clock = FixedClockProvider(
            date = LocalDate.of(2026, 12, 30),
            time = LocalTime.of(12, 54)
        )
        repository = TakeYourPillRepository(db, configStore, clock)
        backupManager = BackupManager(
            repository = repository,
            configStore = configStore,
            clockProvider = clock,
            localBackupsDir = File(tempFolder.root, "backups")
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun annualCsvExportIncludesHeaderAndSpanishLabels() = runTest {
        repository.seedSampleData()

        val csvFile = backupManager.exportAnnualCsvLocally(2026)
        assertTrue(csvFile.exists())
        assertEquals("2026.csv", csvFile.name)

        val lines = csvFile.readLines()
        assertEquals("fecha,hora,medicamento,dosis,estado,registro_tardio", lines.first())
        assertTrue(lines.any { it.contains("2026-12-30,08:00,\"Vitamina D\",\"1000 UI\",\"Completada\",no") })
        assertTrue(lines.any { it.contains("2026-12-30,12:00,\"Paracetamol\",\"1 g\",\"Sin confirmar\",no") })
        assertTrue(lines.any { it.contains(",si") })
    }

    @Test
    fun zipBackupContainsExpectedEntriesAndRestoresFullStateRoundTrip() = runTest {
        repository.seedSampleData()
        repository.updateConfig {
            it.copy(
                temaModo = ThemeMode.NIGHT,
                inicioModoNoche = "21:15",
                vistaPredeterminada = DefaultView.TIMELINE
            )
        }
        val originalTreatmentCount = repository.observeTreatments().first().size
        val originalLogCount = repository.observeAllDoseLogs().first().size

        val zipFile = backupManager.createLocalZipBackup()
        assertTrue(zipFile.exists())
        assertEquals("Hoy, 12:54", repository.config.value.ultimaCopia)

        val entryNames = mutableSetOf<String>()
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entryNames += e.name
                e = zis.nextEntry
            }
        }
        assertTrue(entryNames.contains("config.json"))
        assertTrue(entryNames.contains(BackupManager.DB_SNAPSHOT_ENTRY))
        assertTrue(entryNames.contains("2026.csv"))

        // Wipe everything and reset config
        repository.clearAllData()
        repository.updateConfig { it.copy(temaModo = ThemeMode.DAY, vistaPredeterminada = DefaultView.SPHERE) }
        assertEquals(0, repository.observeTreatments().first().size)

        // Restore from ZIP
        val result = backupManager.restoreFromStream(
            inputStream = ByteArrayInputStream(zipFile.readBytes()),
            fileName = zipFile.name
        )
        assertTrue(result.isSuccess)
        val restoredTreatments = repository.observeTreatments().first()
        assertEquals(originalTreatmentCount, restoredTreatments.size)
        assertEquals("Colecalciferol", restoredTreatments.first { it.treatment.name == "Vitamina D" }.treatment.activeIngredient)
        assertEquals(originalLogCount, repository.observeAllDoseLogs().first().size)
        assertEquals(ThemeMode.NIGHT, repository.config.value.temaModo)
        assertEquals("21:15", repository.config.value.inicioModoNoche)
        assertEquals(DefaultView.TIMELINE, repository.config.value.vistaPredeterminada)
        assertFalse(repository.config.value.sincronizacionNube)
        assertTrue(repository.config.value.ultimaCopia!!.startsWith("Restaurada ("))
    }
}
