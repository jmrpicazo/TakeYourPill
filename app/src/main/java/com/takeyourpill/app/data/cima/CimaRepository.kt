package com.takeyourpill.app.data.cima

interface CimaRepository {
    suspend fun lookupByNationalCode(cn6: String): CimaResult<CimaMedicationResult>
    suspend fun lookupByRegistrationNumber(nregistro: String): CimaResult<CimaMedicationResult>
    suspend fun searchByName(query: String): CimaResult<List<CimaMedicationResult>>
    suspend fun downloadImageBytes(url: String): ByteArray?
}
