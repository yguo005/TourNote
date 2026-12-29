package com.example.finalproject_fall26.data.remote.model

/**
 * The JSON we ask Gemini to produce (see TourRepository.buildPrompt).
 * Property names MUST match the keys listed in the prompt; Gson matches by name.
 */

//The shape of Gemini's answer
//Everything nullable, because Gemini might leave things out
//Used only inside the repository
data class TourAnalysis(
    val propertyName: String? = null,
    val transcript: String? = null,
    val summary: String? = null,
    val rentMonthly: Double? = null,
    val deposit: Double? = null,
    val fees: String? = null,
    val leaseLengthMonths: Int? = null,
    val petPolicy: String? = null,
    val parking: String? = null,
    val agentContact: String? = null,
    val keyDates: List<KeyDateDto>? = null
)

data class KeyDateDto(
    val date: String? = null,
    val description: String? = null,
    val type: String? = null
)