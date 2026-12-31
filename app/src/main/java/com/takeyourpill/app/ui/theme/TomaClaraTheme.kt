package com.takeyourpill.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class TomaClaraColors(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val subtle: Color,
    val text: Color,
    val muted: Color,
    val border: Color,
    val green: Color,
    val greenSoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val warnBorder: Color,
    val omitted: Color,
    val omittedSoft: Color,
    val track: Color,
    val navBg: Color,
    val toastBg: Color,
    val toastText: Color,
    val toastAction: Color,
    val danger: Color,
    val dangerSoft: Color
)

val DayTomaClaraColors = TomaClaraColors(
    isDark = false,
    bg = Color(0xFFF6F7F3),
    card = Color(0xFFFFFFFF),
    subtle = Color(0xFFEDF1EC),
    text = Color(0xFF1A211E),
    muted = Color(0xFF5B6660),
    border = Color(0xFFE0E5DF),
    green = Color(0xFF2E9E6B),
    greenSoft = Color(0xFFE5F6EE),
    teal = Color(0xFF2A7B9B),
    tealSoft = Color(0xFFE6F2F7),
    warn = Color(0xFFD97706),
    warnSoft = Color(0xFFFEF3C7),
    warnBorder = Color(0xFFF59E0B),
    omitted = Color(0xFF64748B),
    omittedSoft = Color(0xFFF1F5F9),
    track = Color(0xFFDDE3DE),
    navBg = Color(0xF5FFFFFF),
    toastBg = Color(0xFF1A211E),
    toastText = Color(0xFFF6F7F3),
    toastAction = Color(0xFF5AD19A),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEE2E2)
)

val NightTomaClaraColors = TomaClaraColors(
    isDark = true,
    bg = Color(0xFF10171A),
    card = Color(0xFF182226),
    subtle = Color(0xFF202D32),
    text = Color(0xFFECF2F0),
    muted = Color(0xFF9BA9A4),
    border = Color(0xFF27353B),
    green = Color(0xFF3BC084),
    greenSoft = Color(0x293BC084),
    teal = Color(0xFF47A3C7),
    tealSoft = Color(0x2E47A3C7),
    warn = Color(0xFFF59E0B),
    warnSoft = Color(0x29F59E0B),
    warnBorder = Color(0x73F59E0B),
    omitted = Color(0xFF94A3B8),
    omittedSoft = Color(0x2494A3B8),
    track = Color(0xFF2A383E),
    navBg = Color(0xF5182226),
    toastBg = Color(0xFFECF2F0),
    toastText = Color(0xFF10171A),
    toastAction = Color(0xFF2A7B9B),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0x33DC2626)
)

val LocalTomaClaraColors = staticCompositionLocalOf { DayTomaClaraColors }

object TomaClaraTheme {
    val colors: TomaClaraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTomaClaraColors.current
}

private val TomaClaraTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun TomaClaraTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) NightTomaClaraColors else DayTomaClaraColors
    val animSpec = tween<Color>(durationMillis = 220)

    val bg by animateColorAsState(target.bg, animSpec, label = "bg")
    val card by animateColorAsState(target.card, animSpec, label = "card")
    val subtle by animateColorAsState(target.subtle, animSpec, label = "subtle")
    val text by animateColorAsState(target.text, animSpec, label = "text")
    val muted by animateColorAsState(target.muted, animSpec, label = "muted")
    val border by animateColorAsState(target.border, animSpec, label = "border")
    val green by animateColorAsState(target.green, animSpec, label = "green")
    val greenSoft by animateColorAsState(target.greenSoft, animSpec, label = "greenSoft")
    val teal by animateColorAsState(target.teal, animSpec, label = "teal")
    val tealSoft by animateColorAsState(target.tealSoft, animSpec, label = "tealSoft")
    val warn by animateColorAsState(target.warn, animSpec, label = "warn")
    val warnSoft by animateColorAsState(target.warnSoft, animSpec, label = "warnSoft")
    val warnBorder by animateColorAsState(target.warnBorder, animSpec, label = "warnBorder")
    val omitted by animateColorAsState(target.omitted, animSpec, label = "omitted")
    val omittedSoft by animateColorAsState(target.omittedSoft, animSpec, label = "omittedSoft")
    val track by animateColorAsState(target.track, animSpec, label = "track")
    val navBg by animateColorAsState(target.navBg, animSpec, label = "navBg")

    val animatedPalette = target.copy(
        bg = bg,
        card = card,
        subtle = subtle,
        text = text,
        muted = muted,
        border = border,
        green = green,
        greenSoft = greenSoft,
        teal = teal,
        tealSoft = tealSoft,
        warn = warn,
        warnSoft = warnSoft,
        warnBorder = warnBorder,
        omitted = omitted,
        omittedSoft = omittedSoft,
        track = track,
        navBg = navBg
    )

    val materialColors = if (darkTheme) {
        darkColorScheme(
            primary = animatedPalette.teal,
            onPrimary = Color.White,
            secondary = animatedPalette.green,
            background = animatedPalette.bg,
            onBackground = animatedPalette.text,
            surface = animatedPalette.card,
            onSurface = animatedPalette.text,
            surfaceVariant = animatedPalette.subtle,
            onSurfaceVariant = animatedPalette.muted,
            outline = animatedPalette.border
        )
    } else {
        lightColorScheme(
            primary = animatedPalette.teal,
            onPrimary = Color.White,
            secondary = animatedPalette.green,
            background = animatedPalette.bg,
            onBackground = animatedPalette.text,
            surface = animatedPalette.card,
            onSurface = animatedPalette.text,
            surfaceVariant = animatedPalette.subtle,
            onSurfaceVariant = animatedPalette.muted,
            outline = animatedPalette.border
        )
    }

    CompositionLocalProvider(LocalTomaClaraColors provides animatedPalette) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = TomaClaraTypography,
            content = content
        )
    }
}
