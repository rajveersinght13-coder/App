package com.example.data.entity

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SubExpense(
    val name: String,
    val amount: Double
)
