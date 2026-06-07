package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "food_items")
@JsonClass(generateAdapter = true)
data class FoodItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val description: String,
    val category: String, // "Asian", "Italian", "American", "Mexican", "Dessert", "Healthy", "AI Special"
    val price: Double,
    val imageUrl: String,
    val prepTimeMinutes: Int,
    val rating: Double,
    val isAISpecial: Boolean = false,
    val chefNote: String? = null,
    val dateAdded: String = "" // e.g. "2026-06-07"
)

@Entity(tableName = "cart_items")
data class CartItem(
    @PrimaryKey val foodId: Int,
    val quantity: Int,
    val customNote: String = ""
)

@Entity(tableName = "order_status")
data class OrderStatus(
    @PrimaryKey(autoGenerate = true) val orderId: Int = 0,
    val foodName: String,
    val imageUrl: String,
    val price: Double,
    val status: String, // "PLACED", "PREPARING", "ON_THE_WAY", "DELIVERED"
    val timestamp: Long,
    val durationSeconds: Int,
    val deliveryAddress: String
)
