package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.ExpenseDatabase
import com.example.data.entity.Category
import com.example.data.entity.Expense
import com.example.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ExpenseViewModel(private val repository: ExpenseRepository) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    private val _selectedDateFilter = MutableStateFlow<Long?>(null)
    val selectedDateFilter: StateFlow<Long?> = _selectedDateFilter.asStateFlow()

    // Observe categories
    val categories: StateFlow<List<Category>> = repository.allCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Observe expenses dynamically based on search query, category filter, and date filter
    val expenses: StateFlow<List<Expense>> = combine(
        _searchQuery,
        _selectedCategoryFilter,
        _selectedDateFilter
    ) { query, categoryFilter, dateFilter ->
        Triple(query, categoryFilter, dateFilter)
    }.flatMapLatest { (query, categoryFilter, dateFilter) ->
        repository.searchExpenses(query).combine(repository.allCategories) { expenseList, categoryList ->
            var filtered = if (categoryFilter != null) {
                expenseList.filter { it.categoryName == categoryFilter }
            } else {
                expenseList
            }
            if (dateFilter != null) {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val filterDateStr = sdf.format(Date(dateFilter))
                filtered = filtered.filter { sdf.format(Date(it.date)) == filterDateStr }
            }
            filtered
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategoryFilter(categoryName: String?) {
        _selectedCategoryFilter.value = categoryName
    }

    fun selectDateFilter(date: Long?) {
        _selectedDateFilter.value = date
    }

    fun addExpense(
        name: String,
        description: String,
        amount: Double,
        date: Long,
        categoryName: String,
        imageUri: String?,
        subExpenses: List<com.example.data.entity.SubExpense> = emptyList(),
        id: Long = 0L
    ) {
        viewModelScope.launch {
            repository.insertExpense(
                Expense(
                    id = id,
                    name = name,
                    description = description,
                    amount = amount,
                    date = date,
                    categoryName = categoryName,
                    imageUri = imageUri,
                    subExpenses = subExpenses
                )
            )
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    fun addCategory(name: String, colorHex: String, iconName: String) {
        viewModelScope.launch {
            repository.insertCategory(
                Category(
                    name = name,
                    colorHex = colorHex,
                    iconName = iconName
                )
            )
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category)
        }
    }

    fun updateCategory(oldCategory: Category, newCategory: Category) {
        viewModelScope.launch {
            repository.updateCategory(oldCategory, newCategory)
        }
    }

    class Factory(private val repository: ExpenseRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ExpenseViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ExpenseViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
