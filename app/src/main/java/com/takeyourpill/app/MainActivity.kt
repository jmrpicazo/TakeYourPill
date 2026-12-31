package com.takeyourpill.app

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import com.takeyourpill.app.ui.MainViewModel
import com.takeyourpill.app.ui.TakeYourPillApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TakeYourPillApplication
        setContent {
            val vm: MainViewModel = viewModel(
                factory = MainViewModel.Factory(
                    repository = app.repository,
                    clockProvider = app.clockProvider,
                    backupManager = app.backupManager
                )
            )

            val csvExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("text/csv")
            ) { uri: Uri? ->
                if (uri != null) {
                    val out = contentResolver.openOutputStream(uri)
                    if (out != null) {
                        vm.exportCsvToStream(out)
                    }
                }
            }

            val zipExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/zip")
            ) { uri: Uri? ->
                if (uri != null) {
                    val out = contentResolver.openOutputStream(uri)
                    if (out != null) {
                        vm.exportZipToStream(out)
                    }
                }
            }

            val restorePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    val name = resolveDisplayName(uri) ?: "copia_local.zip"
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null) {
                        vm.stageRestorePayload(fileName = name, bytes = bytes)
                    }
                }
            }

            TakeYourPillApp(
                viewModel = vm,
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
                }
            )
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
}
