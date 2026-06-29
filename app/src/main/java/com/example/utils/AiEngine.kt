package com.example.utils

import com.example.model.Task
import com.example.model.TaskStep
import java.util.*

object AiEngine {

    /**
     * Priority Score = (Deadline Urgency * 40) + (Importance * 25) + (Effort Risk * 20) + (Goal Match * 15)
     */
    fun calculatePriority(
        deadlineTime: Long,
        importance: Int, // 1-5
        effortRisk: Int, // 1-5
        goalMatch: Int // 1-5
    ): Triple<Int, String, String> {
        val currentTime = System.currentTimeMillis()
        val hoursLeft = (deadlineTime - currentTime) / (1000 * 60 * 60)
        
        val urgency = when {
            hoursLeft <= 0 -> 5 // Already overdue
            hoursLeft <= 12 -> 5
            hoursLeft <= 24 -> 4
            hoursLeft <= 48 -> 3
            hoursLeft <= 72 -> 2
            else -> 1
        }

        val score = (urgency * 40) + (importance * 25) + (effortRisk * 20) + (goalMatch * 15)

        val level = when {
            score >= 400 -> "Critical"
            score >= 300 -> "High"
            score >= 200 -> "Medium"
            else -> "Low"
        }

        val reason = when (level) {
            "Critical" -> "CRITICAL: Urgent deadline (${if (hoursLeft <= 0) "overdue" else "${hoursLeft}h remaining"}) with extremely high importance. Drop everything else and start immediately!"
            "High" -> "HIGH: High impact task with moderate urgency. Dedicate your prime focus block to this today."
            "Medium" -> "MEDIUM: Important but manageable timeline. Schedule a clean time slot to complete it without rushing."
            else -> "LOW: Flexible deadline and low risk. Defer to low-energy hours or complete during empty blocks."
        }

        return Triple(score, level, reason)
    }

    /**
     * Breaks a task down into actionable steps based on title keywords and estimated effort.
     */
    fun breakIntoSteps(title: String, description: String, totalMinutes: Int): List<TaskStep> {
        val normalized = title.lowercase()
        val m = if (totalMinutes <= 0) 60 else totalMinutes

        val templates = when {
            normalized.contains("dbms") || normalized.contains("database") || normalized.contains("sql") -> listOf(
                "Review schema design and collect requirements" to 0.15,
                "Write and execute query scripts locally" to 0.40,
                "Verify database normalization and integrity checks" to 0.25,
                "Format output and submit assignment/report" to 0.20
            )
            normalized.contains("code") || normalized.contains("program") || normalized.contains("develop") || normalized.contains("build") || normalized.contains("app") -> listOf(
                "Setup repository and outline architecture" to 0.15,
                "Implement primary logical classes & functions" to 0.50,
                "Debug edge cases and run compiler tests" to 0.20,
                "Refactor codebase, commit, and push to GitHub" to 0.15
            )
            normalized.contains("study") || normalized.contains("exam") || normalized.contains("test") || normalized.contains("read") || normalized.contains("learn") -> listOf(
                "Gather textbook chapters and lecture slides" to 0.15,
                "Review key concepts and summarize equations/formulas" to 0.35,
                "Solve previous years' questions & practice sheets" to 0.35,
                "Perform self-test quiz to identify remaining gaps" to 0.15
            )
            normalized.contains("design") || normalized.contains("figma") || normalized.contains("ui") || normalized.contains("ux") || normalized.contains("wireframe") -> listOf(
                "Research style guidelines and build typography scales" to 0.20,
                "Layout skeleton wireframes of key screen layouts" to 0.25,
                "Refine details, elevations, and ripple/animation specs" to 0.40,
                "Export clean SVG/Vector resources for integration" to 0.15
            )
            normalized.contains("present") || normalized.contains("slide") || normalized.contains("pitch") || normalized.contains("deck") || normalized.contains("talk") -> listOf(
                "Brainstorm story structure and main headings" to 0.20,
                "Design visual slide template, cards, and diagrams" to 0.40,
                "Draft presenter script and write down talking cues" to 0.25,
                "Conduct live rehearsal run-through with timer" to 0.15
            )
            normalized.contains("clean") || normalized.contains("room") || normalized.contains("house") || normalized.contains("laundry") -> listOf(
                "Gather cleaning supplies and empty trash bins" to 0.15,
                "De-clutter surfaces and organize items" to 0.35,
                "Dust, sanitize surfaces, and vacuum floors" to 0.35,
                "Put away clothes and restore layout" to 0.15
            )
            else -> listOf(
                "Initial prep work and resource gathering" to 0.20,
                "Core execution of the primary task goals" to 0.50,
                "Quality checks, formatting, and refining details" to 0.15,
                "Final review, wrap up, and submission/completion" to 0.15
            )
        }

        return templates.mapIndexed { index, (stepTitle, ratio) ->
            val stepMinutes = (m * ratio).toInt().coerceAtLeast(10)
            TaskStep(
                id = UUID.randomUUID().toString(),
                title = stepTitle,
                durationMin = stepMinutes,
                isCompleted = false
            )
        }
    }

    /**
     * Parses natural language instructions (e.g., "Remind me to submit DBMS assignment by Friday 6 PM")
     * into a pre-filled Task structure.
     */
    fun parseVoiceInput(text: String): Task {
        val cleaned = text.trim()
        val lower = cleaned.lowercase()

        // 1. Identify Title: Strip out common prefixes
        var title = cleaned
        val prefixes = listOf(
            "remind me to", "add a task to", "create a task to", "i need to", 
            "please remind me to", "remind me to go to", "schedule"
        )
        for (prefix in prefixes) {
            if (lower.startsWith(prefix)) {
                title = cleaned.substring(prefix.length).trim()
                break
            }
        }

        // 2. Extract Date / Time (by / on / at / tomorrow / etc.)
        val (deadline, titleWithoutTime) = parseDeadline(title)
        
        // 3. Category detection
        val category = when {
            lower.contains("dbms") || lower.contains("assignment") || lower.contains("exam") || lower.contains("study") || lower.contains("class") -> "Study"
            lower.contains("work") || lower.contains("meeting") || lower.contains("project") || lower.contains("client") -> "Work"
            lower.contains("gym") || lower.contains("workout") || lower.contains("run") || lower.contains("doctor") || lower.contains("meds") -> "Health"
            lower.contains("clean") || lower.contains("chore") || lower.contains("buy") || lower.contains("laundry") -> "Personal"
            else -> "Other"
        }

        // 4. Default importance based on language triggers
        val importance = when {
            lower.contains("urgent") || lower.contains("asap") || lower.contains("critical") || lower.contains("extremely") -> 5
            lower.contains("important") || lower.contains("must") -> 4
            lower.contains("chore") || lower.contains("minor") -> 2
            else -> 3
        }

        val formattedTitle = titleWithoutTime.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

        // Compute AI Prioritization details
        val (score, level, reason) = calculatePriority(
            deadlineTime = deadline,
            importance = importance,
            effortRisk = 3, // default
            goalMatch = 3   // default
        )

        return Task(
            title = formattedTitle,
            description = "Created via Voice Input: \"$cleaned\"",
            deadlineTime = deadline,
            importance = importance,
            effortRisk = 3,
            estimatedEffort = 60, // Default 1 hour
            goalMatch = 3,
            category = category,
            status = "Pending",
            stepsRaw = "",
            priorityScore = score,
            priorityLevel = level,
            priorityReason = reason
        )
    }

    private fun parseDeadline(title: String): Pair<Long, String> {
        val lower = title.lowercase()
        val calendar = Calendar.getInstance()
        var strippedTitle = title

        // Set default: tomorrow same hour
        calendar.add(Calendar.DAY_OF_YEAR, 1)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)

        // Find "by" or "on"
        val timeMarkers = listOf(" by ", " on ", " due ")
        for (marker in timeMarkers) {
            val index = lower.lastIndexOf(marker)
            if (index != -1) {
                val timeString = lower.substring(index + marker.length).trim()
                strippedTitle = title.substring(0, index).trim()
                
                // Parse specific day/time
                val parsedCal = parseDateString(timeString)
                if (parsedCal != null) {
                    return Pair(parsedCal.timeInMillis, strippedTitle)
                }
                break
            }
        }

        return Pair(calendar.timeInMillis, strippedTitle)
    }

    private fun parseDateString(text: String): Calendar? {
        val cal = Calendar.getInstance()
        val lower = text.lowercase()

        // Days of week
        val daysOfWeek = mapOf(
            "sunday" to Calendar.SUNDAY,
            "monday" to Calendar.MONDAY,
            "tuesday" to Calendar.TUESDAY,
            "wednesday" to Calendar.WEDNESDAY,
            "thursday" to Calendar.THURSDAY,
            "friday" to Calendar.FRIDAY,
            "saturday" to Calendar.SATURDAY
        )

        var matchedDay = false
        for ((dayName, dayConst) in daysOfWeek) {
            if (lower.contains(dayName)) {
                val currentDay = cal.get(Calendar.DAY_OF_WEEK)
                var daysDiff = dayConst - currentDay
                if (daysDiff <= 0) daysDiff += 7 // Next week's Friday
                cal.add(Calendar.DAY_OF_YEAR, daysDiff)
                matchedDay = true
                break
            }
        }

        if (lower.contains("tomorrow")) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            matchedDay = true
        } else if (lower.contains("today")) {
            // today
            matchedDay = true
        }

        // Time parsing (e.g., "6 pm", "6pm", "9 am")
        val pm = lower.contains("pm")
        val am = lower.contains("am")
        
        var hour = 12 // Default
        val hourRegex = "(\\d+)\\s*(pm|am|pm|am)?".toRegex()
        val match = hourRegex.find(lower)
        if (match != null) {
            val hVal = match.groupValues[1].toIntOrNull()
            if (hVal != null && hVal in 1..12) {
                hour = hVal
            }
        }

        if (pm && hour < 12) hour += 12
        if (am && hour == 12) hour = 0

        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)

        return if (matchedDay || pm || am) cal else null
    }
}
