package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.data.AppDatabase
import com.example.repository.GoalRepository
import com.example.repository.HabitRepository
import com.example.repository.TaskRepository
import com.example.repository.UserRepository
import com.example.ui.screens.AppNavigation
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.MainViewModelFactory

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    
    // Initialize Room DB
    val database = AppDatabase.getDatabase(applicationContext)
    
    // Setup Repositories
    val userRepository = UserRepository(database.userDao())
    val taskRepository = TaskRepository(database.taskDao())
    val goalRepository = GoalRepository(database.goalDao())
    val habitRepository = HabitRepository(database.habitDao())
    val customCategoryRepository = com.example.repository.CustomCategoryRepository(database.customCategoryDao())
    val weeklySummaryRepository = com.example.repository.WeeklySummaryRepository(database.weeklySummaryDao())
    
    // Instantiating ViewModel Factory
    val factory = MainViewModelFactory(
      application = application,
      userRepository = userRepository,
      taskRepository = taskRepository,
      goalRepository = goalRepository,
      habitRepository = habitRepository,
      customCategoryRepository = customCategoryRepository,
      weeklySummaryRepository = weeklySummaryRepository
    )
    val viewModel by viewModels<MainViewModel> { factory }

    enableEdgeToEdge()
    setContent {
      val isDark by viewModel.isDarkMode.collectAsState()
      MyApplicationTheme(darkTheme = isDark) {
        Surface(modifier = Modifier.fillMaxSize()) {
          AppNavigation(viewModel = viewModel)
        }
      }
    }
  }
}
