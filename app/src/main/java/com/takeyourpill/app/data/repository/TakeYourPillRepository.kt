package com.takeyourpill.app.data.repository

import androidx.room.withTransaction
import com.takeyourpill.app.data.local.ConfigStore
import com.takeyourpill.app.data.local.TakeYourPillDatabase
import com.takeyourpill.app.data.local.entity.BackupEntity
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.ScheduleEntity
import com.takeyourpill.app.data.local.entity.TreatmentEntity
import com.takeyourpill.app.data.local.entity.TreatmentWithSchedules
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.BackupType
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.SampleDataSeeder
import com.takeyourpill.app.domain.TimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class UndoSnapshot(
    val treatments: List<TreatmentEntity>,
    val schedules: List<ScheduleEntity>,
    val doseLogs: List<DoseLogEntity>
)

class TakeYourPillRepository(
    private val database: TakeYourPillDatabase,
    private val configStore: ConfigStore,
    private val clockProvider: ClockProvider,
    private val onDataChanged: (() -> Unit)? = null
) {
    private val treatmentDao = database.treatmentDao()
    private val scheduleDao = database.scheduleDao()
    private val doseLogDao = database.doseLogDao()
    private val backupDao = database.backupDao()

    private var lastUndoSnapshot: UndoSnapshot? = null

    val config: StateFlow<AppConfig> = configStore.config

    fun observeTreatments(): Flow<List<TreatmentWithSchedules>> =
        treatmentDao.observeAllWithSchedules()

    fun observeAllDoseLogs(): Flow<List<DoseLogEntity>> =
        doseLogDao.observeAll()

    fun observeDoseLogsByDate(dateKey: String): Flow<List<DoseLogEntity>> =
        doseLogDao.observeByDate(dateKey)

    fun observeBackups(): Flow<List<BackupEntity>> =
        backupDao.observeAll()

    fun updateConfig(transform: (AppConfig) -> AppConfig): AppConfig =
        configStore.update(transform)

    fun replaceConfig(newConfig: AppConfig): AppConfig =
        configStore.replace(newConfig)

    suspend fun captureUndoSnapshot() {
        lastUndoSnapshot = UndoSnapshot(
            treatments = treatmentDao.getAll(),
            schedules = scheduleDao.getAll(),
            doseLogs = doseLogDao.getAll()
        )
    }

    suspend fun undoLastAction(): Boolean {
        val snapshot = lastUndoSnapshot ?: return false
        database.withTransaction {
            doseLogDao.deleteAll()
            scheduleDao.deleteAll()
            treatmentDao.deleteAll()
            treatmentDao.insertAll(snapshot.treatments)
            scheduleDao.insertAll(snapshot.schedules)
            doseLogDao.insertAll(snapshot.doseLogs)
        }
        lastUndoSnapshot = null
        onDataChanged?.invoke()
        return true
    }

    suspend fun ensureTodayDosesGenerated() {
        val todayKey = clockProvider.todayKey()
        val dayOfWeekIndex = clockProvider.todayDate().dayOfWeek.value - 1 // Monday = 0 .. Sunday = 6
        val activeTreatments = treatmentDao.getAllWithSchedules().filter { it.treatment.active }
        val existingToday = doseLogDao.getByDate(todayKey)
        val existingScheduleIds = existingToday.mapNotNull { it.scheduleId }.toSet()

        val newLogs = mutableListOf<DoseLogEntity>()
        for (item in activeTreatments) {
            for (schedule in item.schedules) {
                val scheduledToday = schedule.active &&
                    (schedule.daysOfWeek.length < 7 || schedule.daysOfWeek[dayOfWeekIndex] == '1')
                if (scheduledToday && schedule.id !in existingScheduleIds) {
                    newLogs += DoseLogEntity(
                        treatmentId = item.treatment.id,
                        scheduleId = schedule.id,
                        dateKey = todayKey,
                        scheduledTime = schedule.timeHhmm,
                        treatmentName = item.treatment.name,
                        dose = item.treatment.dose,
                        note = item.treatment.note,
                        status = DoseStatus.PENDING,
                        isLate = false,
                        registeredAt = null
                    )
                }
            }
        }
        if (newLogs.isNotEmpty()) {
            doseLogDao.insertAll(newLogs)
        }
    }

    suspend fun addTreatment(
        name: String,
        dose: String,
        timeHhmm: String,
        note: String,
        daysOfWeek: String = "1111111",
        activeIngredient: String = "",
        nationalCode: String = "",
        manufacturer: String = "",
        pharmaceuticalForm: String = "",
        imageLocalPath: String = ""
    ): Long = addTreatment(
        name = name,
        dose = dose,
        timesHhmm = listOf(timeHhmm),
        note = note,
        daysOfWeek = daysOfWeek,
        activeIngredient = activeIngredient,
        nationalCode = nationalCode,
        manufacturer = manufacturer,
        pharmaceuticalForm = pharmaceuticalForm,
        imageLocalPath = imageLocalPath
    )

    suspend fun addTreatment(
        name: String,
        dose: String,
        timesHhmm: List<String>,
        note: String,
        daysOfWeek: String = "1111111",
        activeIngredient: String = "",
        nationalCode: String = "",
        manufacturer: String = "",
        pharmaceuticalForm: String = "",
        imageLocalPath: String = ""
    ): Long {
        captureUndoSnapshot()
        val cleanName = name.trim()
        val cleanDose = dose.trim()
        val cleanNote = note.trim().ifEmpty { "Sin indicaciones" }
        val cleanIngredient = activeIngredient.trim()
        val cleanNationalCode = nationalCode.trim()
        val cleanManufacturer = manufacturer.trim()
        val cleanForm = pharmaceuticalForm.trim()
        val cleanImage = imageLocalPath.trim()
        val normalizedTimes = com.takeyourpill.app.domain.DoseFormatUtils.normalizeTimesList(timesHhmm)
            .ifEmpty { listOf("08:00") }
        val todayKey = clockProvider.todayKey()
        val dayOfWeekIndex = clockProvider.todayDate().dayOfWeek.value - 1
        val scheduledToday = daysOfWeek.length < 7 || daysOfWeek[dayOfWeekIndex] == '1'

        var createdTreatmentId = 0L
        database.withTransaction {
            createdTreatmentId = treatmentDao.insert(
                TreatmentEntity(
                    name = cleanName,
                    activeIngredient = cleanIngredient,
                    nationalCode = cleanNationalCode,
                    manufacturer = cleanManufacturer,
                    pharmaceuticalForm = cleanForm,
                    imageLocalPath = cleanImage,
                    dose = cleanDose,
                    note = cleanNote,
                    active = true,
                    createdAt = clockProvider.nowEpochMillis()
                )
            )
            for (time in normalizedTimes) {
                val scheduleId = scheduleDao.insert(
                    ScheduleEntity(
                        treatmentId = createdTreatmentId,
                        timeHhmm = time,
                        daysOfWeek = daysOfWeek,
                        active = true
                    )
                )
                if (scheduledToday) {
                    doseLogDao.insert(
                        DoseLogEntity(
                            treatmentId = createdTreatmentId,
                            scheduleId = scheduleId,
                            dateKey = todayKey,
                            scheduledTime = time,
                            treatmentName = cleanName,
                            dose = cleanDose,
                            note = cleanNote,
                            status = DoseStatus.PENDING,
                            isLate = false,
                            registeredAt = null
                        )
                    )
                }
            }
        }
        onDataChanged?.invoke()
        return createdTreatmentId
    }

    suspend fun updateTreatment(
        treatmentId: Long,
        name: String,
        activeIngredient: String,
        dose: String,
        timeHhmm: String,
        note: String,
        nationalCode: String = "",
        manufacturer: String = "",
        pharmaceuticalForm: String = "",
        imageLocalPath: String = ""
    ): Boolean = updateTreatment(
        treatmentId = treatmentId,
        name = name,
        activeIngredient = activeIngredient,
        dose = dose,
        timesHhmm = listOf(timeHhmm),
        note = note,
        nationalCode = nationalCode,
        manufacturer = manufacturer,
        pharmaceuticalForm = pharmaceuticalForm,
        imageLocalPath = imageLocalPath
    )

    suspend fun updateTreatment(
        treatmentId: Long,
        name: String,
        activeIngredient: String,
        dose: String,
        timesHhmm: List<String>,
        note: String,
        nationalCode: String = "",
        manufacturer: String = "",
        pharmaceuticalForm: String = "",
        imageLocalPath: String = ""
    ): Boolean {
        val existing = treatmentDao.getById(treatmentId) ?: return false
        captureUndoSnapshot()
        val cleanName = name.trim()
        val cleanIngredient = activeIngredient.trim()
        val cleanNationalCode = nationalCode.trim()
        val cleanManufacturer = manufacturer.trim()
        val cleanForm = pharmaceuticalForm.trim()
        val cleanImage = imageLocalPath.trim()
        val cleanDose = dose.trim()
        val cleanNote = note.trim().ifEmpty { "Sin indicaciones" }
        val normalizedTimes = com.takeyourpill.app.domain.DoseFormatUtils.normalizeTimesList(timesHhmm)
            .ifEmpty { listOf("08:00") }
        val todayKey = clockProvider.todayKey()

        database.withTransaction {
            treatmentDao.update(
                existing.copy(
                    name = cleanName,
                    activeIngredient = cleanIngredient,
                    nationalCode = cleanNationalCode,
                    manufacturer = cleanManufacturer,
                    pharmaceuticalForm = cleanForm,
                    imageLocalPath = cleanImage,
                    dose = cleanDose,
                    note = cleanNote
                )
            )
            val existingSchedules = scheduleDao.getByTreatment(treatmentId)
            val targetSet = normalizedTimes.toSet()
            val keptByTime = mutableMapOf<String, ScheduleEntity>()

            // Remove schedules whose time was removed (only clearing today's PENDING log)
            for (schedule in existingSchedules) {
                if (schedule.timeHhmm in targetSet && schedule.timeHhmm !in keptByTime) {
                    keptByTime[schedule.timeHhmm] = schedule
                } else {
                    doseLogDao.deleteByScheduleDateAndStatus(
                        scheduleId = schedule.id,
                        dateKey = todayKey,
                        status = DoseStatus.PENDING
                    )
                    scheduleDao.deleteById(schedule.id)
                }
            }

            // Update remaining today's PENDING logs with latest name/dose/note
            val pendingToday = doseLogDao.getByTreatmentDateAndStatus(
                treatmentId = treatmentId,
                dateKey = todayKey,
                status = DoseStatus.PENDING
            )
            val existingTodayScheduleIds = doseLogDao.getByDate(todayKey)
                .mapNotNull { it.scheduleId }
                .toSet()
            for (log in pendingToday) {
                doseLogDao.update(
                    log.copy(
                        treatmentName = cleanName,
                        dose = cleanDose,
                        note = cleanNote
                    )
                )
            }

            // Insert newly added schedules and create today's PENDING log if treatment is active
            for (time in normalizedTimes) {
                if (time !in keptByTime) {
                    val newScheduleId = scheduleDao.insert(
                        ScheduleEntity(
                            treatmentId = treatmentId,
                            timeHhmm = time,
                            daysOfWeek = "1111111",
                            active = existing.active
                        )
                    )
                    if (existing.active && newScheduleId !in existingTodayScheduleIds) {
                        doseLogDao.insert(
                            DoseLogEntity(
                                treatmentId = treatmentId,
                                scheduleId = newScheduleId,
                                dateKey = todayKey,
                                scheduledTime = time,
                                treatmentName = cleanName,
                                dose = cleanDose,
                                note = cleanNote,
                                status = DoseStatus.PENDING,
                                isLate = false,
                                registeredAt = null
                            )
                        )
                    }
                }
            }
        }
        onDataChanged?.invoke()
        return true
    }

    suspend fun toggleTreatmentActive(treatmentId: Long): Boolean? {
        val current = treatmentDao.getById(treatmentId) ?: return null
        val nextActive = !current.active
        val todayKey = clockProvider.todayKey()
        database.withTransaction {
            treatmentDao.setActive(treatmentId, nextActive)
            scheduleDao.setActiveByTreatment(treatmentId, nextActive)
            if (!nextActive) {
                doseLogDao.deleteByTreatmentDateAndStatus(
                    treatmentId = treatmentId,
                    dateKey = todayKey,
                    status = DoseStatus.PENDING
                )
            }
        }
        if (nextActive) {
            ensureTodayDosesGenerated()
        }
        onDataChanged?.invoke()
        return nextActive
    }

    suspend fun deleteTreatment(treatmentId: Long): String? {
        val current = treatmentDao.getById(treatmentId) ?: return null
        captureUndoSnapshot()
        val todayKey = clockProvider.todayKey()
        database.withTransaction {
            doseLogDao.deleteByTreatmentDateAndStatus(
                treatmentId = treatmentId,
                dateKey = todayKey,
                status = DoseStatus.PENDING
            )
            treatmentDao.deleteById(treatmentId)
        }
        onDataChanged?.invoke()
        return current.name
    }

    suspend fun deleteDoseLog(doseId: Long): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        doseLogDao.deleteById(doseId)
        onDataChanged?.invoke()
        return current
    }

    suspend fun confirmDose(doseId: Long, isLate: Boolean = false): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        val updated = current.copy(
            status = DoseStatus.COMPLETED,
            isLate = isLate,
            registeredAt = clockProvider.currentTimeHhmm()
        )
        doseLogDao.update(updated)
        onDataChanged?.invoke()
        return updated
    }

    suspend fun ignoreWarning(doseId: Long): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        val updated = current.copy(status = DoseStatus.IGNORED)
        doseLogDao.update(updated)
        onDataChanged?.invoke()
        return updated
    }

    suspend fun omitDose(doseId: Long): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        val updated = current.copy(status = DoseStatus.OMITTED)
        doseLogDao.update(updated)
        onDataChanged?.invoke()
        return updated
    }

    suspend fun postponeDose(doseId: Long, deltaMinutes: Int = config.value.posponerMin): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        val newTime = TimeUtils.addMinutes(current.scheduledTime, deltaMinutes)
        val updated = current.copy(
            scheduledTime = newTime,
            status = DoseStatus.PENDING
        )
        doseLogDao.update(updated)
        onDataChanged?.invoke()
        return updated
    }

    suspend fun seedSampleData() {
        val seed = SampleDataSeeder.buildSampleData(
            todayDate = clockProvider.todayDate(),
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
        database.withTransaction {
            doseLogDao.deleteAll()
            scheduleDao.deleteAll()
            treatmentDao.deleteAll()
            treatmentDao.insertAll(seed.treatments)
            scheduleDao.insertAll(seed.schedules)
            doseLogDao.insertAll(seed.doseLogs)
        }
        lastUndoSnapshot = null
        onDataChanged?.invoke()
    }

    suspend fun clearAllData() {
        database.withTransaction {
            doseLogDao.deleteAll()
            scheduleDao.deleteAll()
            treatmentDao.deleteAll()
        }
        lastUndoSnapshot = null
        onDataChanged?.invoke()
    }

    suspend fun getDoseLogById(doseId: Long): DoseLogEntity? = doseLogDao.getById(doseId)
    suspend fun getDoseLogsByDate(dateKey: String): List<DoseLogEntity> = doseLogDao.getByDate(dateKey)
    suspend fun getAllTreatmentsSnapshot(): List<TreatmentEntity> = treatmentDao.getAll()
    suspend fun getAllSchedulesSnapshot(): List<ScheduleEntity> = scheduleDao.getAll()
    suspend fun getAllDoseLogsSnapshot(): List<DoseLogEntity> = doseLogDao.getAll()
    suspend fun getDoseLogsByYear(year: Int): List<DoseLogEntity> =
        doseLogDao.getByYearPrefix("$year-%")

    suspend fun recordBackup(type: BackupType, fileName: String, status: String) {
        backupDao.insert(
            BackupEntity(
                createdAt = clockProvider.nowEpochMillis(),
                type = type,
                fileName = fileName,
                status = status
            )
        )
    }

    suspend fun restoreSnapshot(
        treatments: List<TreatmentEntity>,
        schedules: List<ScheduleEntity>,
        doseLogs: List<DoseLogEntity>,
        restoredConfig: AppConfig?
    ) {
        database.withTransaction {
            doseLogDao.deleteAll()
            scheduleDao.deleteAll()
            treatmentDao.deleteAll()
            treatmentDao.insertAll(treatments)
            scheduleDao.insertAll(schedules)
            doseLogDao.insertAll(doseLogs)
        }
        if (restoredConfig != null) {
            configStore.replace(restoredConfig)
        }
        lastUndoSnapshot = null
        onDataChanged?.invoke()
    }
}
