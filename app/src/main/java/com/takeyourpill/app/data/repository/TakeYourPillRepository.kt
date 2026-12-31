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
    private val clockProvider: ClockProvider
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
        activeIngredient: String = ""
    ): Long {
        captureUndoSnapshot()
        val cleanNote = note.trim().ifEmpty { "Sin indicaciones" }
        val cleanIngredient = activeIngredient.trim()
        val todayKey = clockProvider.todayKey()
        var createdTreatmentId = 0L
        database.withTransaction {
            createdTreatmentId = treatmentDao.insert(
                TreatmentEntity(
                    name = name.trim(),
                    activeIngredient = cleanIngredient,
                    dose = dose.trim(),
                    note = cleanNote,
                    active = true,
                    createdAt = clockProvider.nowEpochMillis()
                )
            )
            val scheduleId = scheduleDao.insert(
                ScheduleEntity(
                    treatmentId = createdTreatmentId,
                    timeHhmm = timeHhmm.trim(),
                    daysOfWeek = daysOfWeek,
                    active = true
                )
            )
            val dayOfWeekIndex = clockProvider.todayDate().dayOfWeek.value - 1
            val scheduledToday = daysOfWeek.length < 7 || daysOfWeek[dayOfWeekIndex] == '1'
            if (scheduledToday) {
                doseLogDao.insert(
                    DoseLogEntity(
                        treatmentId = createdTreatmentId,
                        scheduleId = scheduleId,
                        dateKey = todayKey,
                        scheduledTime = timeHhmm.trim(),
                        treatmentName = name.trim(),
                        dose = dose.trim(),
                        note = cleanNote,
                        status = DoseStatus.PENDING,
                        isLate = false,
                        registeredAt = null
                    )
                )
            }
        }
        return createdTreatmentId
    }

    suspend fun updateTreatment(
        treatmentId: Long,
        name: String,
        activeIngredient: String,
        dose: String,
        timeHhmm: String,
        note: String
    ): Boolean {
        val existing = treatmentDao.getById(treatmentId) ?: return false
        captureUndoSnapshot()
        val cleanName = name.trim()
        val cleanIngredient = activeIngredient.trim()
        val cleanDose = dose.trim()
        val cleanTime = timeHhmm.trim()
        val cleanNote = note.trim().ifEmpty { "Sin indicaciones" }
        val todayKey = clockProvider.todayKey()

        database.withTransaction {
            treatmentDao.update(
                existing.copy(
                    name = cleanName,
                    activeIngredient = cleanIngredient,
                    dose = cleanDose,
                    note = cleanNote
                )
            )
            val schedules = scheduleDao.getByTreatment(treatmentId)
            val primarySchedule = schedules.minByOrNull { it.timeHhmm }
            if (primarySchedule != null) {
                scheduleDao.update(primarySchedule.copy(timeHhmm = cleanTime))
            } else {
                scheduleDao.insert(
                    ScheduleEntity(
                        treatmentId = treatmentId,
                        timeHhmm = cleanTime,
                        daysOfWeek = "1111111",
                        active = existing.active
                    )
                )
            }
            val pendingToday = doseLogDao.getByTreatmentDateAndStatus(
                treatmentId = treatmentId,
                dateKey = todayKey,
                status = DoseStatus.PENDING
            )
            for (log in pendingToday) {
                doseLogDao.update(
                    log.copy(
                        treatmentName = cleanName,
                        dose = cleanDose,
                        scheduledTime = cleanTime,
                        note = cleanNote
                    )
                )
            }
        }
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
        return current.name
    }

    suspend fun deleteDoseLog(doseId: Long): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        doseLogDao.deleteById(doseId)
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
        return updated
    }

    suspend fun ignoreWarning(doseId: Long): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        val updated = current.copy(status = DoseStatus.IGNORED)
        doseLogDao.update(updated)
        return updated
    }

    suspend fun omitDose(doseId: Long): DoseLogEntity? {
        val current = doseLogDao.getById(doseId) ?: return null
        captureUndoSnapshot()
        val updated = current.copy(status = DoseStatus.OMITTED)
        doseLogDao.update(updated)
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
    }

    suspend fun clearAllData() {
        database.withTransaction {
            doseLogDao.deleteAll()
            scheduleDao.deleteAll()
            treatmentDao.deleteAll()
        }
        lastUndoSnapshot = null
    }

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
    }
}
