package com.example.repository

import com.example.data.GoalDao
import com.example.data.HabitDao
import com.example.data.TaskDao
import com.example.data.UserDao
import com.example.data.CustomCategoryDao
import com.example.data.WeeklySummaryDao
import com.example.model.Goal
import com.example.model.Habit
import com.example.model.Task
import com.example.model.User
import com.example.model.CustomCategory
import com.example.model.WeeklySummary
import kotlinx.coroutines.flow.Flow

class UserRepository(private val userDao: UserDao) {
    suspend fun getUserByUsername(username: String): User? = userDao.getUserByUsername(username)
    suspend fun insertUser(user: User): Long = userDao.insertUser(user)
    fun getUserByIdFlow(id: Int): Flow<User?> = userDao.getUserByIdFlow(id)
    suspend fun updateUser(user: User) = userDao.updateUser(user)
}

class TaskRepository(private val taskDao: TaskDao) {
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    fun getTaskById(id: Int): Flow<Task?> = taskDao.getTaskById(id)
    suspend fun insertTask(task: Task): Long = taskDao.insertTask(task)
    suspend fun updateTask(task: Task) = taskDao.updateTask(task)
    suspend fun deleteTask(task: Task) = taskDao.deleteTask(task)
}

class GoalRepository(private val goalDao: GoalDao) {
    val allGoals: Flow<List<Goal>> = goalDao.getAllGoals()
    suspend fun insertGoal(goal: Goal): Long = goalDao.insertGoal(goal)
    suspend fun updateGoal(goal: Goal) = goalDao.updateGoal(goal)
    suspend fun deleteGoal(goal: Goal) = goalDao.deleteGoal(goal)
}

class HabitRepository(private val habitDao: HabitDao) {
    val allHabits: Flow<List<Habit>> = habitDao.getAllHabits()
    suspend fun insertHabit(habit: Habit): Long = habitDao.insertHabit(habit)
    suspend fun updateHabit(habit: Habit) = habitDao.updateHabit(habit)
    suspend fun deleteHabit(habit: Habit) = habitDao.deleteHabit(habit)
}

class CustomCategoryRepository(private val customCategoryDao: CustomCategoryDao) {
    val allCategories: Flow<List<CustomCategory>> = customCategoryDao.getAllCategories()
    suspend fun insertCategory(category: CustomCategory): Long = customCategoryDao.insertCategory(category)
    suspend fun deleteCategoryByName(name: String) = customCategoryDao.deleteCategoryByName(name)
}

class WeeklySummaryRepository(private val weeklySummaryDao: WeeklySummaryDao) {
    val allWeeklySummaries: Flow<List<WeeklySummary>> = weeklySummaryDao.getAllWeeklySummaries()
    suspend fun insertWeeklySummary(summary: WeeklySummary): Long = weeklySummaryDao.insertWeeklySummary(summary)
    suspend fun deleteWeeklySummary(summary: WeeklySummary) = weeklySummaryDao.deleteWeeklySummary(summary)
    suspend fun deleteAllSummaries() = weeklySummaryDao.deleteAllSummaries()
}
