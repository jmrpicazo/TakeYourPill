package com.takeyourpill.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.ui.theme.TomaClaraTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs

val QUARTER_HOUR_MINUTES = listOf(0, 15, 30, 45)
val HOURS_24 = (0..23).toList()

/**
 * Parses an "HH:mm" string and snaps minutes to the closest quarter-hour (0, 15, 30, 45).
 */
fun parseQuarterHourTime(hhmm: String): Pair<Int, Int> {
    val parts = hhmm.trim().split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 16
    val rawMinute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val snappedMinute = QUARTER_HOUR_MINUTES.minByOrNull { abs(it - rawMinute) } ?: 0
    return hour to snappedMinute
}

fun formatTimeHhmm(hour: Int, minute: Int): String =
    "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

/**
 * Tactile senior-friendly numeric wheel picker for medication hours (00..23)
 * and quarter-hour minutes (00, 15, 30, 45). Eliminates free-text time input.
 */
@Composable
fun QuarterHourTimeWheelPicker(
    selectedHour: Int,
    selectedMinute: Int,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val safeHour = selectedHour.coerceIn(0, 23)
    val safeMinuteIndex = QUARTER_HOUR_MINUTES.indexOf(selectedMinute).let { idx ->
        if (idx >= 0) idx else 0
    }
    val safeMinute = QUARTER_HOUR_MINUTES[safeMinuteIndex]

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Hora *",
                color = colors.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.tealSoft)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = formatTimeHhmm(safeHour, safeMinute),
                    color = colors.teal,
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.subtle)
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        text = "Horas",
                        color = colors.muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(24.dp))
                    Text(
                        text = "Minutos",
                        color = colors.muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Centered highlight bar behind the active wheel row
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.tealSoft)
                            .border(
                                width = 1.dp,
                                color = colors.teal.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            )
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        WheelColumn(
                            values = HOURS_24,
                            selectedIndex = safeHour,
                            semanticPrefix = "Hora",
                            onSelectIndex = { newHourIndex ->
                                onTimeChange(HOURS_24[newHourIndex], safeMinute)
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = ":",
                            color = colors.teal,
                            style = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(24.dp)
                        )

                        WheelColumn(
                            values = QUARTER_HOUR_MINUTES,
                            selectedIndex = safeMinuteIndex,
                            semanticPrefix = "Minuto",
                            onSelectIndex = { newMinuteIdx ->
                                onTimeChange(safeHour, QUARTER_HOUR_MINUTES[newMinuteIdx])
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelColumn(
    values: List<Int>,
    selectedIndex: Int,
    semanticPrefix: String,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val itemHeight = 44.dp
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, values.lastIndex))
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    // Keep wheel synchronized when parent switches between Add / Edit treatments
    LaunchedEffect(selectedIndex) {
        val target = selectedIndex.coerceIn(0, values.lastIndex)
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != target) {
            listState.scrollToItem(target)
        }
    }

    // Track which index is currently closest to the center band
    val centeredIndex by remember(listState, values.size) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) {
                selectedIndex.coerceIn(0, values.lastIndex)
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visible.minByOrNull { info ->
                    abs((info.offset + info.size / 2) - viewportCenter)
                }?.index?.coerceIn(0, values.lastIndex) ?: selectedIndex
            }
        }
    }

    val currentSelectedIndex by androidx.compose.runtime.rememberUpdatedState(selectedIndex)
    val currentOnSelectIndex by androidx.compose.runtime.rememberUpdatedState(onSelectIndex)

    // Notify caller when user finishes scrolling/flinging the wheel
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { scrolling -> !scrolling }
            .collect {
                val idx = centeredIndex
                if (idx != currentSelectedIndex) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnSelectIndex(idx)
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapBehavior,
        contentPadding = PaddingValues(vertical = itemHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .height(itemHeight * 3)
            .semantics {
                contentDescription = "Selector de $semanticPrefix"
            }
    ) {
        itemsIndexed(values) { index, value ->
            val isCentered = index == centeredIndex
            val formatted = "%02d".format(value)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectIndex(index)
                        scope.launch {
                            listState.animateScrollToItem(index)
                        }
                    }
                    .semantics {
                        contentDescription = "$semanticPrefix $formatted"
                        role = Role.Button
                        selected = isCentered
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatted,
                    color = if (isCentered) colors.teal else colors.muted,
                    style = TextStyle(
                        fontSize = if (isCentered) 22.sp else 16.sp,
                        fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.alpha(if (isCentered) 1f else 0.58f)
                )
            }
        }
    }
}
