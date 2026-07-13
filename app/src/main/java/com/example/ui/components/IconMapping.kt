package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

fun getIconByName(name: String): ImageVector {
    return when (name.lowercase()) {
        "restaurant", "food", "dining" -> Icons.Default.Restaurant
        "directions_car", "car", "transport", "travel" -> Icons.Default.DirectionsCar
        "shopping_bag", "shopping", "bag" -> Icons.Default.ShoppingBag
        "movie", "entertainment", "play", "show" -> Icons.Default.Movie
        "receipt", "bill", "invoice", "utility", "bills" -> Icons.Default.Receipt
        "favorite", "health", "fitness", "heart" -> Icons.Default.Favorite
        "school", "education", "book" -> Icons.Default.School
        "category", "others", "misc" -> Icons.Default.Category
        "work", "salary", "income" -> Icons.Default.Work
        "house", "rent", "home" -> Icons.Default.Home
        "flight", "vacation" -> Icons.Default.Flight
        "trending_up", "investment" -> Icons.Default.TrendingUp
        else -> Icons.Default.AttachMoney
    }
}

val availableIconList = listOf(
    "restaurant" to "Food & Dining",
    "directions_car" to "Transport",
    "shopping_bag" to "Shopping",
    "movie" to "Entertainment",
    "receipt" to "Bills & Utilities",
    "favorite" to "Health & Fitness",
    "school" to "Education",
    "category" to "Others",
    "work" to "Work/Income",
    "home" to "Home/Rent",
    "flight" to "Travel",
    "trending_up" to "Investment"
)
