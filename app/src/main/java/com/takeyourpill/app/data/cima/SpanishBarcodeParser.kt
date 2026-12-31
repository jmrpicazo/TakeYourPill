package com.takeyourpill.app.data.cima

enum class SpanishBarcodeFormat {
    EAN_13_CN,
    GS1_DATAMATRIX_NTIN,
    GS1_DATAMATRIX_AI_712,
    MANUAL_CN
}

data class SpanishBarcodeResult(
    val nationalCode: String,
    val rawValue: String,
    val format: SpanishBarcodeFormat,
    val batchNumber: String? = null,
    val expiryDate: String? = null
)

/**
 * Parses Spanish pharmaceutical barcodes (AEMPS / SEVeM) and manual Código Nacional (CN) strings
 * into the canonical 6-digit Código Nacional expected by CIMA REST API (`?cn={6-digits}`).
 *
 * Supported formats:
 * - EAN-13 linear barcode: `847000<CN6><checkDigit>` (13 digits)
 * - GS1 DataMatrix 2D (FMD) with Spanish NTIN in AI (01): `0847000<CN6><checkDigit>`
 * - GS1 DataMatrix 2D (FMD) with manufacturer GTIN in AI (01) + Spanish NHRN in AI (712): `<CN6><checkDigit>`
 * - Manual CN entry: `672723`, `672723.2`, `672723-2`, or `6727232`
 */
object SpanishBarcodeParser {

    private const val GS = '\u001D'
    private val EAN13_CN_REGEX = Regex("^847000(\\d{6})(\\d)$")
    private val NTIN_SPANISH_REGEX = Regex("^0847000(\\d{6})\\d$")
    private val MANUAL_CN_REGEX = Regex("^(\\d{6})(?:[.\\-\\s]?\\d)?$")
    private val PARENTHESIZED_AI_REGEX = Regex("\\((\\d{2,4})\\)([^()]+)")
    private val FALLBACK_GS_712_REGEX = Regex("(?:^|\\u001D)712(\\d{6})\\d?(?:\\u001D|$)")
    private val FALLBACK_NTIN_REGEX = Regex("(?:^|\\u001D)010847000(\\d{6})\\d")

    /**
     * Parses a scanned camera barcode value (EAN-13 or GS1 DataMatrix 2D).
     * Returns null if the code does not correspond to a recognized Spanish pharmaceutical code.
     */
    fun parseScannedBarcode(rawValue: String): SpanishBarcodeResult? {
        val cleaned = stripSymbologyPrefix(rawValue.trim())
        if (cleaned.isEmpty()) return null

        // 1. Linear EAN-13 starting with Spanish pharma prefix 847000
        val digitsOnly = cleaned.filter { it.isDigit() }
        if (cleaned.length == 13 && digitsOnly.length == 13) {
            val eanMatch = EAN13_CN_REGEX.matchEntire(cleaned)
            if (eanMatch != null) {
                return SpanishBarcodeResult(
                    nationalCode = eanMatch.groupValues[1],
                    rawValue = rawValue,
                    format = SpanishBarcodeFormat.EAN_13_CN
                )
            }
        }

        // 2. Human-readable parenthesized GS1 string: (01)0847000... or (01)...(712)...
        if (cleaned.contains("(01)") || cleaned.contains("(712)")) {
            parseParenthesizedGs1(cleaned, rawValue)?.let { return it }
        }

        // 3. Raw GS1 DataMatrix element string (FMD / SEVeM)
        parseRawGs1DataMatrix(cleaned, rawValue)?.let { return it }

        // 4. Fallback pattern extraction for unusual GS1 AI orderings
        FALLBACK_NTIN_REGEX.find(cleaned)?.let { match ->
            return SpanishBarcodeResult(
                nationalCode = match.groupValues[1],
                rawValue = rawValue,
                format = SpanishBarcodeFormat.GS1_DATAMATRIX_NTIN
            )
        }
        FALLBACK_GS_712_REGEX.find(cleaned)?.let { match ->
            return SpanishBarcodeResult(
                nationalCode = match.groupValues[1],
                rawValue = rawValue,
                format = SpanishBarcodeFormat.GS1_DATAMATRIX_AI_712
            )
        }

        return null
    }

    /**
     * Parses manual user input: either a 6/7-digit Spanish CN (`672723`, `672723.2`, `6727232`)
     * or a full 13-digit Spanish pharma EAN-13 (`8470006727232`).
     */
    fun parseManualNationalCode(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        EAN13_CN_REGEX.matchEntire(trimmed)?.let { return it.groupValues[1] }
        MANUAL_CN_REGEX.matchEntire(trimmed)?.let { return it.groupValues[1] }
        return null
    }

    private fun stripSymbologyPrefix(value: String): String {
        var result = value
        // Strip standard ISO/IEC 15424 symbology identifiers (]d2 for GS1 DataMatrix, ]C1 for GS1-128, ]E0 for EAN-13)
        if (result.startsWith("]d2") || result.startsWith("]C1") || result.startsWith("]E0")) {
            result = result.drop(3)
        }
        // Strip leading FNC1 / GS separator if present
        while (result.startsWith(GS)) {
            result = result.drop(1)
        }
        return result
    }

    private fun parseParenthesizedGs1(cleaned: String, rawValue: String): SpanishBarcodeResult? {
        val ais = mutableMapOf<String, String>()
        PARENTHESIZED_AI_REGEX.findAll(cleaned).forEach { match ->
            ais[match.groupValues[1]] = match.groupValues[2].trim()
        }
        return buildGs1Result(ais, rawValue)
    }

    private fun parseRawGs1DataMatrix(cleaned: String, rawValue: String): SpanishBarcodeResult? {
        if (cleaned.length < 16) return null
        val ais = mutableMapOf<String, String>()
        var idx = 0
        val len = cleaned.length

        while (idx < len) {
            if (cleaned[idx] == GS) {
                idx++
                continue
            }
            if (idx + 2 > len) break
            val two = cleaned.substring(idx, idx + 2)
            when (two) {
                "01" -> {
                    if (idx + 16 > len) break
                    ais["01"] = cleaned.substring(idx + 2, idx + 16)
                    idx += 16
                }
                "17", "11", "13", "15" -> {
                    if (idx + 8 > len) break
                    ais[two] = cleaned.substring(idx + 2, idx + 8)
                    idx += 8
                }
                "10", "21" -> {
                    val end = cleaned.indexOf(GS, idx + 2).let { if (it == -1) len else it }
                    ais[two] = cleaned.substring(idx + 2, end)
                    idx = if (end < len) end + 1 else len
                }
                else -> {
                    if (idx + 3 <= len) {
                        val three = cleaned.substring(idx, idx + 3)
                        if (three in setOf("710", "711", "712", "713", "714", "715", "240")) {
                            val end = cleaned.indexOf(GS, idx + 3).let { if (it == -1) len else it }
                            ais[three] = cleaned.substring(idx + 3, end)
                            idx = if (end < len) end + 1 else len
                            continue
                        }
                    }
                    // Skip to next GS separator if an unknown AI is encountered
                    val nextGs = cleaned.indexOf(GS, idx + 1)
                    if (nextGs == -1) break else idx = nextGs + 1
                }
            }
        }

        return buildGs1Result(ais, rawValue)
    }

    private fun buildGs1Result(
        ais: Map<String, String>,
        rawValue: String
    ): SpanishBarcodeResult? {
        val gtin = ais["01"]
        val batch = ais["10"]?.takeIf { it.isNotBlank() }
        val expiry = ais["17"]?.takeIf { it.length == 6 }

        if (gtin != null) {
            val ntinMatch = NTIN_SPANISH_REGEX.matchEntire(gtin)
            if (ntinMatch != null) {
                return SpanishBarcodeResult(
                    nationalCode = ntinMatch.groupValues[1],
                    rawValue = rawValue,
                    format = SpanishBarcodeFormat.GS1_DATAMATRIX_NTIN,
                    batchNumber = batch,
                    expiryDate = expiry
                )
            }
        }

        val ai712 = ais["712"]?.filter { it.isDigit() }
        if (ai712 != null && ai712.length >= 6) {
            return SpanishBarcodeResult(
                nationalCode = ai712.take(6),
                rawValue = rawValue,
                format = SpanishBarcodeFormat.GS1_DATAMATRIX_AI_712,
                batchNumber = batch,
                expiryDate = expiry
            )
        }

        return null
    }
}
