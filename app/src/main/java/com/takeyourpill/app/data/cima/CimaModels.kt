package com.takeyourpill.app.data.cima

enum class CimaPhotoType {
    BOX,
    PILL,
    OTHER
}

data class CimaPhotoOption(
    val url: String,
    val type: CimaPhotoType,
    val label: String
)

data class CimaMedicationResult(
    val nationalCode: String,
    val registrationNumber: String,
    val name: String,
    val activeIngredient: String,
    val manufacturer: String,
    val pharmaceuticalForm: String,
    val doseAmount: String,
    val doseUnit: String,
    val photos: List<CimaPhotoOption>
) {
    /**
     * Auto-selected default photo: Caja (`BOX` / `materialas`) when available,
     * otherwise the first available CIMA photo.
     */
    val preferredPhotoUrl: String?
        get() = photos.firstOrNull { it.type == CimaPhotoType.BOX }?.url
            ?: photos.firstOrNull()?.url
}

sealed interface CimaResult<out T> {
    data class Success<T>(val data: T) : CimaResult<T>
    data class NotFound(val message: String) : CimaResult<Nothing>
    data class Error(val message: String) : CimaResult<Nothing>
}
