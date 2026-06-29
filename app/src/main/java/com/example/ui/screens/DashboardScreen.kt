package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Goal
import com.example.model.Habit
import com.example.model.Task
import com.example.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
private fun getGeoTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFF0F172A),
    unfocusedTextColor = Color(0xFF0F172A),
    focusedLabelColor = SaaSPrimary,
    unfocusedLabelColor = Color(0xFF475569),
    focusedBorderColor = SaaSPrimary,
    unfocusedBorderColor = Color(0xFFCBD5E1),
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToAddTask: () -> Unit,
    onNavigateToTaskDetails: (Int) -> Unit,
    onNavigateToInsights: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val habits by viewModel.habits.collectAsState()
    val score by viewModel.productivityScore.collectAsState()
    val reminders by viewModel.smartReminders.collectAsState()
    val customCategories by viewModel.customCategories.collectAsState()

    val isDark by viewModel.isDarkMode.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var showVoiceDialog by remember { mutableStateOf(false) }

    // Dynamic adaptive colors based on dark theme
    val backgroundColor = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val cardColor = if (isDark) Color(0xFF1E293B) else Color.White
    val textPrimaryColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondaryColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val dividerColor = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)

    val pendingTasks = tasks.filter { it.status == "Pending" }.sortedBy { it.deadlineTime }
    val filteredPendingTasks = pendingTasks.filter { task ->
        val matchesSearch = if (searchQuery.isBlank()) true else {
            task.title.contains(searchQuery, ignoreCase = true) ||
            task.description.contains(searchQuery, ignoreCase = true) ||
            task.category.contains(searchQuery, ignoreCase = true) ||
            task.priorityLevel.contains(searchQuery, ignoreCase = true)
        }
        val matchesCategory = if (selectedCategoryFilter == "All") true else task.category == selectedCategoryFilter
        matchesSearch && matchesCategory
    }
    val completedTasksCount = tasks.count { it.status == "Completed" }
    val totalTasksCount = tasks.size

    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 0..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    if (showVoiceDialog) {
        VoiceCommandDialog(
            onDismissRequest = { showVoiceDialog = false },
            onTaskAdded = { task ->
                viewModel.addTask(task)
                showVoiceDialog = false
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = backgroundColor, // Adaptive background
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Voice Floating Action Button
                FloatingActionButton(
                    onClick = { showVoiceDialog = true },
                    containerColor = Color.White,
                    contentColor = SaaSPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .border(BorderStroke(1.dp, SaaSPrimary.copy(alpha = 0.25f)), RoundedCornerShape(16.dp))
                        .testTag("dashboard_voice_task_fab")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice Task Add", modifier = Modifier.size(20.dp), tint = SaaSPrimary)
                        Text("Voice Add", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SaaSPrimary)
                    }
                }

                // Main Add Task Floating Action Button
                FloatingActionButton(
                    onClick = onNavigateToAddTask,
                    containerColor = SaaSPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .testTag("dashboard_add_task_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Task", modifier = Modifier.size(28.dp))
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .testTag("dashboard_scroll_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "$greeting, ${currentUser?.username ?: "Hero"}!",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimaryColor
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = SaaSPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${currentUser?.role ?: "Student"} Workspace",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondaryColor
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Dark Mode Toggle
                        IconButton(
                            onClick = { viewModel.toggleDarkMode() },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0))
                                .testTag("dashboard_dark_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle Dark Mode",
                                tint = if (isDark) Color(0xFFFDE047) else SaaSPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onNavigateToInsights,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0))
                                .testTag("dashboard_insights_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.TrendingUp,
                                contentDescription = "View Productivity Insights",
                                tint = SaaSPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(SaaSPrimary.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (currentUser?.username?.take(1)?.uppercase() ?: "U"),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = SaaSPrimary
                            )
                        }
                    }
                }
            }

            // Global Search Bar Section
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search tasks, categories, or keywords...",
                            fontSize = 14.sp,
                            color = textSecondaryColor
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search icon",
                            tint = if (isDark) SaaSPrimary else Color(0xFF64748B),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search query",
                                    tint = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { showVoiceDialog = true },
                                modifier = Modifier.testTag("dashboard_mic_search_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Add task by voice",
                                    tint = SaaSPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimaryColor,
                        unfocusedTextColor = textPrimaryColor,
                        focusedBorderColor = SaaSPrimary,
                        unfocusedBorderColor = dividerColor,
                        focusedContainerColor = cardColor,
                        unfocusedContainerColor = cardColor,
                        cursorColor = SaaSPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_global_search_bar")
                )
            }

            // Summary Metrics Card (Productivity Score)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Productivity Index",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondaryColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    score >= 85 -> "Peak Execution 🚀"
                                    score >= 70 -> "Steady Pace ⚡"
                                    else -> "At Risk! ⚠️"
                                },
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimaryColor
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            // Task Completion Bar
                            Text(
                                text = "Tasks completed: $completedTasksCount/$totalTasksCount",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondaryColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { if (totalTasksCount > 0) completedTasksCount.toFloat() / totalTasksCount.toFloat() else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = SaaSPrimary,
                                trackColor = dividerColor
                            )
                        }
                        Spacer(modifier = Modifier.width(20.dp))
                        // Circle score view
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(80.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { score.toFloat() / 100f },
                                modifier = Modifier.size(80.dp),
                                color = when {
                                    score >= 85 -> Color(0xFF10B981) // Green
                                    score >= 70 -> SaaSPrimary
                                    else -> Color(0xFFEF4444) // Red
                                },
                                strokeWidth = 8.dp,
                                trackColor = dividerColor
                            )
                            Text(
                                text = "$score",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimaryColor
                            )
                        }
                    }
                }
            }

            // AI Recommendations Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(SaaSGradient)
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .padding(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "AI Recommendation",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "AI COMPANION RECOMMENDS",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = reminders.firstOrNull() ?: "Add tasks to receive optimal scheduler plans.",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                lineHeight = 20.sp,
                                modifier = Modifier.testTag("dashboard_ai_tip")
                            )
                        }
                    }
                }
            }

            // Productivity Insights Preview Call-to-Action Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToInsights() }
                        .testTag("dashboard_insights_preview_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                    border = BorderStroke(1.dp, SaaSPrimary.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ANALYZE PERFORMANCE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = SaaSPrimary,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Productivity Insights Dashboard",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Visualize your task completion rates over time, track efficiency trends, and see category effectiveness.",
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SaaSPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = "Open Insights",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Habit Streaks Carousel
            item {
                Column {
                    Text(
                        text = "Daily Habit Streaks",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimaryColor,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    if (habits.isEmpty()) {
                        Text(
                            text = "No habits tracked yet. Go to Habits tab to create one!",
                            fontSize = 13.sp,
                            color = textSecondaryColor,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(habits) { habit ->
                                val today = viewModel.getTodayString()
                                val isCompletedToday = habit.lastCompletedDate == today
                                Card(
                                    modifier = Modifier
                                        .width(150.dp)
                                        .clickable { viewModel.completeHabitToday(habit) }
                                        .testTag("dashboard_habit_card_${habit.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isCompletedToday) {
                                            if (isDark) Color(0xFF064E3B) else Color(0xFFECFDF5)
                                        } else {
                                            cardColor
                                        }
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(if (isCompletedToday) Color(0xFF10B981) else SaaSPrimary.copy(alpha = 0.1f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isCompletedToday) Icons.Default.Check else Icons.Default.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = if (isCompletedToday) Color.White else SaaSPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = habit.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimaryColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${habit.streakCount} Day Streak",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isCompletedToday) {
                                                if (isDark) Color(0xFF34D399) else Color(0xFF059669)
                                            } else {
                                                textSecondaryColor
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Urgent Deadlines List
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Urgent Deadlines",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimaryColor
                    )
                    Text(
                        text = "${filteredPendingTasks.size} pending",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SaaSPrimary
                    )
                }
            }

            // Categories Filter Chips
            item {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        val isAllSelected = selectedCategoryFilter == "All"
                        FilterChip(
                            selected = isAllSelected,
                            onClick = { selectedCategoryFilter = "All" },
                            label = { Text("All Tasks", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SaaSPrimary.copy(alpha = 0.15f),
                                selectedLabelColor = SaaSPrimary
                            ),
                            modifier = Modifier.testTag("filter_chip_All")
                        )
                    }

                    items(customCategories) { category ->
                        val isSelected = selectedCategoryFilter == category.name
                        val categoryColor = parseColorHex(category.colorHex)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategoryFilter = category.name },
                            label = { Text(category.name, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = categoryColor.copy(alpha = 0.15f),
                                selectedLabelColor = categoryColor
                            ),
                            modifier = Modifier.testTag("filter_chip_${category.name}")
                        )
                    }
                }
            }

            if (filteredPendingTasks.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Celebration, contentDescription = null, tint = SaaSPrimary, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (selectedCategoryFilter == "All") "No pending deadlines. Excellent work!" else "No pending deadlines in \"$selectedCategoryFilter\"!",
                                    fontSize = 14.sp,
                                    color = Color(0xFF64748B),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            } else {
                items(filteredPendingTasks) { task ->
                    val catColorHex = customCategories.find { it.name == task.category }?.colorHex ?: "#FF64748B"
                    TaskCard(
                        task = task,
                        categoryColorHex = catColorHex,
                        onCompleteToggle = {
                            viewModel.updateTask(task.copy(status = if (task.status == "Pending") "Completed" else "Pending"))
                        },
                        onNavigate = { onNavigateToTaskDetails(task.id) }
                    )
                }
            }
        }
    }
}

fun parseColorHex(hex: String, default: Color = Color(0xFF64748B)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        default
    }
}

@Composable
fun TaskCard(
    task: Task,
    categoryColorHex: String = "#FF64748B",
    onCompleteToggle: () -> Unit,
    onNavigate: () -> Unit
) {
    val deadlineDate = Date(task.deadlineTime)
    val sdf = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())
    val formattedDeadline = sdf.format(deadlineDate)

    val badgeColor = when (task.priorityLevel) {
        "Critical" -> Color(0xFFFEE2E2) // Light red
        "High" -> Color(0xFFFFEDD5) // Light orange
        "Medium" -> Color(0xFFEFF6FF) // Light blue
        else -> Color(0xFFF1F5F9) // Light gray
    }

    val badgeTextColor = when (task.priorityLevel) {
        "Critical" -> Color(0xFFEF4444)
        "High" -> Color(0xFFF97316)
        "Medium" -> Color(0xFF3B82F6)
        else -> Color(0xFF64748B)
    }

    val borderBarColor = when (task.priorityLevel) {
        "Critical" -> Color(0xFFEF4444)
        "High" -> Color(0xFFF97316)
        "Medium" -> SaaSPrimary
        else -> Color(0xFF94A3B8)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onNavigate() }
            .testTag("task_card_${task.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left geometric indicator bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(68.dp)
                    .background(borderBarColor)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Checkbox
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (task.status == "Completed") SaaSPrimary else Color(0xFFF1F5F9))
                        .clickable { onCompleteToggle() }
                        .testTag("task_checkbox_${task.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.status == "Completed") {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Info
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = task.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // Category Tag
                        val parsedColor = parseColorHex(categoryColorHex)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(parsedColor.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(task.category, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = parsedColor)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Alarm, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Due: $formattedDeadline",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Priority Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = task.priorityLevel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor
                    )
                }
            }
        }
    }
}

@Composable
fun GoalsScreen(viewModel: MainViewModel) {
    val goals by viewModel.goals.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Academic") }

    val categories = listOf("Academic", "Career", "Health", "Personal")

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFF8FAFC),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = SaaSPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_goal_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Goal")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Milestones & Goals",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
            Text(
                text = "Align tasks with long-term aspirations",
                fontSize = 13.sp,
                color = Color(0xFF64748B),
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            if (goals.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.Flag, contentDescription = null, tint = SaaSPrimary, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No active goals tracked yet.", fontSize = 14.sp, color = Color(0xFF64748B))
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(goals) { goal ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("goal_card_${goal.id}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = goal.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { viewModel.deleteGoal(goal) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(SaaSPrimary.copy(alpha = 0.1f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(goal.category, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SaaSPrimary)
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Goal Alignment Progress",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF64748B)
                                    )
                                    Text(
                                        text = "${goal.progress}%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SaaSPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Slider(
                                        value = goal.progress.toFloat(),
                                        onValueChange = { viewModel.updateGoal(goal.copy(progress = it.toInt())) },
                                        valueRange = 0f..100f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Define New Milestone", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("Milestone Goal Title") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("goal_title_input"),
                            colors = getGeoTextFieldColors()
                        )
                        Text("Category Target", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF475569))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            categories.forEach { cat ->
                                val selected = selectedCategory == cat
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) SaaSPrimary else Color(0xFFF1F5F9))
                                        .clickable { selectedCategory = cat },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(cat, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (selected) Color.White else Color(0xFF475569))
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newTitle.isNotBlank()) {
                                viewModel.addGoal(
                                    Goal(
                                        title = newTitle,
                                        targetDate = System.currentTimeMillis() + (30L * 24 * 3600 * 1000),
                                        progress = 0,
                                        category = selectedCategory
                                    )
                                )
                                newTitle = ""
                                showAddDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                        modifier = Modifier.testTag("goal_save_button")
                    ) {
                        Text("Save Goal")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) {
                        Text("Cancel", color = Color(0xFF64748B))
                    }
                }
            )
        }
    }
}

@Composable
fun HabitsScreen(viewModel: MainViewModel) {
    val habits by viewModel.habits.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var newHabitName by remember { mutableStateOf("") }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFF8FAFC),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = SaaSPrimary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_habit_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Habit")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Habit Streaks",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
            Text(
                text = "Daily incremental disciplines build massive scores",
                fontSize = 13.sp,
                color = Color(0xFF64748B),
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            if (habits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = SaaSPrimary, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No active habits tracked yet.", fontSize = 14.sp, color = Color(0xFF64748B))
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(habits) { habit ->
                        val today = viewModel.getTodayString()
                        val isCompletedToday = habit.lastCompletedDate == today

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("habit_card_${habit.id}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = habit.name,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = if (isCompletedToday) Color(0xFFF59E0B) else Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${habit.streakCount} Day Streak",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCompletedToday) Color(0xFFD97706) else Color(0xFF64748B)
                                        )
                                    }
                                }
                                
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = { viewModel.completeHabitToday(habit) },
                                        enabled = !isCompletedToday,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isCompletedToday) Color(0xFF10B981) else SaaSPrimary,
                                            disabledContainerColor = Color(0xFFD1FAE5)
                                        ),
                                        modifier = Modifier.testTag("habit_check_button_${habit.id}")
                                    ) {
                                        if (isCompletedToday) {
                                            Icon(Icons.Default.Check, contentDescription = "Done", tint = Color(0xFF059669))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Done", color = Color(0xFF059669), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        } else {
                                            Text("Log Daily", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    IconButton(onClick = { viewModel.deleteHabit(habit) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFF94A3B8), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Log New Habit Pattern", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                text = {
                    OutlinedTextField(
                        value = newHabitName,
                        onValueChange = { newHabitName = it },
                        label = { Text("Habit Name (e.g. Read SQL slides)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("habit_name_input"),
                        colors = getGeoTextFieldColors()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newHabitName.isNotBlank()) {
                                viewModel.addHabit(
                                    Habit(
                                        name = newHabitName,
                                        streakCount = 0,
                                        lastCompletedDate = "",
                                        frequency = "Daily"
                                    )
                                )
                                newHabitName = ""
                                showAddDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                        modifier = Modifier.testTag("habit_save_button")
                    ) {
                        Text("Log Habit")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) {
                        Text("Cancel", color = Color(0xFF64748B))
                    }
                }
            )
        }
    }
}

@Composable
fun SettingsScreen(viewModel: MainViewModel, onLogout: () -> Unit) {
    val currentUser by viewModel.currentUser.collectAsState()
    val score by viewModel.productivityScore.collectAsState()
    
    var dayStart by remember { mutableStateOf(viewModel.dailyStartTime) }
    var dayEnd by remember { mutableStateOf(viewModel.dailyEndTime) }
    var bufferSlider by remember { mutableStateOf(viewModel.dailyBufferPercentage.toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Workspace Settings",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )

        // Profile details Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(SaaSPrimary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = currentUser?.username?.take(1)?.uppercase() ?: "U",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = SaaSPrimary
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = currentUser?.username ?: "Anonymous User",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Workspace Persona: ${currentUser?.role ?: "Student"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }

        // Daily Planner Calibration settings
        Text(
            text = "AI Daily Scheduler Calibration",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155),
            modifier = Modifier.padding(top = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Day Start Time
                OutlinedTextField(
                    value = dayStart,
                    onValueChange = {
                        dayStart = it
                        viewModel.dailyStartTime = it
                    },
                    label = { Text("Day Core Start (24h style, e.g. 09:00)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_start_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = getGeoTextFieldColors()
                )

                // Day End Time
                OutlinedTextField(
                    value = dayEnd,
                    onValueChange = {
                        dayEnd = it
                        viewModel.dailyEndTime = it
                    },
                    label = { Text("Day Core End (24h style, e.g. 18:00)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_end_input"),
                    shape = RoundedCornerShape(10.dp),
                    colors = getGeoTextFieldColors()
                )

                // Buffer Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Buffer & Relaxation Ratio",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                        Text(
                            text = "${bufferSlider.toInt()}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = SaaSPrimary
                        )
                    }
                    Slider(
                        value = bufferSlider,
                        onValueChange = {
                            bufferSlider = it
                            viewModel.dailyBufferPercentage = it.toInt()
                        },
                        valueRange = 10f..40f
                    )
                    Text(
                        text = "Determines allocation of free breathing/buffer slots after urgent study blocks.",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Log out button
        Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("logout_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.Logout, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out of Workspace", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}
