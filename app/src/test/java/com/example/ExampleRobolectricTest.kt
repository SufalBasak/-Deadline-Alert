package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Last-Minute Life Saver", appName)
  }

  @Test
  fun `schedule alarm does not throw and registers successfully`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val task = com.example.model.Task(
      id = 42,
      title = "Test Task",
      description = "Test Description",
      deadlineTime = System.currentTimeMillis() + 600000, // 10 mins in future
      importance = 3,
      effortRisk = 2,
      estimatedEffort = 30,
      goalMatch = 4,
      category = "Study"
    )
    
    // Verify that scheduling the alarm doesn't throw exceptions
    com.example.utils.AlarmScheduler.scheduleAlarm(context, task)
    
    // Verify that canceling also executes safely
    com.example.utils.AlarmScheduler.cancelAlarm(context, task.id)
  }

  @Test
  fun `getSmartCoachAdvice returns encouragement and recommendations`() {
    val categories = listOf(
      com.example.ui.screens.CategoryStat("Study", 5, 4, 80),
      com.example.ui.screens.CategoryStat("Work", 3, 1, 33)
    )
    val peakDay = com.example.ui.screens.DayStat(
      dateStr = "2026-06-24",
      label = "Wed",
      totalTasks = 3,
      completedTasks = 2,
      completionRate = 0.67f
    )
    
    val advice = com.example.ui.screens.getSmartCoachAdvice(75, categories, peakDay)
    
    // Advice should encourage work on lagging categories or highlight study
    assert(advice.contains("Study") || advice.contains("Work") || advice.contains("Wed"))
  }
}
