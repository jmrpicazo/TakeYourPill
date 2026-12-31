package com.takeyourpill.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.takeyourpill.app.data.local.dao.BackupDao
import com.takeyourpill.app.data.local.dao.DoseLogDao
import com.takeyourpill.app.data.local.dao.ScheduleDao
import com.takeyourpill.app.data.local.dao.TreatmentDao
import com.takeyourpill.app.data.local.entity.BackupEntity
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.ScheduleEntity
import com.takeyourpill.app.data.local.entity.TreatmentEntity
import com.takeyourpill.app.data.model.BackupType
import com.takeyourpill.app.data.model.DoseStatus

class Converters {
    @TypeConverter
    fun fromDoseStatus(status: DoseStatus): String = status.dbValue

    @TypeConverter
    fun toDoseStatus(value: String): DoseStatus = DoseStatus.fromDbValue(value)

    @TypeConverter
    fun fromBackupType(type: BackupType): String = type.dbValue

    @TypeConverter
    fun toBackupType(value: String): BackupType = BackupType.fromDbValue(value)
}

@Database(
    entities = [
        TreatmentEntity::class,
        ScheduleEntity::class,
        DoseLogEntity::class,
        BackupEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class TakeYourPillDatabase : RoomDatabase() {
    abstract fun treatmentDao(): TreatmentDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun doseLogDao(): DoseLogDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val DB_NAME = "takeyourpill.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE treatments ADD COLUMN active_ingredient TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE treatments ADD COLUMN national_code TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE treatments ADD COLUMN manufacturer TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE treatments ADD COLUMN pharmaceutical_form TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE treatments ADD COLUMN image_local_path TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun create(context: Context): TakeYourPillDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                TakeYourPillDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
