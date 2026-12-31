package com.takeyourpill.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class DoseStatus(val dbValue: String) {
    @SerialName("pending")
    PENDING("pending"),

    @SerialName("completed")
    COMPLETED("completed"),

    @SerialName("warning")
    WARNING("warning"),

    @SerialName("ignored")
    IGNORED("ignored"),

    @SerialName("omitted")
    OMITTED("omitted");

    companion object {
        fun fromDbValue(value: String): DoseStatus =
            entries.firstOrNull { it.dbValue == value } ?: PENDING
    }
}

@Serializable
enum class BackupType(val dbValue: String) {
    @SerialName("zip")
    ZIP("zip"),

    @SerialName("csv")
    CSV("csv");

    companion object {
        fun fromDbValue(value: String): BackupType =
            entries.firstOrNull { it.dbValue == value } ?: ZIP
    }
}

@Serializable
enum class ThemeMode(val wireValue: String) {
    @SerialName("auto")
    AUTO("auto"),

    @SerialName("day")
    DAY("day"),

    @SerialName("night")
    NIGHT("night")
}

@Serializable
enum class DefaultView(val wireValue: String) {
    @SerialName("sphere")
    SPHERE("sphere"),

    @SerialName("timeline")
    TIMELINE("timeline")
}

@Serializable
enum class TextScaleMode(val wireValue: String, val scaleFactor: Float) {
    @SerialName("normal")
    NORMAL("normal", 1.0f),

    @SerialName("large")
    LARGE("large", 1.12f),

    @SerialName("extra_large")
    EXTRA_LARGE("extra_large", 1.24f)
}
