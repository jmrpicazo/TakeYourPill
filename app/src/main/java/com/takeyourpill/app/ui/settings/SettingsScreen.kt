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
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PushPin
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.model.AppConfig
import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.data.model.TextScaleMode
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
 * Settings screen per SPEC.md §4.4 & Propuesta v2.
 * Strict group ordering:
 * 1. Apariencia y tema (includes Tamaño de texto: Normal | Grande | Muy grande)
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
    onSelectTextScale: (TextScaleMode) -> Unit,
    onExportCsv: () -> Unit,
    onCreateZipBackup: () -> Unit,
    onRequestRestoreFile: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onToggleAppActions: (Boolean) -> Unit,
    onTestVoiceCommand: () -> Unit,
    onPinVoiceShortcut: () -> Unit,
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
            .padding(top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // =====================================================================
        // 1. APARIENCIA Y TEMA
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(text = "Apariencia y tema")
            TomaClaraCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SegmentedControl(
                        options = listOf(
                            ThemeMode.AUTO to "Automático",
                            ThemeMode.DAY to "Día",
                            ThemeMode.NIGHT to "Noche"
                        ),
                        selectedOption = config.temaModo,
                        onOptionSelected = onSelectThemeMode
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = ThemeResolver.statusSummary(config, currentTimeHhmm),
                        color = colors.teal,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                val autoAlpha = if (config.temaModo == ThemeMode.AUTO) 1f else 0.55f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(autoAlpha)
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inicio de modo noche",
                            color = colors.text,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Activa el tema oscuro",
                            color = colors.muted,
                            fontSize = 13.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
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
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inicio de modo día",
                            color = colors.text,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Vuelve al tema claro",
                            color = colors.muted,
                            fontSize = 13.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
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
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Vista predeterminada",
                        color = colors.text,
                        fontSize = 15.5.sp,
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
                }

                HorizontalDivider(thickness = 1.dp, color = colors.border)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tamaño de texto",
                        color = colors.text,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    SegmentedControl(
                        options = listOf(
                            TextScaleMode.NORMAL to "Normal",
                            TextScaleMode.LARGE to "Grande",
                            TextScaleMode.EXTRA_LARGE to "Muy grande"
                        ),
                        selectedOption = config.escalaTexto,
                        onOptionSelected = onSelectTextScale
                    )
                    Text(
                        text = "Nota MVP: el cambio automático por sensor de luz y ubicación se añadirá en una iteración futura.",
                        color = colors.muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // =====================================================================
        // 2. COPIA DE SEGURIDAD Y SINCRONIZACIÓN
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel(text = "Copia de seguridad y sincronización")
            TomaClaraCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        fontSize = 13.5.sp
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
                                shape = RoundedCornerShape(14.dp),
                                color = colors.tealSoft,
                                border = BorderStroke(1.dp, colors.teal)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "¿Restaurar desde $pendingRestoreFileName?",
                                        color = colors.text,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Esta acción sobrescribirá tus datos locales actuales con la copia seleccionada.",
                                        color = colors.muted,
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        TomaClaraPillButton(
                                            text = "Confirmar",
                                            onClick = onConfirmRestore,
                                            containerColor = colors.teal,
                                            contentColor = Color.White,
                                            minHeight = 46.dp,
                                            fontSize = 14.sp,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TomaClaraPillButton(
                                            text = "Cancelar",
                                            onClick = onCancelRestore,
                                            containerColor = colors.card,
                                            contentColor = colors.text,
                                            borderColor = colors.border,
                                            minHeight = 46.dp,
                                            fontSize = 14.sp,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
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
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sincronización en la nube",
                            color = colors.text,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "No disponible en MVP (solo almacenamiento local)",
                            color = colors.muted,
                            fontSize = 13.5.sp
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
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsActionButton(
                        text = "Probar comando de voz",
                        icon = androidx.compose.material.icons.Icons.Outlined.Mic,
                        containerColor = colors.tealSoft,
                        contentColor = colors.teal,
                        borderColor = null,
                        onClick = onTestVoiceCommand
                    )
                    SettingsActionButton(
                        text = "Fijar acceso directo en inicio",
                        icon = androidx.compose.material.icons.Icons.Outlined.PushPin,
                        containerColor = colors.card,
                        contentColor = colors.text,
                        borderColor = colors.border,
                        onClick = onPinVoiceShortcut
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.subtle)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .padding(13.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Cómo activar «Ok Google, registra la toma»",
                                color = colors.text,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "1. Abre Google → Ajustes → Asistente → Accesos directos.\n2. Busca «Registrar toma» de TomaClara.\n3. Asígnale la frase «registra la toma» (funciona sin Play Store).",
                                color = colors.muted,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                    TomaClaraPillButton(
                        text = "Volver a ver introducción (Onboarding)",
                        onClick = onOpenOnboarding,
                        containerColor = colors.card,
                        contentColor = colors.text,
                        borderColor = colors.border,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        fontSize = 14.5.sp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // =====================================================================
        // 4. CONFIGURACIÓN JSON (config.json)
        // =====================================================================
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionLabel(text = "Configuración JSON (config.json)")
                Text(
                    text = if (showJson) "Ocultar" else "Mostrar",
                    color = colors.teal,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { showJson = !showJson }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            TomaClaraCard {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    if (showJson) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.subtle)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp)
                        ) {
                            Text(
                                text = configJsonText,
                                color = colors.text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        TomaClaraPillButton(
                            text = "Copiar JSON",
                            onClick = { onCopyJson(configJsonText) },
                            containerColor = colors.tealSoft,
                            contentColor = colors.teal,
                            cornerRadius = 14.dp,
                            minHeight = 48.dp,
                            fontSize = 14.5.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            leadingIcon = Icons.Outlined.ContentCopy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Pulsa “Mostrar” para inspeccionar el archivo en vivo.",
                            color = colors.muted,
                            fontSize = 13.5.sp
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
                    fontSize = 18.sp,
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
                    Text("Aceptar", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { activePicker = null }) {
                    Text("Cancelar", fontSize = 15.sp)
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
        modifier = Modifier.heightIn(min = 42.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.subtle,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = value,
                color = colors.text,
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                )
            )
            Icon(
                imageVector = Icons.Outlined.AccessTime,
                contentDescription = contentDescriptionText,
                tint = colors.muted,
                modifier = Modifier.size(18.dp)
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
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                color = contentColor,
                fontSize = 15.sp,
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
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.muted,
                fontSize = 13.5.sp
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
