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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.model.TextScaleMode

@Immutable
data class TomaClaraColors(
    val isDark: Boolean,
    val bg: Color,
    val bgBottom: Color,
    val card: Color,
    val dialSurface: Color,
    val dialBorder: Color,
    val subtle: Color,
    val text: Color,
    val muted: Color,
    val border: Color,
    val green: Color,
    val greenBright: Color,
    val greenSoft: Color,
    val teal: Color,
    val tealBright: Color,
    val tealSoft: Color,
    val warn: Color,
    val warnBright: Color,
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
    val dangerSoft: Color,
    val medallionBlueBg: Color,
    val medallionBlueFg: Color,
    val medallionPeachBg: Color,
    val medallionPeachFg: Color,
    val medallionSageBg: Color,
    val medallionSageFg: Color,
    val medallionLavenderBg: Color,
    val medallionLavenderFg: Color
)

val DayTomaClaraColors = TomaClaraColors(
    isDark = false,
    bg = Color(0xFFF7F5EF),
    bgBottom = Color(0xFFEEF2EC),
    card = Color(0xFFFFFFFF),
    dialSurface = Color(0xFFFCFBF8),
    dialBorder = Color(0xFFE7E5DC),
    subtle = Color(0xFFECEFE9),
    text = Color(0xFF17201C),
    muted = Color(0xFF4B5751),
    border = Color(0xFFDFE4DD),
    green = Color(0xFF239463),
    greenBright = Color(0xFF3CC285),
    greenSoft = Color(0xFFE3F5EC),
    teal = Color(0xFF1E6F91),
    tealBright = Color(0xFF3CA0C4),
    tealSoft = Color(0xFFE4F1F7),
    warn = Color(0xFFC96B05),
    warnBright = Color(0xFFF59E0B),
    warnSoft = Color(0xFFFEF2CC),
    warnBorder = Color(0xFFF2A422),
    omitted = Color(0xFF5A6A80),
    omittedSoft = Color(0xFFEDF2F7),
    track = Color(0xFFDCDFD6),
    navBg = Color(0xFAFFFFFF),
    toastBg = Color(0xFF17201C),
    toastText = Color(0xFFF7F5EF),
    toastAction = Color(0xFF5AD19A),
    danger = Color(0xFFCC2929),
    dangerSoft = Color(0xFFFEE2E2),
    medallionBlueBg = Color(0xFFE3F0F8),
    medallionBlueFg = Color(0xFF1E6F91),
    medallionPeachBg = Color(0xFFFCEBE2),
    medallionPeachFg = Color(0xFFC25B3A),
    medallionSageBg = Color(0xFFE2F4EA),
    medallionSageFg = Color(0xFF239463),
    medallionLavenderBg = Color(0xFFEEEAF9),
    medallionLavenderFg = Color(0xFF644FA8)
)

val NightTomaClaraColors = TomaClaraColors(
    isDark = true,
    bg = Color(0xFF0C1418),
    bgBottom = Color(0xFF122026),
    card = Color(0xFF172328),
    dialSurface = Color(0xFF152228),
    dialBorder = Color(0xFF263941),
    subtle = Color(0xFF1F2E34),
    text = Color(0xFFF0F5F3),
    muted = Color(0xFFA6B5B0),
    border = Color(0xFF273940),
    green = Color(0xFF3CC285),
    greenBright = Color(0xFF5BE0A1),
    greenSoft = Color(0x2B3CC285),
    teal = Color(0xFF47A7CC),
    tealBright = Color(0xFF6AC5E8),
    tealSoft = Color(0x3047A7CC),
    warn = Color(0xFFF5A31A),
    warnBright = Color(0xFFFBBF24),
    warnSoft = Color(0x2DF5A31A),
    warnBorder = Color(0x7AF5A31A),
    omitted = Color(0xFF9FB0C4),
    omittedSoft = Color(0x269FB0C4),
    track = Color(0xFF283A42),
    navBg = Color(0xFA142025),
    toastBg = Color(0xFFF0F5F3),
    toastText = Color(0xFF0C1418),
    toastAction = Color(0xFF1E6F91),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0x33DC2626),
    medallionBlueBg = Color(0x2B47A7CC),
    medallionBlueFg = Color(0xFF6AC5E8),
    medallionPeachBg = Color(0x2BE88B6A),
    medallionPeachFg = Color(0xFFF2A689),
    medallionSageBg = Color(0x2B3CC285),
    medallionSageFg = Color(0xFF5BE0A1),
    medallionLavenderBg = Color(0x2B9D86E3),
    medallionLavenderFg = Color(0xFFBBA9F2)
)

val LocalTomaClaraColors = compositionLocalOf { DayTomaClaraColors }

object TomaClaraTheme {
    val colors: TomaClaraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTomaClaraColors.current
}

private val TomaClaraTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 22.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.7.sp
    )
)

@Composable
fun TomaClaraTheme(
    darkTheme: Boolean = false,
    textScaleMode: TextScaleMode = TextScaleMode.NORMAL,
    content: @Composable () -> Unit
) {
    val target = if (darkTheme) NightTomaClaraColors else DayTomaClaraColors
    val animSpec = tween<Color>(durationMillis = 240)

    val bg by animateColorAsState(target.bg, animSpec, label = "bg")
    val bgBottom by animateColorAsState(target.bgBottom, animSpec, label = "bgBottom")
    val card by animateColorAsState(target.card, animSpec, label = "card")
    val dialSurface by animateColorAsState(target.dialSurface, animSpec, label = "dialSurface")
    val dialBorder by animateColorAsState(target.dialBorder, animSpec, label = "dialBorder")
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
        bgBottom = bgBottom,
        card = card,
        dialSurface = dialSurface,
        dialBorder = dialBorder,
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

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * textScaleMode.scaleFactor).coerceAtMost(1.6f)
    )

    CompositionLocalProvider(
        LocalTomaClaraColors provides animatedPalette,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = TomaClaraTypography,
            content = content
        )
    }
}
