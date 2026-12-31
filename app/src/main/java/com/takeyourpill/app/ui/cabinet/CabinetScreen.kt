package com.takeyourpill.app.ui.cabinet

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.cima.CimaMedicationResult
import com.takeyourpill.app.data.cima.CimaPhotoOption
import com.takeyourpill.app.data.local.ImageStorageManager
import com.takeyourpill.app.data.local.entity.TreatmentWithSchedules
import com.takeyourpill.app.domain.DoseFormatUtils
import com.takeyourpill.app.ui.CimaUiState
import com.takeyourpill.app.ui.components.QuarterHourTimeWheelPicker
import com.takeyourpill.app.ui.components.TomaClaraCard
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.components.TomaClaraSwitch
import com.takeyourpill.app.ui.components.formatTimeHhmm
import com.takeyourpill.app.ui.components.parseQuarterHourTime
import com.takeyourpill.app.ui.theme.TomaClaraTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CabinetScreen(
    treatments: List<TreatmentWithSchedules>,
    showAddForm: Boolean,
    editingTreatmentId: Long?,
    cimaState: CimaUiState = CimaUiState(),
    openManualCimaSearchSignal: Int = 0,
    onToggleAddForm: () -> Unit,
    onStartEditTreatment: (Long) -> Unit,
    onCloseForm: () -> Unit,
    onSearchCima: (String) -> Unit = {},
    onSelectCimaMedication: (CimaMedicationResult) -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onAddTreatment: (
        name: String,
        activeIngredient: String,
        dose: String,
        timesHhmm: List<String>,
        note: String,
        nationalCode: String,
        manufacturer: String,
        pharmaceuticalForm: String,
        imageLocalPath: String,
        selectedCimaPhotoUrl: String?
    ) -> Unit,
    onUpdateTreatment: (
        treatmentId: Long,
        name: String,
        activeIngredient: String,
        dose: String,
        timesHhmm: List<String>,
        note: String,
        nationalCode: String,
        manufacturer: String,
        pharmaceuticalForm: String,
        imageLocalPath: String,
        selectedCimaPhotoUrl: String?
    ) -> Unit,
    onToggleTreatmentActive: (Long) -> Unit,
    onDeleteTreatment: (Long) -> Unit,
    onPickLocalPhoto: (((String) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val scrollState = rememberScrollState()
    val editingItem = remember(treatments, editingTreatmentId) {
        editingTreatmentId?.let { id -> treatments.firstOrNull { it.treatment.id == id } }
    }
    val isEditing = editingItem != null

    var name by remember { mutableStateOf("") }
    var activeIngredient by remember { mutableStateOf("") }
    var manufacturer by remember { mutableStateOf("") }
    var pharmaceuticalForm by remember { mutableStateOf("") }
    var nationalCode by remember { mutableStateOf("") }
    var imageLocalPath by remember { mutableStateOf("") }
    var selectedCimaPhotoUrl by remember { mutableStateOf<String?>(null) }
    var showCimaSearchBox by remember { mutableStateOf(false) }
    var cimaQuery by remember { mutableStateOf("") }
    var doseAmount by remember { mutableStateOf("") }
    var doseUnit by remember { mutableStateOf("mg") }
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableIntStateOf(16) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var selectedTimes by remember { mutableStateOf(listOf("16:00")) }
    var multiTimeMode by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openManualCimaSearchSignal) {
        if (openManualCimaSearchSignal > 0) {
            showCimaSearchBox = true
        }
    }

    LaunchedEffect(showAddForm, editingTreatmentId) {
        if (showAddForm && editingItem != null) {
            val t = editingItem.treatment
            val times = editingItem.sortedTimes.ifEmpty { listOf("08:00") }
            val (h, m) = parseQuarterHourTime(times.first())
            val (parsedAmount, parsedUnit) = DoseFormatUtils.parseDose(t.dose)
            name = t.name
            activeIngredient = t.activeIngredient
            manufacturer = t.manufacturer
            pharmaceuticalForm = t.pharmaceuticalForm
            nationalCode = t.nationalCode
            imageLocalPath = t.imageLocalPath
            selectedCimaPhotoUrl = null
            showCimaSearchBox = false
            cimaQuery = ""
            doseAmount = parsedAmount
            doseUnit = parsedUnit
            selectedHour = h
            selectedMinute = m
            selectedTimes = times
            multiTimeMode = times.size > 1
            note = if (t.note == "Sin indicaciones") "" else t.note
            formError = null
            scrollState.animateScrollTo(0)
        } else if (showAddForm && editingTreatmentId == null) {
            name = ""
            activeIngredient = ""
            manufacturer = ""
            pharmaceuticalForm = ""
            nationalCode = ""
            imageLocalPath = ""
            selectedCimaPhotoUrl = null
            showCimaSearchBox = false
            cimaQuery = ""
            doseAmount = ""
            doseUnit = "mg"
            selectedHour = 16
            selectedMinute = 0
            selectedTimes = listOf("16:00")
            multiTimeMode = false
            note = ""
            formError = null
        }
    }

    LaunchedEffect(cimaState.autofillEventId) {
        val med = cimaState.autofilledMedication
        if (cimaState.autofillEventId > 0L && med != null) {
            if (med.name.isNotBlank()) name = med.name
            if (med.activeIngredient.isNotBlank()) activeIngredient = med.activeIngredient
            if (med.doseAmount.isNotBlank()) {
                doseAmount = med.doseAmount
                doseUnit = med.doseUnit
            }
            if (med.manufacturer.isNotBlank()) manufacturer = med.manufacturer
            if (med.pharmaceuticalForm.isNotBlank()) pharmaceuticalForm = med.pharmaceuticalForm
            if (med.nationalCode.isNotBlank()) nationalCode = med.nationalCode
            imageLocalPath = ""
            selectedCimaPhotoUrl = med.preferredPhotoUrl
            showCimaSearchBox = false
            formError = null
        }
    }

    val medallionPalette = listOf(
        colors.medallionBlueBg to colors.medallionBlueFg,
        colors.medallionPeachBg to colors.medallionPeachFg,
        colors.medallionSageBg to colors.medallionSageFg,
        colors.medallionLavenderBg to colors.medallionLavenderFg
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 4.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TomaClaraPillButton(
            text = if (showAddForm && !isEditing) "Cerrar formulario" else "+ Añadir medicamento",
            onClick = {
                formError = null
                onToggleAddForm()
            },
            containerColor = colors.teal,
            contentColor = Color.White,
            cornerRadius = 16.dp,
            minHeight = 52.dp,
            fontSize = 16.sp,
            elevation = 3.dp,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedVisibility(
            visible = showAddForm,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            TomaClaraCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isEditing) "Editar medicamento" else "Nuevo medicamento",
                        color = colors.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // CIMA AEMPS quick lookup bar (Scan box barcode / Search CIMA by name or CN)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onOpenBarcodeScanner,
                            shape = RoundedCornerShape(14.dp),
                            color = colors.tealSoft,
                            border = BorderStroke(1.dp, colors.teal.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = null,
                                    tint = colors.teal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Escanear caja",
                                    color = colors.teal,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = { showCimaSearchBox = !showCimaSearchBox },
                            shape = RoundedCornerShape(14.dp),
                            color = if (showCimaSearchBox) colors.tealSoft else colors.subtle,
                            border = BorderStroke(
                                1.dp,
                                if (showCimaSearchBox) colors.teal.copy(alpha = 0.45f) else colors.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = if (showCimaSearchBox) colors.teal else colors.text,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Buscar en CIMA",
                                    color = if (showCimaSearchBox) colors.teal else colors.text,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Inline CIMA search box + official AEMPS catalog results
                    AnimatedVisibility(
                        visible = showCimaSearchBox || cimaState.isLoading || cimaState.results.isNotEmpty() || cimaState.error != null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.subtle.copy(alpha = 0.65f))
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Catálogo oficial CIMA (AEMPS)",
                                color = colors.muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                FormInputField(
                                    label = "Nombre o Código Nacional",
                                    value = cimaQuery,
                                    placeholder = "Ej. Ibuprofeno o 672723",
                                    onValueChange = { cimaQuery = it },
                                    modifier = Modifier.weight(1f)
                                )
                                TomaClaraPillButton(
                                    text = "Buscar",
                                    onClick = { onSearchCima(cimaQuery) },
                                    containerColor = colors.teal,
                                    contentColor = Color.White,
                                    cornerRadius = 12.dp,
                                    minHeight = 46.dp,
                                    fontSize = 14.sp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }

                            if (cimaState.isLoading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.teal
                                    )
                                    Text(
                                        text = "Consultando CIMA (AEMPS)...",
                                        color = colors.muted,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            if (cimaState.error != null) {
                                Text(
                                    text = cimaState.error,
                                    color = colors.warn,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (cimaState.results.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    cimaState.results.take(6).forEach { result ->
                                        Surface(
                                            onClick = { onSelectCimaMedication(result) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = colors.card,
                                            border = BorderStroke(1.dp, colors.border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = result.name,
                                                    color = colors.text,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val subParts = buildList {
                                                    if (result.manufacturer.isNotBlank()) add(result.manufacturer)
                                                    val dose = DoseFormatUtils.formatDose(result.doseAmount, result.doseUnit)
                                                    if (dose.isNotBlank()) add(dose)
                                                    if (result.photos.isNotEmpty()) {
                                                        val label = if (result.photos.size == 1) "1 foto" else "${result.photos.size} fotos"
                                                        add(label)
                                                    }
                                                }
                                                if (subParts.isNotEmpty()) {
                                                    Text(
                                                        text = subParts.joinToString(" · "),
                                                        color = colors.muted,
                                                        fontSize = 12.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (nationalCode.isNotBlank()) {
                        Text(
                            text = "Código Nacional (CN): $nationalCode",
                            color = colors.teal,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    FormInputField(
                        label = "Nombre *",
                        value = name,
                        placeholder = "Ej. Omeprazol",
                        onValueChange = {
                            name = it
                            formError = null
                        }
                    )

                    FormInputField(
                        label = "Principio activo",
                        value = activeIngredient,
                        placeholder = "Ej. Omeprazol / Colecalciferol",
                        onValueChange = { activeIngredient = it }
                    )

                    // Structured Dose: numeric amount + unit selector dropdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        FormInputField(
                            label = "Cantidad *",
                            value = doseAmount,
                            placeholder = "Ej. 20",
                            keyboardType = KeyboardType.Decimal,
                            onValueChange = { raw ->
                                doseAmount = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                formError = null
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Column(modifier = Modifier.weight(1.15f)) {
                            Text(
                                text = "Unidad *",
                                color = colors.muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Box {
                                Surface(
                                    onClick = { unitMenuExpanded = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.subtle,
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .semantics {
                                            contentDescription = "Unidad de dosis: $doseUnit"
                                            role = Role.DropdownList
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = doseUnit,
                                            color = colors.text,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = colors.muted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = unitMenuExpanded,
                                    onDismissRequest = { unitMenuExpanded = false }
                                ) {
                                    DoseFormatUtils.DOSE_UNITS.forEach { unitOption ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = unitOption,
                                                    fontSize = 15.sp,
                                                    fontWeight = if (unitOption == doseUnit) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                doseUnit = unitOption
                                                unitMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Optional laboratory + pharmaceutical form metadata (auto-filled by CIMA)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FormInputField(
                            label = "Laboratorio",
                            value = manufacturer,
                            placeholder = "Ej. Cinfa",
                            onValueChange = { manufacturer = it },
                            modifier = Modifier.weight(1f)
                        )
                        FormInputField(
                            label = "Formato",
                            value = pharmaceuticalForm,
                            placeholder = "Ej. Comprimidos",
                            onValueChange = { pharmaceuticalForm = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Multi-schedule (N tomas al día) + Wheel Time Picker
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuarterHourTimeWheelPicker(
                            selectedHour = selectedHour,
                            selectedMinute = selectedMinute,
                            onTimeChange = { hour, minute ->
                                selectedHour = hour
                                selectedMinute = minute
                                val formatted = formatTimeHhmm(hour, minute)
                                // In single-time mode, spinning the wheel updates the active dose time directly
                                if (!multiTimeMode && selectedTimes.size <= 1) {
                                    selectedTimes = listOf(formatted)
                                }
                                formError = null
                            }
                        )

                        // Quick multi-dose actions: + Añadir hora, Cada 12 h, Cada 8 h
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    val candidate = formatTimeHhmm(selectedHour, selectedMinute)
                                    multiTimeMode = true
                                    selectedTimes = DoseFormatUtils.normalizeTimesList(selectedTimes + candidate)
                                    formError = null
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = colors.tealSoft,
                                border = BorderStroke(1.dp, colors.teal.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        tint = colors.teal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Añadir hora",
                                        color = colors.teal,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            PresetIntervalChip(
                                label = "Cada 12 h",
                                onClick = {
                                    multiTimeMode = true
                                    selectedTimes = DoseFormatUtils.generateIntervalTimes(
                                        startHour = selectedHour,
                                        startMinute = selectedMinute,
                                        intervalHours = 12
                                    )
                                    formError = null
                                }
                            )

                            PresetIntervalChip(
                                label = "Cada 8 h",
                                onClick = {
                                    multiTimeMode = true
                                    selectedTimes = DoseFormatUtils.generateIntervalTimes(
                                        startHour = selectedHour,
                                        startMinute = selectedMinute,
                                        intervalHours = 8
                                    )
                                    formError = null
                                }
                            )
                        }

                        // Scheduled daily times chips
                        if (selectedTimes.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (selectedTimes.size == 1) {
                                        "1 toma al día"
                                    } else {
                                        "${selectedTimes.size} tomas al día"
                                    },
                                    color = colors.muted,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    selectedTimes.forEach { hhmm ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = colors.card,
                                            border = BorderStroke(1.dp, colors.teal.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    start = 12.dp,
                                                    end = if (selectedTimes.size > 1) 6.dp else 12.dp,
                                                    top = 6.dp,
                                                    bottom = 6.dp
                                                ),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = hhmm,
                                                    color = colors.teal,
                                                    style = TextStyle(
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFeatureSettings = "tnum"
                                                    )
                                                )
                                                if (selectedTimes.size > 1) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Close,
                                                        contentDescription = "Quitar hora $hhmm",
                                                        tint = colors.muted,
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .clickable {
                                                                val next = selectedTimes.filterNot { it == hhmm }
                                                                selectedTimes = next
                                                                if (next.size <= 1) multiTimeMode = false
                                                            }
                                                            .padding(1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Medication photo picker (CIMA thumbnails Caja/Pastilla + gallery + Sin foto)
                    MedicationPhotoSelectorSection(
                        cimaPhotos = cimaState.autofilledMedication?.photos.orEmpty(),
                        cimaThumbnails = cimaState.photoThumbnails,
                        loadingPhotoUrls = cimaState.loadingPhotoUrls,
                        selectedCimaPhotoUrl = selectedCimaPhotoUrl,
                        imageLocalPath = imageLocalPath,
                        onSelectCimaPhoto = { url ->
                            selectedCimaPhotoUrl = url
                            imageLocalPath = ""
                        },
                        onPickLocalPhoto = {
                            onPickLocalPhoto?.invoke { savedPath ->
                                imageLocalPath = savedPath
                                selectedCimaPhotoUrl = null
                            }
                        },
                        onClearPhoto = {
                            imageLocalPath = ""
                            selectedCimaPhotoUrl = null
                        }
                    )

                    FormInputField(
                        label = "Indicación",
                        value = note,
                        placeholder = "Ej. En ayunas",
                        onValueChange = { note = it }
                    )

                    if (formError != null) {
                        Text(
                            text = formError.orEmpty(),
                            color = colors.warn,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TomaClaraPillButton(
                            text = "Cancelar",
                            onClick = {
                                formError = null
                                onCloseForm()
                            },
                            containerColor = colors.card,
                            contentColor = colors.text,
                            borderColor = colors.border,
                            minHeight = 48.dp,
                            fontSize = 15.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        TomaClaraPillButton(
                            text = if (isEditing) "Guardar cambios" else "Guardar",
                            onClick = {
                                val cleanName = name.trim()
                                val cleanIngredient = activeIngredient.trim()
                                val formattedDose = DoseFormatUtils.formatDose(doseAmount, doseUnit)
                                val finalTimes = DoseFormatUtils.normalizeTimesList(
                                    selectedTimes.ifEmpty { listOf(formatTimeHhmm(selectedHour, selectedMinute)) }
                                )
                                if (cleanName.isEmpty() || formattedDose.isEmpty()) {
                                    formError = "Completa nombre y cantidad de dosis."
                                } else {
                                    val targetEdit = editingItem
                                    if (targetEdit != null) {
                                        onUpdateTreatment(
                                            targetEdit.treatment.id,
                                            cleanName,
                                            cleanIngredient,
                                            formattedDose,
                                            finalTimes,
                                            note.trim(),
                                            nationalCode.trim(),
                                            manufacturer.trim(),
                                            pharmaceuticalForm.trim(),
                                            imageLocalPath.trim(),
                                            selectedCimaPhotoUrl
                                        )
                                    } else {
                                        onAddTreatment(
                                            cleanName,
                                            cleanIngredient,
                                            formattedDose,
                                            finalTimes,
                                            note.trim(),
                                            nationalCode.trim(),
                                            manufacturer.trim(),
                                            pharmaceuticalForm.trim(),
                                            imageLocalPath.trim(),
                                            selectedCimaPhotoUrl
                                        )
                                    }
                                    name = ""
                                    activeIngredient = ""
                                    manufacturer = ""
                                    pharmaceuticalForm = ""
                                    nationalCode = ""
                                    imageLocalPath = ""
                                    selectedCimaPhotoUrl = null
                                    showCimaSearchBox = false
                                    cimaQuery = ""
                                    doseAmount = ""
                                    doseUnit = "mg"
                                    selectedHour = 16
                                    selectedMinute = 0
                                    selectedTimes = listOf("16:00")
                                    multiTimeMode = false
                                    note = ""
                                    formError = null
                                }
                            },
                            containerColor = colors.teal,
                            contentColor = Color.White,
                            minHeight = 48.dp,
                            fontSize = 15.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (treatments.isEmpty()) {
            TomaClaraCard {
                Text(
                    text = "No hay medicamentos en el botiquín.",
                    color = colors.muted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                )
            }
        } else {
            treatments.forEachIndexed { index, item ->
                val t = item.treatment
                val (medBg, medFg) = medallionPalette[index % medallionPalette.size]
                val cardBitmap = remember(t.imageLocalPath) {
                    ImageStorageManager.loadBitmap(t.imageLocalPath)
                }

                TomaClaraCard(
                    modifier = Modifier.alpha(if (t.active) 1f else 0.62f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (cardBitmap != null) {
                            Image(
                                bitmap = cardBitmap.asImageBitmap(),
                                contentDescription = "Foto de ${t.name}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(medBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Medication,
                                    contentDescription = null,
                                    tint = medFg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t.name,
                                color = colors.text,
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (t.activeIngredient.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Principio activo: ${t.activeIngredient}",
                                    color = colors.teal,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (t.manufacturer.isNotBlank()) {
                                Text(
                                    text = t.manufacturer,
                                    color = colors.muted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${t.dose} · ${item.formattedTimes} · ${t.note}",
                                color = colors.muted,
                                style = TextStyle(
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TomaClaraSwitch(
                                checked = t.active,
                                onCheckedChange = { onToggleTreatmentActive(t.id) },
                                contentDescriptionText = "Activar ${t.name}"
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = { onStartEditTreatment(t.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Editar ${t.name}",
                                        tint = colors.teal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteTreatment(t.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Eliminar ${t.name}",
                                        tint = colors.muted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetIntervalChip(
    label: String,
    onClick: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = colors.subtle,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Text(
            text = label,
            color = colors.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun MedicationPhotoSelectorSection(
    cimaPhotos: List<CimaPhotoOption>,
    cimaThumbnails: Map<String, ByteArray>,
    loadingPhotoUrls: Set<String>,
    selectedCimaPhotoUrl: String?,
    imageLocalPath: String,
    onSelectCimaPhoto: (String) -> Unit,
    onPickLocalPhoto: () -> Unit,
    onClearPhoto: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    val localBitmap = remember(imageLocalPath) {
        ImageStorageManager.loadBitmap(imageLocalPath)
    }
    val hasNoPhotoSelected = imageLocalPath.isBlank() && selectedCimaPhotoUrl.isNullOrBlank()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Imagen del medicamento",
            color = colors.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (cimaPhotos.isNotEmpty()) {
            Text(
                text = "Elige la foto que mejor reconozcas (caja o pastilla). Se guardará en tu teléfono.",
                color = colors.muted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            // 1. Official CIMA thumbnails (Caja first, then Pastilla, etc.)
            cimaPhotos.forEach { photo ->
                val isSelected = imageLocalPath.isBlank() && selectedCimaPhotoUrl == photo.url
                val thumbBytes = cimaThumbnails[photo.url]
                val thumbBitmap = remember(photo.url, thumbBytes) {
                    thumbBytes?.let { bytes ->
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                    }
                }
                val isLoading = photo.url in loadingPhotoUrls && thumbBitmap == null

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectCimaPhoto(photo.url) }
                        .semantics {
                            contentDescription = "Foto CIMA ${photo.label}"
                            role = Role.RadioButton
                            selected = isSelected
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.subtle)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) colors.teal else colors.border,
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            thumbBitmap != null -> {
                                Image(
                                    bitmap = thumbBitmap.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            isLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.teal
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Outlined.Medication,
                                    contentDescription = null,
                                    tint = colors.muted,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(colors.teal),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = photo.label,
                        color = if (isSelected) colors.teal else colors.muted,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 2. Existing custom local gallery photo (when selected)
            if (localBitmap != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.width(72.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.5.dp, colors.teal, RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            bitmap = localBitmap.asImageBitmap(),
                            contentDescription = "Imagen propia seleccionada",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(colors.teal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = "Propia",
                        color = colors.teal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // 3. Upload own photo from gallery (+ Foto propia)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onPickLocalPhoto)
                    .semantics {
                        contentDescription = "Subir foto propia"
                        role = Role.Button
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.subtle)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        tint = colors.teal,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Foto propia",
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }

            // 4. Sin foto option
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onClearPhoto)
                    .semantics {
                        contentDescription = "Sin foto"
                        role = Role.RadioButton
                        selected = hasNoPhotoSelected
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (hasNoPhotoSelected) colors.tealSoft else colors.subtle)
                        .border(
                            width = if (hasNoPhotoSelected) 2.dp else 1.dp,
                            color = if (hasNoPhotoSelected) colors.teal else colors.border,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HideImage,
                        contentDescription = null,
                        tint = if (hasNoPhotoSelected) colors.teal else colors.muted,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "Sin foto",
                    color = if (hasNoPhotoSelected) colors.teal else colors.muted,
                    fontSize = 12.sp,
                    fontWeight = if (hasNoPhotoSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun FormInputField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val colors = TomaClaraTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            color = colors.muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.subtle)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = colors.muted.copy(alpha = 0.72f),
                    fontSize = 15.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(
                    color = colors.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(colors.teal),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
            )
        }
    }
}
