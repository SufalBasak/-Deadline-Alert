package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val username: String,
    val passwordHash: String,
    val role: String, // "Student", "Professional", "Entrepreneur"
    val productivityScore: Int = 75
)

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val deadlineTime: Long, // Epoch millis
    val importance: Int, // 1 to 5
    val effortRisk: Int, // 1 to 5
    val estimatedEffort: Int, // Minutes
    val goalMatch: Int, // 1 to 5
    val category: String, // "Study", "Work", "Personal", "Health", "Other"
    val status: String = "Pending", // "Pending", "Completed"
    val stepsRaw: String = "", // Delimited steps
    val priorityScore: Int = 0,
    val priorityLevel: String = "Medium", // "Critical", "High", "Medium", "Low"
    val priorityReason: String = "",
    val completedPomodoros: Int = 0,
    val assignmentText: String = "",
    val attachmentType: String = "None", // "None", "Text", "Image", "PDF"
    val attachmentUri: String = "",
    val solvedAnswer: String = ""
)

data class TaskStep(
    val id: String,
    val title: String,
    val durationMin: Int,
    val isCompleted: Boolean = false
) {
    fun toRawString(): String {
        return "$id|${title.replace("|", "").replace(";", "")}|$durationMin|$isCompleted"
    }

    companion object {
        fun fromRawString(raw: String): TaskStep? {
            val parts = raw.split("|")
            if (parts.size < 4) return null
            return TaskStep(
                id = parts[0],
                title = parts[1],
                durationMin = parts[2].toIntOrNull() ?: 0,
                isCompleted = parts[3].toBoolean()
            )
        }
    }
}

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val targetDate: Long,
    val progress: Int = 0, // 0 to 100
    val category: String // "Academic", "Career", "Health", "Personal"
)

@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val streakCount: Int = 0,
    val lastCompletedDate: String = "", // "YYYY-MM-DD"
    val frequency: String = "Daily", // "Daily", "Weekly"
    val historyRaw: String = "" // Delimited completed dates
)

@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey val name: String,
    val colorHex: String
)

@Entity(tableName = "weekly_summaries")
data class WeeklySummary(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val generatedAt: Long, // timestamp
    val summaryText: String, // dynamic trend summary from Gemini
    val adviceText: String, // dynamic advice from Gemini
    val completedCount: Int,
    val pendingCount: Int,
    val totalCount: Int,
    val completionRate: Int
)

