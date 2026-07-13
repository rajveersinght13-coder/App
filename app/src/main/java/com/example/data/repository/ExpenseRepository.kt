package com.example.data.repository

import com.example.data.dao.CategoryDao
import com.example.data.dao.ExpenseDao
import com.example.data.entity.Category
import com.example.data.entity.Expense
import kotlinx.coroutines.flow.Flow

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val categoryDao: CategoryDao
) {
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    val allCategories: Flow<List<Category>> = categoryDao.getAllCategories()

    fun searchExpenses(query: String): Flow<List<Expense>> {
        return if (query.isBlank()) {
            expenseDao.getAllExpenses()
        } else {
            expenseDao.searchExpenses("%$query%")
        }
    }

    suspend fun insertExpense(expense: Expense) {
        expenseDao.insertExpense(expense)
    }

    suspend fun deleteExpense(expense: Expense) {
        expenseDao.deleteExpense(expense)
    }

    suspend fun insertCategory(category: Category) {
        categoryDao.insertCategory(category)
    }

    suspend fun deleteCategory(category: Category) {
        categoryDao.deleteCategory(category)
    }

    suspend fun updateCategory(oldCategory: Category, newCategory: Category) {
        if (oldCategory.name != newCategory.name) {
            categoryDao.insertCategory(newCategory)
            expenseDao.updateExpenseCategoryName(oldCategory.name, newCategory.name)
            categoryDao.deleteCategory(oldCategory)
        } else {
            categoryDao.insertCategory(newCategory)
        }
    }
}
