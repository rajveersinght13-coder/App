package com.example

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.data.database.ExpenseDatabase
import com.example.data.entity.Category
import com.example.data.entity.Expense
import com.example.data.entity.SubExpense
import com.example.data.repository.ExpenseRepository
import com.example.ui.components.availableIconList
import com.example.ui.components.getIconByName
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ExpenseViewModel
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val sharedPreferences = remember { context.getSharedPreferences("app_prefs", MODE_PRIVATE) }
            var themePreference by remember { mutableStateOf(sharedPreferences.getString("theme_mode", "system") ?: "system") }

            val darkTheme = when (themePreference) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = darkTheme) {
                val coroutineScope = rememberCoroutineScope()
                val database = remember { ExpenseDatabase.getDatabase(context, coroutineScope) }
                val repository = remember { ExpenseRepository(database.expenseDao(), database.categoryDao()) }
                val factory = remember { ExpenseViewModel.Factory(repository) }
                val viewModel: ExpenseViewModel = viewModel(factory = factory)

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ExpenseTrackerApp(
                        viewModel = viewModel,
                        themePreference = themePreference,
                        onThemeChange = { newTheme ->
                            themePreference = newTheme
                            sharedPreferences.edit().putString("theme_mode", newTheme).apply()
                        }
                    )
                }
            }
        }
    }
}

enum class NavigationTab {
    HOME, ANALYTICS, SETTINGS
}

sealed class Screen {
    object CategoryList : Screen()
    data class CategoryDetail(val category: Category) : Screen()
    data class ExpenseDetail(val expense: Expense) : Screen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseTrackerApp(
    viewModel: ExpenseViewModel,
    themePreference: String,
    onThemeChange: (String) -> Unit
) {
    val expenses by viewModel.expenses.collectAsState()
    val categories by viewModel.categories.collectAsState()

    // Navigation and backstack states
    var currentTab by remember { mutableStateOf(NavigationTab.HOME) }
    var homeBackstack by remember { mutableStateOf<List<Screen>>(listOf(Screen.CategoryList)) }

    // Dialog trigger states
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var expenseToEdit by remember { mutableStateOf<Expense?>(null) }
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }
    var selectedPreviewImageUri by remember { mutableStateOf<String?>(null) }
    var showAddOptionsSheet by remember { mutableStateOf(false) }

    // Specific preset default category name if opening add from inside a category Detail view
    var activeCategoryContext by remember { mutableStateOf<String?>(null) }

    // Register BackHandler for popping the local screens of the Home tab
    BackHandler(enabled = currentTab == NavigationTab.HOME && homeBackstack.size > 1) {
        homeBackstack = homeBackstack.dropLast(1)
    }

    // Category spends dictionary
    val categoryTotals = remember(expenses) {
        expenses.groupBy { it.categoryName }.mapValues { entry ->
            entry.value.sumOf { it.amount }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 8.dp,
                modifier = Modifier.shadow(12.dp, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                NavigationBarItem(
                    selected = currentTab == NavigationTab.HOME,
                    onClick = { currentTab = NavigationTab.HOME },
                    icon = { Icon(imageVector = Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color(0xFF0E4B43),
                        indicatorColor = Color(0xFF0E4B43),
                        unselectedIconColor = Color(0xFF7C7C7C),
                        unselectedTextColor = Color(0xFF7C7C7C)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == NavigationTab.ANALYTICS,
                    onClick = { currentTab = NavigationTab.ANALYTICS },
                    icon = { Icon(imageVector = Icons.Default.Analytics, contentDescription = "Analytics") },
                    label = { Text("Analytics", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color(0xFF0E4B43),
                        indicatorColor = Color(0xFF0E4B43),
                        unselectedIconColor = Color(0xFF7C7C7C),
                        unselectedTextColor = Color(0xFF7C7C7C)
                    )
                )
                NavigationBarItem(
                    selected = currentTab == NavigationTab.SETTINGS,
                    onClick = { currentTab = NavigationTab.SETTINGS },
                    icon = { Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color(0xFF0E4B43),
                        indicatorColor = Color(0xFF0E4B43),
                        unselectedIconColor = Color(0xFF7C7C7C),
                        unselectedTextColor = Color(0xFF7C7C7C)
                    )
                )
            }
        },
        floatingActionButton = {
            if (currentTab == NavigationTab.HOME) {
                FloatingActionButton(
                    onClick = {
                        val lastScreen = homeBackstack.lastOrNull()
                        if (lastScreen is Screen.CategoryDetail) {
                            activeCategoryContext = lastScreen.category.name
                            showAddExpenseDialog = true
                        } else {
                            showAddOptionsSheet = true
                        }
                    },
                    containerColor = Color(0xFF0E4B43),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .testTag("add_expense_fab")
                        .shadow(6.dp, RoundedCornerShape(16.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Item",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF6F7F9))
        ) {
            when (currentTab) {
                NavigationTab.HOME -> {
                    Crossfade(targetState = homeBackstack.last(), label = "HomeNavigationTransition") { screen ->
                        when (screen) {
                            is Screen.CategoryList -> {
                                HomeScreenCategoryList(
                                    categories = categories,
                                    categoryTotals = categoryTotals,
                                    onCategoryClick = { clickedCategory ->
                                        homeBackstack = homeBackstack + Screen.CategoryDetail(clickedCategory)
                                    },
                                    onCategoryLongClick = { category ->
                                        categoryToDelete = category
                                    }
                                )
                            }
                            is Screen.CategoryDetail -> {
                                CategoryDetailView(
                                    category = screen.category,
                                    expenses = expenses,
                                    categories = categories,
                                    onBackClick = {
                                        homeBackstack = homeBackstack.dropLast(1)
                                    },
                                    onExpenseClick = { clickedExpense ->
                                        homeBackstack = homeBackstack + Screen.ExpenseDetail(clickedExpense)
                                    },
                                    onDeleteExpense = { expenseToDelete ->
                                        viewModel.deleteExpense(expenseToDelete)
                                    },
                                    onImageClick = { imgUri ->
                                        selectedPreviewImageUri = imgUri
                                    },
                                    onDeleteCategoryClick = {
                                        categoryToDelete = screen.category
                                    }
                                )
                            }
                            is Screen.ExpenseDetail -> {
                                ExpenseDetailView(
                                    expense = screen.expense,
                                    categories = categories,
                                    onBackClick = {
                                        homeBackstack = homeBackstack.dropLast(1)
                                    },
                                    onEditClick = {
                                        expenseToEdit = screen.expense
                                    },
                                    onDeleteClick = {
                                        viewModel.deleteExpense(screen.expense)
                                        homeBackstack = homeBackstack.dropLast(1)
                                    },
                                    onImagePreview = { uri ->
                                        selectedPreviewImageUri = uri
                                    }
                                )
                            }
                        }
                    }
                }
                NavigationTab.ANALYTICS -> {
                    AnalyticsDashboard(
                        categories = categories,
                        expenses = expenses,
                        categoryTotals = categoryTotals
                    )
                }
                NavigationTab.SETTINGS -> {
                    SettingsView(
                        viewModel = viewModel,
                        categories = categories,
                        expenses = expenses,
                        themePreference = themePreference,
                        onThemeChange = onThemeChange
                    )
                }
            }

            // Quick Floating Add Choice Menu
            if (showAddOptionsSheet) {
                Dialog(onDismissRequest = { showAddOptionsSheet = false }) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(24.dp)),
                        color = Color.White,
                        tonalElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Create New Entry",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0E4B43)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Button(
                                onClick = {
                                    showAddOptionsSheet = false
                                    activeCategoryContext = null
                                    showAddExpenseDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Receipt, contentDescription = "Receipt")
                                    Text("Add New Expense", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    showAddOptionsSheet = false
                                    showAddCategoryDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0E4B43)),
                                border = BorderStroke(1.dp, Color(0xFF0E4B43)),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Category, contentDescription = "Category")
                                    Text("Add New Category", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Add Expense Dialog (also acts as Edit Expense Dialog!)
            if (showAddExpenseDialog || expenseToEdit != null) {
                val editingExpense = expenseToEdit
                AddExpenseDialog(
                    categories = categories,
                    existingExpense = editingExpense,
                    defaultCategoryName = activeCategoryContext,
                    onDismiss = {
                        showAddExpenseDialog = false
                        expenseToEdit = null
                    },
                    onConfirm = { name, desc, amount, date, cat, img, subExps ->
                        if (editingExpense != null) {
                            // Update existing expense
                            viewModel.addExpense(name, desc, amount, date, cat, img, subExps, id = editingExpense.id)
                            // Update screen reference if we're on Details View so it refreshes instantly
                            val index = homeBackstack.indexOf(Screen.ExpenseDetail(editingExpense))
                            if (index != -1) {
                                val updatedExpense = Expense(
                                    id = editingExpense.id,
                                    name = name,
                                    description = desc,
                                    amount = amount,
                                    date = date,
                                    categoryName = cat,
                                    imageUri = img,
                                    subExpenses = subExps
                                )
                                homeBackstack = homeBackstack.toMutableList().apply {
                                    set(index, Screen.ExpenseDetail(updatedExpense))
                                }
                            }
                        } else {
                            // Add new expense
                            viewModel.addExpense(name, desc, amount, date, cat, img, subExps)
                        }
                        showAddExpenseDialog = false
                        expenseToEdit = null
                    },
                    onAddCategoryClick = { showAddCategoryDialog = true }
                )
            }

            // Add Category Dialog
            if (showAddCategoryDialog) {
                AddCategoryDialog(
                    onDismiss = { showAddCategoryDialog = false },
                    onConfirm = { name, color, icon ->
                        viewModel.addCategory(name, color, icon)
                        showAddCategoryDialog = false
                    }
                )
            }

            // Delete Category Confirmation Dialog
            if (categoryToDelete != null) {
                AlertDialog(
                    onDismissRequest = { categoryToDelete = null },
                    title = { Text("Delete Category", fontWeight = FontWeight.Bold) },
                    text = { Text("Are you sure you want to delete the category \"${categoryToDelete?.name}\"?\nExpenses belonging to this category will not be deleted but they will not have an associated category.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                categoryToDelete?.let { cat ->
                                    val currentScreen = homeBackstack.lastOrNull()
                                    if (currentScreen is Screen.CategoryDetail && currentScreen.category.name == cat.name) {
                                        homeBackstack = listOf(Screen.CategoryList)
                                    }
                                    viewModel.deleteCategory(cat)
                                }
                                categoryToDelete = null
                            }
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { categoryToDelete = null }) {
                            Text("Cancel", color = Color(0xFF7C7C7C))
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = Color.White
                )
            }

            // Full Screen Image Preview Dialog
            if (selectedPreviewImageUri != null) {
                Dialog(
                    onDismissRequest = { selectedPreviewImageUri = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.92f))
                            .clickable { selectedPreviewImageUri = null }
                    ) {
                        AsyncImage(
                            model = selectedPreviewImageUri,
                            contentDescription = "Receipt Image View",
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(16.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Fit
                        )
                        IconButton(
                            onClick = { selectedPreviewImageUri = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(24.dp)
                                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Preview",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN: Home Category Cards Overview
// ==========================================
@Composable
fun HomeScreenCategoryList(
    categories: List<Category>,
    categoryTotals: Map<String, Double>,
    onCategoryClick: (Category) -> Unit,
    onCategoryLongClick: (Category) -> Unit
) {
    var searchCategoryQuery by remember { mutableStateOf("") }

    val filteredCategories = remember(categories, searchCategoryQuery) {
        categories.filter {
            it.name.contains(searchCategoryQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Curved Top Emerald Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E4B43),
                            Color(0xFF1D6F64)
                        )
                    ),
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                )
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp)
            ) {
                Text(
                    text = "Rajveer Expenses Trackers",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Expense Tracker",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        }

        // Glassmorphism Search Bar, overlapping bottom corner of header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset(y = (-28).dp)
        ) {
            OutlinedTextField(
                value = searchCategoryQuery,
                onValueChange = { searchCategoryQuery = it },
                placeholder = {
                    Text(
                        "Search Categories...",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                },
                trailingIcon = {
                    if (searchCategoryQuery.isNotEmpty()) {
                        IconButton(onClick = { searchCategoryQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                    .border(
                        width = 1.1.dp,
                        color = Color.White.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .testTag("search_field"),
                shape = RoundedCornerShape(18.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = Color.White
                )
            )
        }

        // Categories List Header
        Text(
            text = "All Categories",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF111111),
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .offset(y = (-12).dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        if (filteredCategories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Category,
                        contentDescription = "No Categories",
                        tint = Color(0xFF7C7C7C).copy(alpha = 0.4f),
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = "No categories found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7C7C7C)
                    )
                    Text(
                        text = "Create a category to begin tracking spends.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C7C7C).copy(alpha = 0.8f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .offset(y = (-8).dp)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 90.dp)
            ) {
                items(filteredCategories, key = { it.name }) { category ->
                    val grandTotal = categoryTotals[category.name] ?: 0.0
                    CategoryCardItem(
                        category = category,
                        grandTotal = grandTotal,
                        onClick = { onCategoryClick(category) },
                        onLongClick = { onCategoryLongClick(category) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryCardItem(
    category: Category,
    grandTotal: Double,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val categoryColor = remember(category.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(category.colorHex))
        } catch (e: Exception) {
            Color(0xFF0E4B43)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Circular colored icon badge
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(categoryColor.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = getIconByName(category.iconName),
                        contentDescription = category.name,
                        tint = categoryColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF111111),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = String.format(Locale.getDefault(), "₹%,.2f", grandTotal),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF111111)
                )

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Details",
                    tint = Color(0xFF7C7C7C),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// ==========================================
// SCREEN: Category Details & Date Grouped Spends
// ==========================================
@Composable
fun CategoryDetailView(
    category: Category,
    expenses: List<Expense>,
    categories: List<Category>,
    onBackClick: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onImageClick: (String) -> Unit,
    onDeleteCategoryClick: () -> Unit
) {
    var searchExpenseQuery by remember { mutableStateOf("") }

    val categoryColor = remember(category.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(category.colorHex))
        } catch (e: Exception) {
            Color(0xFF0E4B43)
        }
    }

    val categoryExpenses = remember(expenses, category, searchExpenseQuery) {
        expenses.filter {
            it.categoryName == category.name &&
                    (searchExpenseQuery.isEmpty() ||
                            it.name.contains(searchExpenseQuery, ignoreCase = true) ||
                            it.description.contains(searchExpenseQuery, ignoreCase = true))
        }
    }

    // Calculate sum specifically of this category
    val totalCategorySpends = remember(categoryExpenses) {
        categoryExpenses.sumOf { it.amount }
    }

    // Group expenses by Date
    val groupedExpenses = remember(categoryExpenses) {
        categoryExpenses.groupBy { expense ->
            if (expense.date <= 0L) {
                "Date not set"
            } else {
                val sdf = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
                sdf.format(Date(expense.date))
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Redesigned curved dark header for category context
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E4B43),
                            Color(0xFF1D6F64)
                        )
                    ),
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                IconButton(onClick = onDeleteCategoryClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Category",
                        tint = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Main display column
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Premium total card styled beautifully with curved lines
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = categoryColor),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Total in ${category.name}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(Locale.getDefault(), "₹%,.2f", totalCategorySpends),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Search only inside category
            OutlinedTextField(
                value = searchExpenseQuery,
                onValueChange = { searchExpenseQuery = it },
                placeholder = { Text("Search spends inside this category...", color = Color(0xFF7C7C7C), fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color(0xFF7C7C7C)
                    )
                },
                trailingIcon = {
                    if (searchExpenseQuery.isNotEmpty()) {
                        IconButton(onClick = { searchExpenseQuery = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear search", tint = Color(0xFF7C7C7C))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = Color(0xFF0E4B43),
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color(0xFF111111),
                    unfocusedTextColor = Color(0xFF111111)
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Scrollable grouped list
            if (categoryExpenses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Empty",
                            tint = Color(0xFF7C7C7C).copy(alpha = 0.4f),
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "No spends recorded",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C7C7C)
                        )
                        Text(
                            text = if (searchExpenseQuery.isNotEmpty()) "No match for '$searchExpenseQuery'" else "Tap '+' to add your first expense here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7C7C7C).copy(alpha = 0.7f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    groupedExpenses.forEach { (dateStr, list) ->
                        // Header showing date
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Date",
                                    tint = Color(0xFF7C7C7C),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF111111)
                                )
                            }
                        }

                        items(list, key = { it.id }) { expense ->
                            CategoryExpenseItemCard(
                                expense = expense,
                                categoryColor = categoryColor,
                                onClick = { onExpenseClick(expense) },
                                onDelete = { onDeleteExpense(expense) },
                                onImageClick = { onImageClick(expense.imageUri!!) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryExpenseItemCard(
    expense: Expense,
    categoryColor: Color,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onImageClick: () -> Unit
) {
    var expandedMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 1.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.06f)
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Optional receipt image thumbnail on left
                if (!expense.imageUri.isNullOrEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFECEFF1))
                            .clickable { onImageClick() }
                    ) {
                        AsyncImage(
                            model = expense.imageUri,
                            contentDescription = "Thumbnail",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                } else {
                    // Modern bullet circle with category color
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(categoryColor.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(categoryColor, CircleShape)
                        )
                    }
                }

                // Name and optional subtitle
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = expense.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF111111),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (expense.description.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = expense.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7C7C7C),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right amount & options menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (expense.amount <= 0.0) "Amt not set" else String.format(Locale.getDefault(), "₹%,.2f", expense.amount),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Black,
                    color = if (expense.amount <= 0.0) Color(0xFF7C7C7C).copy(alpha = 0.7f) else Color(0xFF0E4B43)
                )

                Box {
                    IconButton(onClick = { expandedMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options",
                            tint = Color(0xFF7C7C7C),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = expandedMenu,
                        onDismissRequest = { expandedMenu = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        DropdownMenuItem(
                            text = { Text("View Details", color = Color(0xFF111111)) },
                            leadingIcon = { Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = Color(0xFF0E4B43)) },
                            onClick = {
                                expandedMenu = false
                                onClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Spends", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                expandedMenu = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN: Expense Details Hero Card Overlay
// ==========================================
@Composable
fun ExpenseDetailView(
    expense: Expense,
    categories: List<Category>,
    onBackClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onImagePreview: (String) -> Unit
) {
    val context = LocalContext.current

    val matchedCategory = remember(categories, expense.categoryName) {
        categories.find { it.name == expense.categoryName }
    }

    val categoryColor = remember(matchedCategory?.colorHex) {
        try {
            Color(android.graphics.Color.parseColor(matchedCategory?.colorHex ?: "#0E4B43"))
        } catch (e: Exception) {
            Color(0xFF0E4B43)
        }
    }

    val formattedDate = remember(expense.date) {
        if (expense.date <= 0L) {
            "Date not set"
        } else {
            val sdf = SimpleDateFormat("dd MMMM yyyy, hh:mm a", Locale.getDefault())
            sdf.format(Date(expense.date))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Hero Header (Image or gradient block)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        ) {
            if (!expense.imageUri.isNullOrEmpty()) {
                AsyncImage(
                    model = expense.imageUri,
                    contentDescription = "Receipt Image Hero",
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onImagePreview(expense.imageUri) },
                    contentScale = ContentScale.Crop
                )
                // Linear dark cover shadow
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.4f),
                                    Color.Black.copy(alpha = 0.1f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            } else {
                // Sleek premium default geometric gradient block
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    categoryColor,
                                    Color(0xFF1D6F64)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = getIconByName(matchedCategory?.iconName ?: "category"),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(110.dp)
                    )
                }
            }

            // Top overlay bar with round button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            }
        }

        // Beautiful overlapping white card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-32).dp)
                .shadow(16.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Category Tag pill
                Box(
                    modifier = Modifier
                        .background(categoryColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .align(Alignment.Start)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = getIconByName(matchedCategory?.iconName ?: "category"),
                            contentDescription = null,
                            tint = categoryColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = expense.categoryName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = categoryColor
                        )
                    }
                }

                // Title
                Text(
                    text = expense.name,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF111111)
                )

                // Large Amount
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (expense.amount <= 0.0) "Amt not set" else String.format(Locale.getDefault(), "₹%,.2f", expense.amount),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = if (expense.amount <= 0.0) Color(0xFF7C7C7C) else Color(0xFFFF7A00)
                    )
                }

                HorizontalDivider(color = Color(0xFFECEFF1))

                // Date row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFFF6F7F9), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = Color(0xFF0E4B43),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Date & Time",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C7C7C)
                        )
                        Text(
                            text = formattedDate,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111111)
                        )
                    }
                }

                // Description
                if (expense.description.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Details / Description",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C7C7C)
                        )
                        Text(
                            text = expense.description,
                            fontSize = 14.sp,
                            color = Color(0xFF111111),
                            lineHeight = 20.sp
                        )
                    }
                }

                // Sub Expenses breakdown list (Invoice table look)
                if (!expense.subExpenses.isNullOrEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF6F7F9), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Sub-Expenses Itemized Breakdown",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0E4B43)
                        )

                        expense.subExpenses.forEach { sub ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .background(categoryColor, CircleShape)
                                    )
                                    Text(
                                        text = sub.name,
                                        fontSize = 13.sp,
                                        color = Color(0xFF111111),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = String.format(Locale.getDefault(), "₹%,.2f", sub.amount),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF111111)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = Color(0xFFECEFF1))

                // Action buttons row: Edit, Delete, Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Edit button
                    OutlinedButton(
                        onClick = onEditClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF0E4B43)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0E4B43))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                            Text("Edit", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Share button
                    Button(
                        onClick = {
                            val shareIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Expense details")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Spends: ${expense.name}\n" +
                                            "Amount: ${if (expense.amount <= 0.0) "Not set" else "₹" + expense.amount}\n" +
                                            "Category: ${expense.categoryName}\n" +
                                            "Date: $formattedDate\n" +
                                            "Description: ${expense.description}"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Spends Details"))
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(16.dp))
                            Text("Share", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    // Delete button (IconButton styled specifically)
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Red.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = Color.Red
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB: Analytics Dashboard (Custom Graph & Spend breakdowns)
// ==========================================
@Composable
fun AnalyticsDashboard(
    categories: List<Category>,
    expenses: List<Expense>,
    categoryTotals: Map<String, Double>
) {
    val totalSpend = remember(expenses) {
        expenses.sumOf { it.amount }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Top Curved Green Block
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E4B43),
                            Color(0xFF1D6F64)
                        )
                    ),
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                )
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp)
            ) {
                Text(
                    text = "Spending Analytics",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    text = "Visual summary of all recorded spends",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Net Total Spend Banner Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Total Combined Outflow",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7C7C7C)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(Locale.getDefault(), "₹%,.2f", totalSpend),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0E4B43)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Across ${expenses.size} total entries",
                        fontSize = 11.sp,
                        color = Color(0xFF7C7C7C)
                    )
                }
            }

            // Category Spend Meters
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Outflow Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111111)
                    )

                    if (categories.isEmpty() || totalSpend <= 0.0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Add positive expenses to generate charts.",
                                fontSize = 13.sp,
                                color = Color(0xFF7C7C7C)
                            )
                        }
                    } else {
                        categories.forEach { category ->
                            val catSpend = categoryTotals[category.name] ?: 0.0
                            val percentage = if (totalSpend > 0.0) (catSpend / totalSpend).toFloat() else 0f
                            val categoryColor = remember(category.colorHex) {
                                try {
                                    Color(android.graphics.Color.parseColor(category.colorHex))
                                } catch (e: Exception) {
                                    Color(0xFF0E4B43)
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(categoryColor, CircleShape)
                                        )
                                        Text(
                                            text = category.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF111111)
                                        )
                                    }
                                    Text(
                                        text = String.format(
                                            Locale.getDefault(),
                                            "₹%,.0f (%.1f%%)",
                                            catSpend,
                                            percentage * 100
                                        ),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF111111)
                                    )
                                }

                                // Visual Horizontal progress bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFECEFF1))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fraction = percentage.coerceIn(0f, 1f))
                                            .clip(CircleShape)
                                            .background(categoryColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB: Settings & Demo Data Loader Screen
// ==========================================
@Composable
fun SettingsView(
    viewModel: ExpenseViewModel,
    categories: List<Category>,
    expenses: List<Expense>,
    themePreference: String,
    onThemeChange: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showClearDataConfirm by remember { mutableStateOf(false) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Top Curved Block
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E4B43),
                            Color(0xFF1D6F64)
                        )
                    ),
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                )
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp)
            ) {
                Text(
                    text = "App Settings",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    text = "Configure limits & developer options",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Preferences section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Preferences",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Active Currency", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Default formatting style", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Text("INR (₹)", fontWeight = FontWeight.Black, color = Color(0xFF0E4B43))
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("App Theme", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("Force Light, Dark, or follow system", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        // Theme Switcher Group
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val options = listOf(
                                Triple("light", Icons.Default.WbSunny, "Light"),
                                Triple("dark", Icons.Default.NightsStay, "Dark"),
                                Triple("system", Icons.Default.Settings, "System")
                            )
                            options.forEach { (mode, icon, label) ->
                                val isSelected = themePreference == mode
                                val tintColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                val bg = if (isSelected) Color(0xFF0E4B43) else MaterialTheme.colorScheme.surfaceVariant
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .clickable { onThemeChange(mode) }
                                        .testTag("theme_btn_$mode"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = tintColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Categories Management section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Categories & Styling",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manage Categories", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            Text("View, edit colors/icons, or delete categories", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { showManageCategoriesDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("manage_categories_btn")
                        ) {
                            Text("Manage", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Developer / Demo Loader options
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(3.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Developer & Sandbox Tools",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Quickly test the redesigned layout by loading high-fidelity mock demo data or flushing the database.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            // Seed realistic mock data
                            seedDemoMockData(viewModel)
                            Toast.makeText(context, "Mock Demo Data seeded successfully!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Seed Realistic Sandbox Data", fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    Button(
                        onClick = { showClearDataConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = Color.Red, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Flush / Wipe Database", fontWeight = FontWeight.Bold, color = Color.Red)
                    }
                }
            }

            // Info credits
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Rajveer Expenses Trackers",
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Premium Minimalist Spends Manager",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "v1.0.0 • Material 3",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }

    if (showClearDataConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDataConfirm = false },
            title = { Text("Flushing Database", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete ALL categories and expenses? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        categories.forEach { viewModel.deleteCategory(it) }
                        expenses.forEach { viewModel.deleteExpense(it) }
                        showClearDataConfirm = false
                        Toast.makeText(context, "Database cleared!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Clear All", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataConfirm = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showManageCategoriesDialog) {
        ManageCategoriesDialog(
            viewModel = viewModel,
            categories = categories,
            onDismiss = { showManageCategoriesDialog = false }
        )
    }
}

// Seeding sandbox data
fun seedDemoMockData(viewModel: ExpenseViewModel) {
    // 1. Seed demo categories
    viewModel.addCategory("Food & Dining", "#FF7043", "restaurant")
    viewModel.addCategory("Transport", "#42A5F5", "directions_car")
    viewModel.addCategory("Shopping", "#EC407A", "shopping_bag")
    viewModel.addCategory("Bills & Utilities", "#26A69A", "receipt")
    viewModel.addCategory("Health & Fitness", "#66BB6A", "favorite")

    val calendar = Calendar.getInstance()

    // 2. Add realistic demo expenses
    calendar.set(2026, Calendar.JULY, 12, 13, 15)
    viewModel.addExpense(
        name = "Lunch at Cafe",
        description = "Cafe Brownie with hot latte and wrap",
        amount = 450.0,
        date = calendar.timeInMillis,
        categoryName = "Food & Dining",
        imageUri = null,
        subExpenses = listOf(
            SubExpense("Brownie", 200.0),
            SubExpense("Latte", 150.0),
            SubExpense("Veg Wrap", 100.0)
        )
    )

    calendar.set(2026, Calendar.JULY, 12, 20, 30)
    viewModel.addExpense(
        name = "Dinner Burger King",
        description = "Whopper combo dinner with fries",
        amount = 650.0,
        date = calendar.timeInMillis,
        categoryName = "Food & Dining",
        imageUri = null
    )

    calendar.set(2026, Calendar.JULY, 11, 10, 0)
    viewModel.addExpense(
        name = "Uber Office Ride",
        description = "Daily commuting ride",
        amount = 320.0,
        date = calendar.timeInMillis,
        categoryName = "Transport",
        imageUri = null
    )

    calendar.set(2026, Calendar.JULY, 10, 15, 45)
    viewModel.addExpense(
        name = "Nike Running Shoes",
        description = "Nike Air Zoom Peg sports edition",
        amount = 6780.0,
        date = calendar.timeInMillis,
        categoryName = "Shopping",
        imageUri = null
    )

    calendar.set(2026, Calendar.JULY, 8, 11, 0)
    viewModel.addExpense(
        name = "Monthly Electricity",
        description = "Home electric board bills",
        amount = 3250.0,
        date = calendar.timeInMillis,
        categoryName = "Bills & Utilities",
        imageUri = null
    )

    calendar.set(2026, Calendar.JULY, 6, 9, 30)
    viewModel.addExpense(
        name = "Protein Powder",
        description = "Gold Standard Whey Chocolate",
        amount = 1980.0,
        date = calendar.timeInMillis,
        categoryName = "Health & Fitness",
        imageUri = null
    )
}

// ==========================================
// COMPONENT: Add / Edit Expense Dialog
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseDialog(
    categories: List<Category>,
    existingExpense: Expense? = null,
    defaultCategoryName: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, Long, String, String?, List<SubExpense>) -> Unit,
    onAddCategoryClick: () -> Unit
) {
    var name by remember { mutableStateOf(existingExpense?.name ?: "") }
    var description by remember { mutableStateOf(existingExpense?.description ?: "") }
    var amountStr by remember {
        mutableStateOf(
            if (existingExpense != null && existingExpense.amount > 0.0) {
                String.format(Locale.getDefault(), "%.2f", existingExpense.amount)
            } else ""
        )
    }
    var selectedDateMs by remember { mutableStateOf(existingExpense?.date ?: 0L) }
    var selectedCategoryName by remember {
        mutableStateOf(
            existingExpense?.categoryName
                ?: defaultCategoryName
                ?: categories.firstOrNull()?.name
                ?: ""
        )
    }
    var imageUri by remember { mutableStateOf<String?>(existingExpense?.imageUri) }
    var expandedDropdown by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Sub-Expenses states
    var subExpensesList by remember { mutableStateOf(existingExpense?.subExpenses ?: listOf<SubExpense>()) }
    var newSubExpenseName by remember { mutableStateOf("") }
    var newSubExpenseAmountStr by remember { mutableStateOf("") }

    val formattedDate = remember(selectedDateMs) {
        if (selectedDateMs <= 0L) {
            "Date not set"
        } else {
            val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            sdf.format(Date(selectedDateMs))
        }
    }

    val datePickerDialog = remember {
        val calendar = Calendar.getInstance()
        if (selectedDateMs > 0L) {
            calendar.timeInMillis = selectedDateMs
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val newCalendar = Calendar.getInstance()
                newCalendar.set(year, month, dayOfMonth)
                selectedDateMs = newCalendar.timeInMillis
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    val pickMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            imageUri = uri.toString()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp)),
            color = Color.White,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Title Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (existingExpense != null) "Edit Spends" else "Add Spends",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0E4B43)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF7C7C7C))
                        }
                    }

                    // Name Input
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Expense Title (Required)") },
                        placeholder = { Text("e.g. Lunch with client") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_name_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF0E4B43),
                            focusedLabelColor = Color(0xFF0E4B43)
                        )
                    )

                    // Amount Input
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount (₹) (Optional)") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_amount_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        prefix = { Text("₹ ") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF0E4B43),
                            focusedLabelColor = Color(0xFF0E4B43)
                        )
                    )

                    // Sub-Expenses section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF6F7F9), RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFFECEFF1), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Itemized Break-up (Optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0E4B43)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        if (subExpensesList.isNotEmpty()) {
                            subExpensesList.forEachIndexed { index, sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .background(Color(0xFF0E4B43), CircleShape)
                                        )
                                        Text(
                                            text = sub.name,
                                            fontSize = 13.sp,
                                            color = Color(0xFF111111)
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = String.format(Locale.getDefault(), "₹%.2f", sub.amount),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF111111)
                                        )
                                        IconButton(
                                            onClick = {
                                                subExpensesList = subExpensesList.filterIndexed { idx, _ -> idx != index }
                                                val newSum = subExpensesList.sumOf { it.amount }
                                                amountStr = if (newSum > 0.0) String.format(Locale.getDefault(), "%.2f", newSum) else ""
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete Item",
                                                tint = Color.Red,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFFECEFF1))
                        }

                        // Add item fields
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newSubExpenseName,
                                onValueChange = { newSubExpenseName = it },
                                placeholder = { Text("Item", fontSize = 12.sp) },
                                modifier = Modifier
                                    .weight(1.5f)
                                    .heightIn(min = 40.dp),
                                maxLines = 1,
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF0E4B43)
                                )
                            )
                            OutlinedTextField(
                                value = newSubExpenseAmountStr,
                                onValueChange = { newSubExpenseAmountStr = it },
                                placeholder = { Text("Amt", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp),
                                maxLines = 1,
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF0E4B43)
                                )
                            )
                            IconButton(
                                onClick = {
                                    val amt = newSubExpenseAmountStr.toDoubleOrNull() ?: 0.0
                                    if (newSubExpenseName.isBlank()) {
                                        Toast.makeText(context, "Enter item name", Toast.LENGTH_SHORT).show()
                                    } else if (amt <= 0.0) {
                                        Toast.makeText(context, "Enter valid amount", Toast.LENGTH_SHORT).show()
                                    } else {
                                        subExpensesList = subExpensesList + SubExpense(newSubExpenseName, amt)
                                        newSubExpenseName = ""
                                        newSubExpenseAmountStr = ""
                                        val newSum = subExpensesList.sumOf { it.amount }
                                        amountStr = String.format(Locale.getDefault(), "%.2f", newSum)
                                    }
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color(0xFF0E4B43), RoundedCornerShape(8.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add Item",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Category Selector
                    ExposedDropdownMenuBox(
                        expanded = expandedDropdown,
                        onExpandedChange = { expandedDropdown = !expandedDropdown }
                    ) {
                        OutlinedTextField(
                            value = selectedCategoryName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("expense_category_dropdown"),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF0E4B43),
                                focusedLabelColor = Color(0xFF0E4B43)
                            )
                        )

                        ExposedDropdownMenu(
                            expanded = expandedDropdown,
                            onDismissRequest = { expandedDropdown = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            categories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name, color = Color(0xFF111111)) },
                                    onClick = {
                                        selectedCategoryName = category.name
                                        expandedDropdown = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("+ Add New Category", color = Color(0xFF0E4B43), fontWeight = FontWeight.Bold) },
                                onClick = {
                                    expandedDropdown = false
                                    onAddCategoryClick()
                                }
                            )
                        }
                    }

                    // Date Picker Select
                    Surface(
                        onClick = { datePickerDialog.show() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFECEFF1), RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Calendar",
                                    tint = Color(0xFF0E4B43)
                                )
                                Column {
                                    Text(
                                        text = "Expense Date (Optional)",
                                        fontSize = 11.sp,
                                        color = Color(0xFF7C7C7C)
                                    )
                                    Text(
                                        text = formattedDate,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF111111)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (selectedDateMs > 0L) {
                                    TextButton(
                                        onClick = { selectedDateMs = 0L },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Clear", color = Color.Red, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = if (selectedDateMs <= 0L) "Set Date" else "Change",
                                    color = Color(0xFF0E4B43),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Upload Image area
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Expense Receipt (Optional)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C7C7C)
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        if (imageUri != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF6F7F9))
                            ) {
                                AsyncImage(
                                    model = imageUri,
                                    contentDescription = "Receipt Attachment",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            pickMedia.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.6f)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Replace", fontSize = 11.sp, color = Color.White)
                                    }
                                    Button(
                                        onClick = { imageUri = null },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Remove", fontSize = 11.sp, color = Color.White)
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    pickMedia.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0E4B43)),
                                border = BorderStroke(1.dp, Color(0xFFECEFF1))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.Image, contentDescription = "Add image", modifier = Modifier.size(18.dp))
                                    Text("Upload Receipt/Image", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Details notes Input
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Details / Note (Optional)") },
                        placeholder = { Text("Add transaction details or location") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_desc_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF0E4B43),
                            focusedLabelColor = Color(0xFF0E4B43)
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bottom Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF7C7C7C)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7C7C7C))
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val amount = amountStr.toDoubleOrNull() ?: 0.0
                            if (name.isBlank()) {
                                Toast.makeText(context, "Please enter an expense title", Toast.LENGTH_SHORT).show()
                            } else if (selectedCategoryName.isBlank()) {
                                Toast.makeText(context, "Please select/add a category first", Toast.LENGTH_SHORT).show()
                            } else {
                                onConfirm(
                                    name.trim(),
                                    description.trim(),
                                    amount,
                                    selectedDateMs,
                                    selectedCategoryName,
                                    imageUri,
                                    subExpensesList
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("confirm_expense_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43))
                    ) {
                        Text("Save Spends", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var categoryName by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf("#FF7043") }
    var selectedIconName by remember { mutableStateOf("category") }
    val context = LocalContext.current

    val presetColors = listOf(
        "#0E4B43", // Emerald Green
        "#FF7043", // Orange
        "#42A5F5", // Blue
        "#AB47BC", // Purple
        "#EC407A", // Pink
        "#26A69A", // Teal
        "#66BB6A", // Green
        "#FFA726", // Amber
        "#78909C", // Blue Grey
        "#5C6BC0", // Indigo
        "#26C6DA", // Cyan
        "#8D6E63"  // Brown
    )

    Dialog(
        onDismissRequest = onDismiss
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(20.dp)),
            color = Color.White,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Create New Category",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0E4B43)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Category Name Textfield
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Travel, Gym, Rent") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF0E4B43),
                        focusedLabelColor = Color(0xFF0E4B43)
                    )
                )

                // Color Selection Palette Grid
                Column {
                    Text(
                        text = "Select Palette Color",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C7C7C),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.height(72.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(presetColors) { colorHex ->
                            val color = remember(colorHex) { Color(android.graphics.Color.parseColor(colorHex)) }
                            val isSelected = selectedColorHex == colorHex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable { selectedColorHex = colorHex }
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) Color(0xFF111111) else Color.Transparent,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                // Icon Selection Grid
                Column {
                    Text(
                        text = "Select Category Icon",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C7C7C),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.height(72.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableIconList) { (iconName, _) ->
                            val isSelected = selectedIconName == iconName
                            val color = remember(selectedColorHex) { Color(android.graphics.Color.parseColor(selectedColorHex)) }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) color.copy(alpha = 0.2f) else Color(0xFFF6F7F9)
                                    )
                                    .clickable { selectedIconName = iconName }
                                    .border(
                                        width = if (isSelected) 2.dp else 0.dp,
                                        color = if (isSelected) color else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = getIconByName(iconName),
                                    contentDescription = iconName,
                                    tint = if (isSelected) color else Color(0xFF7C7C7C),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Action Buttons at Bottom
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF7C7C7C)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7C7C7C))
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (categoryName.isBlank()) {
                                Toast.makeText(context, "Please enter a category name", Toast.LENGTH_SHORT).show()
                            } else {
                                onConfirm(categoryName.trim(), selectedColorHex, selectedIconName)
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("confirm_category_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43))
                    ) {
                        Text("Save Category", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun EditCategoryDialog(
    category: Category,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var categoryName by remember { mutableStateOf(category.name) }
    var selectedColorHex by remember { mutableStateOf(category.colorHex) }
    var selectedIconName by remember { mutableStateOf(category.iconName) }
    val context = LocalContext.current

    val presetColors = listOf(
        "#0E4B43", // Emerald Green
        "#FF7043", // Orange
        "#42A5F5", // Blue
        "#AB47BC", // Purple
        "#EC407A", // Pink
        "#26A69A", // Teal
        "#66BB6A", // Green
        "#FFA726", // Amber
        "#78909C", // Blue Grey
        "#5C6BC0", // Indigo
        "#26C6DA", // Cyan
        "#8D6E63"  // Brown
    )

    Dialog(
        onDismissRequest = onDismiss
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Edit Category",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0E4B43)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Category Name Textfield
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g. Travel, Gym, Rent") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_category_name_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF0E4B43),
                        focusedLabelColor = Color(0xFF0E4B43)
                    )
                )

                // Color Selection Palette Grid
                Column {
                    Text(
                        text = "Select Palette Color",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C7C7C),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.height(72.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(presetColors) { colorHex ->
                            val color = remember(colorHex) { Color(android.graphics.Color.parseColor(colorHex)) }
                            val isSelected = selectedColorHex == colorHex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable { selectedColorHex = colorHex }
                                    .border(
                                        width = if (isSelected) 3.dp else 0.dp,
                                        color = if (isSelected) Color(0xFF111111) else Color.Transparent,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                // Icon Selection Grid
                Column {
                    Text(
                        text = "Select Category Icon",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C7C7C),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.height(72.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableIconList) { (iconName, _) ->
                            val isSelected = selectedIconName == iconName
                            val color = remember(selectedColorHex) { Color(android.graphics.Color.parseColor(selectedColorHex)) }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) color.copy(alpha = 0.2f) else Color(0xFFF6F7F9)
                                    )
                                    .clickable { selectedIconName = iconName }
                                    .border(
                                        width = if (isSelected) 2.dp else 0.dp,
                                        color = if (isSelected) color else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = getIconByName(iconName),
                                    contentDescription = iconName,
                                    tint = if (isSelected) color else Color(0xFF7C7C7C),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Action Buttons at Bottom
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF7C7C7C)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7C7C7C))
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (categoryName.isBlank()) {
                                Toast.makeText(context, "Please enter a category name", Toast.LENGTH_SHORT).show()
                            } else {
                                onConfirm(categoryName.trim(), selectedColorHex, selectedIconName)
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("confirm_edit_category_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43))
                    ) {
                        Text("Update Category", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun ManageCategoriesDialog(
    viewModel: ExpenseViewModel,
    categories: List<Category>,
    onDismiss: () -> Unit
) {
    var categoryToEdit by remember { mutableStateOf<Category?>(null) }
    var categoryToDeleteConfirm by remember { mutableStateOf<Category?>(null) }

    Dialog(
        onDismissRequest = onDismiss
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Manage Categories",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0E4B43)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { category ->
                        val parsedColor = try {
                            Color(android.graphics.Color.parseColor(category.colorHex))
                        } catch (e: Exception) {
                            Color(0xFF0E4B43)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(parsedColor.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = getIconByName(category.iconName),
                                        contentDescription = category.name,
                                        tint = parsedColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = category.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { categoryToEdit = category }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Category",
                                        tint = Color(0xFF0E4B43),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { categoryToDeleteConfirm = category }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Category",
                                        tint = Color.Red,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E4B43)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    categoryToEdit?.let { category ->
        EditCategoryDialog(
            category = category,
            onDismiss = { categoryToEdit = null },
            onConfirm = { name, color, icon ->
                viewModel.updateCategory(category, Category(name, color, icon))
                categoryToEdit = null
            }
        )
    }

    categoryToDeleteConfirm?.let { category ->
        AlertDialog(
            onDismissRequest = { categoryToDeleteConfirm = null },
            title = { Text("Delete Category", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete '${category.name}'? This will not delete the expenses under this category, but they will no longer be assigned to this category.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCategory(category)
                        categoryToDeleteConfirm = null
                    }
                ) {
                    Text("Delete", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDeleteConfirm = null }) {
                    Text("Cancel", color = Color(0xFF7C7C7C))
                }
            },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}
