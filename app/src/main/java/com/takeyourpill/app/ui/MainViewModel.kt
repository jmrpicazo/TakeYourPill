package com.takeyourpill.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.takeyourpill.app.data.backup.BackupManager
import com.takeyourpill.app.data.cima.CimaApiClient
import com.takeyourpill.app.data.cima.CimaMedicationResult
import com.takeyourpill.app.data.cima.CimaRepository
import com.takeyourpill.app.data.cima.CimaResult
import com.takeyourpill.app.data.cima.SpanishBarcodeParser
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.TreatmentWithSchedules
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.data.model.ThemeMode
import com.takeyourpill.app.data.repository.TakeYourPillRepository
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.domain.ThemeResolver
import com.takeyourpill.app.domain.TimeUtils
import com.takeyourpill.app.voice.VoiceActionOutcome
import com.takeyourpill.app.voice.VoiceDoseHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.OutputStream

enum class AppTab {
    HOY,
    BOTIQUIN,
    HISTORIAL,
    AJUSTES
}

enum class OnboardingDataChoice {
    SAMPLE,
    EMPTY
}

data class ToastState(
    val message: String,
    val canUndo: Boolean = false
)

sealed interface VoiceDialogState {
    data class Disambiguation(
        val prompt: String,
        val candidates: List<DoseLogEntity>
    ) : VoiceDialogState

    data class EarlyConfirmation(
        val prompt: String,
        val dose: DoseLogEntity
    ) : VoiceDialogState
}

data class PendingRestore(
    val fileName: String,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingRestore) return false
        return fileName == other.fileName && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * fileName.hashCode() + bytes.contentHashCode()
}

sealed interface PendingDeleteConfirmation {
    data class Treatment(
        val treatmentId: Long,
        val name: String
    ) : PendingDeleteConfirmation

    data class DoseLog(
        val doseId: Long,
        val treatmentName: String,
        val scheduledTime: String
    ) : PendingDeleteConfirmation
}

private data class NavUiState(
    val activeTab: AppTab = AppTab.HOY,
    val lastMainTab: AppTab = AppTab.HOY,
    val hoyViewOverride: DefaultView? = null,
    val showAddMedForm: Boolean = false,
    val editingTreatmentId: Long? = null,
    val selectedDateKey: String? = null,
    val calendarYear: Int? = null,
    val calendarMonth: Int? = null,
    val highlightDoseId: Long? = null,
    val onboardingOpenOverride: Boolean? = null,
    val onboardingStep: Int = 1,
    val onboardingChoice: OnboardingDataChoice = OnboardingDataChoice.SAMPLE,
    val pendingRestore: PendingRestore? = null,
    val pendingDelete: PendingDeleteConfirmation? = null,
    val voiceDialog: VoiceDialogState? = null,
    val toast: ToastState? = null
)

data class MainUiState(
    val activeTab: AppTab = AppTab.HOY,
    val hoyView: DefaultView = DefaultView.SPHERE,
    val config: AppConfig = AppConfig(),
    val isDarkTheme: Boolean = false,
    val todayKey: String = "",
    val currentTimeHhmm: String = "12:00",
    val currentYear: Int = 2026,
    val todayHeaderTitle: String = "",
    val treatments: List<TreatmentWithSchedules> = emptyList(),
    val allDoseLogs: List<DoseLogEntity> = emptyList(),
    val todayDoses: List<DoseLogEntity> = emptyList(),
    val totalWarnings: Int = 0,
    val showAddMedForm: Boolean = false,
    val editingTreatmentId: Long? = null,
    val selectedDateKey: String = "",
    val calendarYear: Int = 2026,
    val calendarMonth: Int = 12,
    val highlightDoseId: Long? = null,
    val onboardingOpen: Boolean = false,
    val onboardingStep: Int = 1,
    val onboardingChoice: OnboardingDataChoice = OnboardingDataChoice.SAMPLE,
    val pendingRestoreFileName: String? = null,
    val pendingDelete: PendingDeleteConfirmation? = null,
    val voiceDialog: VoiceDialogState? = null,
    val toast: ToastState? = null
)

data class CimaUiState(
    val isLoading: Boolean = false,
    val results: List<CimaMedicationResult> = emptyList(),
    val error: String? = null,
    val autofillEventId: Long = 0L,
    val autofilledMedication: CimaMedicationResult? = null,
    val photoThumbnails: Map<String, ByteArray> = emptyMap(),
    val loadingPhotoUrls: Set<String> = emptySet()
)

class MainViewModel(
    private val repository: TakeYourPillRepository,
    private val clockProvider: ClockProvider,
    private val backupManager: BackupManager? = null,
    private val voiceDoseHandler: VoiceDoseHandler = VoiceDoseHandler(repository, clockProvider),
    private val cimaRepository: CimaRepository = CimaApiClient(),
    private val saveImageBytes: ((ByteArray) -> String?)? = null,
    private val onPermissionsUpdated: ((AppConfig) -> Unit)? = null,
    private val onDoseLogged: (() -> Unit)? = null
) : ViewModel() {

    private val navState = MutableStateFlow(NavUiState())
    private val clockTick = MutableStateFlow(0L)
    private val _cimaState = MutableStateFlow(CimaUiState())
    val cimaState: StateFlow<CimaUiState> = _cimaState.asStateFlow()

    private var toastJob: Job? = null
    private var cimaLookupJob: Job? = null
    private val cimaPhotoJobs = mutableListOf<Job>()

    val uiState: StateFlow<MainUiState> = combine(
        repository.config,
        repository.observeTreatments(),
        repository.observeAllDoseLogs(),
        navState,
        clockTick
    ) { config, treatments, allLogs, nav, _ ->
        val todayDate = clockProvider.todayDate()
        val todayKey = clockProvider.todayKey()
        val nowHhmm = clockProvider.currentTimeHhmm()
        val isDark = ThemeResolver.isDarkTheme(config, nowHhmm)
        val todayDoses = allLogs
            .filter { it.dateKey == todayKey }
            .sortedBy { TimeUtils.parseHhmmToMinutes(it.scheduledTime) }
        val totalWarnings = DoseStatusEvaluator.countTotalWarnings(
            allLogs = allLogs,
            todayKey = todayKey,
            currentTimeHhmm = nowHhmm,
            graceMinutes = config.margenAlertaMin
        )
        val onboardingOpen = nav.onboardingOpenOverride ?: !config.onboardingCompletado

        MainUiState(
            activeTab = nav.activeTab,
            hoyView = nav.hoyViewOverride ?: config.vistaPredeterminada,
            config = config,
            isDarkTheme = isDark,
            todayKey = todayKey,
            currentTimeHhmm = nowHhmm,
            currentYear = todayDate.year,
            todayHeaderTitle = TimeUtils.formatTodayHeader(todayDate),
            treatments = treatments.sortedBy { TimeUtils.parseHhmmToMinutes(it.primaryTime) },
            allDoseLogs = allLogs,
            todayDoses = todayDoses,
            totalWarnings = totalWarnings,
            showAddMedForm = nav.showAddMedForm,
            editingTreatmentId = nav.editingTreatmentId,
            selectedDateKey = nav.selectedDateKey ?: todayKey,
            calendarYear = nav.calendarYear ?: todayDate.year,
            calendarMonth = nav.calendarMonth ?: todayDate.monthValue,
            highlightDoseId = nav.highlightDoseId,
            onboardingOpen = onboardingOpen,
            onboardingStep = nav.onboardingStep,
            onboardingChoice = nav.onboardingChoice,
            pendingRestoreFileName = nav.pendingRestore?.fileName,
            pendingDelete = nav.pendingDelete,
            voiceDialog = nav.voiceDialog,
            toast = nav.toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            config = repository.config.value,
            isDarkTheme = ThemeResolver.isDarkTheme(
                repository.config.value,
                clockProvider.currentTimeHhmm()
            ),
            todayKey = clockProvider.todayKey(),
            currentTimeHhmm = clockProvider.currentTimeHhmm(),
            currentYear = clockProvider.todayDate().year,
            todayHeaderTitle = TimeUtils.formatTodayHeader(clockProvider.todayDate()),
            selectedDateKey = clockProvider.todayKey(),
            calendarYear = clockProvider.todayDate().year,
            calendarMonth = clockProvider.todayDate().monthValue,
            onboardingOpen = !repository.config.value.onboardingCompletado
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureTodayDosesGenerated()
        }
        if (clockProvider is com.takeyourpill.app.domain.SystemClockProvider) {
            viewModelScope.launch(Dispatchers.Default) {
                while (true) {
                    val now = System.currentTimeMillis()
                    val delayToNextMinute = (60_000L - (now % 60_000L)) + 250L
                    delay(delayToNextMinute)
                    clockTick.update { it + 1L }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        navState.update { current ->
            val lastMain = if (tab != AppTab.AJUSTES) tab else current.lastMainTab
            current.copy(
                activeTab = tab,
                lastMainTab = lastMain,
                highlightDoseId = null
            )
        }
    }

    fun openSettings() {
        navState.update { current ->
            val lastMain = if (current.activeTab != AppTab.AJUSTES) current.activeTab else current.lastMainTab
            current.copy(activeTab = AppTab.AJUSTES, lastMainTab = lastMain)
        }
    }

    fun navigateBackFromSettings() {
        navState.update { current ->
            current.copy(activeTab = current.lastMainTab)
        }
    }

    fun selectHoyView(view: DefaultView) {
        navState.update { it.copy(hoyViewOverride = view) }
    }

    fun toggleQuickTheme() {
        val currentDark = ThemeResolver.isDarkTheme(
            repository.config.value,
            clockProvider.currentTimeHhmm()
        )
        repository.updateConfig { cfg ->
            cfg.copy(temaModo = if (currentDark) ThemeMode.DAY else ThemeMode.NIGHT)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.updateConfig { it.copy(temaModo = mode) }
    }

    fun setNightStart(hhmm: String) {
        repository.updateConfig { it.copy(inicioModoNoche = hhmm) }
    }

    fun setDayStart(hhmm: String) {
        repository.updateConfig { it.copy(inicioModoDia = hhmm) }
    }

    fun setDefaultView(view: DefaultView) {
        repository.updateConfig { it.copy(vistaPredeterminada = view) }
        navState.update { it.copy(hoyViewOverride = view) }
    }

    fun setTextScale(scale: com.takeyourpill.app.data.model.TextScaleMode) {
        repository.updateConfig { it.copy(escalaTexto = scale) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        val next = repository.updateConfig {
            it.copy(permisos = it.permisos.copy(notificaciones = enabled))
        }
        onPermissionsUpdated?.invoke(next)
    }

    fun setBackgroundEnabled(enabled: Boolean) {
        val next = repository.updateConfig {
            it.copy(permisos = it.permisos.copy(segundoPlano = enabled))
        }
        onPermissionsUpdated?.invoke(next)
    }

    fun setAppActionsEnabled(enabled: Boolean) {
        val next = repository.updateConfig {
            it.copy(permisos = it.permisos.copy(appActionsVoz = enabled))
        }
        onPermissionsUpdated?.invoke(next)
    }

    fun setCameraEnabled(enabled: Boolean) {
        val next = repository.updateConfig {
            it.copy(permisos = it.permisos.copy(camara = enabled))
        }
        onPermissionsUpdated?.invoke(next)
    }

    fun openOnboarding() {
        navState.update {
            it.copy(
                onboardingOpenOverride = true,
                onboardingStep = 1
            )
        }
    }

    fun onboardingNext() {
        navState.update { current ->
            current.copy(onboardingStep = (current.onboardingStep + 1).coerceAtMost(4))
        }
    }

    fun onboardingPrev() {
        navState.update { current ->
            current.copy(onboardingStep = (current.onboardingStep - 1).coerceAtLeast(1))
        }
    }

    fun setOnboardingChoice(choice: OnboardingDataChoice) {
        navState.update { it.copy(onboardingChoice = choice) }
    }

    fun skipOnboarding() {
        repository.updateConfig { it.copy(onboardingCompletado = true) }
        navState.update { it.copy(onboardingOpenOverride = false) }
    }

    fun finishOnboarding() {
        val choice = navState.value.onboardingChoice
        viewModelScope.launch {
            if (choice == OnboardingDataChoice.SAMPLE) {
                repository.seedSampleData()
                repository.updateConfig { it.copy(onboardingCompletado = true) }
                navState.update {
                    it.copy(
                        onboardingOpenOverride = false,
                        activeTab = AppTab.HOY,
                        lastMainTab = AppTab.HOY,
                        showAddMedForm = false
                    )
                }
            } else {
                repository.clearAllData()
                repository.updateConfig { it.copy(onboardingCompletado = true) }
                navState.update {
                    it.copy(
                        onboardingOpenOverride = false,
                        activeTab = AppTab.BOTIQUIN,
                        lastMainTab = AppTab.BOTIQUIN,
                        showAddMedForm = true
                    )
                }
            }
            showToast("¡Configuración lista!", canUndo = false)
        }
    }

    fun confirmDose(doseId: Long) {
        viewModelScope.launch {
            val updated = repository.confirmDose(doseId, isLate = false)
            if (updated != null) {
                onDoseLogged?.invoke()
                navState.update { it.copy(highlightDoseId = null) }
                showToast("${updated.treatmentName} confirmada", canUndo = true)
            }
        }
    }

    fun markDoseLate(doseId: Long) {
        viewModelScope.launch {
            val updated = repository.confirmDose(doseId, isLate = true)
            if (updated != null) {
                onDoseLogged?.invoke()
                navState.update { it.copy(highlightDoseId = null) }
                showToast("${updated.treatmentName} marcada como tomada", canUndo = true)
            }
        }
    }

    fun ignoreWarning(doseId: Long) {
        viewModelScope.launch {
            val updated = repository.ignoreWarning(doseId)
            if (updated != null) {
                navState.update { it.copy(highlightDoseId = null) }
                showToast("Alerta de ${updated.treatmentName} ignorada", canUndo = true)
            }
        }
    }

    fun postponeDose(doseId: Long) {
        viewModelScope.launch {
            val updated = repository.postponeDose(doseId)
            if (updated != null) {
                showToast("${updated.treatmentName} pospuesta a las ${updated.scheduledTime}", canUndo = true)
            }
        }
    }

    fun omitDose(doseId: Long) {
        viewModelScope.launch {
            val updated = repository.omitDose(doseId)
            if (updated != null) {
                showToast("${updated.treatmentName} omitida", canUndo = true)
            }
        }
    }

    fun goToTodayHistory() {
        val today = clockProvider.todayDate()
        navState.update {
            it.copy(
                activeTab = AppTab.HISTORIAL,
                lastMainTab = AppTab.HISTORIAL,
                selectedDateKey = clockProvider.todayKey(),
                calendarYear = today.year,
                calendarMonth = today.monthValue,
                highlightDoseId = null
            )
        }
    }

    fun toggleAddMedForm() {
        clearCimaState()
        navState.update { current ->
            val opening = !current.showAddMedForm || current.editingTreatmentId != null
            current.copy(
                showAddMedForm = opening,
                editingTreatmentId = null
            )
        }
    }

    fun startEditTreatment(treatmentId: Long) {
        clearCimaState()
        navState.update {
            it.copy(
                showAddMedForm = true,
                editingTreatmentId = treatmentId
            )
        }
    }

    fun closeTreatmentForm() {
        clearCimaState()
        navState.update {
            it.copy(
                showAddMedForm = false,
                editingTreatmentId = null
            )
        }
    }

    fun clearCimaState() {
        cimaLookupJob?.cancel()
        cimaLookupJob = null
        cimaPhotoJobs.forEach { it.cancel() }
        cimaPhotoJobs.clear()
        _cimaState.value = CimaUiState()
    }

    fun searchCima(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _cimaState.update { it.copy(error = "Escribe un nombre o Código Nacional (6 dígitos).", results = emptyList()) }
            return
        }
        val parsedCn = SpanishBarcodeParser.parseManualNationalCode(trimmed)
        if (parsedCn != null) {
            lookupCimaByNationalCode(parsedCn)
            return
        }
        cimaLookupJob?.cancel()
        cimaLookupJob = viewModelScope.launch {
            _cimaState.update { it.copy(isLoading = true, error = null, results = emptyList()) }
            when (val res = cimaRepository.searchByName(trimmed)) {
                is CimaResult.Success -> {
                    _cimaState.update { it.copy(isLoading = false, results = res.data, error = null) }
                }
                is CimaResult.NotFound -> {
                    _cimaState.update { it.copy(isLoading = false, results = emptyList(), error = res.message) }
                }
                is CimaResult.Error -> {
                    _cimaState.update { it.copy(isLoading = false, results = emptyList(), error = res.message) }
                }
            }
        }
    }

    fun lookupCimaByNationalCode(cn6: String) {
        val cleanCn = cn6.filter { it.isDigit() }.take(6)
        if (cleanCn.length != 6) {
            _cimaState.update { it.copy(error = "Código Nacional no válido.") }
            return
        }
        cimaLookupJob?.cancel()
        cimaLookupJob = viewModelScope.launch {
            _cimaState.update { it.copy(isLoading = true, error = null, results = emptyList()) }
            when (val res = cimaRepository.lookupByNationalCode(cleanCn)) {
                is CimaResult.Success -> {
                    applyCimaAutofill(res.data)
                    showToast("Datos cargados desde CIMA (CN $cleanCn)", canUndo = false)
                }
                is CimaResult.NotFound -> {
                    _cimaState.update { it.copy(isLoading = false, error = res.message) }
                }
                is CimaResult.Error -> {
                    _cimaState.update { it.copy(isLoading = false, error = res.message) }
                }
            }
        }
    }

    fun selectCimaMedication(med: CimaMedicationResult) {
        cimaLookupJob?.cancel()
        cimaLookupJob = viewModelScope.launch {
            val needsDetail = (med.activeIngredient.isBlank() || med.nationalCode.isBlank()) &&
                med.registrationNumber.isNotBlank()
            val resolved = if (needsDetail) {
                _cimaState.update { it.copy(isLoading = true, error = null) }
                when (val detail = cimaRepository.lookupByRegistrationNumber(med.registrationNumber)) {
                    is CimaResult.Success -> detail.data
                    else -> med
                }
            } else {
                med
            }
            applyCimaAutofill(resolved)
        }
    }

    private fun applyCimaAutofill(med: CimaMedicationResult) {
        cimaPhotoJobs.forEach { it.cancel() }
        cimaPhotoJobs.clear()

        val photoUrls = med.photos.map { it.url }.toSet()
        _cimaState.update { current ->
            current.copy(
                isLoading = false,
                results = emptyList(),
                error = null,
                autofillEventId = current.autofillEventId + 1L,
                autofilledMedication = med,
                photoThumbnails = emptyMap(),
                loadingPhotoUrls = photoUrls
            )
        }

        med.photos.forEach { photo ->
            val job = viewModelScope.launch {
                val bytes = cimaRepository.downloadImageBytes(photo.url)
                _cimaState.update { current ->
                    val nextThumbs = if (bytes != null && bytes.isNotEmpty()) {
                        current.photoThumbnails + (photo.url to bytes)
                    } else {
                        current.photoThumbnails
                    }
                    current.copy(
                        photoThumbnails = nextThumbs,
                        loadingPhotoUrls = current.loadingPhotoUrls - photo.url
                    )
                }
            }
            cimaPhotoJobs.add(job)
        }
    }

    private suspend fun resolvePersistedImagePath(
        localPath: String,
        selectedCimaPhotoUrl: String?
    ): String {
        if (localPath.isNotBlank()) return localPath.trim()
        val photoUrl = selectedCimaPhotoUrl?.trim().orEmpty()
        if (photoUrl.isEmpty()) return ""
        val saver = saveImageBytes ?: return ""
        val bytes = _cimaState.value.photoThumbnails[photoUrl]
            ?: cimaRepository.downloadImageBytes(photoUrl)
            ?: return ""
        return withContext(Dispatchers.IO) {
            saver(bytes).orEmpty()
        }
    }

    fun addTreatment(
        name: String,
        activeIngredient: String,
        dose: String,
        timesHhmm: List<String>,
        note: String,
        nationalCode: String = "",
        manufacturer: String = "",
        pharmaceuticalForm: String = "",
        imageLocalPath: String = "",
        selectedCimaPhotoUrl: String? = null
    ) {
        val normalized = com.takeyourpill.app.domain.DoseFormatUtils.normalizeTimesList(timesHhmm)
            .ifEmpty { listOf("16:00") }
        viewModelScope.launch {
            val finalImagePath = resolvePersistedImagePath(imageLocalPath, selectedCimaPhotoUrl)
            repository.addTreatment(
                name = name,
                dose = dose,
                timesHhmm = normalized,
                note = note,
                activeIngredient = activeIngredient,
                nationalCode = nationalCode,
                manufacturer = manufacturer,
                pharmaceuticalForm = pharmaceuticalForm,
                imageLocalPath = finalImagePath
            )
            clearCimaState()
            navState.update { it.copy(showAddMedForm = false, editingTreatmentId = null) }
            val toastText = if (normalized.size == 1) {
                "${name.trim()} añadido a las ${normalized.first()}"
            } else {
                "${name.trim()} añadido (${normalized.size} tomas/día)"
            }
            showToast(toastText, canUndo = true)
        }
    }

    fun updateTreatment(
        treatmentId: Long,
        name: String,
        activeIngredient: String,
        dose: String,
        timesHhmm: List<String>,
        note: String,
        nationalCode: String = "",
        manufacturer: String = "",
        pharmaceuticalForm: String = "",
        imageLocalPath: String = "",
        selectedCimaPhotoUrl: String? = null
    ) {
        val normalized = com.takeyourpill.app.domain.DoseFormatUtils.normalizeTimesList(timesHhmm)
            .ifEmpty { listOf("16:00") }
        viewModelScope.launch {
            val finalImagePath = resolvePersistedImagePath(imageLocalPath, selectedCimaPhotoUrl)
            val updated = repository.updateTreatment(
                treatmentId = treatmentId,
                name = name,
                activeIngredient = activeIngredient,
                dose = dose,
                timesHhmm = normalized,
                note = note,
                nationalCode = nationalCode,
                manufacturer = manufacturer,
                pharmaceuticalForm = pharmaceuticalForm,
                imageLocalPath = finalImagePath
            )
            clearCimaState()
            navState.update { it.copy(showAddMedForm = false, editingTreatmentId = null) }
            if (updated) {
                showToast("${name.trim()} actualizado", canUndo = true)
            }
        }
    }

    fun toggleTreatmentActive(treatmentId: Long) {
        viewModelScope.launch {
            val treatmentName = uiState.value.treatments
                .firstOrNull { it.treatment.id == treatmentId }
                ?.treatment?.name
                ?: "Medicamento"
            val nextActive = repository.toggleTreatmentActive(treatmentId)
            if (nextActive != null) {
                showToast("$treatmentName ${if (nextActive) "activado" else "pausado"}", canUndo = false)
            }
        }
    }

    fun requestDeleteTreatment(treatmentId: Long) {
        val treatment = uiState.value.treatments
            .firstOrNull { it.treatment.id == treatmentId }
            ?.treatment ?: return
        navState.update {
            it.copy(
                pendingDelete = PendingDeleteConfirmation.Treatment(
                    treatmentId = treatment.id,
                    name = treatment.name
                )
            )
        }
    }

    fun requestDeleteDoseLog(doseId: Long) {
        val dose = uiState.value.allDoseLogs
            .firstOrNull { it.id == doseId } ?: return
        navState.update {
            it.copy(
                pendingDelete = PendingDeleteConfirmation.DoseLog(
                    doseId = dose.id,
                    treatmentName = dose.treatmentName,
                    scheduledTime = dose.scheduledTime
                )
            )
        }
    }

    fun cancelPendingDelete() {
        navState.update { it.copy(pendingDelete = null) }
    }

    fun confirmPendingDelete() {
        val pending = navState.value.pendingDelete ?: return
        navState.update { it.copy(pendingDelete = null) }
        when (pending) {
            is PendingDeleteConfirmation.Treatment -> deleteTreatment(pending.treatmentId)
            is PendingDeleteConfirmation.DoseLog -> deleteDoseLog(pending.doseId)
        }
    }

    fun deleteTreatment(treatmentId: Long) {
        viewModelScope.launch {
            val deletedName = repository.deleteTreatment(treatmentId)
            if (deletedName != null) {
                navState.update {
                    if (it.editingTreatmentId == treatmentId) {
                        it.copy(showAddMedForm = false, editingTreatmentId = null)
                    } else {
                        it
                    }
                }
                showToast("$deletedName eliminado", canUndo = true)
            }
        }
    }

    fun deleteDoseLog(doseId: Long) {
        viewModelScope.launch {
            val deleted = repository.deleteDoseLog(doseId)
            if (deleted != null) {
                navState.update {
                    if (it.highlightDoseId == doseId) it.copy(highlightDoseId = null) else it
                }
                showToast("Registro de ${deleted.treatmentName} eliminado", canUndo = true)
            }
        }
    }

    fun selectHistoryDate(dateKey: String) {
        navState.update {
            it.copy(
                selectedDateKey = dateKey,
                highlightDoseId = null
            )
        }
    }

    fun calendarPrevMonth() {
        navState.update { current ->
            val today = clockProvider.todayDate()
            val y = current.calendarYear ?: today.year
            val m = current.calendarMonth ?: today.monthValue
            val prev = java.time.YearMonth.of(y, m).minusMonths(1)
            current.copy(calendarYear = prev.year, calendarMonth = prev.monthValue)
        }
    }

    fun calendarNextMonth() {
        navState.update { current ->
            val today = clockProvider.todayDate()
            val y = current.calendarYear ?: today.year
            val m = current.calendarMonth ?: today.monthValue
            val currentYm = java.time.YearMonth.of(today.year, today.monthValue)
            val next = java.time.YearMonth.of(y, m).plusMonths(1)
            if (!next.isAfter(currentYm)) {
                current.copy(calendarYear = next.year, calendarMonth = next.monthValue)
            } else {
                current
            }
        }
    }

    fun calendarGoToday() {
        val today = clockProvider.todayDate()
        navState.update {
            it.copy(
                calendarYear = today.year,
                calendarMonth = today.monthValue,
                selectedDateKey = clockProvider.todayKey(),
                highlightDoseId = null
            )
        }
    }

    fun reviewNextWarning() {
        val state = uiState.value
        val warningDays = DoseStatusEvaluator.warningDateKeysDescending(
            allLogs = state.allDoseLogs,
            todayKey = state.todayKey,
            currentTimeHhmm = state.currentTimeHhmm,
            graceMinutes = state.config.margenAlertaMin
        )
        if (warningDays.isEmpty()) return
        val curIdx = warningDays.indexOf(state.selectedDateKey)
        val targetKey = warningDays[(curIdx + 1) % warningDays.size]
        val parsed = runCatching {
            java.time.LocalDate.parse(targetKey, ClockProvider.DATE_KEY_FORMATTER)
        }.getOrNull() ?: return
        val firstWarning = state.allDoseLogs
            .filter { it.dateKey == targetKey }
            .sortedBy { TimeUtils.parseHhmmToMinutes(it.scheduledTime) }
            .firstOrNull {
                DoseStatusEvaluator.effectiveStatus(
                    dose = it,
                    todayKey = state.todayKey,
                    currentTimeHhmm = state.currentTimeHhmm,
                    graceMinutes = state.config.margenAlertaMin
                ) == com.takeyourpill.app.data.model.DoseStatus.WARNING
            }
        navState.update {
            it.copy(
                calendarYear = parsed.year,
                calendarMonth = parsed.monthValue,
                selectedDateKey = targetKey,
                highlightDoseId = firstWarning?.id
            )
        }
    }

    fun suggestedZipFileName(): String =
        backupManager?.defaultZipFileName() ?: "takeyourpill_backup.zip"

    fun exportCsvToStream(outputStream: OutputStream) {
        val manager = backupManager ?: return
        viewModelScope.launch {
            runCatching {
                manager.exportAnnualCsvToStream(outputStream, clockProvider.todayDate().year)
            }.onSuccess { result ->
                showToast("Exportado ${result.fileName}", canUndo = false)
            }.onFailure {
                showToast("Error al exportar CSV", canUndo = false)
            }
        }
    }

    fun exportCsvLocally() {
        val manager = backupManager ?: return
        viewModelScope.launch {
            runCatching {
                manager.exportAnnualCsvLocally(clockProvider.todayDate().year)
            }.onSuccess { file ->
                showToast("Exportado ${file.name}", canUndo = false)
            }.onFailure {
                showToast("Error al exportar CSV", canUndo = false)
            }
        }
    }

    fun exportZipToStream(outputStream: OutputStream) {
        val manager = backupManager ?: return
        viewModelScope.launch {
            runCatching {
                manager.exportZipToStream(outputStream)
            }.onSuccess {
                showToast("Copia .ZIP creada localmente", canUndo = false)
            }.onFailure {
                showToast("Error al crear copia .ZIP", canUndo = false)
            }
        }
    }

    fun createLocalZipBackup() {
        val manager = backupManager ?: return
        viewModelScope.launch {
            runCatching {
                manager.createLocalZipBackup()
            }.onSuccess {
                showToast("Copia .ZIP creada localmente", canUndo = false)
            }.onFailure {
                showToast("Error al crear copia .ZIP", canUndo = false)
            }
        }
    }

    fun stageRestorePayload(fileName: String, bytes: ByteArray) {
        navState.update { it.copy(pendingRestore = PendingRestore(fileName, bytes)) }
    }

    fun cancelPendingRestore() {
        navState.update { it.copy(pendingRestore = null) }
    }

    fun confirmPendingRestore() {
        val pending = navState.value.pendingRestore ?: return
        val manager = backupManager ?: return
        navState.update { it.copy(pendingRestore = null) }
        viewModelScope.launch {
            val res = manager.restoreFromStream(
                inputStream = ByteArrayInputStream(pending.bytes),
                fileName = pending.fileName
            )
            res.onSuccess { name ->
                showToast("Copia restaurada desde $name", canUndo = false)
            }.onFailure {
                showToast("No se pudo restaurar la copia", canUndo = false)
            }
        }
    }

    fun handleVoiceLogDoseCommand(medicationQuery: String? = null) {
        viewModelScope.launch {
            when (val outcome = voiceDoseHandler.handleLogDoseCommand(medicationQuery)) {
                is VoiceActionOutcome.Disabled -> {
                    showToast(outcome.message, canUndo = false)
                }
                is VoiceActionOutcome.Registered -> {
                    onDoseLogged?.invoke()
                    navState.update { it.copy(activeTab = AppTab.HOY, voiceDialog = null) }
                    showToast(outcome.message, canUndo = true)
                }
                is VoiceActionOutcome.NeedsDisambiguation -> {
                    navState.update {
                        it.copy(
                            activeTab = AppTab.HOY,
                            voiceDialog = VoiceDialogState.Disambiguation(
                                prompt = outcome.prompt,
                                candidates = outcome.candidates
                            )
                        )
                    }
                }
                is VoiceActionOutcome.NeedsEarlyConfirmation -> {
                    navState.update {
                        it.copy(
                            activeTab = AppTab.HOY,
                            voiceDialog = VoiceDialogState.EarlyConfirmation(
                                prompt = outcome.prompt,
                                dose = outcome.nextFutureDose
                            )
                        )
                    }
                }
                is VoiceActionOutcome.NothingToRegister -> {
                    showToast(outcome.message, canUndo = false)
                }
            }
        }
    }

    fun confirmVoiceSelectedDose(dose: DoseLogEntity) {
        navState.update { it.copy(voiceDialog = null) }
        val effective = DoseStatusEvaluator.effectiveStatus(
            dose = dose,
            todayKey = clockProvider.todayKey(),
            currentTimeHhmm = clockProvider.currentTimeHhmm(),
            graceMinutes = repository.config.value.margenAlertaMin
        )
        if (effective == com.takeyourpill.app.data.model.DoseStatus.WARNING) {
            markDoseLate(dose.id)
        } else {
            confirmDose(dose.id)
        }
    }

    fun dismissVoiceDialog() {
        navState.update { it.copy(voiceDialog = null) }
    }

    fun showToast(message: String, canUndo: Boolean = false) {
        toastJob?.cancel()
        navState.update { it.copy(toast = ToastState(message, canUndo)) }
        toastJob = viewModelScope.launch {
            delay(4_200)
            navState.update { it.copy(toast = null) }
        }
    }

    fun undoLastAction() {
        viewModelScope.launch {
            val undone = repository.undoLastAction()
            if (undone) {
                toastJob?.cancel()
                navState.update { it.copy(toast = null) }
            }
        }
    }

    class Factory(
        private val repository: TakeYourPillRepository,
        private val clockProvider: ClockProvider,
        private val backupManager: BackupManager? = null,
        private val voiceDoseHandler: VoiceDoseHandler = VoiceDoseHandler(repository, clockProvider),
        private val cimaRepository: CimaRepository = CimaApiClient(),
        private val saveImageBytes: ((ByteArray) -> String?)? = null,
        private val onPermissionsUpdated: ((AppConfig) -> Unit)? = null,
        private val onDoseLogged: (() -> Unit)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = repository,
                clockProvider = clockProvider,
                backupManager = backupManager,
                voiceDoseHandler = voiceDoseHandler,
                cimaRepository = cimaRepository,
                saveImageBytes = saveImageBytes,
                onPermissionsUpdated = onPermissionsUpdated,
                onDoseLogged = onDoseLogged
            ) as T
        }
    }
}
