package com.example.data.database

import androidx.room.TypeConverter
import com.example.data.entity.SubExpense
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class Converters {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val type = Types.newParameterizedType(List::class.java, SubExpense::class.java)
    private val adapter = moshi.adapter<List<SubExpense>>(type)

    @TypeConverter
    fun fromSubExpenseList(value: List<SubExpense>?): String? {
        return value?.let { adapter.toJson(it) }
    }

    @TypeConverter
    fun toSubExpenseList(value: String?): List<SubExpense>? {
        return if (value.isNullOrEmpty()) {
            emptyList()
        } else {
            try {
                adapter.fromJson(value) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
