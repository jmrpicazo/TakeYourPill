package com.takeyourpill.app.ui.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.local.entity.TreatmentWithSchedules
import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.domain.DoseStatusEvaluator
import com.takeyourpill.app.ui.components.DoseCard
import com.takeyourpill.app.ui.components.TomaClaraCard
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.theme.TomaClaraTheme
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    hoyView: DefaultView,
    todayDoses: List<DoseLogEntity>,
    treatments: List<TreatmentWithSchedules>,
    todayKey: String,
    currentTimeHhmm: String,
    graceMinutes: Int,
    onConfirmDose: (Long) -> Unit,
    onMarkLate: (Long) -> Unit,
    onIgnoreWarning: (Long) -> Unit,
    onPostponeDose: (Long) -> Unit,
    onOmitDose: (Long) -> Unit,
    onReviewTodayWarnings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveStatuses = todayDoses.associate { dose ->
        dose.id to DoseStatusEvaluator.effectiveStatus(
            dose = dose,
            todayKey = todayKey,
            currentTimeHhmm = currentTimeHhmm,
            graceMinutes = graceMinutes
        )
    }

    val total = todayDoses.size
    val completed = todayDoses.count { effectiveStatuses[it.id] == DoseStatus.COMPLETED }
    val warnings = todayDoses.filter { effectiveStatuses[it.id] == DoseStatus.WARNING }
    val pending = todayDoses.filter { effectiveStatuses[it.id] == DoseStatus.PENDING }
    val focusDose = DoseStatusEvaluator.selectFocusDose(
        todayDoses = todayDoses,
        todayKey = todayKey,
        currentTimeHhmm = currentTimeHhmm,
        graceMinutes = graceMinutes
    )

    AnimatedContent(
        targetState = hoyView,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "hoyViewMode",
        modifier = modifier.fillMaxSize()
    ) { viewMode ->
        when (viewMode) {
            DefaultView.SPHERE -> TodaySphereContent(
                todayDoses = todayDoses,
                effectiveStatuses = effectiveStatuses,
                todayKey = todayKey,
                currentTimeHhmm = currentTimeHhmm,
                completed = completed,
                total = total,
                warnings = warnings,
                pending = pending,
                focusDose = focusDose,
                treatments = treatments,
                onConfirmDose = onConfirmDose,
                onMarkLate = onMarkLate,
                onPostponeDose = onPostponeDose,
                onOmitDose = onOmitDose,
                onReviewTodayWarnings = onReviewTodayWarnings
            )

            DefaultView.TIMELINE -> TodayTimelineContent(
                todayDoses = todayDoses,
                effectiveStatuses = effectiveStatuses,
                todayKey = todayKey,
                currentTimeHhmm = currentTimeHhmm,
                completed = completed,
                total = total,
                warnings = warnings,
                focusDoseId = focusDose?.id,
                onConfirmDose = onConfirmDose,
                onMarkLate = onMarkLate,
                onIgnoreWarning = onIgnoreWarning,
                onReviewTodayWarnings = onReviewTodayWarnings
            )
        }
    }
}

@Composable
private fun TodayWarningBanner(
    warnings: List<DoseLogEntity>,
    onMarkFirstLate: (Long) -> Unit,
    onReview: () -> Unit
) {
    if (warnings.isEmpty()) return
    val colors = TomaClaraTheme.colors
    val first = warnings.first()
    val countText = if (warnings.size == 1) "1 toma" else "${warnings.size} tomas"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.warnSoft,
        border = BorderStroke(1.dp, colors.warnBorder),
        shadowElevation = if (colors.isDark) 2.dp else 1.dp
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(colors.warn)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.warn,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "$countText sin confirmar hoy · ${first.treatmentName} ${first.scheduledTime}",
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TomaClaraPillButton(
                        text = "La tomé",
                        onClick = { onMarkFirstLate(first.id) },
                        containerColor = colors.green,
                        contentColor = Color.White,
                        cornerRadius = 12.dp,
                        minHeight = 44.dp,
                        fontSize = 14.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier.weight(1f)
                    )
                    TomaClaraPillButton(
                        text = "Revisar",
                        onClick = onReview,
                        containerColor = colors.card,
                        contentColor = colors.text,
                        borderColor = colors.border,
                        cornerRadius = 12.dp,
                        minHeight = 44.dp,
                        fontSize = 14.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TodaySphereContent(
    todayDoses: List<DoseLogEntity>,
    effectiveStatuses: Map<Long, DoseStatus>,
    todayKey: String,
    currentTimeHhmm: String,
    completed: Int,
    total: Int,
    warnings: List<DoseLogEntity>,
    pending: List<DoseLogEntity>,
    focusDose: DoseLogEntity?,
    treatments: List<TreatmentWithSchedules>,
    onConfirmDose: (Long) -> Unit,
    onMarkLate: (Long) -> Unit,
    onPostponeDose: (Long) -> Unit,
    onOmitDose: (Long) -> Unit,
    onReviewTodayWarnings: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    val nextDose = pending.firstOrNull { it.id != focusDose?.id }
    val firstActiveTreatment = treatments.firstOrNull { it.treatment.active }
    val isFutureFocus = focusDose != null && DoseStatusEvaluator.isFutureDose(
        dose = focusDose,
        todayKey = todayKey,
        currentTimeHhmm = currentTimeHhmm
    )
    val minutesUntilFocus = if (focusDose != null && isFutureFocus) {
        DoseStatusEvaluator.minutesUntilDose(
            dose = focusDose,
            todayKey = todayKey,
            currentTimeHhmm = currentTimeHhmm
        )
    } else {
        0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (warnings.isNotEmpty()) {
            TodayWarningBanner(
                warnings = warnings,
                onMarkFirstLate = onMarkLate,
                onReview = onReviewTodayWarnings
            )
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Sculptural 8-Segment Ring + Inner Ceramic Frosted Dial
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(312.dp),
                contentAlignment = Alignment.Center
            ) {
                EightSegmentRing(
                    doses = todayDoses,
                    effectiveStatuses = effectiveStatuses,
                    focusId = focusDose?.id,
                    modifier = Modifier.fillMaxSize()
                )

                // Ceramic inner dial disc matching Propuesta v2
                Surface(
                    modifier = Modifier.size(234.dp),
                    shape = CircleShape,
                    color = colors.dialSurface,
                    border = BorderStroke(1.dp, colors.dialBorder),
                    shadowElevation = if (colors.isDark) 8.dp else 5.dp
                ) {
                    AnimatedContent(
                        targetState = Triple(focusDose?.id, completed, isFutureFocus),
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "sphereCenter",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) { (_, doneCount, futureState) ->
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (focusDose != null) {
                                val isWarnFocus = effectiveStatuses[focusDose.id] == DoseStatus.WARNING
                                val focusImagePath = remember(treatments, focusDose.treatmentId) {
                                    treatments.firstOrNull { it.treatment.id == focusDose.treatmentId }
                                        ?.treatment?.imageLocalPath.orEmpty()
                                }
                                val focusBitmap = remember(focusImagePath) {
                                    com.takeyourpill.app.data.local.ImageStorageManager.loadBitmap(focusImagePath)
                                }

                                // Compact top header: photo/icon + daily counter
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (focusBitmap != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = focusBitmap.asImageBitmap(),
                                            contentDescription = focusDose.treatmentName,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, colors.border, CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Medication,
                                            contentDescription = null,
                                            tint = colors.muted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "$doneCount de $total tomas",
                                        color = colors.muted,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Hero time capsule: prominent scheduled time alongside medication name
                                val timeBg = when {
                                    isWarnFocus -> colors.warnSoft
                                    futureState -> colors.tealSoft
                                    else -> colors.tealSoft
                                }
                                val timeFg = when {
                                    isWarnFocus -> colors.warn
                                    else -> colors.teal
                                }
                                val timeBorder = when {
                                    isWarnFocus -> colors.warnBorder
                                    else -> colors.teal.copy(alpha = 0.28f)
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = timeBg,
                                    border = BorderStroke(1.dp, timeBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = timeFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = focusDose.scheduledTime,
                                            color = timeFg,
                                            style = TextStyle(
                                                fontSize = 23.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = (-0.4).sp,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = focusDose.treatmentName,
                                    color = colors.text,
                                    fontSize = 20.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                    lineHeight = 23.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = focusDose.dose,
                                    color = colors.muted,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                if (futureState) {
                                    // Future dose: confirmation blocked strictly until scheduledTime
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = colors.subtle,
                                        border = BorderStroke(1.dp, colors.border)
                                    ) {
                                        Text(
                                            text = DoseStatusEvaluator.formatCountdownSpanish(minutesUntilFocus),
                                            color = colors.muted,
                                            style = TextStyle(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                } else {
                                    TomaClaraPillButton(
                                        text = "Confirmar toma",
                                        onClick = {
                                            if (isWarnFocus) onMarkLate(focusDose.id)
                                            else onConfirmDose(focusDose.id)
                                        },
                                        containerColor = colors.teal,
                                        contentColor = Color.White,
                                        minHeight = 44.dp,
                                        fontSize = 14.5.sp,
                                        elevation = 4.dp,
                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 9.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(colors.greenSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = colors.green,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "$doneCount de $total tomas",
                                    color = colors.muted,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (total == 0) "Sin tomas hoy" else "¡Día completado!",
                                    color = colors.text,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (total == 0) "Añade un medicamento en Botiquín" else "Todo registrado por hoy",
                                    color = colors.muted,
                                    fontSize = 13.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Tactile pill buttons below the ring — both disabled while focus dose is future
            if (focusDose != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TomaClaraPillButton(
                        text = "Posponer 15 min",
                        onClick = { onPostponeDose(focusDose.id) },
                        enabled = !isFutureFocus,
                        containerColor = colors.card,
                        contentColor = colors.teal,
                        borderColor = colors.border,
                        minHeight = 44.dp,
                        fontSize = 14.sp,
                        elevation = 1.dp,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                    )
                    TomaClaraPillButton(
                        text = "Omitir",
                        onClick = { onOmitDose(focusDose.id) },
                        enabled = !isFutureFocus,
                        containerColor = colors.card,
                        contentColor = colors.muted,
                        borderColor = colors.border,
                        minHeight = 44.dp,
                        fontSize = 14.sp,
                        elevation = 1.dp,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bottom Siguiente / Mañana card
        TomaClaraCard {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                val (tagLabel, titleText, subText) = when {
                    nextDose != null -> Triple(
                        "SIGUIENTE",
                        "${nextDose.treatmentName} · ${nextDose.scheduledTime}",
                        nextDose.note
                    )
                    firstActiveTreatment != null -> Triple(
                        "MAÑANA",
                        "${firstActiveTreatment.treatment.name} · ${firstActiveTreatment.primaryTime}",
                        firstActiveTreatment.treatment.note
                    )
                    else -> Triple(
                        "MAÑANA",
                        "Sin tomas programadas",
                        "Añade tratamientos desde Botiquín"
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (nextDose != null) colors.greenSoft else colors.subtle)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = tagLabel,
                        color = if (nextDose != null) colors.green else colors.muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = titleText,
                    color = colors.text,
                    style = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (subText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subText,
                        color = colors.muted,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

/**
 * Sculptural 8-segment circular ring per SPEC.md §4.1 and Propuesta v2.
 * Always renders 8 balanced arcs (never 12 like a clock) mapped proportionally to today's doses.
 */
@Composable
fun EightSegmentRing(
    doses: List<DoseLogEntity>,
    effectiveStatuses: Map<Long, DoseStatus>,
    focusId: Long?,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val segmentCount = 8
    val gapDeg = 9.5f
    val spanDeg = (360f / segmentCount) - gapDeg
    val startBase = -90f + gapDeg / 2f

    val animatedSegmentColors = (0 until segmentCount).map { i ->
        val targetColor = if (doses.isEmpty()) {
            colors.track
        } else {
            val idx = (i * doses.size) / segmentCount
            val dose = doses.getOrNull(idx)
            when {
                dose == null -> colors.track
                effectiveStatuses[dose.id] == DoseStatus.COMPLETED -> colors.green
                effectiveStatuses[dose.id] == DoseStatus.WARNING -> colors.warn
                effectiveStatuses[dose.id] == DoseStatus.IGNORED ||
                    effectiveStatuses[dose.id] == DoseStatus.OMITTED -> colors.omitted
                dose.id == focusId -> colors.teal
                else -> colors.track
            }
        }
        animateColorAsState(
            targetValue = targetColor,
            animationSpec = tween(260),
            label = "ringSeg$i"
        ).value
    }

    val isDark = colors.isDark
    val trackColor = colors.track
    val tealGlow = colors.tealBright
    val greenGlow = colors.greenBright

    Canvas(modifier = modifier) {
        val strokePx = 13.5.dp.toPx()
        val inset = strokePx / 2f + 12.dp.toPx()
        val arcDiameter = size.minDimension - inset * 2f
        val topLeft = Offset(
            x = (size.width - arcDiameter) / 2f,
            y = (size.height - arcDiameter) / 2f
        )
        val arcSize = Size(arcDiameter, arcDiameter)

        // Subtle ambient radial aura in Night mode
        if (isDark) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tealGlow.copy(alpha = 0.14f),
                        greenGlow.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )
        }

        for (i in 0 until segmentCount) {
            val startAngle = startBase + i * (360f / segmentCount)
            val color = animatedSegmentColors[i]

            // Soft outer halo on colored segments (more luminous in Night mode)
            if (color != trackColor) {
                drawArc(
                    color = color.copy(alpha = if (isDark) 0.28f else 0.12f),
                    startAngle = startAngle,
                    sweepAngle = spanDeg,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + if (isDark) 10.dp.toPx() else 5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = spanDeg,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun TodayTimelineContent(
    todayDoses: List<DoseLogEntity>,
    effectiveStatuses: Map<Long, DoseStatus>,
    todayKey: String,
    currentTimeHhmm: String,
    completed: Int,
    total: Int,
    warnings: List<DoseLogEntity>,
    focusDoseId: Long?,
    onConfirmDose: (Long) -> Unit,
    onMarkLate: (Long) -> Unit,
    onIgnoreWarning: (Long) -> Unit,
    onReviewTodayWarnings: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    val pct = if (total > 0) ((completed.toFloat() / total) * 100f).roundToInt() else 0
    val animatedProgress by animateFloatAsState(
        targetValue = if (total > 0) completed.toFloat() / total else 0f,
        animationSpec = tween(300),
        label = "dailyProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (warnings.isNotEmpty()) {
            TodayWarningBanner(
                warnings = warnings,
                onMarkFirstLate = onMarkLate,
                onReview = onReviewTodayWarnings
            )
        }

        // Daily progress bar
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Progreso diario · $pct%",
                    color = colors.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$completed de $total",
                    color = colors.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(colors.track)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.green, colors.greenBright)
                            )
                        )
                )
            }
        }

        if (todayDoses.isEmpty()) {
            TomaClaraCard {
                Text(
                    text = "No hay tomas programadas para hoy.",
                    color = colors.muted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                todayDoses.forEachIndexed { index, dose ->
                    val status = effectiveStatuses[dose.id] ?: dose.status
                    val isFocus = dose.id == focusDoseId
                    val isFuture = DoseStatusEvaluator.isFutureDose(
                        dose = dose,
                        todayKey = todayKey,
                        currentTimeHhmm = currentTimeHhmm
                    )
                    val isLast = index == todayDoses.lastIndex

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Left vertical timeline rail with larger check dot for completed doses
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (!isLast) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 28.dp)
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(colors.border)
                                )
                            }
                            if (status == DoseStatus.COMPLETED) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 18.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(colors.green),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            } else {
                                val dotColor = when {
                                    status == DoseStatus.WARNING -> colors.warn
                                    status == DoseStatus.IGNORED || status == DoseStatus.OMITTED -> colors.omitted
                                    isFocus -> colors.teal
                                    else -> colors.track
                                }
                                val haloColor = when {
                                    status == DoseStatus.WARNING -> colors.warnSoft
                                    isFocus && status == DoseStatus.PENDING -> colors.tealSoft
                                    else -> colors.bg
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(top = 19.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(haloColor)
                                        .border(3.dp, haloColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = if (isLast) 0.dp else 12.dp)
                        ) {
                            DoseCard(
                                dose = dose,
                                effectiveStatus = status,
                                isFocus = isFocus,
                                isFuture = isFuture,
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
