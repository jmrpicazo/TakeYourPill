package com.takeyourpill.app.data.cima

import org.junit.Assert.assertEquals
import org.junit.Test

class CimaApiClientTest {

    private val client = CimaApiClient(minRequestIntervalMs = 0L)

    @Test
    fun parsesSingleMedicationOrdersBoxPhotoFirstAndExtractsStructuredDose() {
        val sampleJson = """
            {
              "nregistro": "65432",
              "nombre": "IBUPROFENO CINFA 600 MG COMPRIMIDOS RECUBIERTOS CON PELICULA EFG",
              "pactivos": "IBUPROFENO",
              "labtitular": "LABORATORIOS CINFA S.A.",
              "dosis": "600 mg",
              "formaFarmaceutica": { "id": 40, "nombre": "COMPRIMIDO RECUBIERTO CON PELICULA" },
              "formaFarmaceuticaSimplificada": { "id": 10, "nombre": "COMPRIMIDO" },
              "principiosActivos": [
                { "id": 1, "codigo": "IBUPROFENO", "nombre": "IBUPROFENO", "cantidad": "600", "unidad": "mg" }
              ],
              "presentaciones": [
                { "cn": "672723", "nombre": "IBUPROFENO CINFA 600 MG, 40 comprimidos" }
              ],
              "fotos": [
                { "tipo": "formafarmac", "url": "https://cima.aemps.es/cima/fotos/thumbnails/formafarmac/65432/pill.jpg" },
                { "tipo": "materialas", "url": "http://cima.aemps.es/cima/fotos/thumbnails/materialas/65432/box.jpg" }
              ]
            }
        """.trimIndent()

        val result = client.parseSingleMedicationJson(sampleJson, fallbackCn = "672723")

        assertEquals("672723", result.nationalCode)
        assertEquals("65432", result.registrationNumber)
        assertEquals("Ibuprofeno Cinfa 600 mg Comprimidos Recubiertos con Pelicula EFG", result.name)
        assertEquals("Ibuprofeno", result.activeIngredient)
        assertEquals("Laboratorios Cinfa S.A.", result.manufacturer)
        assertEquals("Comprimido", result.pharmaceuticalForm)
        assertEquals("600", result.doseAmount)
        assertEquals("mg", result.doseUnit)

        // Box photo (materialas) must be sorted first and upgraded to HTTPS, and chosen as preferredPhotoUrl
        assertEquals(2, result.photos.size)
        assertEquals(CimaPhotoType.BOX, result.photos[0].type)
        assertEquals("Caja", result.photos[0].label)
        assertEquals("https://cima.aemps.es/cima/fotos/thumbnails/materialas/65432/box.jpg", result.photos[0].url)
        assertEquals(CimaPhotoType.PILL, result.photos[1].type)
        assertEquals("Pastilla", result.photos[1].label)
        assertEquals(result.photos[0].url, result.preferredPhotoUrl)
    }

    @Test
    fun fallsBackToFirstPhotoWhenBoxPhotoIsAbsent() {
        val sampleJson = """
            {
              "nregistro": "77777",
              "nombre": "PARACETAMOL KERN PHARMA 1 G COMPRIMIDOS EFG",
              "pactivos": "PARACETAMOL",
              "labtitular": "KERN PHARMA S.L.",
              "dosis": "1 g",
              "fotos": [
                { "tipo": "formafarmac", "url": "https://cima.aemps.es/cima/fotos/thumbnails/formafarmac/77777/pill.jpg" }
              ]
            }
        """.trimIndent()

        val result = client.parseSingleMedicationJson(sampleJson)
        assertEquals("1", result.doseAmount)
        assertEquals("g", result.doseUnit)
        assertEquals(1, result.photos.size)
        assertEquals(CimaPhotoType.PILL, result.photos[0].type)
        assertEquals(result.photos[0].url, result.preferredPhotoUrl)
    }

    @Test
    fun parsesSearchResponseList() {
        val searchJson = """
            {
              "totalFilas": 2,
              "pagina": 1,
              "tamanioPagina": 25,
              "resultados": [
                {
                  "nregistro": "10001",
                  "nombre": "OMEPRAZOL NORMON 20 MG CAPSULAS EFG",
                  "labtitular": "LABORATORIOS NORMON S.A.",
                  "dosis": "20 mg"
                },
                {
                  "nregistro": "10002",
                  "nombre": "COLECALCIFEROL 1000 UI SOLUCION ORAL",
                  "labtitular": "ITF RESEARCH PHARMA S.L.U.",
                  "dosis": "1000 UI"
                }
              ]
            }
        """.trimIndent()

        val results = client.parseSearchResponseJson(searchJson)
        assertEquals(2, results.size)
        assertEquals("20", results[0].doseAmount)
        assertEquals("mg", results[0].doseUnit)
        assertEquals("1000", results[1].doseAmount)
        assertEquals("UI", results[1].doseUnit)
    }
}
