package com.takeyourpill.app.ui.cabinet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.local.entity.TreatmentWithSchedules
import com.takeyourpill.app.ui.components.QuarterHourTimeWheelPicker
import com.takeyourpill.app.ui.components.TomaClaraCard
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.components.TomaClaraSwitch
import com.takeyourpill.app.ui.components.formatTimeHhmm
import com.takeyourpill.app.ui.components.parseQuarterHourTime
import com.takeyourpill.app.ui.theme.TomaClaraTheme

@Composable
fun CabinetScreen(
    treatments: List<TreatmentWithSchedules>,
    showAddForm: Boolean,
    editingTreatmentId: Long?,
    onToggleAddForm: () -> Unit,
    onStartEditTreatment: (Long) -> Unit,
    onCloseForm: () -> Unit,
    onAddTreatment: (name: String, activeIngredient: String, dose: String, timeHhmm: String, note: String) -> Unit,
    onUpdateTreatment: (treatmentId: Long, name: String, activeIngredient: String, dose: String, timeHhmm: String, note: String) -> Unit,
    onToggleTreatmentActive: (Long) -> Unit,
    onDeleteTreatment: (Long) -> Unit,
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
    var dose by remember { mutableStateOf("") }
    var selectedHour by remember { mutableIntStateOf(16) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showAddForm, editingTreatmentId) {
        if (showAddForm && editingItem != null) {
            val t = editingItem.treatment
            val (h, m) = parseQuarterHourTime(editingItem.primaryTime)
            name = t.name
            activeIngredient = t.activeIngredient
            dose = t.dose
            selectedHour = h
            selectedMinute = m
            note = if (t.note == "Sin indicaciones") "" else t.note
            formError = null
            scrollState.animateScrollTo(0)
        } else if (showAddForm && editingTreatmentId == null) {
            name = ""
            activeIngredient = ""
            dose = ""
            selectedHour = 16
            selectedMinute = 0
            note = ""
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

                    FormInputField(
                        label = "Dosis *",
                        value = dose,
                        placeholder = "Ej. 20 mg",
                        onValueChange = {
                            dose = it
                            formError = null
                        }
                    )

                    QuarterHourTimeWheelPicker(
                        selectedHour = selectedHour,
                        selectedMinute = selectedMinute,
                        onTimeChange = { hour, minute ->
                            selectedHour = hour
                            selectedMinute = minute
                            formError = null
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
                                val cleanDose = dose.trim()
                                val formattedTime = formatTimeHhmm(selectedHour, selectedMinute)
                                if (cleanName.isEmpty() || cleanDose.isEmpty()) {
                                    formError = "Completa nombre y dosis."
                                } else {
                                    val targetEdit = editingItem
                                    if (targetEdit != null) {
                                        onUpdateTreatment(
                                            targetEdit.treatment.id,
                                            cleanName,
                                            cleanIngredient,
                                            cleanDose,
                                            formattedTime,
                                            note.trim()
                                        )
                                    } else {
                                        onAddTreatment(
                                            cleanName,
                                            cleanIngredient,
                                            cleanDose,
                                            formattedTime,
                                            note.trim()
                                        )
                                    }
                                    name = ""
                                    activeIngredient = ""
                                    dose = ""
                                    selectedHour = 16
                                    selectedMinute = 0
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
                        // Circular pastel medication medallion (Propuesta v2)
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
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${t.dose} · ${item.primaryTime} · ${t.note}",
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
private fun FormInputField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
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
