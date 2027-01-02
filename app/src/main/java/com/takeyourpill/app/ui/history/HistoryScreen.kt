package com.takeyourpill.app.ui.history

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.domain.CalendarDayIndicator
import com.takeyourpill.app.domain.ClockProvider
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.domain.TimeUtils
import com.takeyourpill.app.ui.components.DoseCard
import com.takeyourpill.app.ui.components.TomaClaraCard
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.theme.TomaClaraTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Historial screen per SPEC.md §4.3 & Propuesta v2.
 * Strict MVP rule: NO backup or export block appears in this screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    allDoseLogs: List<DoseLogEntity>,
    totalWarnings: Int,
    todayKey: String,
    currentTimeHhmm: String,
    graceMinutes: Int,
    selectedDateKey: String,
    calendarYear: Int,
    calendarMonth: Int,
    highlightDoseId: Long?,
    onReviewNextWarning: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onGoToday: () -> Unit,
    onSelectDate: (String) -> Unit,
    onConfirmDose: (Long) -> Unit,
    onMarkLate: (Long) -> Unit,
    onIgnoreWarning: (Long) -> Unit,
    onDeleteDoseLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val logsByDate = remember(allDoseLogs) {
        allDoseLogs.groupBy { it.dateKey }
    }
    val todayDate = runCatching { LocalDate.parse(todayKey, ClockProvider.DATE_KEY_FORMATTER) }
        .getOrElse { LocalDate.of(calendarYear, calendarMonth, 1) }

    val displayedMonth = YearMonth.of(calendarYear, calendarMonth)
    val currentMonth = YearMonth.of(todayDate.year, todayDate.monthValue)
    val canGoNext = displayedMonth.isBefore(currentMonth)

    val selectedDayLogs = (logsByDate[selectedDateKey] ?: emptyList())
        .sortedBy { TimeUtils.parseHhmmToMinutes(it.scheduledTime) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Conditional top warm honey-amber warning banner
        if (totalWarnings > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.warnSoft,
                border = BorderStroke(1.dp, colors.warnBorder),
                shadowElevation = if (colors.isDark) 2.dp else 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = colors.warn,
                            modifier = Modifier.size(22.dp)
                        )
                        val countLabel = if (totalWarnings == 1) "1 toma" else "$totalWarnings tomas"
                        Text(
                            text = "$countLabel sin confirmar",
                            color = colors.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TomaClaraPillButton(
                        text = "Revisar",
                        onClick = onReviewNextWarning,
                        containerColor = colors.warn,
                        contentColor = Color.White,
                        minHeight = 44.dp,
                        fontSize = 14.sp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Monthly Calendar Card (Monday first: L M X J V S D)
        TomaClaraCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
                // Header: < Month Year >   [Hoy]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CalendarArrowButton(
                            isPrevious = true,
                            enabled = true,
                            onClick = onPrevMonth
                        )
                        Text(
                            text = TimeUtils.formatMonthYear(calendarYear, calendarMonth),
                            color = colors.text,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(142.dp)
                        )
                        CalendarArrowButton(
                            isPrevious = false,
                            enabled = canGoNext,
                            onClick = onNextMonth
                        )
                    }

                    TomaClaraPillButton(
                        text = "Hoy",
                        onClick = onGoToday,
                        containerColor = colors.tealSoft,
                        contentColor = colors.teal,
                        minHeight = 40.dp,
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Weekdays header (Monday first)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("L", "M", "X", "J", "V", "S", "D").forEach { dayLetter ->
                        Text(
                            text = dayLetter,
                            color = colors.muted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Month grid cells (48dp senior-friendly touch height)
                val firstOfMonth = displayedMonth.atDay(1)
                val mondayOffset = firstOfMonth.dayOfWeek.value - 1
                val daysInMonth = displayedMonth.lengthOfMonth()
                val totalSlots = mondayOffset + daysInMonth
                val rowCount = (totalSlots + 6) / 7

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0 until rowCount) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (col in 0 until 7) {
                                val slot = row * 7 + col
                                val dayNum = slot - mondayOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f))
                                } else {
                                    val dateKey = displayedMonth.atDay(dayNum)
                                        .format(ClockProvider.DATE_KEY_FORMATTER)
                                    val isFuture = dateKey > todayKey
                                    val isToday = dateKey == todayKey
                                    val isSelected = dateKey == selectedDateKey
                                    val indicator = if (isFuture) {
                                        CalendarDayIndicator.NONE
                                    } else {
                                        DoseStatusEvaluator.dayIndicator(
                                            dateKey = dateKey,
                                            dayDoses = logsByDate[dateKey].orEmpty(),
                                            todayKey = todayKey,
                                            currentTimeHhmm = currentTimeHhmm,
                                            graceMinutes = graceMinutes
                                        )
                                    }
                                    CalendarDayCell(
                                        dayNumber = dayNum,
                                        dateKey = dateKey,
                                        isFuture = isFuture,
                                        isToday = isToday,
                                        isSelected = isSelected,
                                        indicator = indicator,
                                        onClick = { onSelectDate(dateKey) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                Spacer(modifier = Modifier.height(12.dp))

                // Calendar legend
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LegendItem(color = colors.green, label = "Completa")
                    LegendItem(color = colors.warn, label = "Sin confirmar")
                    LegendItem(color = colors.omitted, label = "Con omisiones")
                    LegendItem(color = colors.teal, label = "Hoy")
                }
            }
        }

        // Selected Day Title + swipe hint
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = TimeUtils.formatLongSpanishDate(selectedDateKey),
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (selectedDayLogs.isNotEmpty()) {
                Text(
                    text = "Desliza un registro a la izquierda para borrarlo",
                    color = colors.muted,
                    fontSize = 12.5.sp
                )
            }
        }

        // Selected Day Doses List
        if (selectedDayLogs.isEmpty()) {
            TomaClaraCard {
                Text(
                    text = "No hay registros para este día.",
                    color = colors.muted,
                    fontSize = 14.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                selectedDayLogs.forEach { dose ->
                    androidx.compose.runtime.key(dose.id) {
                        val effectiveStatus = DoseStatusEvaluator.effectiveStatus(
                            dose = dose,
                            todayKey = todayKey,
                            currentTimeHhmm = currentTimeHhmm,
                            graceMinutes = graceMinutes
                        )
                        val isFuture = DoseStatusEvaluator.isFutureDose(
                            dose = dose,
                            todayKey = todayKey,
                            currentTimeHhmm = currentTimeHhmm
                        )
                        SwipeToDeleteHistoryRow(
                            dose = dose,
                            onDelete = { onDeleteDoseLog(dose.id) }
                        ) {
                            DoseCard(
                                dose = dose,
                                effectiveStatus = effectiveStatus,
                                isFocus = false,
                                isFuture = isFuture,
                                highlighted = dose.id == highlightDoseId,
                                onConfirm = onConfirmDose,
                                onMarkLate = onMarkLate,
                                onIgnoreWarning = onIgnoreWarning
                            )
                        }
                    }
                }
            }
        }
    }
}

private val HistoryDeleteRed = Color(0xFFD93F3F)

@Composable
private fun SwipeToDeleteHistoryRow(
    dose: DoseLogEntity,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val revealWidthDp = 86.dp
    val revealWidthPx = with(density) { revealWidthDp.toPx() }
    val offsetX = remember(dose.id) { Animatable(0f) }
    val revealFraction = (-offsetX.value / revealWidthPx).coerceIn(0f, 1f)
    val isRevealed = revealFraction > 0.25f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Revealed red delete action panel on the right
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(78.dp)
                .fillMaxHeight()
                .alpha(revealFraction)
                .clip(RoundedCornerShape(20.dp))
                .background(HistoryDeleteRed)
                .then(
                    if (isRevealed) {
                        Modifier.clickable(role = Role.Button) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                offsetX.animateTo(0f, tween(140))
                                onDelete()
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .semantics {
                    contentDescription = "Eliminar registro ${dose.treatmentName} ${dose.scheduledTime}"
                    role = Role.Button
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Borrar",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Foreground draggable dose card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (offsetX.value + delta).coerceIn(-revealWidthPx, 0f)
                            offsetX.snapTo(next)
                        }
                    },
                    onDragStopped = { velocity ->
                        scope.launch {
                            val shouldOpen = offsetX.value <= -revealWidthPx * 0.35f || velocity < -400f
                            val target = if (shouldOpen) -revealWidthPx else 0f
                            if (shouldOpen) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            offsetX.animateTo(target, tween(180))
                        }
                    }
                )
        ) {
            content()
        }
    }
}

@Composable
private fun CalendarArrowButton(
    isPrevious: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    Box(
        modifier = Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(colors.subtle)
            .border(1.dp, colors.border, CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = if (isPrevious) "Mes anterior" else "Mes siguiente"
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPrevious) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    dateKey: String,
    isFuture: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    indicator: CalendarDayIndicator,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val hasWarn = !isFuture && indicator == CalendarDayIndicator.WARNING

    val numBg = when {
        isSelected -> colors.teal
        hasWarn -> colors.warnSoft
        else -> Color.Transparent
    }
    val numBorder = when {
        isSelected -> Color.Transparent
        isToday -> colors.teal
        hasWarn -> colors.warnBorder
        else -> Color.Transparent
    }
    val numTextColor = when {
        isSelected -> Color.White
        isToday -> colors.teal
        else -> colors.text
    }
    val dotColor = when (indicator) {
        CalendarDayIndicator.COMPLETE -> colors.green
        CalendarDayIndicator.WARNING -> colors.warn
        CalendarDayIndicator.OMITTED -> colors.omitted
        CalendarDayIndicator.TODAY -> colors.teal
        CalendarDayIndicator.NONE -> Color.Transparent
    }

    Column(
        modifier = modifier
            .height(48.dp)
            .alpha(if (isFuture) 0.3f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .then(if (!isFuture) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = "Día $dateKey"
                selected = isSelected
                role = Role.Button
                if (isFuture) disabled()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(numBg)
                .border(1.5.dp, numBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dayNumber.toString(),
                color = numTextColor,
                style = TextStyle(
                    fontSize = 14.5.sp,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                )
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String
) {
    val colors = TomaClaraTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = colors.muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
