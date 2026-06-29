package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.model.Goal
import com.example.model.Habit
import com.example.model.Task
import com.example.model.TaskStep
import com.example.model.User
import com.example.model.WeeklySummary
import org.json.JSONObject
import com.example.repository.GoalRepository
import com.example.repository.HabitRepository
import com.example.repository.TaskRepository
import com.example.repository.UserRepository
import com.example.utils.AiEngine
import com.example.utils.AlarmScheduler
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainViewModel(
    application: Application,
    private val userRepository: UserRepository,
    private val taskRepository: TaskRepository,
    private val goalRepository: GoalRepository,
    private val habitRepository: HabitRepository,
    private val customCategoryRepository: com.example.repository.CustomCategoryRepository,
    private val weeklySummaryRepository: com.example.repository.WeeklySummaryRepository
) : AndroidViewModel(application) {

    // 1. Authentication State
    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
    }

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _registerError = MutableStateFlow<String?>(null)
    val registerError: StateFlow<String?> = _registerError.asStateFlow()

    // 2. Room reactive data streams
    val tasks: StateFlow<List<Task>> = taskRepository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goals: StateFlow<List<Goal>> = goalRepository.allGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habits: StateFlow<List<Habit>> = habitRepository.allHabits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCategories: StateFlow<List<com.example.model.CustomCategory>> = customCategoryRepository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weeklySummaries: StateFlow<List<WeeklySummary>> = weeklySummaryRepository.allWeeklySummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isGeneratingSummary = MutableStateFlow(false)
    val isGeneratingSummary: StateFlow<Boolean> = _isGeneratingSummary.asStateFlow()

    private val _summaryError = MutableStateFlow<String?>(null)
    val summaryError: StateFlow<String?> = _summaryError.asStateFlow()

    // 3. Dynamic Productivity Score Flow (Task completions, streaks, goal progress)
    val productivityScore: StateFlow<Int> = combine(tasks, habits, goals) { tList, hList, gList ->
        var score = 70 // Base baseline
        
        val completedTasks = tList.count { it.status == "Completed" }
        val totalTasks = tList.size
        if (totalTasks > 0) {
            score += (completedTasks.toFloat() / totalTasks.toFloat() * 15f).toInt()
        }

        val streaks = hList.sumOf { it.streakCount }
        score += (streaks * 2).coerceAtMost(10)

        val completedGoalsProgress = gList.sumOf { it.progress }
        val totalGoals = gList.size
        if (totalGoals > 0) {
            score += (completedGoalsProgress / (totalGoals * 10))
        }

        score.coerceIn(0, 100)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 75)

    // 4. Action-based Smart Reminders
    val smartReminders: StateFlow<List<String>> = combine(tasks, habits) { tList, hList ->
        val reminders = mutableListOf<String>()
        val pendingTasks = tList.filter { it.status == "Pending" }.sortedBy { it.deadlineTime }
        
        if (pendingTasks.isNotEmpty()) {
            val mostUrgent = pendingTasks.first()
            val steps = parseSteps(mostUrgent.stepsRaw)
            val incompleteStep = steps.firstOrNull { !it.isCompleted }
            
            if (incompleteStep != null) {
                reminders.add("💡 You have free time! Start step: \"${incompleteStep.title}\" (${incompleteStep.durationMin} mins) for \"${mostUrgent.title}\"!")
            } else if (steps.isEmpty()) {
                reminders.add("⚡ Urgent Task \"${mostUrgent.title}\" has no action steps. Tap \"Break into Steps\" to decompose it!")
            } else {
                reminders.add("🎉 You completed all steps for \"${mostUrgent.title}\"! Mark it completed now.")
            }
        } else {
            reminders.add("🌟 All deadlines cleared! Keep your streak alive by checking off a daily habit.")
        }

        val uncompletedHabits = hList.filter { it.lastCompletedDate != getTodayString() }
        if (uncompletedHabits.isNotEmpty()) {
            reminders.add("🔥 Don't break your momentum! Secure your streak for \"${uncompletedHabits.random().name}\" today.")
        }

        reminders
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Welcome! Add tasks to start saving your schedule."))

    // Time Buffer Settings
    var dailyStartTime = "09:00"
    var dailyEndTime = "18:00"
    var dailyBufferPercentage = 20 // 20% of time left as buffer / breaks

    init {
        // Auto-seed data on first start if tasks/habits empty
        viewModelScope.launch {
            tasks.take(2).collectLatest { list ->
                if (list.isEmpty()) {
                    seedSampleData()
                }
            }
        }
        viewModelScope.launch {
            customCategories.take(2).collectLatest { list ->
                if (list.isEmpty()) {
                    seedDefaultCategories()
                }
            }
        }
    }

    fun seedDefaultCategories() {
        viewModelScope.launch {
            customCategoryRepository.insertCategory(com.example.model.CustomCategory("Study", "#FF3B82F6"))
            customCategoryRepository.insertCategory(com.example.model.CustomCategory("Work", "#FF6366F1"))
            customCategoryRepository.insertCategory(com.example.model.CustomCategory("Personal", "#FF10B981"))
            customCategoryRepository.insertCategory(com.example.model.CustomCategory("Health", "#FFF43F5E"))
            customCategoryRepository.insertCategory(com.example.model.CustomCategory("Other", "#FF64748B"))
        }
    }

    fun addCustomCategory(name: String, colorHex: String) {
        viewModelScope.launch {
            customCategoryRepository.insertCategory(com.example.model.CustomCategory(name, colorHex))
        }
    }

    // --- Authentication Actions ---
    fun login(username: String, passwordHash: String, onSuccess: () -> Unit) {
        _loginError.value = null
        if (username.isBlank() || passwordHash.isBlank()) {
            _loginError.value = "Please fill in all fields"
            return
        }
        viewModelScope.launch {
            val user = userRepository.getUserByUsername(username)
            if (user != null && user.passwordHash == passwordHash) {
                _currentUser.value = user
                onSuccess()
            } else {
                _loginError.value = "Invalid username or password"
            }
        }
    }

    fun register(username: String, passwordHash: String, role: String, onSuccess: () -> Unit) {
        _registerError.value = null
        if (username.isBlank() || passwordHash.isBlank()) {
            _registerError.value = "Please fill in all fields"
            return
        }
        viewModelScope.launch {
            val existing = userRepository.getUserByUsername(username)
            if (existing != null) {
                _registerError.value = "Username already exists"
                return@launch
            }
            val newUser = User(username = username, passwordHash = passwordHash, role = role)
            val newId = userRepository.insertUser(newUser)
            _currentUser.value = newUser.copy(id = newId.toInt())
            onSuccess()
        }
    }

    fun logout() {
        _currentUser.value = null
    }

    // --- Task Actions ---
    fun addTask(task: Task) {
        viewModelScope.launch {
            val id = taskRepository.insertTask(task)
            val addedTask = task.copy(id = id.toInt())
            AlarmScheduler.scheduleAlarm(getApplication(), addedTask)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            taskRepository.updateTask(task)
            if (task.status == "Completed") {
                AlarmScheduler.cancelAlarm(getApplication(), task.id)
            } else {
                AlarmScheduler.scheduleAlarm(getApplication(), task)
            }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            taskRepository.deleteTask(task)
            AlarmScheduler.cancelAlarm(getApplication(), task.id)
        }
    }

    fun breakTaskIntoSteps(taskId: Int) {
        viewModelScope.launch {
            val taskList = tasks.value
            val task = taskList.find { it.id == taskId } ?: return@launch
            val steps = AiEngine.breakIntoSteps(task.title, task.description, task.estimatedEffort)
            val raw = steps.joinToString(";") { it.toRawString() }
            val updated = task.copy(stepsRaw = raw)
            taskRepository.updateTask(updated)
            // Re-schedule alarm if title/description changed due to breaking into steps, or keep it.
            AlarmScheduler.scheduleAlarm(getApplication(), updated)
        }
    }

    fun toggleStepCompleted(taskId: Int, stepId: String) {
        viewModelScope.launch {
            val taskList = tasks.value
            val task = taskList.find { it.id == taskId } ?: return@launch
            val steps = parseSteps(task.stepsRaw).map {
                if (it.id == stepId) it.copy(isCompleted = !it.isCompleted) else it
            }
            val raw = steps.joinToString(";") { it.toRawString() }
            val updated = task.copy(stepsRaw = raw)
            taskRepository.updateTask(updated)
        }
    }

    fun addVoiceParsedTask(voiceText: String) {
        viewModelScope.launch {
            val parsed = AiEngine.parseVoiceInput(voiceText)
            val id = taskRepository.insertTask(parsed)
            val addedTask = parsed.copy(id = id.toInt())
            AlarmScheduler.scheduleAlarm(getApplication(), addedTask)
        }
    }

    fun solveTaskAssignment(
        task: Task,
        context: android.content.Context,
        onStart: () -> Unit,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            onStart()
            try {
                val promptBuilder = java.lang.StringBuilder()
                promptBuilder.append("You are an elite academic tutor. Solve this assignment / task step-by-step with clear explanations and direct answers:\n\n")
                promptBuilder.append("Assignment/Task Title: ${task.title}\n")
                promptBuilder.append("Assignment/Task Description: ${task.description}\n")
                if (task.assignmentText.isNotBlank()) {
                    promptBuilder.append("\nAssignment/Task pasted details:\n${task.assignmentText}\n")
                }
                if (task.attachmentType == "PDF" && task.attachmentUri.isNotBlank()) {
                    promptBuilder.append("\nNote: A PDF document named \"${task.attachmentUri.substringAfterLast("/")}\" was attached to this assignment by the student. Solve this task appropriately based on these details.\n")
                }

                var imageBytes: ByteArray? = null
                var mimeType: String? = null
                if (task.attachmentType == "Image" && task.attachmentUri.isNotBlank()) {
                    try {
                        val uri = android.net.Uri.parse(task.attachmentUri)
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            imageBytes = inputStream.readBytes()
                        }
                        mimeType = when {
                            task.attachmentUri.lowercase().contains(".png") -> "image/png"
                            task.attachmentUri.lowercase().contains(".webp") -> "image/webp"
                            else -> "image/jpeg"
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("MainViewModel", "Failed to read image content URI", e)
                    }
                }

                val answer = com.example.utils.GeminiClient.solveAssignment(
                    apiKeyOverride = null,
                    prompt = promptBuilder.toString(),
                    imageBytes = imageBytes,
                    imageMimeType = mimeType
                )

                if (answer == "API_KEY_MISSING") {
                    onError("No Gemini API key detected. Please configure a system key in BuildConfig or enter your own in the Insights Screen config.")
                } else if (answer.startsWith("API_ERROR:")) {
                    onError(answer.removePrefix("API_ERROR:"))
                } else {
                    val updatedTask = task.copy(solvedAnswer = answer)
                    taskRepository.updateTask(updatedTask)
                    onSuccess(answer)
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to solve assignment via Gemini API", e)
                onError(e.message ?: "Unknown error occurred while solving assignment.")
            }
        }
    }

    fun updateTaskSolvedAnswer(task: Task, answer: String) {
        viewModelScope.launch {
            val updated = task.copy(solvedAnswer = answer)
            taskRepository.updateTask(updated)
        }
    }

    fun scanImageAndExtractText(
        imageUri: android.net.Uri,
        context: android.content.Context,
        onStart: () -> Unit,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            onStart()
            try {
                var imageBytes: ByteArray? = null
                context.contentResolver.openInputStream(imageUri)?.use { inputStream ->
                    imageBytes = inputStream.readBytes()
                }

                if (imageBytes == null) {
                    onError("Failed to read image from device.")
                    return@launch
                }

                val mimeType = when {
                    imageUri.toString().lowercase().contains(".png") -> "image/png"
                    imageUri.toString().lowercase().contains(".webp") -> "image/webp"
                    else -> "image/jpeg"
                }

                val extractedText = com.example.utils.GeminiClient.scanDocumentToText(
                    apiKeyOverride = null,
                    imageBytes = imageBytes!!,
                    imageMimeType = mimeType
                )

                if (extractedText == "API_KEY_MISSING") {
                    onError("No Gemini API key detected. Please configure a system key in BuildConfig or enter your own in the Insights Screen config.")
                } else if (extractedText.startsWith("API_ERROR:")) {
                    onError(extractedText.removePrefix("API_ERROR:"))
                } else {
                    onSuccess(extractedText)
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to scan document", e)
                onError(e.message ?: "Unknown error during document scanning.")
            }
        }
    }

    fun scanPdfAndExtractText(
        pdfUri: android.net.Uri,
        context: android.content.Context,
        onStart: () -> Unit,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            onStart()
            try {
                val contentResolver = context.contentResolver
                val parcelFileDescriptor = contentResolver.openFileDescriptor(pdfUri, "r")
                if (parcelFileDescriptor == null) {
                    onError("Failed to open PDF file.")
                    return@launch
                }
                
                val pdfRenderer = android.graphics.pdf.PdfRenderer(parcelFileDescriptor)
                val pageCount = pdfRenderer.pageCount
                if (pageCount == 0) {
                    pdfRenderer.close()
                    parcelFileDescriptor.close()
                    onError("The PDF file is empty.")
                    return@launch
                }

                val maxPagesToScan = 5
                val pagesToScan = minOf(pageCount, maxPagesToScan)
                val stringBuilder = java.lang.StringBuilder()

                for (i in 0 until pagesToScan) {
                    val page = pdfRenderer.openPage(i)
                    
                    val width = 1080
                    val height = (width * page.height / page.width)
                    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                    
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    
                    page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val outputStream = java.io.ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, outputStream)
                    val imageBytes = outputStream.toByteArray()

                    val extractedPageText = com.example.utils.GeminiClient.scanDocumentToText(
                        apiKeyOverride = null,
                        imageBytes = imageBytes,
                        imageMimeType = "image/jpeg"
                    )

                    if (extractedPageText == "API_KEY_MISSING") {
                        pdfRenderer.close()
                        parcelFileDescriptor.close()
                        onError("No Gemini API key detected. Please configure a system key in BuildConfig or enter your own in the Insights Screen config.")
                        return@launch
                    } else if (extractedPageText.startsWith("API_ERROR:")) {
                        pdfRenderer.close()
                        parcelFileDescriptor.close()
                        onError(extractedPageText.removePrefix("API_ERROR:"))
                        return@launch
                    }

                    if (extractedPageText.isNotBlank()) {
                        stringBuilder.append("--- PDF Page ${i + 1} Extracted Text ---\n")
                        stringBuilder.append(extractedPageText)
                        stringBuilder.append("\n\n")
                    }
                }

                pdfRenderer.close()
                parcelFileDescriptor.close()

                val resultText = stringBuilder.toString().trim()
                if (resultText.isBlank()) {
                    onError("No readable text could be extracted from the PDF pages.")
                } else {
                    onSuccess(resultText)
                }
            } catch (e: Exception) {
                android.util.Log.e("MainViewModel", "Failed to scan PDF", e)
                onError(e.message ?: "Unknown error during PDF scanning.")
            }
        }
    }

    // --- Goal Actions ---
    fun addGoal(goal: Goal) {
        viewModelScope.launch {
            goalRepository.insertGoal(goal)
        }
    }

    fun updateGoal(goal: Goal) {
        viewModelScope.launch {
            goalRepository.updateGoal(goal)
        }
    }

    fun deleteGoal(goal: Goal) {
        viewModelScope.launch {
            goalRepository.deleteGoal(goal)
        }
    }

    // --- Habit Actions ---
    fun addHabit(habit: Habit) {
        viewModelScope.launch {
            habitRepository.insertHabit(habit)
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            habitRepository.deleteHabit(habit)
        }
    }

    fun completeHabitToday(habit: Habit) {
        viewModelScope.launch {
            val today = getTodayString()
            if (habit.lastCompletedDate == today) return@launch // Already done today

            val historyList = habit.historyRaw.split(",").filter { it.isNotEmpty() }.toMutableList()
            historyList.add(today)
            
            val updated = habit.copy(
                streakCount = habit.streakCount + 1,
                lastCompletedDate = today,
                historyRaw = historyList.joinToString(",")
            )
            habitRepository.updateHabit(updated)
        }
    }

    // --- Weekly Summary AI Actions ---
    fun generateAndSaveWeeklySummary(apiKeyOverride: String?, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isGeneratingSummary.value = true
            _summaryError.value = null
            
            val allTasks = tasks.value
            val total = allTasks.size
            val completed = allTasks.count { it.status == "Completed" }
            val pending = allTasks.count { it.status == "Pending" }
            val rate = if (total > 0) (completed.toFloat() / total.toFloat() * 100).toInt() else 0

            // Categorized counts
            val categoriesInfo = allTasks.groupBy { it.category }.map { (cat, list) ->
                val catCompleted = list.count { it.status == "Completed" }
                val catTotal = list.size
                "$cat ($catCompleted/$catTotal completed)"
            }.joinToString(", ")

            val prompt = """
                Analyze this user's weekly task completion data and generate a structured JSON report.
                
                Overall Statistics:
                - Total tasks: $total
                - Completed: $completed
                - Pending: $pending
                - Overall Completion Rate: $rate%
                
                Breakdown by workflow category:
                $categoriesInfo
                
                Please generate:
                1. A summary describing their main productivity trends, focus strengths, and areas lagging behind. Be encouraging but direct.
                2. Bullet-pointed actionable advice tailored specifically to this performance data to optimize their workflow next week.
            """.trimIndent()

            val result = com.example.utils.GeminiClient.generateWeeklySummary(apiKeyOverride, prompt)
            
            if (result == "API_KEY_MISSING") {
                _summaryError.value = "MISSING_KEY"
                _isGeneratingSummary.value = false
                onComplete(false)
                return@launch
            } else if (result.startsWith("API_ERROR:")) {
                _summaryError.value = result.removePrefix("API_ERROR:")
                _isGeneratingSummary.value = false
                onComplete(false)
                return@launch
            }

            try {
                val json = JSONObject(result)
                val summary = json.getString("summary")
                val advice = json.getString("advice")

                val weeklySummary = WeeklySummary(
                    generatedAt = System.currentTimeMillis(),
                    summaryText = summary,
                    adviceText = advice,
                    completedCount = completed,
                    pendingCount = pending,
                    totalCount = total,
                    completionRate = rate
                )

                weeklySummaryRepository.insertWeeklySummary(weeklySummary)
                onComplete(true)
            } catch (e: Exception) {
                _summaryError.value = "Failed to parse AI output: ${e.message}"
                onComplete(false)
            } finally {
                _isGeneratingSummary.value = false
            }
        }
    }

    fun deleteWeeklySummary(summary: WeeklySummary) {
        viewModelScope.launch {
            weeklySummaryRepository.deleteWeeklySummary(summary)
        }
    }

    fun clearSummaryError() {
        _summaryError.value = null
    }

    // --- Seeding of Rich Sample Data ---
    private suspend fun seedSampleData() {
        val calendar = Calendar.getInstance()
        
        // 1. Default user profile
        userRepository.insertUser(
            User(
                username = "demo",
                passwordHash = "demo123",
                role = "Student"
            )
        )

        // 2. Seeding tasks
        // DBMS Assignment due in 24 hours
        calendar.time = Date()
        calendar.add(Calendar.HOUR, 18)
        val t1Time = calendar.timeInMillis
        val t1Priority = AiEngine.calculatePriority(t1Time, 5, 4, 3)
        val t1Steps = AiEngine.breakIntoSteps("Submit DBMS assignment", "Finish indexing and SQL queries module", 120)
        taskRepository.insertTask(
            Task(
                title = "Submit DBMS assignment",
                description = "Complete the Relational Schema, Indexing optimization, and SQL Query sheets.",
                deadlineTime = t1Time,
                importance = 5,
                effortRisk = 4,
                estimatedEffort = 120,
                goalMatch = 4,
                category = "Study",
                stepsRaw = t1Steps.joinToString(";") { it.toRawString() },
                priorityScore = t1Priority.first,
                priorityLevel = t1Priority.second,
                priorityReason = t1Priority.third
            )
        )

        // Project presentation slides in 3 days
        calendar.time = Date()
        calendar.add(Calendar.DAY_OF_YEAR, 3)
        val t2Time = calendar.timeInMillis
        val t2Priority = AiEngine.calculatePriority(t2Time, 4, 3, 5)
        taskRepository.insertTask(
            Task(
                title = "Pitch Deck Slides for Presentation",
                description = "Structure the SaaS architecture diagrams and competitor matrix slides.",
                deadlineTime = t2Time,
                importance = 4,
                effortRisk = 3,
                estimatedEffort = 90,
                goalMatch = 5,
                category = "Work",
                priorityScore = t2Priority.first,
                priorityLevel = t2Priority.second,
                priorityReason = t2Priority.third
            )
        )

        // Clean room in 5 days
        calendar.time = Date()
        calendar.add(Calendar.DAY_OF_YEAR, 5)
        val t3Time = calendar.timeInMillis
        val t3Priority = AiEngine.calculatePriority(t3Time, 2, 2, 1)
        taskRepository.insertTask(
            Task(
                title = "Clean Workspace & Organize Desk",
                description = "Cable routing, dust monitors, and store loose textbooks.",
                deadlineTime = t3Time,
                importance = 2,
                effortRisk = 2,
                estimatedEffort = 45,
                goalMatch = 1,
                category = "Personal",
                priorityScore = t3Priority.first,
                priorityLevel = t3Priority.second,
                priorityReason = t3Priority.third
            )
        )

        // 3. Seeding Goals
        val oneMonthLater = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000)
        goalRepository.insertGoal(Goal(title = "Achieve a 9.0+ Semester GPA", targetDate = oneMonthLater, progress = 65, category = "Academic"))
        goalRepository.insertGoal(Goal(title = "Launch SaaS MVP Product", targetDate = oneMonthLater + 15L * 24 * 60 * 60 * 1000, progress = 40, category = "Career"))

        // 4. Seeding Habits
        habitRepository.insertHabit(Habit(name = "Read Technical Articles", streakCount = 5, lastCompletedDate = "2026-06-22", frequency = "Daily"))
        habitRepository.insertHabit(Habit(name = "Morning 3K Jog", streakCount = 2, lastCompletedDate = "", frequency = "Daily"))
    }

    // --- Helper Parsers ---
    fun parseSteps(raw: String): List<TaskStep> {
        if (raw.isEmpty()) return emptyList()
        return raw.split(";").mapNotNull { TaskStep.fromRawString(it) }
    }

    fun getTodayString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }
}

class MainViewModelFactory(
    private val application: Application,
    private val userRepository: UserRepository,
    private val taskRepository: TaskRepository,
    private val goalRepository: GoalRepository,
    private val habitRepository: HabitRepository,
    private val customCategoryRepository: com.example.repository.CustomCategoryRepository,
    private val weeklySummaryRepository: com.example.repository.WeeklySummaryRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(application, userRepository, taskRepository, goalRepository, habitRepository, customCategoryRepository, weeklySummaryRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
