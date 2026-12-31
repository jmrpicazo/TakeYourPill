package com.takeyourpill.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.model.DefaultView
import com.takeyourpill.app.ui.AppTab
import com.takeyourpill.app.ui.ToastState
import com.takeyourpill.app.ui.theme.TomaClaraTheme

@Composable
fun TomaClaraCard(
    modifier: Modifier = Modifier,
    containerColor: Color = TomaClaraTheme.colors.card,
    borderColor: Color = TomaClaraTheme.colors.border,
    cornerRadius: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (TomaClaraTheme.colors.isDark) 2.dp else 1.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        color = TomaClaraTheme.colors.muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.7.sp,
        modifier = modifier
    )
}

enum class BadgeStyle {
    GREEN,
    TEAL,
    WARN,
    OMITTED,
    PENDING
}

@Composable
fun StatusBadge(
    text: String,
    style: BadgeStyle,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val (bg, fg, border) = when (style) {
        BadgeStyle.GREEN -> Triple(colors.greenSoft, colors.green, null)
        BadgeStyle.TEAL -> Triple(colors.tealSoft, colors.teal, null)
        BadgeStyle.WARN -> Triple(colors.warnSoft, colors.warn, colors.warnBorder)
        BadgeStyle.OMITTED -> Triple(colors.omittedSoft, colors.omitted, null)
        BadgeStyle.PENDING -> Triple(colors.subtle, colors.muted, null)
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .then(
                if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun TomaClaraSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = TomaClaraTheme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.teal else colors.track,
        animationSpec = tween(180),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = tween(180),
        label = "switchThumb"
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(CircleShape)
            .background(trackColor)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Switch
                selected = checked
            }
            .then(
                if (enabled && onCheckedChange != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onCheckedChange(!checked) }
                } else {
                    Modifier
                }
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.subtle)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selectedOption
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.card else Color.Transparent,
                animationSpec = tween(180),
                label = "segBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.text else colors.muted,
                animationSpec = tween(180),
                label = "segFg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (isSelected) Modifier.shadow(1.dp, RoundedCornerShape(9.dp)) else Modifier
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .clickable { onOptionSelected(value) }
                    .semantics {
                        selected = isSelected
                        role = Role.Tab
                    }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AppTopHeader(
    activeTab: AppTab,
    todayHeaderTitle: String,
    hoyView: DefaultView,
    isDarkTheme: Boolean,
    onSelectHoyView: (DefaultView) -> Unit,
    onToggleQuickTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val title = when (activeTab) {
        AppTab.HOY -> todayHeaderTitle
        AppTab.BOTIQUIN -> "Botiquín"
        AppTab.HISTORIAL -> "Historial"
        AppTab.AJUSTES -> "Ajustes"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (activeTab == AppTab.AJUSTES) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(36.dp)
                        .offset(x = (-6).dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = colors.muted
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = title,
                color = colors.text,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (activeTab != AppTab.AJUSTES) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (activeTab == AppTab.HOY) {
                    ViewModePill(
                        hoyView = hoyView,
                        onSelectHoyView = onSelectHoyView
                    )
                    IconButton(
                        onClick = onToggleQuickTheme,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Cambiar tema",
                            tint = if (isDarkTheme) Color(0xFFF59E0B) else colors.muted,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Ajustes",
                        tint = colors.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewModePill(
    hoyView: DefaultView,
    onSelectHoyView: (DefaultView) -> Unit
) {
    val colors = TomaClaraTheme.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.card)
            .border(1.dp, colors.border, CircleShape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillToggleButton(
            icon = Icons.Outlined.RadioButtonUnchecked,
            contentDescriptionText = "Vista Esfera",
            active = hoyView == DefaultView.SPHERE,
            onClick = { onSelectHoyView(DefaultView.SPHERE) }
        )
        PillToggleButton(
            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
            contentDescriptionText = "Vista Línea temporal",
            active = hoyView == DefaultView.TIMELINE,
            onClick = { onSelectHoyView(DefaultView.TIMELINE) }
        )
    }
}

@Composable
private fun PillToggleButton(
    icon: ImageVector,
    contentDescriptionText: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    Box(
        modifier = Modifier
            .size(width = 30.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (active) colors.tealSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = contentDescriptionText
                selected = active
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) colors.teal else colors.muted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun AppBottomNavBar(
    activeTab: AppTab,
    totalWarnings: Int,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.navBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BottomNavItem(
                label = "Hoy",
                icon = Icons.Outlined.CalendarToday,
                selected = activeTab == AppTab.HOY,
                badgeCount = 0,
                onClick = { onSelectTab(AppTab.HOY) },
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                label = "Botiquín",
                icon = Icons.Outlined.MedicalServices,
                selected = activeTab == AppTab.BOTIQUIN,
                badgeCount = 0,
                onClick = { onSelectTab(AppTab.BOTIQUIN) },
                modifier = Modifier.weight(1f)
            )
            BottomNavItem(
                label = "Historial",
                icon = Icons.Outlined.History,
                selected = activeTab == AppTab.HISTORIAL,
                badgeCount = totalWarnings,
                onClick = { onSelectTab(AppTab.HISTORIAL) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    val tint by animateColorAsState(
        targetValue = if (selected) colors.teal else colors.muted,
        animationSpec = tween(180),
        label = "navTint"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) colors.tealSoft else Color.Transparent,
        animationSpec = tween(180),
        label = "navPill"
    )

    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .semantics {
                this.selected = selected
                role = Role.Tab
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 30.dp)
                .clip(CircleShape)
                .background(pillBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-6).dp, y = 1.dp)
                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                        .clip(CircleShape)
                        .background(colors.warn)
                        .border(2.dp, colors.card, CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun TomaClaraToastBanner(
    toast: ToastState?,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        if (toast != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.toastBg,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = toast.message,
                        color = colors.toastText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    if (toast.canUndo) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Deshacer",
                            color = colors.toastAction,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onUndo)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TomaClaraPillButton(
    text: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    cornerRadius: Dp = 999.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    leadingIcon: ImageVector? = null
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = contentColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
