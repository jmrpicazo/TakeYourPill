package com.takeyourpill.app.data.cima

import com.takeyourpill.app.domain.DoseFormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Serializable
internal data class CimaSearchResponseDto(
    val totalFilas: Int = 0,
    val pagina: Int = 1,
    val tamanioPagina: Int = 0,
    val resultados: List<CimaMedicationDto> = emptyList()
)

@Serializable
internal data class CimaMedicationDto(
    val nregistro: String = "",
    val nombre: String = "",
    val pactivos: String = "",
    val labtitular: String = "",
    val labcomercializador: String = "",
    val dosis: String = "",
    val formaFarmaceutica: CimaNamedItemDto? = null,
    val formaFarmaceuticaSimplificada: CimaNamedItemDto? = null,
    val principiosActivos: List<CimaActiveIngredientDto> = emptyList(),
    val presentaciones: List<CimaPresentationDto> = emptyList(),
    val fotos: List<CimaPhotoDto> = emptyList()
)

@Serializable
internal data class CimaNamedItemDto(
    val id: Int = 0,
    val nombre: String = ""
)

@Serializable
internal data class CimaActiveIngredientDto(
    val id: Int = 0,
    val codigo: String = "",
    val nombre: String = "",
    val cantidad: String = "",
    val unidad: String = ""
)

@Serializable
internal data class CimaPresentationDto(
    val cn: String = "",
    val nombre: String = ""
)

@Serializable
internal data class CimaPhotoDto(
    val tipo: String = "",
    val url: String = "",
    val fecha: Long = 0L
)

/**
 * Read-only REST client for the official Spanish AEMPS CIMA catalog
 * (`https://cima.aemps.es/cima/rest/`).
 *
 * Privacy guarantee: only sends the queried national code or medication name in GET requests;
 * zero user treatments, schedules, logs, or identifiers are ever transmitted.
 */
class CimaApiClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val minRequestIntervalMs: Long = 350L
) : CimaRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val rateLimitMutex = Mutex()
    private var lastNetworkCallMs = 0L

    private val cnCache = ConcurrentHashMap<String, CimaMedicationResult>()
    private val nregCache = ConcurrentHashMap<String, CimaMedicationResult>()
    private val searchCache = ConcurrentHashMap<String, List<CimaMedicationResult>>()
    private val imageCache = ConcurrentHashMap<String, ByteArray>()

    override suspend fun lookupByNationalCode(cn6: String): CimaResult<CimaMedicationResult> {
        val cleanCn = cn6.filter { it.isDigit() }.take(6)
        if (cleanCn.length != 6) {
            return CimaResult.NotFound("Código Nacional no válido.")
        }
        cnCache[cleanCn]?.let { return CimaResult.Success(it) }

        return withContext(Dispatchers.IO) {
            when (val http = fetchJson("$baseUrl/medicamento?cn=$cleanCn")) {
                is HttpFetchResult.Ok -> {
                    if (http.body.isBlank()) {
                        CimaResult.NotFound("No se encontró ningún medicamento con CN $cleanCn en CIMA.")
                    } else {
                        runCatching {
                            val dto = json.decodeFromString(CimaMedicationDto.serializer(), http.body)
                            val mapped = mapDto(dto, fallbackCn = cleanCn)
                            cnCache[cleanCn] = mapped
                            if (mapped.registrationNumber.isNotBlank()) {
                                nregCache[mapped.registrationNumber] = mapped
                            }
                            CimaResult.Success(mapped)
                        }.getOrElse {
                            CimaResult.Error("No se pudo interpretar la respuesta de CIMA.")
                        }
                    }
                }
                is HttpFetchResult.EmptyOrNotFound -> {
                    CimaResult.NotFound("No se encontró ningún medicamento con CN $cleanCn en CIMA.")
                }
                is HttpFetchResult.RateLimited -> {
                    CimaResult.Error("CIMA está ocupado en este momento. Inténtalo de nuevo en unos segundos.")
                }
                is HttpFetchResult.Failure -> {
                    CimaResult.Error(http.message)
                }
            }
        }
    }

    override suspend fun lookupByRegistrationNumber(nregistro: String): CimaResult<CimaMedicationResult> {
        val cleanNreg = nregistro.trim()
        if (cleanNreg.isEmpty()) {
            return CimaResult.NotFound("Número de registro no válido.")
        }
        nregCache[cleanNreg]?.let { return CimaResult.Success(it) }

        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(cleanNreg, "UTF-8")
            when (val http = fetchJson("$baseUrl/medicamento?nregistro=$encoded")) {
                is HttpFetchResult.Ok -> {
                    if (http.body.isBlank()) {
                        CimaResult.NotFound("No se encontró detalle del medicamento en CIMA.")
                    } else {
                        runCatching {
                            val dto = json.decodeFromString(CimaMedicationDto.serializer(), http.body)
                            val mapped = mapDto(dto, fallbackCn = "")
                            nregCache[cleanNreg] = mapped
                            if (mapped.nationalCode.length == 6) {
                                cnCache[mapped.nationalCode] = mapped
                            }
                            CimaResult.Success(mapped)
                        }.getOrElse {
                            CimaResult.Error("No se pudo interpretar el detalle del medicamento.")
                        }
                    }
                }
                is HttpFetchResult.EmptyOrNotFound -> {
                    CimaResult.NotFound("No se encontró detalle del medicamento en CIMA.")
                }
                is HttpFetchResult.RateLimited -> {
                    CimaResult.Error("CIMA está ocupado en este momento. Inténtalo de nuevo en unos segundos.")
                }
                is HttpFetchResult.Failure -> {
                    CimaResult.Error(http.message)
                }
            }
        }
    }

    override suspend fun searchByName(query: String): CimaResult<List<CimaMedicationResult>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            return CimaResult.Error("Escribe al menos 2 caracteres para buscar en CIMA.")
        }
        val cacheKey = trimmed.lowercase(Locale.ROOT)
        searchCache[cacheKey]?.let { return CimaResult.Success(it) }

        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            when (val http = fetchJson("$baseUrl/medicamentos?nombre=$encoded")) {
                is HttpFetchResult.Ok -> {
                    runCatching {
                        val response = json.decodeFromString(CimaSearchResponseDto.serializer(), http.body)
                        val mapped = response.resultados
                            .take(12)
                            .map { mapDto(it, fallbackCn = "") }
                        if (mapped.isEmpty()) {
                            CimaResult.NotFound("Sin resultados en CIMA para «$trimmed».")
                        } else {
                            searchCache[cacheKey] = mapped
                            CimaResult.Success(mapped)
                        }
                    }.getOrElse {
                        CimaResult.Error("No se pudieron leer los resultados de CIMA.")
                    }
                }
                is HttpFetchResult.EmptyOrNotFound -> {
                    CimaResult.NotFound("Sin resultados en CIMA para «$trimmed».")
                }
                is HttpFetchResult.RateLimited -> {
                    CimaResult.Error("CIMA está ocupado en este momento. Inténtalo de nuevo en unos segundos.")
                }
                is HttpFetchResult.Failure -> {
                    CimaResult.Error(http.message)
                }
            }
        }
    }

    override suspend fun downloadImageBytes(url: String): ByteArray? {
        val safeUrl = normalizeHttpsUrl(url) ?: return null
        imageCache[safeUrl]?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(safeUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", USER_AGENT)
                    instanceFollowRedirects = true
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val out = ByteArrayOutputStream()
                    conn.inputStream.use { input ->
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            total += read
                            if (total > MAX_IMAGE_BYTES) return@runCatching null
                            out.write(buffer, 0, read)
                        }
                    }
                    val bytes = out.toByteArray()
                    if (bytes.isNotEmpty()) {
                        imageCache[safeUrl] = bytes
                        bytes
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }

    private suspend fun fetchJson(urlString: String): HttpFetchResult {
        if (minRequestIntervalMs > 0L) {
            rateLimitMutex.withLock {
                val now = System.currentTimeMillis()
                val elapsed = now - lastNetworkCallMs
                if (lastNetworkCallMs > 0L && elapsed < minRequestIntervalMs) {
                    delay(minRequestIntervalMs - elapsed)
                }
                lastNetworkCallMs = System.currentTimeMillis()
            }
        }

        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                when (val code = conn.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        if (body.isBlank()) HttpFetchResult.EmptyOrNotFound else HttpFetchResult.Ok(body)
                    }
                    HttpURLConnection.HTTP_NO_CONTENT,
                    HttpURLConnection.HTTP_NOT_FOUND -> HttpFetchResult.EmptyOrNotFound
                    429 -> HttpFetchResult.RateLimited
                    else -> HttpFetchResult.Failure("Error al consultar CIMA (HTTP $code).")
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            HttpFetchResult.Failure("Sin conexión con CIMA. Puedes introducir los datos manualmente.")
        }
    }

    internal fun parseSingleMedicationJson(jsonString: String, fallbackCn: String = ""): CimaMedicationResult {
        val dto = json.decodeFromString(CimaMedicationDto.serializer(), jsonString)
        return mapDto(dto, fallbackCn)
    }

    internal fun parseSearchResponseJson(jsonString: String): List<CimaMedicationResult> {
        val response = json.decodeFromString(CimaSearchResponseDto.serializer(), jsonString)
        return response.resultados.map { mapDto(it, fallbackCn = "") }
    }

    private fun mapDto(dto: CimaMedicationDto, fallbackCn: String): CimaMedicationResult {
        val resolvedCn = fallbackCn.ifBlank {
            dto.presentaciones.firstOrNull { it.cn.isNotBlank() }?.cn?.filter { it.isDigit() }?.take(6).orEmpty()
        }
        val activeIngredient = dto.pactivos.trim().ifBlank {
            dto.principiosActivos
                .map { it.nombre.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(" + ")
        }.let(::formatReadableLabel)

        val manufacturer = dto.labtitular.trim()
            .ifBlank { dto.labcomercializador.trim() }
            .let(::formatManufacturerName)

        val pharmaceuticalForm = dto.formaFarmaceuticaSimplificada?.nombre?.trim()
            .orEmpty()
            .ifBlank { dto.formaFarmaceutica?.nombre?.trim().orEmpty() }
            .let(::formatReadableLabel)

        val (doseAmount, doseUnit) = extractDoseAndUnit(dto)

        val orderedPhotos = dto.fotos
            .mapNotNull { photo ->
                val safeUrl = normalizeHttpsUrl(photo.url) ?: return@mapNotNull null
                val type = when (photo.tipo.trim().lowercase(Locale.ROOT)) {
                    "materialas" -> CimaPhotoType.BOX
                    "formafarmac" -> CimaPhotoType.PILL
                    else -> CimaPhotoType.OTHER
                }
                val label = when (type) {
                    CimaPhotoType.BOX -> "Caja"
                    CimaPhotoType.PILL -> "Pastilla"
                    CimaPhotoType.OTHER -> "Foto"
                }
                CimaPhotoOption(url = safeUrl, type = type, label = label)
            }
            .distinctBy { it.url }
            .sortedBy { photo ->
                when (photo.type) {
                    CimaPhotoType.BOX -> 0
                    CimaPhotoType.PILL -> 1
                    CimaPhotoType.OTHER -> 2
                }
            }

        return CimaMedicationResult(
            nationalCode = resolvedCn,
            registrationNumber = dto.nregistro.trim(),
            name = formatMedicationDisplayName(dto.nombre),
            activeIngredient = activeIngredient,
            manufacturer = manufacturer,
            pharmaceuticalForm = pharmaceuticalForm,
            doseAmount = doseAmount,
            doseUnit = doseUnit,
            photos = orderedPhotos
        )
    }

    private fun extractDoseAndUnit(dto: CimaMedicationDto): Pair<String, String> {
        val rawDosis = dto.dosis.trim()
        if (rawDosis.isNotEmpty()) {
            val (amt, unit) = DoseFormatUtils.parseDose(rawDosis)
            if (amt.isNotEmpty() && amt.first().isDigit()) {
                return amt to unit
            }
        }
        val firstIngredient = dto.principiosActivos.firstOrNull { it.cantidad.isNotBlank() }
        if (firstIngredient != null) {
            val amount = firstIngredient.cantidad.trim().replace(',', '.')
            val unit = DoseFormatUtils.matchCanonicalUnit(firstIngredient.unidad)
            if (amount.isNotEmpty() && amount.first().isDigit()) {
                return amount to unit
            }
        }
        // Fallback: try extracting numeric dose directly from the medication name (e.g. "600 mg", "1 g")
        val nameMatch = DOSE_IN_NAME_REGEX.find(dto.nombre)
        if (nameMatch != null) {
            val amount = nameMatch.groupValues[1].replace(',', '.')
            val unit = DoseFormatUtils.matchCanonicalUnit(nameMatch.groupValues[2])
            return amount to unit
        }
        return "" to "mg"
    }

    private fun normalizeHttpsUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val normalized = if (trimmed.startsWith("http://cima.aemps.es/", ignoreCase = true)) {
            "https://" + trimmed.substring("http://".length)
        } else {
            trimmed
        }
        return if (normalized.startsWith("https://", ignoreCase = true)) normalized else null
    }

    private fun formatMedicationDisplayName(rawName: String): String {
        val clean = rawName.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return ""
        return clean.split(" ").joinToString(" ") { token ->
            val lower = token.lowercase(Locale.ROOT)
            when {
                lower in PRESERVED_LOWER_UNITS -> lower
                lower == "ui" || lower == "u.i." -> "UI"
                lower == "efg" -> "EFG"
                lower in PREPOSITIONS -> lower
                token.any { it.isDigit() } -> token.lowercase(Locale.ROOT)
                else -> lower.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(SPANISH_LOCALE) else ch.toString()
                }
            }
        }.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(SPANISH_LOCALE) else ch.toString()
        }
    }

    private fun formatReadableLabel(raw: String): String {
        val clean = raw.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return ""
        val lower = clean.lowercase(SPANISH_LOCALE)
        return lower.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(SPANISH_LOCALE) else ch.toString()
        }
    }

    private fun formatManufacturerName(raw: String): String {
        val clean = raw.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return ""
        return clean.split(" ").joinToString(" ") { token ->
            val upper = token.uppercase(SPANISH_LOCALE)
            when {
                upper in LEGAL_SUFFIXES -> upper
                token.lowercase(SPANISH_LOCALE) in PREPOSITIONS -> token.lowercase(SPANISH_LOCALE)
                else -> token.lowercase(SPANISH_LOCALE).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(SPANISH_LOCALE) else ch.toString()
                }
            }
        }
    }

    private sealed interface HttpFetchResult {
        data class Ok(val body: String) : HttpFetchResult
        data object EmptyOrNotFound : HttpFetchResult
        data object RateLimited : HttpFetchResult
        data class Failure(val message: String) : HttpFetchResult
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://cima.aemps.es/cima/rest"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 10_000
        private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
        private const val USER_AGENT = "TakeYourPill-Android/1.3.0"
        private val SPANISH_LOCALE = Locale("es", "ES")
        private val PRESERVED_LOWER_UNITS = setOf("mg", "g", "ml", "mcg", "mg/ml", "mcg/ml", "mg/g")
        private val PREPOSITIONS = setOf("de", "del", "con", "en", "y", "a", "al", "la", "el", "los", "las", "para")
        private val LEGAL_SUFFIXES = setOf("S.A.", "S.L.", "S.L.U.", "S.A.U.", "GMBH", "LTD", "B.V.")
        private val DOSE_IN_NAME_REGEX = Regex("\\b(\\d+(?:[.,]\\d+)?)\\s*(mg/ml|mg|mcg|µg|g|ml|ui|u\\.i\\.)\\b", RegexOption.IGNORE_CASE)
    }
}
