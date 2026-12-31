package com.takeyourpill.app.ui.cabinet

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.takeyourpill.app.data.cima.SpanishBarcodeParser
import com.takeyourpill.app.data.cima.SpanishBarcodeResult
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.theme.TomaClaraTheme
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen CameraX + on-device ML Kit barcode scanner supporting Spanish pharmaceutical
 * EAN-13 (`847000...`) and GS1 DataMatrix 2D (FMD NTIN / AI 712) packaging codes.
 */
@SuppressLint("UnsafeOptInUsageError")
@Composable
fun BarcodeScannerOverlay(
    onBarcodeScanned: (SpanishBarcodeResult) -> Unit,
    onDismiss: () -> Unit,
    onFallbackManualSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = TomaClaraTheme.colors

    BackHandler(onBack = onDismiss)

    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var statusHint by remember {
        mutableStateOf("Apunta al código de barras (847000) o DataMatrix 2D de la caja")
    }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val handledOnce = remember { AtomicBoolean(false) }
    val isDisposed = remember { AtomicBoolean(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_DATA_MATRIX)
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(Unit) {
        onDispose {
            isDisposed.set(true)
            runCatching { cameraRef?.cameraControl?.enableTorch(false) }
            runCatching { cameraProviderRef?.unbindAll() }
            cameraRef = null
            cameraProviderRef = null
            runCatching { barcodeScanner.close() }
            runCatching { analysisExecutor.shutdown() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A1114))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                val previewView = PreviewView(viewContext).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(viewContext)
                cameraProviderFuture.addListener(
                    {
                        if (isDisposed.get()) return@addListener
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            if (isDisposed.get()) return@addListener
                            cameraProviderRef = cameraProvider
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                if (handledOnce.get() || isDisposed.get()) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                val mediaImage = imageProxy.image
                                if (mediaImage == null) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                val inputImage = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                barcodeScanner.process(inputImage)
                                    .addOnSuccessListener { barcodes ->
                                        if (handledOnce.get() || isDisposed.get()) return@addOnSuccessListener
                                        var sawAny = false
                                        for (barcode in barcodes) {
                                            val raw = barcode.rawValue?.trim().orEmpty()
                                            if (raw.isEmpty()) continue
                                            sawAny = true
                                            val parsed = SpanishBarcodeParser.parseScannedBarcode(raw)
                                            if (parsed != null && handledOnce.compareAndSet(false, true)) {
                                                ContextCompat.getMainExecutor(viewContext).execute {
                                                    if (!isDisposed.get()) {
                                                        onBarcodeScanned(parsed)
                                                    }
                                                }
                                                return@addOnSuccessListener
                                            }
                                        }
                                        if (sawAny && !isDisposed.get()) {
                                            ContextCompat.getMainExecutor(viewContext).execute {
                                                if (!isDisposed.get()) {
                                                    statusHint = "Código detectado, pero no corresponde a un envase español (847000 o DataMatrix)."
                                                }
                                            }
                                        }
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            }

                            cameraProvider.unbindAll()
                            cameraRef = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        }.onFailure {
                            if (!isDisposed.get()) {
                                cameraError = "No se pudo iniciar la cámara en este dispositivo."
                            }
                        }
                    },
                    ContextCompat.getMainExecutor(viewContext)
                )
                previewView
            }
        )

        // Subtle dark scrim top & bottom for legible senior-friendly controls
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Title + Torch + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC0D181C),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = Color(0xFF4AD0E8),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Escanear envase",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = if (torchEnabled) colors.teal else Color(0xCC0D181C),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                runCatching { cameraRef?.cameraControl?.enableTorch(next) }
                            }
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                contentDescription = if (torchEnabled) "Apagar linterna" else "Encender linterna",
                                tint = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC0D181C),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cerrar escáner",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Center viewfinder framing box
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(210.dp)
                    .border(
                        width = 2.5.dp,
                        color = Color(0xFF4AD0E8),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (cameraError != null) {
                    Text(
                        text = cameraError.orEmpty(),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // Bottom guidance card + manual fallback button
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xE00D181C),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = statusHint,
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    TomaClaraPillButton(
                        text = "Buscar por nombre o CN",
                        onClick = onFallbackManualSearch,
                        containerColor = colors.teal,
                        contentColor = Color.White,
                        minHeight = 46.dp,
                        fontSize = 14.5.sp,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
