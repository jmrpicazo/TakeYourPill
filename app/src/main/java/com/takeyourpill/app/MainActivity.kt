package com.takeyourpill.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.takeyourpill.app.notifications.DoseNotificationHelper
import com.takeyourpill.app.notifications.ReminderScheduler
import com.takeyourpill.app.ui.MainViewModel
import com.takeyourpill.app.ui.TakeYourPillApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as TakeYourPillApplication
        MainViewModel.Factory(
            repository = app.repository,
            clockProvider = app.clockProvider,
            backupManager = app.backupManager,
            voiceDoseHandler = app.voiceDoseHandler,
            cimaRepository = app.cimaRepository,
            saveImageBytes = { bytes ->
                com.takeyourpill.app.data.local.ImageStorageManager.saveFromBytes(
                    applicationContext,
                    bytes
                )
            },
            onPermissionsUpdated = { cfg ->
                ReminderScheduler.syncWithConfig(applicationContext, cfg)
                app.scheduleAlarmResync()
                com.takeyourpill.app.voice.VoiceShortcutManager.syncDynamicShortcuts(
                    context = applicationContext,
                    enabled = cfg.permisos.appActionsVoz
                )
            },
            onDoseLogged = {
                com.takeyourpill.app.voice.VoiceShortcutManager.reportDoseLoggedShortcutUsed(applicationContext)
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            var systemNotificationsGranted by remember {
                mutableStateOf(DoseNotificationHelper.hasNotificationPermission(this))
            }
            var pendingImageCallback by remember {
                mutableStateOf<((String) -> Unit)?>(null)
            }
            var pendingCameraGrantedCallback by remember {
                mutableStateOf<(() -> Unit)?>(null)
            }
            var pendingTestNotificationAfterGrant by remember {
                mutableStateOf(false)
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        systemNotificationsGranted = DoseNotificationHelper.hasNotificationPermission(this@MainActivity)
                        (application as? TakeYourPillApplication)?.scheduleAlarmResync()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                val actualGranted = granted && DoseNotificationHelper.hasNotificationPermission(this)
                systemNotificationsGranted = actualGranted
                if (actualGranted) {
                    viewModel.setNotificationsEnabled(true)
                    (application as? TakeYourPillApplication)?.scheduleAlarmResync()
                    if (pendingTestNotificationAfterGrant) {
                        pendingTestNotificationAfterGrant = false
                        val sent = DoseNotificationHelper.showTestNotification(this)
                        viewModel.showToast(
                            if (sent) "Notificación de prueba enviada" else "No se pudo mostrar la notificación",
                            canUndo = false
                        )
                    }
                } else {
                    pendingTestNotificationAfterGrant = false
                    viewModel.showToast(
                        "Permiso de notificaciones denegado. Actívalo en Ajustes de Android.",
                        canUndo = false
                    )
                }
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                val onGranted = pendingCameraGrantedCallback
                pendingCameraGrantedCallback = null
                viewModel.setCameraEnabled(granted)
                if (granted) {
                    onGranted?.invoke()
                } else {
                    viewModel.showToast("Permiso de cámara denegado", canUndo = false)
                }
            }

            val photoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri: Uri? ->
                val callback = pendingImageCallback
                pendingImageCallback = null
                if (uri != null && callback != null) {
                    lifecycleScope.launch {
                        val savedPath = withContext(Dispatchers.IO) {
                            com.takeyourpill.app.data.local.ImageStorageManager.saveFromUri(
                                applicationContext,
                                uri
                            )
                        }
                        if (savedPath != null) {
                            callback(savedPath)
                        } else {
                            viewModel.showToast("No se pudo guardar la imagen", canUndo = false)
                        }
                    }
                }
            }

            val csvExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("text/csv")
            ) { uri: Uri? ->
                if (uri != null) {
                    val out = contentResolver.openOutputStream(uri)
                    if (out != null) {
                        viewModel.exportCsvToStream(out)
                    }
                }
            }

            val zipExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/zip")
            ) { uri: Uri? ->
                if (uri != null) {
                    val out = contentResolver.openOutputStream(uri)
                    if (out != null) {
                        viewModel.exportZipToStream(out)
                    }
                }
            }

            val restorePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    lifecycleScope.launch {
                        val payload = withContext(Dispatchers.IO) {
                            val name = resolveDisplayName(uri) ?: "copia_local.zip"
                            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            if (bytes != null) name to bytes else null
                        }
                        if (payload != null) {
                            viewModel.stageRestorePayload(fileName = payload.first, bytes = payload.second)
                        }
                    }
                }
            }

            TakeYourPillApp(
                viewModel = viewModel,
                systemNotificationsGranted = systemNotificationsGranted,
                onLaunchCsvExport = { suggestedName ->
                    csvExportLauncher.launch(suggestedName)
                },
                onLaunchZipExport = { suggestedName ->
                    zipExportLauncher.launch(suggestedName)
                },
                onLaunchRestorePicker = {
                    restorePickerLauncher.launch(
                        arrayOf(
                            "application/zip",
                            "application/json",
                            "text/csv",
                            "text/comma-separated-values",
                            "application/octet-stream"
                        )
                    )
                },
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !DoseNotificationHelper.hasNotificationPermission(this)
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else if (!DoseNotificationHelper.hasNotificationPermission(this)) {
                        openSystemNotificationSettings()
                    }
                },
                onOpenSystemNotificationSettings = {
                    openSystemNotificationSettings()
                },
                onTestNotification = {
                    if (DoseNotificationHelper.hasNotificationPermission(this)) {
                        val sent = DoseNotificationHelper.showTestNotification(this)
                        viewModel.showToast(
                            if (sent) "Notificación de prueba enviada" else "No se pudo mostrar la notificación",
                            canUndo = false
                        )
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pendingTestNotificationAfterGrant = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openSystemNotificationSettings()
                    }
                },
                onRequestCameraPermission = { onGranted ->
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.CAMERA
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        viewModel.setCameraEnabled(true)
                        onGranted?.invoke()
                    } else {
                        pendingCameraGrantedCallback = onGranted
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onPickMedicationPhoto = { onSaved ->
                    pendingImageCallback = onSaved
                    photoPickerLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                onPinVoiceShortcut = {
                    val requested = com.takeyourpill.app.voice.VoiceShortcutManager
                        .requestPinLogDoseShortcut(this)
                    viewModel.showToast(
                        if (requested) "Solicitud de acceso directo enviada al escritorio"
                        else "Tu lanzador no permite fijar accesos directos automáticamente",
                        canUndo = false
                    )
                }
            )
        }
    }

    private fun openSystemNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        }
        runCatching { startActivity(intent) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val isVoiceAction = intent.action == ACTION_VOICE_LOG_DOSE ||
            (intent.action == Intent.ACTION_VIEW &&
                intent.data?.scheme == "takeyourpill" &&
                intent.data?.host == "voice")
        if (isVoiceAction) {
            val query = intent.getStringExtra(EXTRA_MEDICATION_QUERY)
                ?: intent.data?.getQueryParameter("medication")
            viewModel.handleVoiceLogDoseCommand(query)
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    companion object {
        const val ACTION_VOICE_LOG_DOSE = "com.takeyourpill.app.action.VOICE_LOG_DOSE"
        const val EXTRA_MEDICATION_QUERY = "medication_query"
    }
}
