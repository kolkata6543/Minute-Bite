package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.GeminiClient
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val sender: String, // "USER" or "AI"
    val timestamp: Long = System.currentTimeMillis(),
    val suggestedDish: FoodItem? = null
)

class FoodViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "FoodViewModel"
    private val repository: FoodRepository

    val allFoodItems: StateFlow<List<FoodItem>>
    val cartItems: StateFlow<List<CartItem>>
    val activeOrders: StateFlow<List<OrderStatus>>

    private val _isSyncingSpecials = MutableStateFlow(false)
    val isSyncingSpecials: StateFlow<Boolean> = _isSyncingSpecials.asStateFlow()

    private val _currentCategoryFilter = MutableStateFlow("All")
    val currentCategoryFilter: StateFlow<String> = _currentCategoryFilter.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    init {
        val database = FoodDatabase.getDatabase(application)
        repository = FoodRepository(application, database.foodDao())

        allFoodItems = repository.allFoodItems.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        cartItems = repository.cartItems.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        activeOrders = repository.allOrders.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Seed initial chat intro
        _chatMessages.value = listOf(
            ChatMessage(
                text = "Hello! I am your MinuteBite AI Master Chef. Tell me what flavors you are craving right now, or ask to create a custom dish tailored just for you!",
                sender = "AI"
            )
        )

        // Trigger an automatic daily sync on first launch to ensure AI specials are populated immediately!
        triggerDailySync()
    }

    fun setCategoryFilter(category: String) {
        _currentCategoryFilter.value = category
    }

    fun triggerDailySync() {
        if (_isSyncingSpecials.value) return
        viewModelScope.launch {
            _isSyncingSpecials.value = true
            try {
                // Determine day profile dynamically
                val dayFormat = SimpleDateFormat("EEEE", Locale.US)
                val currentDay = dayFormat.format(Date())
                
                val climates = listOf("Sunny Spring", "Cozy Rainy", "Warm Breeze", "Crisp Autumn", "Tropic Summer Heat")
                val weatherHint = climates[Random().nextInt(climates.size)]

                repository.syncDailySpecials(currentDay, weatherHint)
            } catch (e: Exception) {
                Log.e(TAG, "Sync error", e)
            } finally {
                _isSyncingSpecials.value = false
            }
        }
    }

    fun addToCart(foodItem: FoodItem) {
        viewModelScope.launch {
            repository.addToCart(foodItem.id, 1)
        }
    }

    fun addQuickCartItem(name: String, price: Double, description: String, imageUrl: String) {
        viewModelScope.launch {
            var existing = allFoodItems.value.find { it.name.equals(name, ignoreCase = true) }
            val itemId = if (existing != null) {
                existing.id
            } else {
                val newItem = FoodItem(
                    name = name,
                    description = description,
                    category = "AI Special",
                    price = price,
                    imageUrl = imageUrl,
                    prepTimeMinutes = 12,
                    rating = 4.9,
                    isAISpecial = true,
                    chefNote = "AI Recommended Bento Pick!",
                    dateAdded = "QuickCart"
                )
                repository.addCustomAiSuggestDish(newItem).toInt()
            }
            repository.addToCart(itemId, 1)
        }
    }

    fun addToCartWithId(foodId: Int) {
        viewModelScope.launch {
            repository.addToCart(foodId, 1)
        }
    }

    fun updateCartQuantity(foodId: Int, quantity: Int) {
        viewModelScope.launch {
            repository.updateCartQuantity(foodId, quantity)
        }
    }

    fun removeFromCart(foodId: Int) {
        viewModelScope.launch {
            repository.removeFromCart(foodId)
        }
    }

    fun checkout(address: String) {
        viewModelScope.launch {
            repository.checkout(address)
        }
    }

    fun sendChatMessage(text: String) {
        if (text.isBlank() || _isChatLoading.value) return

        val userMessage = ChatMessage(text = text, sender = "USER")
        _chatMessages.value = _chatMessages.value + userMessage
        _isChatLoading.value = true

        viewModelScope.launch {
            try {
                // Build a description of currently available items to help Gemini contextualize
                val menuSummary = allFoodItems.value.take(5).joinToString("\n") { 
                    "- ${it.name} (${it.category}): ${it.description} ($${it.price})" 
                }

                val aiResult = GeminiClient.getChatRecommendation(text, menuSummary)
                
                var suggestedFood: FoodItem? = null
                
                // If the AI generated a new custom-curated dish matching the user prompt, add it to the DB!
                val apiDish = aiResult.suggestedDishes?.firstOrNull()
                if (apiDish != null) {
                    val entity = FoodItem(
                        name = apiDish.name,
                        description = apiDish.description,
                        category = "AI Special",
                        price = apiDish.price,
                        imageUrl = apiDish.imageUrl,
                        prepTimeMinutes = apiDish.prepTimeMinutes,
                        rating = apiDish.rating,
                        isAISpecial = true,
                        chefNote = apiDish.chefNote,
                        dateAdded = "ChatCustom"
                    )
                    // Save food to database so it obtains a valid item ID for ordering!
                    val newId = repository.addCustomAiSuggestDish(entity)
                    suggestedFood = entity.copy(id = newId.toInt())
                }

                val aiMessage = ChatMessage(
                    text = aiResult.aiMessage,
                    sender = "AI",
                    suggestedDish = suggestedFood
                )
                _chatMessages.value = _chatMessages.value + aiMessage
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    text = "I ran into a small recipe block in my AI kitchen! Let's try again with another kitchen prompt.",
                    sender = "AI"
                )
            } finally {
                _isChatLoading.value = false
            }
        }
    }
}
