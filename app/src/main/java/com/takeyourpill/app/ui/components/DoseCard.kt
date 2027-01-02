package com.takeyourpill.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.local.entity.DoseLogEntity
import com.takeyourpill.app.data.model.DoseStatus
import com.takeyourpill.app.ui.theme.TomaClaraTheme

@Composable
fun DoseCard(
    dose: DoseLogEntity,
    effectiveStatus: DoseStatus,
    isFocus: Boolean,
    isFuture: Boolean = false,
    highlighted: Boolean = false,
    onConfirm: (Long) -> Unit,
    onMarkLate: (Long) -> Unit,
    onIgnoreWarning: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors

    val containerBg by animateColorAsState(
        targetValue = when {
            effectiveStatus == DoseStatus.WARNING -> colors.warnSoft
            effectiveStatus == DoseStatus.IGNORED || effectiveStatus == DoseStatus.OMITTED -> colors.omittedSoft
            effectiveStatus == DoseStatus.PENDING && isFocus -> colors.tealSoft
            else -> colors.card
        },
        animationSpec = tween(200),
        label = "doseCardBg"
    )

    val borderColor by animateColorAsState(
        targetValue = when {
            highlighted -> colors.warn
            effectiveStatus == DoseStatus.WARNING -> colors.warnBorder
            effectiveStatus == DoseStatus.PENDING && isFocus -> colors.teal
            else -> colors.border
        },
        animationSpec = tween(200),
        label = "doseCardBorder"
    )

    val cardAlpha = if (effectiveStatus == DoseStatus.IGNORED || effectiveStatus == DoseStatus.OMITTED) {
        0.88f
    } else {
        1f
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha),
        shape = RoundedCornerShape(20.dp),
        color = containerBg,
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, borderColor),
        shadowElevation = if (colors.isDark) 3.dp else 2.dp
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            if (effectiveStatus == DoseStatus.WARNING) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(colors.warn)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 15.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val timeColor = when {
                            effectiveStatus == DoseStatus.WARNING -> colors.warn
                            effectiveStatus == DoseStatus.COMPLETED -> colors.green
                            effectiveStatus == DoseStatus.PENDING && isFocus -> colors.teal
                            effectiveStatus == DoseStatus.PENDING -> colors.text
                            else -> colors.muted
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = timeColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = dose.scheduledTime,
                                color = timeColor,
                                style = TextStyle(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dose.treatmentName,
                            color = if (effectiveStatus == DoseStatus.IGNORED || effectiveStatus == DoseStatus.OMITTED) {
                                colors.omitted
                            } else {
                                colors.text
                            },
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val metaText = when (effectiveStatus) {
                            DoseStatus.WARNING -> "${dose.dose} · No registrada a su hora"
                            DoseStatus.COMPLETED -> buildString {
                                append(dose.dose)
                                if (dose.note.isNotBlank()) append(" · ${dose.note}")
                                if (!dose.registeredAt.isNullOrBlank()) append(" · Reg. ${dose.registeredAt}")
                            }
                            else -> buildString {
                                append(dose.dose)
                                if (dose.note.isNotBlank()) append(" · ${dose.note}")
                            }
                        }
                        Text(
                            text = metaText,
                            color = colors.muted,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    when {
                        effectiveStatus == DoseStatus.WARNING -> StatusBadge(
                            text = "Sin confirmar",
                            style = BadgeStyle.WARN
                        )
                        effectiveStatus == DoseStatus.COMPLETED -> StatusBadge(
                            text = if (dose.isLate) "Registro tardío" else "Completada",
                            style = BadgeStyle.GREEN,
                            leadingIcon = Icons.Rounded.Check
                        )
                        effectiveStatus == DoseStatus.IGNORED -> StatusBadge(
                            text = "Alerta ignorada",
                            style = BadgeStyle.OMITTED
                        )
                        effectiveStatus == DoseStatus.OMITTED -> StatusBadge(
                            text = "Omitida",
                            style = BadgeStyle.OMITTED
                        )
                        effectiveStatus == DoseStatus.PENDING && isFuture -> StatusBadge(
                            text = "Programada",
                            style = BadgeStyle.PENDING,
                            leadingIcon = Icons.Outlined.Schedule
                        )
                        else -> TomaClaraPillButton(
                            text = "Confirmar",
                            onClick = { onConfirm(dose.id) },
                            containerColor = if (isFocus) colors.teal else colors.tealSoft,
                            contentColor = if (isFocus) Color.White else colors.teal,
                            minHeight = 44.dp,
                            fontSize = 14.sp,
                            elevation = if (isFocus) 2.dp else 0.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }

                if (effectiveStatus == DoseStatus.WARNING) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = colors.warn.copy(alpha = 0.24f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TomaClaraPillButton(
                            text = "La tomé",
                            onClick = { onMarkLate(dose.id) },
                            containerColor = colors.green,
                            contentColor = Color.White,
                            cornerRadius = 12.dp,
                            minHeight = 46.dp,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            leadingIcon = Icons.Rounded.Check,
                            modifier = Modifier.weight(0.92f)
                        )
                        TomaClaraPillButton(
                            text = "Ignorar alerta",
                            onClick = { onIgnoreWarning(dose.id) },
                            containerColor = colors.card,
                            contentColor = colors.text,
                            borderColor = colors.border,
                            cornerRadius = 12.dp,
                            minHeight = 46.dp,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            leadingIcon = Icons.Rounded.Close,
                            modifier = Modifier.weight(1.18f)
                        )
                    }
                }
            }
        }
    }
}
