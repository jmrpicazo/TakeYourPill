package com.takeyourpill.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import java.time.LocalDate
import java.time.YearMonth

/**
 * Historial screen per SPEC.md §4.3 & docs/index.html.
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
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val logsByDate = androidx.compose.runtime.remember(allDoseLogs) {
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
            .padding(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Conditional top warning banner
        if (totalWarnings > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colors.warnSoft,
                border = BorderStroke(1.dp, colors.warnBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = colors.warn,
                            modifier = Modifier.size(16.dp)
                        )
                        val countLabel = if (totalWarnings == 1) "1 toma" else "$totalWarnings tomas"
                        Text(
                            text = "$countLabel sin confirmar",
                            color = colors.text,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TomaClaraPillButton(
                        text = "Revisar",
                        onClick = onReviewNextWarning,
                        containerColor = colors.warn,
                        contentColor = Color.White,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Monthly Calendar Card (Monday first: L M X J V S D)
        TomaClaraCard {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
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
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(126.dp)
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Weekdays header (Monday first)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("L", "M", "X", "J", "V", "S", "D").forEach { dayLetter ->
                        Text(
                            text = dayLetter,
                            color = colors.muted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Month grid cells
                val firstOfMonth = displayedMonth.atDay(1)
                val mondayOffset = firstOfMonth.dayOfWeek.value - 1 // Monday = 0 .. Sunday = 6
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

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(thickness = 1.dp, color = colors.border)
                Spacer(modifier = Modifier.height(10.dp))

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

        // Selected Day Title
        Text(
            text = TimeUtils.formatLongSpanishDate(selectedDateKey),
            color = colors.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        // Selected Day Doses List
        if (selectedDayLogs.isEmpty()) {
            TomaClaraCard {
                Text(
                    text = "No hay registros para este día.",
                    color = colors.muted,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                selectedDayLogs.forEach { dose ->
                    val effectiveStatus = DoseStatusEvaluator.effectiveStatus(
                        dose = dose,
                        todayKey = todayKey,
                        currentTimeHhmm = currentTimeHhmm,
                        graceMinutes = graceMinutes
                    )
                    DoseCard(
                        dose = dose,
                        effectiveStatus = effectiveStatus,
                        isFocus = false,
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

@Composable
private fun CalendarArrowButton(
    isPrevious: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    Box(
        modifier = Modifier
            .size(28.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(colors.subtle)
            .border(1.dp, colors.border, CircleShape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = if (isPrevious) "Mes anterior" else "Mes siguiente"
                role = Role.Button
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPrevious) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(18.dp)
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
            .height(42.dp)
            .alpha(if (isFuture) 0.3f else 1f)
            .clip(RoundedCornerShape(10.dp))
            .then(if (!isFuture) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = "Día $dateKey"
                selected = isSelected
                role = Role.Button
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(numBg)
                .border(1.5.dp, numBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dayNumber.toString(),
                color = numTextColor,
                fontSize = 12.5.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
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
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            color = colors.muted,
            fontSize = 10.5.sp
        )
    }
}
