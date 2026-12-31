package com.takeyourpill.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PermissionsConfig(
    @SerialName("notificaciones")
    val notificaciones: Boolean = true,
    @SerialName("segundo_plano")
    val segundoPlano: Boolean = true,
    @SerialName("app_actions_voz")
    val appActionsVoz: Boolean = true,
    @SerialName("camara")
    val camara: Boolean = false
)

@Serializable
data class AppConfig(
    @SerialName("schema_version")
    val schemaVersion: String = "1.0.0",
    @SerialName("tema_modo")
    val temaModo: ThemeMode = ThemeMode.AUTO,
    @SerialName("inicio_modo_noche")
    val inicioModoNoche: String = "20:00",
    @SerialName("inicio_modo_dia")
    val inicioModoDia: String = "07:30",
    @SerialName("vista_predeterminada")
    val vistaPredeterminada: DefaultView = DefaultView.SPHERE,
    @SerialName("escala_texto")
    val escalaTexto: TextScaleMode = TextScaleMode.NORMAL,
    @SerialName("margen_alerta_min")
    val margenAlertaMin: Int = 15,
    @SerialName("posponer_min")
    val posponerMin: Int = 15,
    @SerialName("sincronizacion_nube")
    val sincronizacionNube: Boolean = false,
    @SerialName("ultima_copia")
    val ultimaCopia: String? = null,
    @SerialName("onboarding_completado")
    val onboardingCompletado: Boolean = false,
    @SerialName("permisos")
    val permisos: PermissionsConfig = PermissionsConfig()
)
