package com.takeyourpill.app.domain

import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.ScheduleEntity
import com.takeyourpill.app.data.local.entity.TreatmentEntity
import com.takeyourpill.app.data.model.DoseStatus
import java.time.LocalDate

data class SampleSeedData(
    val treatments: List<TreatmentEntity>,
    val schedules: List<ScheduleEntity>,
    val doseLogs: List<DoseLogEntity>
)

object SampleDataSeeder {

    data class BaseTreatmentDef(
        val id: Long,
        val name: String,
        val activeIngredient: String,
        val dose: String,
        val time: String,
        val note: String
    )

    val BASE_TREATMENTS = listOf(
        BaseTreatmentDef(1L, "Vitamina D", "Colecalciferol", "1000 UI", "08:00", "Con el desayuno"),
        BaseTreatmentDef(2L, "Paracetamol", "Paracetamol", "1 g", "12:00", "Con agua"),
        BaseTreatmentDef(3L, "Ibuprofeno", "Ibuprofeno", "400 mg", "14:00", "Con comida"),
        BaseTreatmentDef(4L, "Magnesio", "Citrato de magnesio", "250 mg", "20:00", "Con la cena")
    )

    fun buildSampleData(
        todayDate: LocalDate,
        nowEpochMillis: Long
    ): SampleSeedData {
        val treatments = BASE_TREATMENTS.map { def ->
            TreatmentEntity(
                id = def.id,
                name = def.name,
                activeIngredient = def.activeIngredient,
                dose = def.dose,
                note = def.note,
                active = true,
                createdAt = nowEpochMillis
            )
        }
        val schedules = BASE_TREATMENTS.map { def ->
            ScheduleEntity(
                id = def.id,
                treatmentId = def.id,
                timeHhmm = def.time,
                daysOfWeek = "1111111",
                active = true
            )
        }

        val logs = mutableListOf<DoseLogEntity>()
        val startDate = todayDate.minusDays(42)

        // Offset-based overrides so sample history mirrors index.html regardless of current date
        val warningOffsets = mapOf(
            1L to "20:00",  // yesterday night
            3L to "14:00",  // 3 days ago afternoon
            6L to "12:00",  // 6 days ago midday
            11L to "20:00"  // 11 days ago night
        )
        val ignoredOffsets = mapOf(
            4L to "14:00",
            18L to "20:00",
            32L to "20:00"
        )
        val lateOffset = 8L to "08:00"

        var cursor = startDate
        while (cursor.isBefore(todayDate)) {
            val daysAgo = java.time.temporal.ChronoUnit.DAYS.between(cursor, todayDate)
            val dateKey = cursor.format(ClockProvider.DATE_KEY_FORMATTER)

            for (def in BASE_TREATMENTS) {
                val status: DoseStatus
                val isLate: Boolean
                val registeredAt: String?

                when {
                    warningOffsets[daysAgo] == def.time -> {
                        status = DoseStatus.WARNING
                        isLate = false
                        registeredAt = null
                    }
                    ignoredOffsets[daysAgo] == def.time -> {
                        status = DoseStatus.IGNORED
                        isLate = false
                        registeredAt = null
                    }
                    lateOffset.first == daysAgo && lateOffset.second == def.time -> {
                        status = DoseStatus.COMPLETED
                        isLate = true
                        registeredAt = "09:15"
                    }
                    else -> {
                        status = DoseStatus.COMPLETED
                        isLate = false
                        registeredAt = def.time
                    }
                }

                logs += DoseLogEntity(
                    treatmentId = def.id,
                    scheduleId = def.id,
                    dateKey = dateKey,
                    scheduledTime = def.time,
                    treatmentName = def.name,
                    dose = def.dose,
                    note = def.note,
                    status = status,
                    isLate = isLate,
                    registeredAt = registeredAt
                )
            }
            cursor = cursor.plusDays(1)
        }

        // Today: first dose (08:00) completed at 08:05, rest pending (12:00 becomes warning after 12:15)
        val todayKey = todayDate.format(ClockProvider.DATE_KEY_FORMATTER)
        for (def in BASE_TREATMENTS) {
            val completedMorning = def.time == "08:00"
            logs += DoseLogEntity(
                treatmentId = def.id,
                scheduleId = def.id,
                dateKey = todayKey,
                scheduledTime = def.time,
                treatmentName = def.name,
                dose = def.dose,
                note = def.note,
                status = if (completedMorning) DoseStatus.COMPLETED else DoseStatus.PENDING,
                isLate = false,
                registeredAt = if (completedMorning) "08:05" else null
            )
        }

        return SampleSeedData(
            treatments = treatments,
            schedules = schedules,
            doseLogs = logs
        )
    }
}
