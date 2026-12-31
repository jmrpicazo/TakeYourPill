package com.takeyourpill.app.voice

import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.domain.TimeUtils

sealed interface VoiceActionOutcome {
    data class Disabled(val message: String) : VoiceActionOutcome

    data class Registered(
        val dose: DoseLogEntity,
        val isLate: Boolean,
        val message: String
    ) : VoiceActionOutcome

    data class NeedsDisambiguation(
        val candidates: List<DoseLogEntity>,
        val prompt: String
    ) : VoiceActionOutcome

    data class NeedsEarlyConfirmation(
        val nextFutureDose: DoseLogEntity,
        val prompt: String
    ) : VoiceActionOutcome

    data class NothingToRegister(val message: String) : VoiceActionOutcome
}

/**
 * Handles Android App Actions voice command «registra la toma» per SPEC.md §5:
 * - Exactly 1 active/due or warning dose: register immediately (marking late if warning) with Undo.
 * - Multiple actionable (due or warning) doses: never guess; ask which one to register.
 * - No active/warning dose (next is future): ask explicit confirmation before advancing it.
 */
class VoiceDoseHandler(
    private val repository: TakeYourPillRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun handleLogDoseCommand(medicationQuery: String? = null): VoiceActionOutcome {
        val config = repository.config.value
        if (!config.permisos.appActionsVoz) {
            return VoiceActionOutcome.Disabled(
                "Android App Actions (voz) está desactivado en Ajustes."
            )
        }

        repository.ensureTodayDosesGenerated()

        val todayKey = clockProvider.todayKey()
        val nowHhmm = clockProvider.currentTimeHhmm()
        val nowMin = TimeUtils.parseHhmmToMinutes(nowHhmm)
        val graceMin = config.margenAlertaMin

        val todayDoses = repository.getAllDoseLogsSnapshot()
            .filter { it.dateKey == todayKey }
            .sortedBy { TimeUtils.parseHhmmToMinutes(it.scheduledTime) }

        val query = medicationQuery?.trim()?.takeIf { it.isNotEmpty() }
        val scopedDoses = if (query != null) {
            todayDoses.filter { it.treatmentName.contains(query, ignoreCase = true) }
        } else {
            todayDoses
        }

        if (scopedDoses.isEmpty()) {
            val msg = if (query != null) {
                "No encontré ninguna toma de «$query» para hoy."
            } else {
                "No hay tomas programadas para hoy."
            }
            return VoiceActionOutcome.NothingToRegister(msg)
        }

        val withStatus = scopedDoses.map { dose ->
            dose to DoseStatusEvaluator.effectiveStatus(
                dose = dose,
                todayKey = todayKey,
                currentTimeHhmm = nowHhmm,
                graceMinutes = graceMin
            )
        }

        val warnings = withStatus
            .filter { it.second == DoseStatus.WARNING }
            .map { it.first }

        // A pending dose is "active/due" if its scheduled time is already reached (now >= scheduledTime)
        val duePending = withStatus
            .filter { (dose, st) ->
                st == DoseStatus.PENDING && nowMin >= TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
            }
            .map { it.first }

        val futurePending = withStatus
            .filter { (dose, st) ->
                st == DoseStatus.PENDING && nowMin < TimeUtils.parseHhmmToMinutes(dose.scheduledTime)
            }
            .map { it.first }

        val actionable = (warnings + duePending).sortedBy { TimeUtils.parseHhmmToMinutes(it.scheduledTime) }

        return when {
            actionable.size == 1 -> {
                val target = actionable.first()
                val isLate = DoseStatusEvaluator.effectiveStatus(
                    dose = target,
                    todayKey = todayKey,
                    currentTimeHhmm = nowHhmm,
                    graceMinutes = graceMin
                ) == DoseStatus.WARNING
                val updated = repository.confirmDose(target.id, isLate = isLate) ?: target
                val msg = if (isLate) {
                    "${updated.treatmentName} marcada como tomada (registro tardío)"
                } else {
                    "${updated.treatmentName} confirmada"
                }
                VoiceActionOutcome.Registered(
                    dose = updated,
                    isLate = isLate,
                    message = msg
                )
            }

            actionable.size > 1 -> {
                VoiceActionOutcome.NeedsDisambiguation(
                    candidates = actionable,
                    prompt = "Hay ${actionable.size} tomas pendientes o sin confirmar. ¿Cuál quieres registrar?"
                )
            }

            futurePending.isNotEmpty() -> {
                val next = futurePending.first()
                VoiceActionOutcome.NeedsEarlyConfirmation(
                    nextFutureDose = next,
                    prompt = "La siguiente toma es ${next.treatmentName} (${next.dose}) a las ${next.scheduledTime}. ¿Quieres adelantarla ahora?"
                )
            }

            else -> {
                VoiceActionOutcome.NothingToRegister("Todas las tomas de hoy ya están registradas.")
            }
        }
    }
}
