package com.takeyourpill.app.data.backup

import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.ScheduleEntity
import com.takeyourpill.app.data.local.entity.TreatmentEntity
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.BackupType
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.DoseStatusEvaluator
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupTreatmentDto(
    val id: Long,
    val name: String,
    val activeIngredient: String = "",
    val nationalCode: String = "",
    val manufacturer: String = "",
    val pharmaceuticalForm: String = "",
    val imageLocalPath: String = "",
    val dose: String,
    val note: String,
    val active: Boolean,
    val createdAt: Long
)

@Serializable
data class BackupScheduleDto(
    val id: Long,
    val treatmentId: Long,
    val timeHhmm: String,
    val daysOfWeek: String,
    val active: Boolean
)

@Serializable
data class BackupDoseLogDto(
    val id: Long,
    val treatmentId: Long?,
    val scheduleId: Long?,
    val dateKey: String,
    val scheduledTime: String,
    val treatmentName: String,
    val dose: String,
    val note: String,
    val status: DoseStatus,
    val isLate: Boolean,
    val registeredAt: String?
)

@Serializable
data class DatabaseBackupSnapshot(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long,
    val treatments: List<BackupTreatmentDto>,
    val schedules: List<BackupScheduleDto>,
    val doseLogs: List<BackupDoseLogDto>
)

data class BackupResult(
    val fileName: String,
    val byteCount: Int
)

class BackupManager(
    private val repository: TakeYourPillRepository,
    private val configStore: ConfigStore,
    private val clockProvider: ClockProvider,
    private val localBackupsDir: File
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    suspend fun buildAnnualCsv(year: Int = clockProvider.todayDate().year): String {
        val todayKey = clockProvider.todayKey()
        val nowHhmm = clockProvider.currentTimeHhmm()
        val grace = repository.config.value.margenAlertaMin
        val logs = repository.getDoseLogsByYear(year)

        val sb = StringBuilder()
        sb.appendLine("fecha,hora,medicamento,dosis,estado,registro_tardio")
        for (log in logs) {
            val effective = DoseStatusEvaluator.effectiveStatus(
                dose = log,
                todayKey = todayKey,
                currentTimeHhmm = nowHhmm,
                graceMinutes = grace
            )
            val label = statusLabelEs(effective)
            val lateStr = if (log.isLate) "si" else "no"
            sb.appendLine(
                "${log.dateKey},${log.scheduledTime},${csvEscape(log.treatmentName)},${csvEscape(log.dose)},${csvEscape(label)},$lateStr"
            )
        }
        return sb.toString()
    }

    suspend fun exportAnnualCsvToStream(
        outputStream: OutputStream,
        year: Int = clockProvider.todayDate().year
    ): BackupResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        outputStream.use { out ->
            val fileName = "$year.csv"
            val bytes = buildAnnualCsv(year).toByteArray(Charsets.UTF_8)
            out.write(bytes)
            repository.recordBackup(BackupType.CSV, fileName, "OK")
            BackupResult(fileName = fileName, byteCount = bytes.size)
        }
    }

    suspend fun exportAnnualCsvLocally(
        year: Int = clockProvider.todayDate().year
    ): File = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        localBackupsDir.mkdirs()
        val file = File(localBackupsDir, "$year.csv")
        exportAnnualCsvToStream(file.outputStream(), year)
        file
    }

    suspend fun buildZipBackupBytes(): ByteArray = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val year = clockProvider.todayDate().year
        val snapshot = DatabaseBackupSnapshot(
            exportedAtMillis = clockProvider.nowEpochMillis(),
            treatments = repository.getAllTreatmentsSnapshot().map {
                BackupTreatmentDto(
                    id = it.id,
                    name = it.name,
                    activeIngredient = it.activeIngredient,
                    nationalCode = it.nationalCode,
                    manufacturer = it.manufacturer,
                    pharmaceuticalForm = it.pharmaceuticalForm,
                    imageLocalPath = it.imageLocalPath,
                    dose = it.dose,
                    note = it.note,
                    active = it.active,
                    createdAt = it.createdAt
                )
            },
            schedules = repository.getAllSchedulesSnapshot().map {
                BackupScheduleDto(
                    id = it.id,
                    treatmentId = it.treatmentId,
                    timeHhmm = it.timeHhmm,
                    daysOfWeek = it.daysOfWeek,
                    active = it.active
                )
            },
            doseLogs = repository.getAllDoseLogsSnapshot().map {
                BackupDoseLogDto(
                    id = it.id,
                    treatmentId = it.treatmentId,
                    scheduleId = it.scheduleId,
                    dateKey = it.dateKey,
                    scheduledTime = it.scheduledTime,
                    treatmentName = it.treatmentName,
                    dose = it.dose,
                    note = it.note,
                    status = it.status,
                    isLate = it.isLate,
                    registeredAt = it.registeredAt
                )
            }
        )

        val configJson = configStore.toPrettyJson().toByteArray(Charsets.UTF_8)
        val dbJson = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val csvBytes = buildAnnualCsv(year).toByteArray(Charsets.UTF_8)

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(ConfigStore.FILE_NAME))
            zos.write(configJson)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry(DB_SNAPSHOT_ENTRY))
            zos.write(dbJson)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("$year.csv"))
            zos.write(csvBytes)
            zos.closeEntry()
        }
        baos.toByteArray()
    }

    suspend fun exportZipToStream(
        outputStream: OutputStream,
        fileName: String = defaultZipFileName()
    ): BackupResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        outputStream.use { out ->
            val bytes = buildZipBackupBytes()
            out.write(bytes)
            val stamp = "Hoy, ${clockProvider.currentTimeHhmm()}"
            repository.updateConfig { it.copy(ultimaCopia = stamp) }
            repository.recordBackup(BackupType.ZIP, fileName, "OK")
            BackupResult(fileName = fileName, byteCount = bytes.size)
        }
    }

    suspend fun createLocalZipBackup(): File = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        localBackupsDir.mkdirs()
        val fileName = defaultZipFileName()
        val file = File(localBackupsDir, fileName)
        exportZipToStream(file.outputStream(), fileName)
        file
    }

    suspend fun restoreFromStream(
        inputStream: InputStream,
        fileName: String
    ): Result<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val rawBytes = inputStream.use { it.readBytes() }
            val lower = fileName.lowercase()
            when {
                lower.endsWith(".zip") -> restoreFromZipBytes(rawBytes, fileName)
                lower.endsWith(".json") -> restoreFromJsonBytes(rawBytes, fileName)
                lower.endsWith(".csv") -> restoreFromCsvBytes(rawBytes, fileName)
                else -> throw IllegalArgumentException("Formato no compatible: $fileName")
            }
            fileName
        }
    }

    private suspend fun restoreFromZipBytes(bytes: ByteArray, fileName: String) {
        var restoredConfig: AppConfig? = null
        var dbSnapshot: DatabaseBackupSnapshot? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val content = zis.readBytes().toString(Charsets.UTF_8)
                    when (entry.name) {
                        ConfigStore.FILE_NAME -> {
                            restoredConfig = configStore.parseJson(content)
                        }
                        DB_SNAPSHOT_ENTRY -> {
                            dbSnapshot = json.decodeFromString<DatabaseBackupSnapshot>(content)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        if (dbSnapshot == null && restoredConfig == null) {
            throw IllegalArgumentException("El archivo .ZIP no contiene datos válidos de Take Your Pill")
        }

        val updatedConfig = (restoredConfig ?: repository.config.value).copy(
            ultimaCopia = "Restaurada ($fileName)",
            sincronizacionNube = false
        )

        if (dbSnapshot != null) {
            val snap = dbSnapshot!!
            repository.restoreSnapshot(
                treatments = snap.treatments.map {
                    TreatmentEntity(
                        id = it.id,
                        name = it.name,
                        activeIngredient = it.activeIngredient,
                        nationalCode = it.nationalCode,
                        manufacturer = it.manufacturer,
                        pharmaceuticalForm = it.pharmaceuticalForm,
                        imageLocalPath = it.imageLocalPath,
                        dose = it.dose,
                        note = it.note,
                        active = it.active,
                        createdAt = it.createdAt
                    )
                },
                schedules = snap.schedules.map {
                    ScheduleEntity(
                        id = it.id,
                        treatmentId = it.treatmentId,
                        timeHhmm = it.timeHhmm,
                        daysOfWeek = it.daysOfWeek,
                        active = it.active
                    )
                },
                doseLogs = snap.doseLogs.map {
                    DoseLogEntity(
                        id = it.id,
                        treatmentId = it.treatmentId,
                        scheduleId = it.scheduleId,
                        dateKey = it.dateKey,
                        scheduledTime = it.scheduledTime,
                        treatmentName = it.treatmentName,
                        dose = it.dose,
                        note = it.note,
                        status = it.status,
                        isLate = it.isLate,
                        registeredAt = it.registeredAt
                    )
                },
                restoredConfig = updatedConfig
            )
        } else {
            repository.replaceConfig(updatedConfig)
        }
    }

    private suspend fun restoreFromJsonBytes(bytes: ByteArray, fileName: String) {
        val text = bytes.toString(Charsets.UTF_8)
        val parsed = configStore.parseJson(text).copy(
            ultimaCopia = "Restaurada ($fileName)",
            sincronizacionNube = false
        )
        repository.replaceConfig(parsed)
    }

    private suspend fun restoreFromCsvBytes(bytes: ByteArray, fileName: String) {
        val lines = bytes.toString(Charsets.UTF_8)
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty() || !lines.first().startsWith("fecha,hora,medicamento")) {
            throw IllegalArgumentException("Cabecera CSV no válida")
        }
        val logs = mutableListOf<DoseLogEntity>()
        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            if (cols.size >= 6) {
                logs += DoseLogEntity(
                    treatmentId = null,
                    scheduleId = null,
                    dateKey = cols[0],
                    scheduledTime = cols[1],
                    treatmentName = cols[2],
                    dose = cols[3],
                    note = "",
                    status = parseStatusLabelEs(cols[4]),
                    isLate = cols[5].equals("si", ignoreCase = true),
                    registeredAt = null
                )
            }
        }
        val updatedConfig = repository.config.value.copy(
            ultimaCopia = "Restaurada ($fileName)",
            sincronizacionNube = false
        )
        repository.restoreSnapshot(
            treatments = repository.getAllTreatmentsSnapshot(),
            schedules = repository.getAllSchedulesSnapshot(),
            doseLogs = logs,
            restoredConfig = updatedConfig
        )
    }

    fun defaultZipFileName(): String {
        val date = clockProvider.todayKey().replace("-", "")
        val time = clockProvider.currentTimeHhmm().replace(":", "")
        return "takeyourpill_backup_${date}_$time.zip"
    }

    private fun statusLabelEs(status: DoseStatus): String = when (status) {
        DoseStatus.COMPLETED -> "Completada"
        DoseStatus.WARNING -> "Sin confirmar"
        DoseStatus.IGNORED -> "Alerta ignorada"
        DoseStatus.OMITTED -> "Omitida"
        DoseStatus.PENDING -> "Pendiente"
    }

    private fun parseStatusLabelEs(label: String): DoseStatus = when (label.trim().lowercase()) {
        "completada" -> DoseStatus.COMPLETED
        "sin confirmar" -> DoseStatus.WARNING
        "alerta ignorada" -> DoseStatus.IGNORED
        "omitida" -> DoseStatus.OMITTED
        else -> DoseStatus.PENDING
    }

    private fun csvEscape(raw: String): String =
        "\"${raw.replace("\"", "\"\"")}\""

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString()
        return result
    }

    companion object {
        const val DB_SNAPSHOT_ENTRY = "database_snapshot.json"
    }
}
