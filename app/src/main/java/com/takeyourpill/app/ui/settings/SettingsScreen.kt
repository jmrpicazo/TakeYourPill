package com.takeyourpill.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.data.model.ThemeMode
import com.takeyourpill.app.domain.ThemeResolver
import com.takeyourpill.app.domain.TimeUtils
import com.takeyourpill.app.ui.components.BadgeStyle
import com.takeyourpill.app.ui.components.SectionLabel
import com.takeyourpill.app.ui.components.SegmentedControl
import com.takeyourpill.app.ui.components.StatusBadge
import com.takeyourpill.app.ui.components.TomaClaraCard
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.components.TomaClaraSwitch
import com.takeyourpill.app.ui.theme.TomaClaraTheme

private enum class TimePickerTarget {
    NIGHT_START,
    DAY_START
}

/**
 * Settings screen per SPEC.md §4.4 & docs/index.html.
 * Strict group ordering:
 * 1. Apariencia y tema
 * 2. Copia de seguridad y sincronización
 * 3. Permisos e integración
 * 4. Configuración JSON (config.json)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    config: AppConfig,
    currentTimeHhmm: String,
    currentYear: Int,
    configJsonText: String,
    pendingRestoreFileName: String?,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSetNightStart: (String) -> Unit,
    onSetDayStart: (String) -> Unit,
    onSelectDefaultView: (DefaultView) -> Unit,
    onExportCsv: () -> Unit,
    onCreateZipBackup: () -> Unit,
    onRequestRestoreFile: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onToggleAppActions: (Boolean) -> Unit,
    onOpenOnboarding: () -> Unit,
    onCopyJson: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    var showJson by remember { mutableStateOf(true) }
    var activePicker by remember { mutableStateOf<TimePickerTarget?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // =====================================================================
        // 1. APARIENCIA Y TEMA
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(text = "Apariencia y tema")
            TomaClaraCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    SegmentedControl(
                        options = listOf(
                            ThemeMode.AUTO to "Automático",
                            ThemeMode.DAY to "Día",
                            ThemeMode.NIGHT to "Noche"
                        ),
                        selectedOption = config.temaModo,
                        onOptionSelected = onSelectThemeMode
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = ThemeResolver.statusSummary(config, currentTimeHhmm),
                        color = colors.teal,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                val autoAlpha = if (config.temaModo == ThemeMode.AUTO) 1f else 0.55f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(autoAlpha)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inicio de modo noche",
                            color = colors.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Activa el tema oscuro",
                            color = colors.muted,
                            fontSize = 11.5.sp
                        )
                    }
                    TimeChipButton(
                        value = config.inicioModoNoche,
                        contentDescriptionText = "Hora inicio de modo noche",
                        onClick = { activePicker = TimePickerTarget.NIGHT_START }
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(autoAlpha)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inicio de modo día",
                            color = colors.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Vuelve al tema claro",
                            color = colors.muted,
                            fontSize = 11.5.sp
                        )
                    }
                    TimeChipButton(
                        value = config.inicioModoDia,
                        contentDescriptionText = "Hora inicio de modo día",
                        onClick = { activePicker = TimePickerTarget.DAY_START }
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Vista predeterminada",
                        color = colors.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    SegmentedControl(
                        options = listOf(
                            DefaultView.SPHERE to "Esfera",
                            DefaultView.TIMELINE to "Línea temporal"
                        ),
                        selectedOption = config.vistaPredeterminada,
                        onOptionSelected = onSelectDefaultView
                    )
                    Text(
                        text = "Nota MVP: el cambio automático por sensor de luz y ubicación se añadirá en una iteración futura.",
                        color = colors.muted,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // =====================================================================
        // 2. COPIA DE SEGURIDAD Y SINCRONIZACIÓN
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(text = "Copia de seguridad y sincronización")
            TomaClaraCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(
                        text = "100% local · Sin cuentas ni nube",
                        style = BadgeStyle.GREEN
                    )

                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.muted)) {
                                append("Última copia: ")
                            }
                            withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.Bold)) {
                                append(config.ultimaCopia ?: "Sin copias todavía")
                            }
                        },
                        fontSize = 11.5.sp
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    SettingsActionButton(
                        text = "Exportar $currentYear.csv",
                        icon = Icons.Outlined.Download,
                        containerColor = colors.tealSoft,
                        contentColor = colors.teal,
                        borderColor = null,
                        onClick = onExportCsv
                    )
                    SettingsActionButton(
                        text = "Crear copia .ZIP",
                        icon = Icons.Outlined.Inventory2,
                        containerColor = colors.card,
                        contentColor = colors.text,
                        borderColor = colors.border,
                        onClick = onCreateZipBackup
                    )
                    SettingsActionButton(
                        text = "Restaurar copia",
                        icon = Icons.Outlined.Upload,
                        containerColor = colors.card,
                        contentColor = colors.text,
                        borderColor = colors.border,
                        onClick = onRequestRestoreFile
                    )

                    AnimatedVisibility(visible = pendingRestoreFileName != null) {
                        if (pendingRestoreFileName != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = colors.tealSoft,
                                border = BorderStroke(1.dp, colors.teal)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "¿Restaurar desde $pendingRestoreFileName?",
                                        color = colors.text,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Esta acción sobrescribirá tus datos locales actuales con la copia seleccionada.",
                                        color = colors.muted,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TomaClaraPillButton(
                                            text = "Confirmar",
                                            onClick = onConfirmRestore,
                                            containerColor = colors.teal,
                                            contentColor = Color.White,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TomaClaraPillButton(
                                            text = "Cancelar",
                                            onClick = onCancelRestore,
                                            containerColor = colors.card,
                                            contentColor = colors.text,
                                            borderColor = colors.border,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sincronización en la nube",
                            color = colors.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "No disponible en MVP (solo almacenamiento local)",
                            color = colors.muted,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    TomaClaraSwitch(
                        checked = false,
                        onCheckedChange = null,
                        contentDescriptionText = "Sincronización en la nube desactivada",
                        enabled = false
                    )
                }
            }
        }

        // =====================================================================
        // 3. PERMISOS E INTEGRACIÓN
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(text = "Permisos e integración")
            TomaClaraCard {
                PermissionSwitchRow(
                    title = "Notificaciones de toma",
                    subtitle = "Avisos puntuales para cada dosis",
                    checked = config.permisos.notificaciones,
                    onCheckedChange = onToggleNotifications
                )
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                PermissionSwitchRow(
                    title = "Ejecución en segundo plano",
                    subtitle = "Mantiene activas las alarmas y alertas",
                    checked = config.permisos.segundoPlano,
                    onCheckedChange = onToggleBackground
                )
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                PermissionSwitchRow(
                    title = "Android App Actions (voz)",
                    subtitle = "“Oye Google, registra la toma”",
                    checked = config.permisos.appActionsVoz,
                    onCheckedChange = onToggleAppActions
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    TomaClaraPillButton(
                        text = "Volver a ver introducción (Onboarding)",
                        onClick = onOpenOnboarding,
                        containerColor = colors.card,
                        contentColor = colors.text,
                        borderColor = colors.border,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // =====================================================================
        // 4. CONFIGURACIÓN JSON (config.json)
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel(text = "Configuración JSON (config.json)")
                Text(
                    text = if (showJson) "Ocultar" else "Mostrar",
                    color = colors.teal,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button) { showJson = !showJson }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            TomaClaraCard {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    if (showJson) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.subtle)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = configJsonText,
                                color = colors.text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TomaClaraPillButton(
                            text = "Copiar JSON",
                            onClick = { onCopyJson(configJsonText) },
                            containerColor = colors.tealSoft,
                            contentColor = colors.teal,
                            cornerRadius = 12.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            leadingIcon = Icons.Outlined.ContentCopy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Pulsa “Mostrar” para inspeccionar el archivo en vivo.",
                            color = colors.muted,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
    }

    // TimePicker dialog for Night/Day thresholds
    val target = activePicker
    if (target != null) {
        val initialHhmm = if (target == TimePickerTarget.NIGHT_START) {
            config.inicioModoNoche
        } else {
            config.inicioModoDia
        }
        val initialMins = TimeUtils.parseHhmmToMinutes(initialHhmm)
        val pickerState = rememberTimePickerState(
            initialHour = initialMins / 60,
            initialMinute = initialMins % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { activePicker = null },
            title = {
                Text(
                    text = if (target == TimePickerTarget.NIGHT_START) {
                        "Inicio de modo noche"
                    } else {
                        "Inicio de modo día"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                TimePicker(state = pickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val formatted = "%02d:%02d".format(pickerState.hour, pickerState.minute)
                        if (target == TimePickerTarget.NIGHT_START) {
                            onSetNightStart(formatted)
                        } else {
                            onSetDayStart(formatted)
                        }
                        activePicker = null
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { activePicker = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun TimeChipButton(
    value: String,
    contentDescriptionText: String,
    onClick: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = colors.subtle,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.Outlined.AccessTime,
                contentDescription = contentDescriptionText,
                tint = colors.muted,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun SettingsActionButton(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                color = contentColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PermissionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = TomaClaraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = colors.muted,
                fontSize = 11.5.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        TomaClaraSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDescriptionText = title
        )
    }
}
