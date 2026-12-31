package com.takeyourpill.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.takeyourpill.app.data.model.BackupType
import com.takeyourpill.app.data.model.DoseStatus

@Entity(tableName = "treatments")
data class TreatmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "active_ingredient", defaultValue = "")
    val activeIngredient: String = "",
    @ColumnInfo(name = "national_code", defaultValue = "")
    val nationalCode: String = "",
    @ColumnInfo(name = "manufacturer", defaultValue = "")
    val manufacturer: String = "",
    @ColumnInfo(name = "pharmaceutical_form", defaultValue = "")
    val pharmaceuticalForm: String = "",
    @ColumnInfo(name = "image_local_path", defaultValue = "")
    val imageLocalPath: String = "",
    val dose: String,
    val note: String = "",
    val active: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

@Entity(
    tableName = "schedules",
    foreignKeys = [
        ForeignKey(
            entity = TreatmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["treatment_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["treatment_id"])]
)
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "treatment_id")
    val treatmentId: Long,
    @ColumnInfo(name = "time_hhmm")
    val timeHhmm: String,
    @ColumnInfo(name = "days_of_week")
    val daysOfWeek: String = "1111111",
    val active: Boolean = true
)

@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = TreatmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["treatment_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = ScheduleEntity::class,
            parentColumns = ["id"],
            childColumns = ["schedule_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["treatment_id"]),
        Index(value = ["schedule_id"]),
        Index(value = ["date_key"]),
        Index(value = ["status"])
    ]
)
data class DoseLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "treatment_id")
    val treatmentId: Long? = null,
    @ColumnInfo(name = "schedule_id")
    val scheduleId: Long? = null,
    @ColumnInfo(name = "date_key")
    val dateKey: String,
    @ColumnInfo(name = "scheduled_time")
    val scheduledTime: String,
    @ColumnInfo(name = "treatment_name")
    val treatmentName: String,
    val dose: String,
    val note: String = "",
    val status: DoseStatus = DoseStatus.PENDING,
    @ColumnInfo(name = "is_late")
    val isLate: Boolean = false,
    @ColumnInfo(name = "registered_at")
    val registeredAt: String? = null
)

@Entity(tableName = "backups")
data class BackupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    val type: BackupType,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    val status: String
)

data class TreatmentWithSchedules(
    @Embedded val treatment: TreatmentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "treatment_id"
    )
    val schedules: List<ScheduleEntity>
) {
    val sortedTimes: List<String>
        get() = schedules
            .map { it.timeHhmm }
            .distinct()
            .sorted()

    val primaryTime: String
        get() = sortedTimes.firstOrNull() ?: "08:00"

    val formattedTimes: String
        get() = sortedTimes.ifEmpty { listOf(primaryTime) }.joinToString(" · ")
}
