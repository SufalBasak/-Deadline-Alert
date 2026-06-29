package com.example.data

import androidx.room.*
import com.example.model.Goal
import com.example.model.Habit
import com.example.model.Task
import com.example.model.User
import com.example.model.CustomCategory
import com.example.model.WeeklySummary
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): User?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User): Long

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun getUserByIdFlow(id: Int): Flow<User?>

    @Update
    suspend fun updateUser(user: User)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY deadlineTime ASC")
    fun getAllTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    fun getTaskById(id: Int): Flow<Task?>

    @Query("SELECT * FROM tasks WHERE status = 'Pending'")
    suspend fun getPendingTasksSync(): List<Task>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task): Long

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY targetDate ASC")
    fun getAllGoals(): Flow<List<Goal>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: Goal): Long

    @Update
    suspend fun updateGoal(goal: Goal)

    @Delete
    suspend fun deleteGoal(goal: Goal)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY id DESC")
    fun getAllHabits(): Flow<List<Habit>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)
}

@Dao
interface CustomCategoryDao {
    @Query("SELECT * FROM custom_categories")
    fun getAllCategories(): Flow<List<CustomCategory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CustomCategory): Long

    @Query("DELETE FROM custom_categories WHERE name = :name")
    suspend fun deleteCategoryByName(name: String)
}

@Dao
interface WeeklySummaryDao {
    @Query("SELECT * FROM weekly_summaries ORDER BY generatedAt DESC")
    fun getAllWeeklySummaries(): Flow<List<WeeklySummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeeklySummary(summary: WeeklySummary): Long

    @Delete
    suspend fun deleteWeeklySummary(summary: WeeklySummary)

    @Query("DELETE FROM weekly_summaries")
    suspend fun deleteAllSummaries()
}
