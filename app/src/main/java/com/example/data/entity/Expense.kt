package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val amount: Double,
    val date: Long, // timestamp
    val categoryName: String,
    val imageUri: String? = null, // local uri or content uri
    val subExpenses: List<SubExpense>? = emptyList()
)

