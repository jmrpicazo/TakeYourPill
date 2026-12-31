package com.takeyourpill.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.takeyourpill.app.ui.cabinet.CabinetScreen
import com.takeyourpill.app.ui.components.AppBottomNavBar
import com.takeyourpill.app.ui.components.AppTopHeader
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.components.TomaClaraToastBanner
import com.takeyourpill.app.ui.history.HistoryScreen
import com.takeyourpill.app.ui.onboarding.OnboardingOverlay
import com.takeyourpill.app.ui.settings.SettingsScreen
import com.takeyourpill.app.ui.theme.TomaClaraTheme
import com.takeyourpill.app.ui.today.TodayScreen

@Composable
fun TakeYourPillApp(
    viewModel: MainViewModel,
    onLaunchCsvExport: ((suggestedFileName: String) -> Unit)? = null,
    onLaunchZipExport: ((suggestedFileName: String) -> Unit)? = null,
    onLaunchRestorePicker: (() -> Unit)? = null,
    onRequestNotificationPermission: (() -> Unit)? = null,
    onPinVoiceShortcut: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    TomaClaraTheme(
        darkTheme = state.isDarkTheme,
        textScaleMode = state.config.escalaTexto
    ) {
        val colors = TomaClaraTheme.colors
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(colors.bg, colors.bgBottom)
                    )
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AppTopHeader(
                    activeTab = state.activeTab,
                    todayHeaderTitle = state.todayHeaderTitle,
                    hoyView = state.hoyView,
                    isDarkTheme = state.isDarkTheme,
                    onSelectHoyView = viewModel::selectHoyView,
                    onToggleQuickTheme = viewModel::toggleQuickTheme,
                    onOpenSettings = viewModel::openSettings,
                    onNavigateBack = viewModel::navigateBackFromSettings
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(horizontal = 18.dp)
                ) {
                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOY -> TodayScreen(
                                hoyView = state.hoyView,
                                todayDoses = state.todayDoses,
                                treatments = state.treatments,
                                todayKey = state.todayKey,
                                currentTimeHhmm = state.currentTimeHhmm,
                                graceMinutes = state.config.margenAlertaMin,
                                onConfirmDose = viewModel::confirmDose,
                                onMarkLate = viewModel::markDoseLate,
                                onIgnoreWarning = viewModel::ignoreWarning,
                                onPostponeDose = viewModel::postponeDose,
                                onOmitDose = viewModel::omitDose,
                                onReviewTodayWarnings = viewModel::goToTodayHistory
                            )
                            AppTab.BOTIQUIN -> CabinetScreen(
                                treatments = state.treatments,
                                showAddForm = state.showAddMedForm,
                                onToggleAddForm = viewModel::toggleAddMedForm,
                                onAddTreatment = viewModel::addTreatment,
                                onToggleTreatmentActive = viewModel::toggleTreatmentActive,
                                onDeleteTreatment = viewModel::deleteTreatment
                            )
                            AppTab.HISTORIAL -> HistoryScreen(
                                allDoseLogs = state.allDoseLogs,
                                totalWarnings = state.totalWarnings,
                                todayKey = state.todayKey,
                                currentTimeHhmm = state.currentTimeHhmm,
                                graceMinutes = state.config.margenAlertaMin,
                                selectedDateKey = state.selectedDateKey,
                                calendarYear = state.calendarYear,
                                calendarMonth = state.calendarMonth,
                                highlightDoseId = state.highlightDoseId,
                                onReviewNextWarning = viewModel::reviewNextWarning,
                                onPrevMonth = viewModel::calendarPrevMonth,
                                onNextMonth = viewModel::calendarNextMonth,
                                onGoToday = viewModel::calendarGoToday,
                                onSelectDate = viewModel::selectHistoryDate,
                                onConfirmDose = viewModel::confirmDose,
                                onMarkLate = viewModel::markDoseLate,
                                onIgnoreWarning = viewModel::ignoreWarning
                            )
                            AppTab.AJUSTES -> SettingsScreen(
                                config = state.config,
                                currentTimeHhmm = state.currentTimeHhmm,
                                currentYear = state.currentYear,
                                configJsonText = state.configJsonText,
                                pendingRestoreFileName = state.pendingRestoreFileName,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onSetNightStart = viewModel::setNightStart,
                                onSetDayStart = viewModel::setDayStart,
                                onSelectDefaultView = viewModel::setDefaultView,
                                onSelectTextScale = viewModel::setTextScale,
                                onExportCsv = {
                                    if (onLaunchCsvExport != null) {
                                        onLaunchCsvExport("${state.currentYear}.csv")
                                    } else {
                                        viewModel.exportCsvLocally()
                                    }
                                },
                                onCreateZipBackup = {
                                    if (onLaunchZipExport != null) {
                                        onLaunchZipExport(viewModel.suggestedZipFileName())
                                    } else {
                                        viewModel.createLocalZipBackup()
                                    }
                                },
                                onRequestRestoreFile = {
                                    onLaunchRestorePicker?.invoke()
                                },
                                onConfirmRestore = viewModel::confirmPendingRestore,
                                onCancelRestore = viewModel::cancelPendingRestore,
                                onToggleNotifications = { enabled ->
                                    if (enabled) onRequestNotificationPermission?.invoke()
                                    viewModel.setNotificationsEnabled(enabled)
                                },
                                onToggleBackground = viewModel::setBackgroundEnabled,
                                onToggleAppActions = viewModel::setAppActionsEnabled,
                                onTestVoiceCommand = { viewModel.handleVoiceLogDoseCommand() },
                                onPinVoiceShortcut = {
                                    if (onPinVoiceShortcut != null) {
                                        onPinVoiceShortcut()
                                    } else {
                                        viewModel.showToast("Acceso directo «Registrar toma» listo", canUndo = false)
                                    }
                                },
                                onOpenOnboarding = viewModel::openOnboarding,
                                onCopyJson = { jsonText ->
                                    clipboard.setText(AnnotatedString(jsonText))
                                    viewModel.showToast("config.json copiado al portapapeles", canUndo = false)
                                }
                            )
                        }
                    }
                }

                AppBottomNavBar(
                    activeTab = state.activeTab,
                    totalWarnings = state.totalWarnings,
                    onSelectTab = viewModel::selectTab
                )
            }

            TomaClaraToastBanner(
                toast = state.toast,
                onUndo = viewModel::undoLastAction,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 78.dp)
            )

            if (state.onboardingOpen) {
                OnboardingOverlay(
                    step = state.onboardingStep,
                    permissions = state.config.permisos,
                    dataChoice = state.onboardingChoice,
                    onToggleNotifications = { enabled ->
                        if (enabled) onRequestNotificationPermission?.invoke()
                        viewModel.setNotificationsEnabled(enabled)
                    },
                    onToggleBackground = viewModel::setBackgroundEnabled,
                    onSelectDataChoice = viewModel::setOnboardingChoice,
                    onPrev = viewModel::onboardingPrev,
                    onNext = viewModel::onboardingNext,
                    onSkip = viewModel::skipOnboarding,
                    onFinish = viewModel::finishOnboarding
                )
            }

            // Voice App Actions disambiguation or early confirmation dialog (SPEC.md §5)
            when (val dialog = state.voiceDialog) {
                is VoiceDialogState.Disambiguation -> {
                    AlertDialog(
                        onDismissRequest = viewModel::dismissVoiceDialog,
                        containerColor = colors.card,
                        title = {
                            Text(
                                text = "Registrar toma por voz",
                                color = colors.text,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 320.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = dialog.prompt,
                                    color = colors.muted,
                                    fontSize = 13.sp
                                )
                                dialog.candidates.forEach { candidate ->
                                    Surface(
                                        onClick = { viewModel.confirmVoiceSelectedDose(candidate) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.subtle,
                                        border = BorderStroke(1.dp, colors.border)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "${candidate.treatmentName} · ${candidate.scheduledTime}",
                                                color = colors.text,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = candidate.dose,
                                                color = colors.muted,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissVoiceDialog) {
                                Text("Cancelar", color = colors.muted)
                            }
                        }
                    )
                }

                is VoiceDialogState.EarlyConfirmation -> {
                    AlertDialog(
                        onDismissRequest = viewModel::dismissVoiceDialog,
                        containerColor = colors.card,
                        title = {
                            Text(
                                text = "¿Adelantar toma?",
                                color = colors.text,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Text(
                                text = dialog.prompt,
                                color = colors.muted,
                                fontSize = 13.sp
                            )
                        },
                        confirmButton = {
                            TomaClaraPillButton(
                                text = "Confirmar toma",
                                onClick = { viewModel.confirmVoiceSelectedDose(dialog.dose) },
                                containerColor = colors.teal,
                                contentColor = Color.White,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            )
                        },
                        dismissButton = {
                            TextButton(onClick = viewModel::dismissVoiceDialog) {
                                Text("Cancelar", color = colors.muted)
                            }
                        }
                    )
                }

                null -> Unit
            }
        }
    }
}
