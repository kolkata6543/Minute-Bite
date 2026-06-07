package com.example.api

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private const val TAG = "GeminiClient"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }

    // High quality food image links that Gemini can choose from
    val IMAGE_RESOURCES = listOf(
        "https://images.unsplash.com/photo-1579871494447-9811cf80d66c?w=600&auto=format&fit=crop" to "Sushi / Asian",
        "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=600&auto=format&fit=crop" to "Pizza / Italian",
        "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=600&auto=format&fit=crop" to "Burger / American",
        "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?w=600&auto=format&fit=crop" to "Tacos / Mexican",
        "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=600&auto=format&fit=crop" to "Salad / Healthy",
        "https://images.unsplash.com/photo-1578985545062-69928b1d9587?w=600&auto=format&fit=crop" to "Cake / Dessert",
        "https://images.unsplash.com/photo-1504674900247-0877df9cc836?w=600&auto=format&fit=crop" to "Steak / Grill",
        "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=600&auto=format&fit=crop" to "Ramen / Bowls",
        "https://images.unsplash.com/photo-1565958011703-44f9829ba187?w=600&auto=format&fit=crop" to "Pastry / Fast",
        "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?w=600&auto=format&fit=crop" to "Asian BBQ"
    )

    suspend fun fetchDailySpecials(day: String, weather: String): List<AutoMenuDish> {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API key is not set. Using mock fallbacks.")
            return getFallbackDailySpecials(day, weather)
        }

        val prompt = """
            Create 4 unique gourmet specials specifically designed for today (Day: $day, general climate mood: $weather).
            Each item must have:
            - name: Short, appetizing, descriptive name.
            - description: Creative, mouth-watering description.
            - category: One of "Asian", "Italian", "American", "Mexican", "Dessert", "Healthy".
            - price: Price in USD (double between 8.00 and 24.50).
            - imageUrl: Select the most appropriate image URL from the following list based on category match:
              ${IMAGE_RESOURCES.map { "${it.first} for ${it.second}" }.joinToString("\n")}
            - prepTimeMinutes: Time in minutes (integer between 6 and 18 for super-fast delivery).
            - rating: Random, realistic rating (double between 4.5 and 4.9).
            - chefNote: A fun AI Chef comment on why this dish was picked for this day (e.g. "Warm energy boost for Sunday", "Crispy treat for a rainy noon").

            Return ONLY a JSON array matching the structure.
        """.trimIndent()

        val systemInstruction = "You are an expert, world-class AI master chef running MinuteBite, a rapid food delivery app delivering gourmet items worldwide in minutes."

        val schema = GeminiSchema(
            type = "ARRAY",
            items = GeminiSchema(
                type = "OBJECT",
                properties = mapOf(
                    "name" to GeminiSchema(type = "STRING", description = "Name of dish"),
                    "description" to GeminiSchema(type = "STRING", description = "Description"),
                    "category" to GeminiSchema(type = "STRING", description = "One of the food categories"),
                    "price" to GeminiSchema(type = "NUMBER", description = "USD Price"),
                    "imageUrl" to GeminiSchema(type = "STRING", description = "Image URL selection"),
                    "prepTimeMinutes" to GeminiSchema(type = "INTEGER", description = "Preparation time (6 to 18)"),
                    "rating" to GeminiSchema(type = "NUMBER", description = "Food rating 1 to 5"),
                    "chefNote" to GeminiSchema(type = "STRING", description = "An AI comment on the item")
                ),
                required = listOf("name", "description", "category", "price", "imageUrl", "prepTimeMinutes", "rating", "chefNote")
            )
        )

        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.8f,
                responseSchema = schema
            ),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstruction)))
        )

        return try {
            val response = service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (jsonText != null) {
                val listType = com.squareup.moshi.Types.newParameterizedType(List::class.java, AutoMenuDish::class.java)
                val adapter = moshi.adapter<List<AutoMenuDish>>(listType)
                adapter.fromJson(jsonText) ?: getFallbackDailySpecials(day, weather)
            } else {
                getFallbackDailySpecials(day, weather)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error generating content", e)
            getFallbackDailySpecials(day, weather)
        }
    }

    suspend fun getChatRecommendation(userPrompt: String, existingMenuDescription: String): FoodChatResponse {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "Gemini API key is not set. Using mock response.")
            return getFallbackChatResponse(userPrompt)
        }

        val prompt = """
            The user is searching for food on MinuteBite. 
            User request: "$userPrompt"
            Here are our existing base items:
            $existingMenuDescription

            Write a friendly response assisting the user. 
            If you want to suggest standard items we already have, describe them in the message.
            Additionally, you can custom-generate 1 or 2 BRAND-NEW items specifically matching their request!
            Each new suggested dish must fit the criteria:
            - name: Creative dish name
            - description: Appreciative summary
            - category: "Asian", "Italian", "American", "Mexican", "Dessert", or "Healthy"
            - price: Price in USD (double between 8.0 and 22.0)
            - imageUrl: Choose a matching URL from here:
              ${IMAGE_RESOURCES.map { "${it.first} for ${it.second}" }.joinToString("\n")}
            - prepTimeMinutes: High speed (integer, 6 to 15 mins)
            - rating: Rating (double between 4.6 and 4.9)
            - chefNote: A tiny AI tag explaining why this matches their request.

            Respond ONLY in structured JSON format with fields:
            - aiMessage: Your friendly assistant message answering the text.
            - suggestedDishes: A list of 1 or 2 newly created dishes (or null if they don't want food/aren't asking for food).
        """.trimIndent()

        val systemInstruction = "You are active at the concierge desk of MinuteBite AI, helping users order food from around the world in minutes."

        val dishSchema = GeminiSchema(
            type = "OBJECT",
            properties = mapOf(
                "name" to GeminiSchema(type = "STRING", description = "Name"),
                "description" to GeminiSchema(type = "STRING", description = "Description"),
                "category" to GeminiSchema(type = "STRING", description = "Food category"),
                "price" to GeminiSchema(type = "NUMBER", description = "USD Price"),
                "imageUrl" to GeminiSchema(type = "STRING", description = "Url from choice list"),
                "prepTimeMinutes" to GeminiSchema(type = "INTEGER", description = "6 to 15 mins limit"),
                "rating" to GeminiSchema(type = "NUMBER", description = "Rating"),
                "chefNote" to GeminiSchema(type = "STRING", description = "Reason for creating this dish")
            ),
            required = listOf("name", "description", "category", "price", "imageUrl", "prepTimeMinutes", "rating", "chefNote")
        )

        val responseSchema = GeminiSchema(
            type = "OBJECT",
            properties = mapOf(
                "aiMessage" to GeminiSchema(type = "STRING", description = "Assistant response message"),
                "suggestedDishes" to GeminiSchema(
                    type = "ARRAY",
                    items = dishSchema
                )
            ),
            required = listOf("aiMessage")
        )

        val request = GeminiRequest(
            contents = listOf(GeminiContent(parts = listOf(GeminiPart(text = prompt)))),
            generationConfig = GeminiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.7f,
                responseSchema = responseSchema
            ),
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemInstruction)))
        )

        return try {
            val response = service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (jsonText != null) {
                val adapter = moshi.adapter(FoodChatResponse::class.java)
                adapter.fromJson(jsonText) ?: getFallbackChatResponse(userPrompt)
            } else {
                getFallbackChatResponse(userPrompt)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error generating message", e)
            getFallbackChatResponse(userPrompt)
        }
    }

    private fun getFallbackDailySpecials(day: String, weather: String): List<AutoMenuDish> {
        return listOf(
            AutoMenuDish(
                name = "Tokyo Express Spicy Ramen",
                description = "Steaming rich pork broth with house-made chili oil, tender chashu pork, and bouncy seaweed noodles. Update: Chef's local choice for $day comfort.",
                category = "Asian",
                price = 14.50,
                imageUrl = "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=600&auto=format&fit=crop",
                prepTimeMinutes = 11,
                rating = 4.8,
                chefNote = "Cozy comfort selection optimized for $weather vibes."
            ),
            AutoMenuDish(
                name = "Roma Truffle Portobello Pizza",
                description = "Stone-baked thin crust featuring roasted portobello, rich white truffle cream, fresh shredded mozzarella, and organic basil leaves.",
                category = "Italian",
                price = 16.90,
                imageUrl = "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=600&auto=format&fit=crop",
                prepTimeMinutes = 13,
                rating = 4.9,
                chefNote = "AI recommendation: High-temperature baking makes this ready in minutes!"
            ),
            AutoMenuDish(
                name = "AI-Curated Vitality Bowl",
                description = "Superfood blend of fresh organic kale, quinoa, sliced avocados, roasted seeds, and a bright zesty lemon-ginger vinaigrette.",
                category = "Healthy",
                price = 12.00,
                imageUrl = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=600&auto=format&fit=crop",
                prepTimeMinutes = 8,
                rating = 4.7,
                chefNote = "Ultimate nutrient density for a refreshing $day morning."
            ),
            AutoMenuDish(
                name = "Fuego Chipotle Taco Tower",
                description = "Three crunchy corn shells overflowing with grilled chipotle chicken, smoked cotija, fresh pico de gallo, and avocado lime cream.",
                category = "Mexican",
                price = 11.50,
                imageUrl = "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?w=600&auto=format&fit=crop",
                prepTimeMinutes = 9,
                rating = 4.8,
                chefNote = "Fastest-prepped mexican bite for your express lunch!"
            )
        )
    }

    private fun getFallbackChatResponse(userPrompt: String): FoodChatResponse {
        val lower = userPrompt.lowercase()
        return when {
            "spicy" in lower || "hot" in lower -> {
                FoodChatResponse(
                    aiMessage = "I found just what you need! For a spicy kick that arrives in under 12 minutes, check out this newly curated Fire-Roasted Habanero Street Taco platter.",
                    suggestedDishes = listOf(
                        AutoMenuDish(
                            name = "Fire-Roasted Habanero Tacos",
                            description = "Freshly pressed corn tortillas with slow-smoked beef brisket, pickled habanero onions, and fresh cilantro lime crema.",
                            category = "Mexican",
                            price = 13.50,
                            imageUrl = "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?w=600&auto=format&fit=crop",
                            prepTimeMinutes = 8,
                            rating = 4.9,
                            chefNote = "Specially generated to satisfy your craving for heat!"
                        )
                    )
                )
            }
            "healthy" in lower || "green" in lower || "vegan" in lower || "salad" in lower -> {
                FoodChatResponse(
                    aiMessage = "Green choices lock in great energy! I've custom-created a high-protein Roasted Chickpea & Avocado Green harvest bowl that's packed with healthy fats.",
                    suggestedDishes = listOf(
                        AutoMenuDish(
                            name = "Roasted Chickpea & Avocado Bowl",
                            description = "Crispy roasted chickpeas, leafy greens, shaved cucumbers, ripe hass avocados, and premium tahini whip.",
                            category = "Healthy",
                            price = 11.80,
                            imageUrl = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=600&auto=format&fit=crop",
                            prepTimeMinutes = 7,
                            rating = 4.8,
                            chefNote = "Rich fiber blend ready in a flash."
                        )
                    )
                )
            }
            "sweet" in lower || "dessert" in lower || "chocolate" in lower -> {
                FoodChatResponse(
                    aiMessage = "Time for something sweet! I've custom-prepared a Warm AI-Belgian Lava Cake that will arrive fresh and perfectly gooey at your safety zone.",
                    suggestedDishes = listOf(
                        AutoMenuDish(
                            name = "Gooey Belgian Lava Cake",
                            description = "Decadent dark chocolate core soufflé served warm with wild summer berry compote.",
                            category = "Dessert",
                            price = 8.50,
                            imageUrl = "https://images.unsplash.com/photo-1578985545062-69928b1d9587?w=600&auto=format&fit=crop",
                            prepTimeMinutes = 10,
                            rating = 4.9,
                            chefNote = "AI Pastry secret recipe baked to order."
                        )
                    )
                )
            }
            else -> {
                FoodChatResponse(
                    aiMessage = "Certainly! Based on your request, I've custom-crafted a high-speed gourmet Fusion Bento that features global favorites. Take a look at this express option!",
                    suggestedDishes = listOf(
                        AutoMenuDish(
                            name = "Global Fusion Express Bento",
                            description = "Seared salmon fillet, gyoza dumplings, edamame pods, and ginger-glazed jasmine rice, boxed for ultra-safe rapid dispatch.",
                            category = "Asian",
                            price = 18.50,
                            imageUrl = "https://images.unsplash.com/photo-1579871494447-9811cf80d66c?w=600&auto=format&fit=crop",
                            prepTimeMinutes = 12,
                            rating = 4.8,
                            chefNote = "The ultimate balance of fast preparation and premium flavor."
                        )
                    )
                )
            }
        }
    }
}
