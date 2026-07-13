package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.CategoryDao
import com.example.data.dao.ExpenseDao
import com.example.data.entity.Category
import com.example.data.entity.Expense
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [Expense::class, Category::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        @Volatile
        private var INSTANCE: ExpenseDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): ExpenseDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ExpenseDatabase::class.java,
                    "expense_database"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(ExpenseDatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }


    private class ExpenseDatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    val categoryDao = database.categoryDao()
                    // Pre-populate default categories
                    val defaultCategories = listOf(
                        Category("Food & Dining", "#FF7043", "restaurant"),
                        Category("Transport", "#42A5F5", "directions_car"),
                        Category("Shopping", "#AB47BC", "shopping_bag"),
                        Category("Entertainment", "#EC407A", "movie"),
                        Category("Bills", "#26A69A", "receipt"),
                        Category("Health", "#66BB6A", "favorite"),
                        Category("Education", "#FFA726", "school"),
                        Category("Others", "#78909C", "category")
                    )
                    for (category in defaultCategories) {
                        categoryDao.insertCategory(category)
                    }

                    // Pre-populate 3 sample expenses
                    val expenseDao = database.expenseDao()
                    val now = System.currentTimeMillis()
                    expenseDao.insertExpense(
                        Expense(
                            name = "Starbucks Coffee",
                            description = "Morning mocha latte with extra shot",
                            amount = 5.75,
                            date = now - 3600000 * 2, // 2 hours ago
                            categoryName = "Food & Dining"
                        )
                    )
                    expenseDao.insertExpense(
                        Expense(
                            name = "Uber Ride",
                            description = "Trip to office",
                            amount = 14.20,
                            date = now - 3600000 * 24, // 1 day ago
                            categoryName = "Transport"
                        )
                    )
                    expenseDao.insertExpense(
                        Expense(
                            name = "Netflix Subscription",
                            description = "Monthly premium subscription package",
                            amount = 19.99,
                            date = now - 3600000 * 48, // 2 days ago
                            categoryName = "Entertainment"
                        )
                    )
                }
            }
        }
    }
}
