package com.example.api

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null,
    val systemInstruction: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseMimeType: String? = null, // e.g. "application/json"
    val temperature: Float? = null,
    val responseSchema: GeminiSchema? = null
)

@JsonClass(generateAdapter = true)
data class GeminiSchema(
    val type: String, // "OBJECT", "ARRAY", "STRING", "NUMBER" etc.
    val description: String? = null,
    val properties: Map<String, GeminiSchema>? = null,
    val items: GeminiSchema? = null,
    val required: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent? = null
)

// --- Local Parse Models ---
@JsonClass(generateAdapter = true)
data class AutoMenuDish(
    val name: String,
    val description: String,
    val category: String,
    val price: Double,
    val imageUrl: String,
    val prepTimeMinutes: Int,
    val rating: Double,
    val chefNote: String
)

@JsonClass(generateAdapter = true)
data class FoodChatResponse(
    val aiMessage: String,
    val suggestedDishes: List<AutoMenuDish>? = null
)
