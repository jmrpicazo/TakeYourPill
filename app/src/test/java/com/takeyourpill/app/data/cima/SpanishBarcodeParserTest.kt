package com.takeyourpill.app.data.cima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SpanishBarcodeParserTest {

    @Test
    fun parsesSpanishPharmaEan13() {
        val result = SpanishBarcodeParser.parseScannedBarcode("8470006727232")
        assertNotNull(result)
        assertEquals("672723", result!!.nationalCode)
        assertEquals(SpanishBarcodeFormat.EAN_13_CN, result.format)
    }

    @Test
    fun parsesGs1DataMatrixWithSpanishNtinAndSymbologyPrefix() {
        val gs = '\u001D'
        val raw = "]d201084700067272321728053110LOTE99${gs}21SN12345"
        val result = SpanishBarcodeParser.parseScannedBarcode(raw)
        assertNotNull(result)
        assertEquals("672723", result!!.nationalCode)
        assertEquals(SpanishBarcodeFormat.GS1_DATAMATRIX_NTIN, result.format)
        assertEquals("LOTE99", result.batchNumber)
        assertEquals("280531", result.expiryDate)
    }

    @Test
    fun parsesGs1DataMatrixWithManufacturerGtinAndSpanishAi712() {
        val gs = '\u001D'
        val raw = "]d201084123456789011727123110LOT1${gs}21SER1${gs}7126727232"
        val result = SpanishBarcodeParser.parseScannedBarcode(raw)
        assertNotNull(result)
        assertEquals("672723", result!!.nationalCode)
        assertEquals(SpanishBarcodeFormat.GS1_DATAMATRIX_AI_712, result.format)
        assertEquals("LOT1", result.batchNumber)
        assertEquals("271231", result.expiryDate)
    }

    @Test
    fun parsesParenthesizedGs1Strings() {
        val ntin = SpanishBarcodeParser.parseScannedBarcode("(01)08470006543210(17)270630(10)B42")
        assertNotNull(ntin)
        assertEquals("654321", ntin!!.nationalCode)
        assertEquals(SpanishBarcodeFormat.GS1_DATAMATRIX_NTIN, ntin.format)

        val ai712 = SpanishBarcodeParser.parseScannedBarcode("(01)05012345678900(712)7012345")
        assertNotNull(ai712)
        assertEquals("701234", ai712!!.nationalCode)
        assertEquals(SpanishBarcodeFormat.GS1_DATAMATRIX_AI_712, ai712.format)
    }

    @Test
    fun normalizesManualNationalCodeVariants() {
        assertEquals("672723", SpanishBarcodeParser.parseManualNationalCode("672723"))
        assertEquals("672723", SpanishBarcodeParser.parseManualNationalCode("672723.2"))
        assertEquals("672723", SpanishBarcodeParser.parseManualNationalCode("672723-2"))
        assertEquals("672723", SpanishBarcodeParser.parseManualNationalCode("6727232"))
        assertEquals("672723", SpanishBarcodeParser.parseManualNationalCode("8470006727232"))
        assertNull(SpanishBarcodeParser.parseManualNationalCode("Ibuprofeno"))
        assertNull(SpanishBarcodeParser.parseManualNationalCode("12345"))
    }

    @Test
    fun rejectsNonSpanishRetailBarcodes() {
        assertNull(SpanishBarcodeParser.parseScannedBarcode("8410000123456"))
        assertNull(SpanishBarcodeParser.parseScannedBarcode("5012345678900"))
        assertNull(SpanishBarcodeParser.parseScannedBarcode("NOT_A_BARCODE"))
    }
}
