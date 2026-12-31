package com.takeyourpill.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.takeyourpill.app.data.local.entity.BackupEntity
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.ScheduleEntity
import com.takeyourpill.app.data.local.entity.TreatmentEntity
import com.takeyourpill.app.data.local.entity.TreatmentWithSchedules
import com.takeyourpill.app.data.model.DoseStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TreatmentDao {
    @Transaction
    @Query("SELECT * FROM treatments ORDER BY id ASC")
    fun observeAllWithSchedules(): Flow<List<TreatmentWithSchedules>>

    @Transaction
    @Query("SELECT * FROM treatments ORDER BY id ASC")
    suspend fun getAllWithSchedules(): List<TreatmentWithSchedules>

    @Query("SELECT * FROM treatments ORDER BY id ASC")
    suspend fun getAll(): List<TreatmentEntity>

    @Query("SELECT * FROM treatments WHERE id = :id")
    suspend fun getById(id: Long): TreatmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(treatment: TreatmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(treatments: List<TreatmentEntity>)

    @Update
    suspend fun update(treatment: TreatmentEntity)

    @Query("UPDATE treatments SET active = :active WHERE id = :id")
    suspend fun setActive(id: Long, active: Boolean)

    @Query("DELETE FROM treatments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM treatments")
    suspend fun deleteAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY time_hhmm ASC")
    suspend fun getAll(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE treatment_id = :treatmentId ORDER BY time_hhmm ASC")
    suspend fun getByTreatment(treatmentId: Long): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<ScheduleEntity>)

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Query("UPDATE schedules SET active = :active WHERE treatment_id = :treatmentId")
    suspend fun setActiveByTreatment(treatmentId: Long, active: Boolean)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM schedules WHERE treatment_id = :treatmentId")
    suspend fun deleteByTreatment(treatmentId: Long)

    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}

@Dao
interface DoseLogDao {
    @Query("SELECT * FROM dose_logs ORDER BY date_key ASC, scheduled_time ASC")
    fun observeAll(): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs WHERE date_key = :dateKey ORDER BY scheduled_time ASC")
    fun observeByDate(dateKey: String): Flow<List<DoseLogEntity>>

    @Query("SELECT * FROM dose_logs WHERE date_key = :dateKey ORDER BY scheduled_time ASC")
    suspend fun getByDate(dateKey: String): List<DoseLogEntity>

    @Query("SELECT * FROM dose_logs ORDER BY date_key ASC, scheduled_time ASC")
    suspend fun getAll(): List<DoseLogEntity>

    @Query("SELECT * FROM dose_logs WHERE date_key LIKE :yearPrefix ORDER BY date_key ASC, scheduled_time ASC")
    suspend fun getByYearPrefix(yearPrefix: String): List<DoseLogEntity>

    @Query("SELECT * FROM dose_logs WHERE id = :id")
    suspend fun getById(id: Long): DoseLogEntity?

    @Query("SELECT * FROM dose_logs WHERE treatment_id = :treatmentId AND date_key = :dateKey AND status = :status")
    suspend fun getByTreatmentDateAndStatus(
        treatmentId: Long,
        dateKey: String,
        status: DoseStatus = DoseStatus.PENDING
    ): List<DoseLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: DoseLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<DoseLogEntity>)

    @Update
    suspend fun update(log: DoseLogEntity)

    @Query("DELETE FROM dose_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM dose_logs WHERE schedule_id = :scheduleId AND date_key = :dateKey AND status = :status")
    suspend fun deleteByScheduleDateAndStatus(
        scheduleId: Long,
        dateKey: String,
        status: DoseStatus = DoseStatus.PENDING
    )

    @Query("DELETE FROM dose_logs WHERE treatment_id = :treatmentId AND date_key = :dateKey AND status = :status")
    suspend fun deleteByTreatmentDateAndStatus(
        treatmentId: Long,
        dateKey: String,
        status: DoseStatus = DoseStatus.PENDING
    )

    @Query("DELETE FROM dose_logs")
    suspend fun deleteAll()
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM backups ORDER BY created_at DESC")
    fun observeAll(): Flow<List<BackupEntity>>

    @Query("SELECT * FROM backups ORDER BY created_at DESC LIMIT 1")
    suspend fun getLatest(): BackupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(backup: BackupEntity): Long

    @Query("DELETE FROM backups")
    suspend fun deleteAll()
}
