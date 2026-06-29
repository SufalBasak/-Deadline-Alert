package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Task
import com.example.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val tasks by viewModel.tasks.collectAsState()
    val weeklySummaries by viewModel.weeklySummaries.collectAsState()
    val isGeneratingSummary by viewModel.isGeneratingSummary.collectAsState()
    val summaryError by viewModel.summaryError.collectAsState()

    var selectedRange7Days by remember { mutableStateOf(true) } // true for 7 days, false for 30 days
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var customApiKey by remember { mutableStateOf("") }
    var showKeySettings by remember { mutableStateOf(false) }

    // Unique Categories
    val categories = listOf("All") + tasks.map { it.category }.distinct()

    // 1. Filtered Tasks
    val filteredTasks = remember(tasks, selectedCategoryFilter) {
        if (selectedCategoryFilter == "All") {
            tasks
        } else {
            tasks.filter { it.category == selectedCategoryFilter }
        }
    }

    // 2. Prepare Timeline Data based on Range
    val rangeDaysCount = if (selectedRange7Days) 7 else 30
    val timelineData = remember(filteredTasks, rangeDaysCount) {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val labelSdf = SimpleDateFormat(if (rangeDaysCount == 7) "EEE" else "MM/dd", Locale.getDefault())

        val days = (0 until rangeDaysCount).map { offset ->
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_YEAR, -offset)
            c.time
        }.reversed()

        days.map { dayDate ->
            val dateStr = sdf.format(dayDate)
            val label = labelSdf.format(dayDate)

            // Find tasks due on this specific day
            val tasksOnDay = filteredTasks.filter { task ->
                sdf.format(Date(task.deadlineTime)) == dateStr
            }

            val total = tasksOnDay.size
            val completed = tasksOnDay.count { it.status == "Completed" }
            val rate = if (total > 0) completed.toFloat() / total.toFloat() else 0f

            DayStat(
                dateStr = dateStr,
                label = label,
                totalTasks = total,
                completedTasks = completed,
                completionRate = rate
            )
        }
    }

    // 3. Stats Computations
    val totalTasksCount = filteredTasks.size
    val completedTasksCount = filteredTasks.count { it.status == "Completed" }
    val overallCompletionRate = if (totalTasksCount > 0) {
        (completedTasksCount.toFloat() / totalTasksCount.toFloat() * 100).toInt()
    } else {
        0
    }

    // Category Breakdown (for the whole dataset or filtered)
    val categoryBreakdown = remember(tasks) {
        val allCats = listOf("Study", "Work", "Personal", "Health", "Other")
        allCats.map { cat ->
            val catTasks = tasks.filter { it.category == cat }
            val total = catTasks.size
            val completed = catTasks.count { it.status == "Completed" }
            val rate = if (total > 0) (completed.toFloat() / total.toFloat() * 100).toInt() else 0
            CategoryStat(cat, total, completed, rate)
        }.sortedByDescending { it.completionRate }
    }

    // Peak Completion Day in the active range
    val peakDay = remember(timelineData) {
        timelineData.filter { it.totalTasks > 0 }
            .maxByOrNull { it.completedTasks }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Productivity Insights",
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0F172A)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("insights_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8FAFC))
            )
        },
        containerColor = Color(0xFFF8FAFC)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Screen Introduction Header
            Column {
                Text(
                    text = "Efficiency Trends Dashboard",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A)
                )
                Text(
                    text = "Analyze your task completion metrics and peak productivity hours.",
                    fontSize = 13.sp,
                    color = Color(0xFF64748B)
                )
            }

            // High-Level Statistics Grid (2x2 Row/Column Layout)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Completion Rate",
                    value = "$overallCompletionRate%",
                    subtitle = "All Filtered Tasks",
                    icon = Icons.Default.TrendingUp,
                    tint = SaaSPrimary,
                    modifier = Modifier.weight(1f).testTag("stat_completion_rate")
                )
                StatCard(
                    title = "Total Tasks",
                    value = "$completedTasksCount/$totalTasksCount",
                    subtitle = "Completed / Total",
                    icon = Icons.Default.TaskAlt,
                    tint = SaaSSecondary,
                    modifier = Modifier.weight(1f).testTag("stat_total_tasks")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Peak Day",
                    value = peakDay?.label ?: "N/A",
                    subtitle = if (peakDay != null) "${peakDay.completedTasks} completed" else "No tasks done",
                    icon = Icons.Default.Star,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.weight(1f).testTag("stat_peak_day")
                )
                StatCard(
                    title = "Efficiency Rate",
                    value = when {
                        overallCompletionRate >= 85 -> "Elite"
                        overallCompletionRate >= 70 -> "Optimal"
                        overallCompletionRate >= 50 -> "Moderate"
                        else -> "Critical"
                    },
                    subtitle = "Based on completion",
                    icon = Icons.Default.Bolt,
                    tint = Color(0xFF10B981),
                    modifier = Modifier.weight(1f).testTag("stat_efficiency_level")
                )
            }

            // Interactive Chart Card Container
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chart_container_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Chart Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Completion Rates Over Time",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "Dual axis: volume (bars) and rate (line)",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }

                        // Range Toggle
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF1F5F9))
                                .padding(2.dp)
                        ) {
                            Text(
                                text = "7 Days",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedRange7Days) Color.White else Color(0xFF475569),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selectedRange7Days) SaaSPrimary else Color.Transparent)
                                    .clickable { selectedRange7Days = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("toggle_7_days")
                            )
                            Text(
                                text = "30 Days",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!selectedRange7Days) Color.White else Color(0xFF475569),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (!selectedRange7Days) SaaSPrimary else Color.Transparent)
                                    .clickable { selectedRange7Days = false }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("toggle_30_days")
                            )
                        }
                    }

                    // Category Filter Chips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val isSelected = selectedCategoryFilter == cat
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategoryFilter = cat },
                                label = { Text(cat, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SaaSPrimary.copy(alpha = 0.15f),
                                    selectedLabelColor = SaaSPrimary
                                ),
                                modifier = Modifier.testTag("filter_chip_$cat")
                            )
                        }
                    }

                    // Native Chart drawing
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .padding(top = 10.dp)
                    ) {
                        ProductivityNativeChart(
                            dayStats = timelineData,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Chart Legend
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFFE2E8F0))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Total Tasks Due", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(SaaSPrimary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Completed Tasks", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp, 2.dp)
                                    .background(SaASTertiary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Completion Rate (%)", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                    }
                }
            }

            // Category Breakdown Section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_breakdown_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Category Effectiveness",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Completion percentage by custom workflow tags",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    categoryBreakdown.forEach { catStat ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val icon = when (catStat.category) {
                                        "Study" -> Icons.Default.School
                                        "Work" -> Icons.Default.Work
                                        "Personal" -> Icons.Default.Person
                                        "Health" -> Icons.Default.Favorite
                                        else -> Icons.Default.Category
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = SaaSPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = catStat.category,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E293B)
                                    )
                                }
                                Text(
                                    text = "${catStat.completionRate}% (${catStat.completedTasks}/${catStat.totalTasks})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SaaSPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { catStat.completionRate / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = when {
                                    catStat.completionRate >= 80 -> Color(0xFF10B981)
                                    catStat.completionRate >= 50 -> SaaSPrimary
                                    else -> Color(0xFFEF4444)
                                },
                                trackColor = Color(0xFFF1F5F9)
                            )
                        }
                    }
                }
            }

            // AI/Smart Productivity Advisor Insights
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_advisor_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                border = BorderStroke(1.dp, SaaSPrimary.copy(alpha = 0.15f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SaaSPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Coach Insights",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Productivity Coach",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = SaaSPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = getSmartCoachAdvice(overallCompletionRate, categoryBreakdown, peakDay),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFF1E293B)
                        )
                    }
                }
            }

            // --- AI Weekly Strategy Reports Section ---
            Text(
                text = "AI Weekly Strategy Reports",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
                modifier = Modifier.padding(top = 8.dp)
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weekly_summary_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = SaaSPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AI Strategic Insights",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }

                        IconButton(
                            onClick = { showKeySettings = !showKeySettings },
                            modifier = Modifier.testTag("summary_settings_button")
                        ) {
                            Icon(
                                imageVector = if (showKeySettings) Icons.Default.SettingsApplications else Icons.Default.Settings,
                                contentDescription = "Toggle Key Settings",
                                tint = Color(0xFF64748B)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showKeySettings) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Gemini API Configuration",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E293B)
                            )
                            Text(
                                text = "To generate dynamic summaries, you can enter a custom Gemini API Key. If left empty, it will fall back to the built-in system key.",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                            OutlinedTextField(
                                value = customApiKey,
                                onValueChange = { customApiKey = it },
                                label = { Text("Custom Gemini API Key", fontSize = 12.sp) },
                                placeholder = { Text("AIzaSy...", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_api_key_input"),
                                shape = RoundedCornerShape(12.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
                            )
                        }
                    }

                    if (isGeneratingSummary) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = SaaSPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Gemini is analyzing your week's productivity metrics...",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF64748B)
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.generateAndSaveWeeklySummary(
                                    apiKeyOverride = customApiKey.trim().takeIf { it.isNotEmpty() }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("generate_weekly_summary_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Generate New AI Report",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (summaryError != null) {
                        val isMissingKey = summaryError == "MISSING_KEY"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isMissingKey) Color(0xFFFEF3C7) else Color(0xFFFEE2E2),
                                    RoundedCornerShape(16.dp)
                                )
                                .border(
                                    1.dp,
                                    if (isMissingKey) Color(0xFFF59E0B) else Color(0xFFEF4444),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isMissingKey) "⚠️ Configuration Required" else "❌ Generation Failed",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMissingKey) Color(0xFFB45309) else Color(0xFFB91C1C)
                                )
                                IconButton(
                                    onClick = { viewModel.clearSummaryError() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss Error",
                                        tint = if (isMissingKey) Color(0xFFB45309) else Color(0xFFB91C1C),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (isMissingKey) {
                                    "No Gemini API key detected. Please click the settings gear above and paste your API key to generate premium productivity insights."
                                } else {
                                    summaryError ?: "Unknown error"
                                },
                                fontSize = 12.sp,
                                color = if (isMissingKey) Color(0xFF78350F) else Color(0xFF7F1D1D)
                            )
                            if (isMissingKey) {
                                Button(
                                    onClick = { showKeySettings = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.align(Alignment.End).height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                                ) {
                                    Text("Enter Key Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (weeklySummaries.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(20.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Summarize,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "No Reports Generated Yet",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )
                            Text(
                                text = "Compile an automated visual trend report and custom actionable advice for next week based on your current task metrics.",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Recent Reports (${weeklySummaries.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64748B)
                            )

                            weeklySummaries.forEachIndexed { index, report ->
                                WeeklyReportItem(
                                    report = report,
                                    isLatest = index == 0,
                                    onDelete = { viewModel.deleteWeeklySummary(report) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF64748B)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ProductivityNativeChart(
    dayStats: List<DayStat>,
    modifier: Modifier = Modifier
) {
    val maxTasks = remember(dayStats) {
        dayStats.maxOfOrNull { it.totalTasks }?.coerceAtLeast(3) ?: 3
    }

    val density = LocalDensity.current
    val gridLineColor = Color(0xFFF1F5F9)
    val textPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = with(density) { 10.sp.toPx() }
            textAlign = android.graphics.Paint.Align.RIGHT
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }

    var activeTooltipIndex by remember { mutableStateOf<Int?>(null) }

    Canvas(
        modifier = modifier
            .pointerInput(dayStats) {
                detectTapGestures { offset ->
                    val paddingLeft = 40.dp.toPx()
                    val paddingRight = 16.dp.toPx()
                    val graphWidth = size.width - paddingLeft - paddingRight
                    val stepX = graphWidth / (dayStats.size - 1).coerceAtLeast(1)

                    var bestIndex = -1
                    var minDistance = Float.MAX_VALUE

                    dayStats.forEachIndexed { index, _ ->
                        val x = paddingLeft + index * stepX
                        val distance = kotlin.math.abs(offset.x - x)
                        if (distance < minDistance && distance < stepX / 2) {
                            minDistance = distance
                            bestIndex = index
                        }
                    }

                    activeTooltipIndex = if (bestIndex != -1 && bestIndex == activeTooltipIndex) {
                        null
                    } else {
                        bestIndex
                    }
                }
            }
    ) {
        val paddingLeft = 40.dp.toPx()
        val paddingRight = 16.dp.toPx()
        val paddingTop = 20.dp.toPx()
        val paddingBottom = 30.dp.toPx()

        val graphWidth = size.width - paddingLeft - paddingRight
        val graphHeight = size.height - paddingTop - paddingBottom

        // 1. Draw horizontal grid lines and Y-axis labels
        val gridLines = 4
        for (i in 0..gridLines) {
            val ratio = i.toFloat() / gridLines
            val y = size.height - paddingBottom - ratio * graphHeight

            drawLine(
                color = gridLineColor,
                start = Offset(paddingLeft, y),
                end = Offset(size.width - paddingRight, y),
                strokeWidth = 1.dp.toPx()
            )

            // Draw Y-axis labels (task volume)
            val labelValue = (ratio * maxTasks).toInt()
            drawContext.canvas.nativeCanvas.drawText(
                labelValue.toString(),
                paddingLeft - 8.dp.toPx(),
                y + 4.dp.toPx(),
                textPaint
            )
        }

        // 2. Draw bars and X-axis labels
        val stepX = graphWidth / (dayStats.size - 1).coerceAtLeast(1)
        val barWidth = if (dayStats.size > 7) 8.dp.toPx() else 18.dp.toPx()

        dayStats.forEachIndexed { index, stat ->
            val x = paddingLeft + index * stepX

            // Draw X-axis text label
            drawContext.canvas.nativeCanvas.drawText(
                stat.label,
                x + 4.dp.toPx(),
                size.height - 8.dp.toPx(),
                android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#64748B")
                    textSize = with(density) { 10.sp.toPx() }
                    textAlign = android.graphics.Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT
                }
            )

            // Draw task bars if volume exists
            if (stat.totalTasks > 0) {
                val totalBarHeight = (stat.totalTasks.toFloat() / maxTasks) * graphHeight
                val completedBarHeight = (stat.completedTasks.toFloat() / maxTasks) * graphHeight

                // Background Total Bar
                drawRoundRect(
                    color = Color(0xFFE2E8F0),
                    topLeft = Offset(x - barWidth / 2, size.height - paddingBottom - totalBarHeight),
                    size = Size(barWidth, totalBarHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Foreground Completed Bar
                if (stat.completedTasks > 0) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(SaaSPrimary, SaaSSecondary)),
                        topLeft = Offset(x - barWidth / 2, size.height - paddingBottom - completedBarHeight),
                        size = Size(barWidth, completedBarHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }

        // 3. Draw line chart overlay representing Completion Rate % (0.0 to 1.0)
        val path = Path()
        val areaPath = Path()

        dayStats.forEachIndexed { index, stat ->
            val x = paddingLeft + index * stepX
            val y = size.height - paddingBottom - stat.completionRate * graphHeight

            if (index == 0) {
                path.moveTo(x, y)
                areaPath.moveTo(x, size.height - paddingBottom)
                areaPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                areaPath.lineTo(x, y)
            }

            if (index == dayStats.size - 1) {
                areaPath.lineTo(x, size.height - paddingBottom)
                areaPath.close()
            }
        }

        if (dayStats.isNotEmpty()) {
            // Fill area under rate line with gradient
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    listOf(
                        SaASTertiary.copy(alpha = 0.25f),
                        SaASTertiary.copy(alpha = 0.0f)
                    )
                )
            )

            // Draw line
            drawPath(
                path = path,
                color = SaASTertiary,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Draw connection circles
            dayStats.forEachIndexed { index, stat ->
                val x = paddingLeft + index * stepX
                val y = size.height - paddingBottom - stat.completionRate * graphHeight

                // Draw outer indicator
                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = Offset(x, y)
                )
                drawCircle(
                    color = SaASTertiary,
                    radius = 3.dp.toPx(),
                    center = Offset(x, y),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // 4. Draw interactive overlay tooltip if selected
        activeTooltipIndex?.let { index ->
            if (index in dayStats.indices) {
                val stat = dayStats[index]
                val x = paddingLeft + index * stepX
                val tooltipText = "${(stat.completionRate * 100).toInt()}% Done"
                val subtitleText = "${stat.completedTasks}/${stat.totalTasks} Tasks"

                // Measure text
                val paintVal = android.graphics.Paint().apply {
                    textSize = with(density) { 11.sp.toPx() }
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val textWidth = paintVal.measureText(tooltipText).coerceAtLeast(paintVal.measureText(subtitleText))
                val rectWidth = textWidth + 16.dp.toPx()
                val rectHeight = 36.dp.toPx()

                // Tooltip position offsets
                var rectX = x - rectWidth / 2
                if (rectX < paddingLeft) rectX = paddingLeft
                if (rectX + rectWidth > size.width - paddingRight) rectX = size.width - paddingRight - rectWidth

                val rectY = paddingTop + 10.dp.toPx()

                // Draw shadow/background card
                drawRoundRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(rectX, rectY),
                    size = Size(rectWidth, rectHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )

                // Draw Text inside tooltip
                drawContext.canvas.nativeCanvas.drawText(
                    tooltipText,
                    rectX + rectWidth / 2,
                    rectY + 14.dp.toPx(),
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = with(density) { 10.sp.toPx() }
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    }
                )

                drawContext.canvas.nativeCanvas.drawText(
                    subtitleText,
                    rectX + rectWidth / 2,
                    rectY + 26.dp.toPx(),
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.parseColor("#94A3B8")
                        textSize = with(density) { 8.sp.toPx() }
                        textAlign = android.graphics.Paint.Align.CENTER
                        typeface = android.graphics.Typeface.DEFAULT
                    }
                )
            }
        }
    }
}

fun getSmartCoachAdvice(overallRate: Int, categories: List<CategoryStat>, peakDay: DayStat?): String {
    if (categories.isEmpty() || categories.all { it.totalTasks == 0 }) {
        return "You don't have enough task history to generate customized suggestions. Create and schedule new task deadlines to build your productivity timeline!"
    }

    val bestCategory = categories.maxByOrNull { it.completionRate }
    val needsWorkCategory = categories.filter { it.totalTasks > 0 }.minByOrNull { it.completionRate }

    val advice = StringBuilder()
    
    when {
        overallRate >= 80 -> {
            advice.append("Superb! You are performing at a master efficiency level. ")
        }
        overallRate >= 60 -> {
            advice.append("Great progress! You are consistently delivering on your goals. ")
        }
        else -> {
            advice.append("Your productivity curve is currently lagging. ")
        }
    }

    if (bestCategory != null && bestCategory.totalTasks > 0 && bestCategory.completionRate > 50) {
        advice.append("You have outstanding focus in your **${bestCategory.category}** workflows, achieving a **${bestCategory.completionRate}%** completion rate. ")
    }

    if (needsWorkCategory != null && needsWorkCategory.totalTasks > 0 && needsWorkCategory.completionRate < 60 && needsWorkCategory.category != bestCategory?.category) {
        advice.append("However, tasks tagged as **${needsWorkCategory.category}** are falling behind with only **${needsWorkCategory.completionRate}%** resolved. Try decomposing these items into minor, actionable steps to lower mental resistance.")
    } else if (peakDay != null && peakDay.completedTasks > 0) {
        advice.append("Your timeline demonstrates peak execution around **${peakDay.label}**. Consider batching critical goals to align with this high-energy day.")
    } else {
        advice.append("Schedule and stagger your upcoming task deadlines evenly to prevent burnout and maintain steady execution.")
    }

    return advice.toString()
}

data class DayStat(
    val dateStr: String,
    val label: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val completionRate: Float
)

data class CategoryStat(
    val category: String,
    val totalTasks: Int,
    val completedTasks: Int,
    val completionRate: Int
)

@Composable
fun WeeklyReportItem(
    report: com.example.model.WeeklySummary,
    isLatest: Boolean,
    onDelete: () -> Unit
) {
    val sdf = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
    val formattedDate = sdf.format(Date(report.generatedAt))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isLatest) SaaSPrimary.copy(alpha = 0.25f) else Color(0xFFE2E8F0),
                RoundedCornerShape(20.dp)
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isLatest) SaaSPrimary.copy(alpha = 0.02f) else Color(0xFFF8FAFC)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isLatest) "Latest Strategy Report" else "Previous Report",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isLatest) SaaSPrimary else Color(0xFF1E293B)
                        )
                        if (isLatest) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(SaaSPrimary.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "NEW",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = SaaSPrimary
                                )
                            }
                        }
                    }
                    Text(
                        text = formattedDate,
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp).testTag("delete_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete report",
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = if (isLatest) SaaSPrimary.copy(alpha = 0.1f) else Color(0xFFE2E8F0))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Completion Rate", fontSize = 10.sp, color = Color(0xFF64748B))
                    Text(
                        "${report.completionRate}%",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = if (report.completionRate >= 75) Color(0xFF10B981) else Color(0xFFEF4444)
                    )
                }
                Column(modifier = Modifier.weight(1.5f)) {
                    Text("Task Deliverables", fontSize = 10.sp, color = Color(0xFF64748B))
                    Text(
                        "${report.completedCount} done / ${report.totalCount} total",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = SaaSPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Productivity Trend Analysis",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF475569)
                    )
                }
                Text(
                    text = report.summaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = Color(0xFF334155),
                    modifier = Modifier.padding(start = 20.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.TipsAndUpdates,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Actionable Recommendations",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF475569)
                    )
                }
                
                val bullets = report.adviceText.split("\n").filter { it.isNotBlank() }
                if (bullets.size > 1) {
                    Column(
                        modifier = Modifier.padding(start = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        bullets.forEach { bullet ->
                            val cleanBullet = bullet.trim().removePrefix("-").removePrefix("*").trim()
                            Row(verticalAlignment = Alignment.Top) {
                                Text("•", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B), modifier = Modifier.padding(end = 6.dp))
                                Text(
                                    text = cleanBullet,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = Color(0xFF334155)
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = report.adviceText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = Color(0xFF334155),
                        modifier = Modifier.padding(start = 20.dp)
                    )
                }
            }
        }
    }
}
