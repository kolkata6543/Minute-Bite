package com.example.data

import android.content.Context
import android.util.Log
import com.example.api.GeminiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FoodRepository(private val context: Context, private val foodDao: FoodDao) {
    private val TAG = "FoodRepository"
    private val scope = CoroutineScope(Dispatchers.IO)

    val allFoodItems: Flow<List<FoodItem>> = foodDao.getAllFoodItems()
    val cartItems: Flow<List<CartItem>> = foodDao.getCartItems()
    val allOrders: Flow<List<OrderStatus>> = foodDao.getAllOrders()

    init {
        // Pre-populate with standard food items if the database is brand new
        scope.launch {
            try {
                val existing = foodDao.getAllFoodItems().first()
                if (existing.isEmpty()) {
                    Log.d(TAG, "Pre-populating base food items")
                    foodDao.insertFoodItems(getInitialGourmetMenu())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to inspect database initialization", e)
            }
        }
    }

    suspend fun syncDailySpecials(day: String, weather: String) = withContext(Dispatchers.IO) {
        try {
            // Fetch daily specials from Gemini API
            val autoDishes = GeminiClient.fetchDailySpecials(day, weather)
            
            // Map to Room entities
            val mapped = autoDishes.map {
                FoodItem(
                    name = it.name,
                    description = it.description,
                    category = "AI Special",
                    price = it.price,
                    imageUrl = it.imageUrl,
                    prepTimeMinutes = it.prepTimeMinutes,
                    rating = it.rating,
                    isAISpecial = true,
                    chefNote = it.chefNote,
                    dateAdded = day
                )
            }

            // Clean previous AI specials and insert new ones
            foodDao.clearAISpecials()
            foodDao.insertFoodItems(mapped)
            Log.d(TAG, "Successfully synchronized ${mapped.size} daily AI specials.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed syncing daily specials", e)
        }
    }

    suspend fun addCustomAiSuggestDish(dish: FoodItem) = withContext(Dispatchers.IO) {
        foodDao.insertFoodItem(dish)
    }

    // --- Cart Actions ---
    suspend fun addToCart(foodId: Int, quantity: Int = 1) = withContext(Dispatchers.IO) {
        val existing = foodDao.getCartItems().first().firstOrNull { it.foodId == foodId }
        if (existing != null) {
            foodDao.insertCartItem(existing.copy(quantity = existing.quantity + quantity))
        } else {
            foodDao.insertCartItem(CartItem(foodId = foodId, quantity = quantity))
        }
    }

    suspend fun updateCartQuantity(foodId: Int, quantity: Int) = withContext(Dispatchers.IO) {
        if (quantity <= 0) {
            foodDao.deleteCartItemById(foodId)
        } else {
            val existing = foodDao.getCartItems().first().firstOrNull { it.foodId == foodId }
            if (existing != null) {
                foodDao.insertCartItem(existing.copy(quantity = quantity))
            }
        }
    }

    suspend fun removeFromCart(foodId: Int) = withContext(Dispatchers.IO) {
        foodDao.deleteCartItemById(foodId)
    }

    suspend fun checkout(address: String) = withContext(Dispatchers.IO) {
        val currentCart = foodDao.getCartItems().first()
        if (currentCart.isEmpty()) return@withContext

        for (cartItem in currentCart) {
            val food = foodDao.getFoodItemById(cartItem.foodId) ?: continue
            val prepMinutes = food.prepTimeMinutes

            val orderId = foodDao.insertOrder(
                OrderStatus(
                    foodName = food.name,
                    imageUrl = food.imageUrl,
                    price = food.price * cartItem.quantity,
                    status = "PLACED",
                    timestamp = System.currentTimeMillis(),
                    durationSeconds = prepMinutes * 60,
                    deliveryAddress = address
                )
            ).toInt()

            // Simulate the countdown and status evolution in the background
            simulateDelivery(orderId, prepMinutes)
        }

        foodDao.clearCart()
    }

    private fun simulateDelivery(orderId: Int, prepMinutes: Int) {
        scope.launch {
            val stepTimeMs = (prepMinutes * 1000).toLong() // Squeezed speed: 1 minute = 1 second for instant fun demo metrics
            
            // Step 1: PLACED to PREPARING
            delay(stepTimeMs / 4)
            updateStatus(orderId, "PREPARING")

            // Step 2: PREPARING to ON_THE_WAY
            delay(stepTimeMs / 2)
            updateStatus(orderId, "ON_THE_WAY")

            // Step 3: ON_THE_WAY to DELIVERED
            delay(stepTimeMs / 4)
            updateStatus(orderId, "DELIVERED")
        }
    }

    private suspend fun updateStatus(orderId: Int, status: String) {
        val orders = foodDao.getAllOrders().first()
        val order = orders.firstOrNull { it.orderId == orderId }
        if (order != null) {
            foodDao.updateOrderStatus(order.copy(status = status))
        }
    }

    private fun getInitialGourmetMenu(): List<FoodItem> {
        return listOf(
            FoodItem(
                name = "Golden Crispy Fried Chicken Box",
                description = "Classic hand-battered tender southern crisp chicken chunks served with honey mustard drizzle and waffle fries.",
                category = "American",
                price = 12.95,
                imageUrl = "https://images.unsplash.com/photo-1565958011703-44f9829ba187?w=600&auto=format&fit=crop",
                prepTimeMinutes = 8,
                rating = 4.7
            ),
            FoodItem(
                name = "Classic Pepperoni & Chili Pizza Slice",
                description = "Neapolitan slice toasted with sweet calabrian chili honey, smoky aged pepperoni, and whole milk mozzarella.",
                category = "Italian",
                price = 9.50,
                imageUrl = "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=600&auto=format&fit=crop",
                prepTimeMinutes = 9,
                rating = 4.8
            ),
            FoodItem(
                name = "Gourmet Avocado Truffle Burger",
                description = "Grass-fed angus beef, glazed brioche bun, double cheddar cheese, fresh sliced avocado, and black truffle mayonnaise.",
                category = "American",
                price = 14.80,
                imageUrl = "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=600&auto=format&fit=crop",
                prepTimeMinutes = 11,
                rating = 4.9
            ),
            FoodItem(
                name = "High-Protein Fresh Salmon Poke Bowl",
                description = "Premium sashimi-grade diced salmon, edamame beans, pickled ginger, sea cucumber spirals, and premium sushi rice.",
                category = "Asian",
                price = 15.90,
                imageUrl = "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=600&auto=format&fit=crop",
                prepTimeMinutes = 7,
                rating = 4.6
            ),
            FoodItem(
                name = "Tacos de Barbacoa El Hefe",
                description = "Three corn tortillas loaded with slow-braised juicy brisket, roasted tomatillo salsa verde, cotija, and fresh lime zest.",
                category = "Mexican",
                price = 11.20,
                imageUrl = "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?w=600&auto=format&fit=crop",
                prepTimeMinutes = 6,
                rating = 4.8
            ),
            FoodItem(
                name = "Fresh Organic Berries Acai Bowl",
                description = "Frozen pure organic acai berry sorbet served with strawberries, toasted rolled oats, golden wild honey, and chia seeds.",
                category = "Healthy",
                price = 10.90,
                imageUrl = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=600&auto=format&fit=crop",
                prepTimeMinutes = 5,
                rating = 4.7
            )
        )
    }
}
