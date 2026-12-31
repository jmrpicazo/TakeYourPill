package com.takeyourpill.app.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.takeyourpill.app.data.model.PermissionsConfig
import com.takeyourpill.app.ui.OnboardingDataChoice
import com.takeyourpill.app.ui.components.TomaClaraCard
import com.takeyourpill.app.ui.components.TomaClaraPillButton
import com.takeyourpill.app.ui.components.TomaClaraSwitch
import com.takeyourpill.app.ui.theme.TomaClaraTheme

@Composable
fun OnboardingOverlay(
    step: Int,
    permissions: PermissionsConfig,
    dataChoice: OnboardingDataChoice,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onToggleAppActions: (Boolean) -> Unit,
    onToggleCamera: (Boolean) -> Unit,
    onSelectDataChoice: (OnboardingDataChoice) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TomaClaraTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.bg, colors.bgBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(22.dp)
    ) {
        // Top progress bar + counter + Omitir
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                (1..4).forEach { index ->
                    val width by animateDpAsState(
                        targetValue = if (index == step) 36.dp else 20.dp,
                        animationSpec = tween(200),
                        label = "obDotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            index == step -> colors.teal
                            index < step -> colors.green
                            else -> colors.track
                        },
                        animationSpec = tween(200),
                        label = "obDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }

            Text(
                text = "$step/4",
                color = colors.muted,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Omitir",
                color = colors.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSkip)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        // Main animated step body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideIn = slideInHorizontally(tween(220)) { if (forward) it / 4 else -it / 4 }
                    val slideOut = slideOutHorizontally(tween(180)) { if (forward) -it / 4 else it / 4 }
                    (fadeIn(tween(220)) + slideIn) togetherWith (fadeOut(tween(180)) + slideOut)
                },
                label = "onboardingStep"
            ) { currentStep ->
                when (currentStep) {
                    1 -> OnboardingStepWelcome()
                    2 -> OnboardingStepPermissions(
                        permissions = permissions,
                        onToggleNotifications = onToggleNotifications,
                        onToggleBackground = onToggleBackground,
                        onToggleAppActions = onToggleAppActions,
                        onToggleCamera = onToggleCamera
                    )
                    3 -> OnboardingStepInitialData(
                        selected = dataChoice,
                        onSelect = onSelectDataChoice
                    )
                    else -> OnboardingStepDone()
                }
            }
        }

        // Bottom navigation actions (52dp senior-friendly buttons)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 1) {
                TomaClaraPillButton(
                    text = "Atrás",
                    onClick = onPrev,
                    containerColor = colors.card,
                    contentColor = colors.text,
                    borderColor = colors.border,
                    minHeight = 52.dp,
                    fontSize = 16.sp,
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
                )
            }
            TomaClaraPillButton(
                text = if (step < 4) "Siguiente" else "Empezar",
                onClick = if (step < 4) onNext else onFinish,
                containerColor = colors.teal,
                contentColor = Color.White,
                minHeight = 52.dp,
                fontSize = 16.sp,
                elevation = 3.dp,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun OnboardingStepWelcome() {
    val colors = TomaClaraTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.tealSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = colors.teal,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Bienvenido a Take Your Pill",
            color = colors.text,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            lineHeight = 34.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Tu seguimiento de medicación es 100% local. Sin cuentas, sin nube y sin rastreo: tus datos nunca salen de tu teléfono.",
            color = colors.muted,
            fontSize = 16.sp,
            lineHeight = 24.sp
        )
    }
}

@Composable
private fun OnboardingStepPermissions(
    permissions: PermissionsConfig,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onToggleAppActions: (Boolean) -> Unit,
    onToggleCamera: (Boolean) -> Unit
) {
    val colors = TomaClaraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "Permisos esenciales",
            color = colors.text,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Activa lo que necesites para avisos, registro por voz o escaneo de cajas. Nunca pedimos ubicación.",
            color = colors.muted,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        TomaClaraCard {
            OnboardingPermissionRow(
                title = "Notificaciones",
                subtitle = "Recordatorios puntuales de toma",
                checked = permissions.notificaciones,
                onCheckedChange = onToggleNotifications
            )
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            OnboardingPermissionRow(
                title = "Segundo plano",
                subtitle = "Alertas siempre a tiempo",
                checked = permissions.segundoPlano,
                onCheckedChange = onToggleBackground
            )
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            OnboardingPermissionRow(
                title = "Voz (Gemini / Asistente)",
                subtitle = "Di «Ok Google, registra la toma»",
                checked = permissions.appActionsVoz,
                onCheckedChange = onToggleAppActions
            )
            HorizontalDivider(thickness = 1.dp, color = colors.border)
            OnboardingPermissionRow(
                title = "Cámara (opcional)",
                subtitle = "Escanear códigos de barras en Botiquín",
                checked = permissions.camara,
                onCheckedChange = onToggleCamera
            )
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = TomaClaraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                fontSize = 13.sp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        TomaClaraSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDescriptionText = title
        )
    }
}

@Composable
private fun OnboardingStepInitialData(
    selected: OnboardingDataChoice,
    onSelect: (OnboardingDataChoice) -> Unit
) {
    val colors = TomaClaraTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Carga inicial",
            color = colors.text,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Elige cómo prefieres empezar:",
            color = colors.muted,
            fontSize = 15.5.sp
        )
        Spacer(modifier = Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OnboardingChoiceCard(
                title = "Usar datos de ejemplo",
                subtitle = "4 tratamientos e historial de prueba",
                selected = selected == OnboardingDataChoice.SAMPLE,
                onClick = { onSelect(OnboardingDataChoice.SAMPLE) }
            )
            OnboardingChoiceCard(
                title = "Añadir mi primera toma",
                subtitle = "Empezar con el botiquín vacío",
                selected = selected == OnboardingDataChoice.EMPTY,
                onClick = { onSelect(OnboardingDataChoice.EMPTY) }
            )
        }
    }
}

@Composable
private fun OnboardingChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = TomaClaraTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (selected) colors.tealSoft else colors.card,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) colors.teal else colors.border
        ),
        shadowElevation = if (selected) 2.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = colors.muted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun OnboardingStepDone() {
    val colors = TomaClaraTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.greenSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "¡Todo listo!",
            color = colors.text,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Ya puedes registrar tus tomas desde la esfera diaria, revisar el calendario en Historial y gestionar tus copias desde Ajustes.",
            color = colors.muted,
            fontSize = 16.sp,
            lineHeight = 24.sp
        )
    }
}
