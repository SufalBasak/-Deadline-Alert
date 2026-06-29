package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.Goal
import com.example.model.Habit
import com.example.model.Task
import com.example.model.User
import com.example.model.CustomCategory
import com.example.model.WeeklySummary

@Database(
    entities = [User::class, Task::class, Goal::class, Habit::class, CustomCategory::class, WeeklySummary::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun taskDao(): TaskDao
    abstract fun goalDao(): GoalDao
    abstract fun habitDao(): HabitDao
    abstract fun customCategoryDao(): CustomCategoryDao
    abstract fun weeklySummaryDao(): WeeklySummaryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "last_minute_life_saver_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
