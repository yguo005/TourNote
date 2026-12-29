package com.example.finalproject_fall26.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * https://aistudio.google.com/docs/audio
 * https://aistudio.google.com/api-reference/interactions-api
 *
 * You find out which classes you need by reading the API's documentation.
 * Gemini's REST API sends and receives JSON.
 * Each data class is a Kotlin copy of one JSON object, and each property is one key in that object.
 * Retrofit and Gson convert between the two automatically.
 */


// ---------- Request ----------
data class InteractionRequest(
    val model: String,
    val input: List<InputPart>,
    @SerializedName("response_format") val responseFormat: ResponseFormat? = null
)

data class ResponseFormat(
    val type: String = "text",
    @SerializedName("mime_type") val mimeType: String = "application/json"
)

data class InputPart(
    val type: String, // "text" or "audio"
    val text: String? = null, // used when type = "text"
    val data: String? = null,  // Base64 audio when type = "audio"
    @SerializedName("mime_type") val mimeType: String? = null
)

// ---------- Response ----------
data class InteractionResponse(
    val id: String?,
    val status: String?,
    val steps: List<Step>?
)



data class Step(val type: String?, val content: List<OutputContent>?)

data class OutputContent(val type: String?, val text: String?)