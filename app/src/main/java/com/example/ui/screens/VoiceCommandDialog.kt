package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.model.Task
import com.example.utils.AiEngine
import com.example.utils.SpeechState
import com.example.utils.rememberSpeechRecognizerState
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceCommandDialog(
    onDismissRequest: () -> Unit,
    onTaskAdded: (Task) -> Unit
) {
    val context = LocalContext.current
    val speechRecognizerState = rememberSpeechRecognizerState()
    
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        micPermissionGranted = isGranted
        if (isGranted) {
            speechRecognizerState.startListening()
        } else {
            Toast.makeText(context, "Audio recording permission is required for Voice Tasks.", Toast.LENGTH_SHORT).show()
        }
    }

    // State of our Voice Assistant dialog:
    // "Listening" or "Review"
    var isReviewMode by remember { mutableStateOf(false) }
    var parsedTask by remember { mutableStateOf<Task?>(null) }
    var manualInputText by remember { mutableStateOf("") }
    var showManualInput by remember { mutableStateOf(false) }

    // Synchronize parsed task from speechRecognizerState
    LaunchedEffect(speechRecognizerState.state) {
        val currentState = speechRecognizerState.state
        if (currentState is SpeechState.Success) {
            val task = AiEngine.parseVoiceInput(currentState.result)
            parsedTask = task
            isReviewMode = true
        }
    }

    // Dynamic scale for pulsing mic background
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    AlertDialog(
        onDismissRequest = {
            speechRecognizerState.cleanup()
            onDismissRequest()
        },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("voice_command_dialog"),
        content = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(28.dp),
                color = Color.White,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Header Section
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
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isReviewMode) "Confirm Parsed Task" else "AI Voice Assistant",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A)
                            )
                        }

                        IconButton(
                            onClick = {
                                speechRecognizerState.cleanup()
                                onDismissRequest()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Voice Dialog",
                                tint = Color(0xFF64748B)
                            )
                        }
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Dialog Content Body
                    AnimatedContent(
                        targetState = isReviewMode,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                        },
                        label = "dialog_content"
                    ) { review ->
                        if (review && parsedTask != null) {
                            // --- REVIEW & EDIT THE PARSED TASK ---
                            val task = parsedTask!!
                            var editedTitle by remember(task.title) { mutableStateOf(task.title) }
                            var editedDescription by remember(task.description) { mutableStateOf(task.description) }
                            var editedCategory by remember(task.category) { mutableStateOf(task.category) }
                            var editedImportance by remember(task.importance) { mutableStateOf(task.importance) }

                            val categories = listOf("Study", "Work", "Health", "Personal", "Other")

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = "Review what we parsed and adjust any fields before saving:",
                                    fontSize = 13.sp,
                                    color = Color(0xFF475569)
                                )

                                // Editable Title
                                OutlinedTextField(
                                    value = editedTitle,
                                    onValueChange = { editedTitle = it },
                                    label = { Text("Task Title", fontSize = 12.sp) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("parsed_task_title_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SaaSPrimary,
                                        unfocusedBorderColor = Color(0xFFE2E8F0)
                                    )
                                )

                                // Editable Description / Original Command
                                OutlinedTextField(
                                    value = editedDescription,
                                    onValueChange = { editedDescription = it },
                                    label = { Text("Task Details", fontSize = 12.sp) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    maxLines = 3,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SaaSPrimary,
                                        unfocusedBorderColor = Color(0xFFE2E8F0)
                                    )
                                )

                                // Category Selection Row
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Category Workflow", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        categories.forEach { cat ->
                                            val isSelected = editedCategory.lowercase() == cat.lowercase()
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (isSelected) SaaSPrimary.copy(alpha = 0.12f) else Color(0xFFF1F5F9))
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isSelected) SaaSPrimary else Color.Transparent,
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable { editedCategory = cat }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = cat,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                    color = if (isSelected) SaaSPrimary else Color(0xFF475569)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Importance Meter
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Task Importance", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                                        Text("Level $editedImportance / 5", fontSize = 12.sp, fontWeight = FontWeight.Black, color = SaaSPrimary)
                                    }
                                    Slider(
                                        value = editedImportance.toFloat(),
                                        onValueChange = { editedImportance = it.toInt() },
                                        valueRange = 1f..5f,
                                        steps = 3,
                                        colors = SliderDefaults.colors(
                                            thumbColor = SaaSPrimary,
                                            activeTrackColor = SaaSPrimary,
                                            inactiveTrackColor = Color(0xFFE2E8F0)
                                        )
                                    )
                                }

                                // Parsed Deadline Information
                                val sdf = SimpleDateFormat("EEEE, MMM d, yyyy 'at' h:mm a", Locale.getDefault())
                                val formattedDeadline = sdf.format(Date(task.deadlineTime))
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarToday,
                                            contentDescription = null,
                                            tint = SaaSPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text("Extracted Target Deadline", fontSize = 10.sp, color = Color(0xFF64748B))
                                            Text(
                                                text = formattedDeadline,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0F172A)
                                            )
                                        }
                                    }
                                }

                                // AI Priority Score and Level Preview
                                val (score, level, reason) = AiEngine.calculatePriority(
                                    deadlineTime = task.deadlineTime,
                                    importance = editedImportance,
                                    effortRisk = task.effortRisk,
                                    goalMatch = task.goalMatch
                                )
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = when (level) {
                                            "Critical" -> Color(0xFFFEF2F2)
                                            "High" -> Color(0xFFFFF7ED)
                                            "Medium" -> Color(0xFFFEFCE8)
                                            else -> Color(0xFFF0FDF4)
                                        }
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = when (level) {
                                            "Critical" -> Color(0xFFFEE2E2)
                                            "High" -> Color(0xFFFFEDD5)
                                            "Medium" -> Color(0xFFFEF9C3)
                                            else -> Color(0xFFDCFCE7)
                                        }
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "AI Priority Matrix Analysis",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF334155)
                                            )
                                            Text(
                                                text = "$level Priority (Score: $score)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Black,
                                                color = when (level) {
                                                    "Critical" -> Color(0xFFEF4444)
                                                    "High" -> Color(0xFFF97316)
                                                    "Medium" -> Color(0xFFEAB308)
                                                    else -> Color(0xFF22C55E)
                                                }
                                            )
                                        }
                                        Text(
                                            text = reason,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            color = Color(0xFF475569)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Bottom Buttons for Review Mode
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            isReviewMode = false
                                            parsedTask = null
                                            speechRecognizerState.reset()
                                        },
                                        modifier = Modifier.weight(1f).height(44.dp).testTag("recollect_voice_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                                    ) {
                                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Re-Speak", fontSize = 13.sp, color = Color(0xFF475569))
                                    }

                                    Button(
                                        onClick = {
                                            // Trigger final additions
                                            val finalTask = task.copy(
                                                title = editedTitle.trim(),
                                                description = editedDescription.trim(),
                                                category = editedCategory,
                                                importance = editedImportance,
                                                priorityScore = score,
                                                priorityLevel = level,
                                                priorityReason = reason
                                            )
                                            onTaskAdded(finalTask)
                                        },
                                        modifier = Modifier.weight(1.3f).height(44.dp).testTag("confirm_parsed_task_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary)
                                    ) {
                                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Task", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            // --- ACTIVE VOICE LISTENING OR STATE OVERVIEWS ---
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                val state = speechRecognizerState.state

                                // Microphone Pulsing / Radar effect
                                Box(
                                    modifier = Modifier
                                        .size(140.dp)
                                        .testTag("microphone_listening_container"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (state is SpeechState.Listening) {
                                        // Animated Radar Rings
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .scale(pulseScale)
                                                .clip(CircleShape)
                                                .background(SaaSPrimary.copy(alpha = pulseAlpha))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(110.dp)
                                                .scale(pulseScale * 0.85f)
                                                .clip(CircleShape)
                                                .background(SaaSPrimary.copy(alpha = pulseAlpha * 0.7f))
                                        )
                                    }

                                    // Solid Center Circle
                                    Box(
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clip(CircleShape)
                                            .background(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(SaaSPrimary, Color(0xFF1D4ED8))
                                                )
                                            )
                                            .clickable {
                                                if (state is SpeechState.Listening) {
                                                    speechRecognizerState.stopListening()
                                                } else {
                                                    if (micPermissionGranted) {
                                                        speechRecognizerState.startListening()
                                                    } else {
                                                        requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (state is SpeechState.Listening) Icons.Default.Mic else Icons.Default.MicNone,
                                            contentDescription = "Microphone Indicator",
                                            tint = Color.White,
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                }

                                // Dynamic Reactive Sound waves bar visualizer
                                if (state is SpeechState.Listening) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        val bars = 7
                                        for (i in 0 until bars) {
                                            // RMS values usually come in between -2 and 10+ dB. Let's normalize it to a beautiful animation height
                                            val multiplier = when (i) {
                                                0, 6 -> 1.5f
                                                1, 5 -> 3.2f
                                                2, 4 -> 5.5f
                                                else -> 7.0f
                                            }
                                            val targetHeight = (speechRecognizerState.rmsLevel.coerceAtLeast(0f) * multiplier + 6f).coerceIn(6f, 32f)
                                            val animatedHeight by animateFloatAsState(
                                                targetValue = targetHeight,
                                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                                                label = "rms_bar_$i"
                                            )

                                            Box(
                                                modifier = Modifier
                                                    .width(5.dp)
                                                    .height(animatedHeight.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(SaaSPrimary)
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(30.dp))
                                }

                                // Human-readable feedback message
                                Text(
                                    text = when (state) {
                                        is SpeechState.Idle -> "Tap microphone to begin speaking"
                                        is SpeechState.Listening -> "Listening closely... Speak now!"
                                        is SpeechState.Processing -> "Analysing speech structures..."
                                        is SpeechState.Error -> state.message
                                        else -> "Speak clearly into your device"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when (state) {
                                        is SpeechState.Error -> Color(0xFFEF4444)
                                        is SpeechState.Listening -> SaaSPrimary
                                        else -> Color(0xFF334155)
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )

                                // Instructions block
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "💡 Voice Format Guide",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF475569)
                                        )
                                        Text(
                                            text = "Say the task title, followed by keywords like 'by/due/on' and a time (e.g. 'Friday 6 PM', 'tomorrow morning', or 'today 9 PM'). It will automatically extract your deadline!",
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            color = Color(0xFF64748B)
                                        )
                                        Text(
                                            text = "Examples:\n• \"Submit study notes tomorrow at 10 AM\"\n• \"Clean the room by Saturday 5 PM\"\n• \"Schedule urgent project meeting by Monday 2 PM\"",
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp,
                                            color = SaaSPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                // --- HEADLESS SIMULATOR OPTION (CRITICAL FOR CLOUD ENVIRONMENT) ---
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showManualInput = !showManualInput }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (showManualInput) Icons.Default.KeyboardHide else Icons.Default.Keyboard,
                                            contentDescription = null,
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (showManualInput) "Hide Voice Simulator" else "Can't speak? Open Voice Simulator",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF64748B)
                                        )
                                    }

                                    AnimatedVisibility(visible = showManualInput) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp))
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "Simulated spoken input text:",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF334155)
                                            )
                                            OutlinedTextField(
                                                value = manualInputText,
                                                onValueChange = { manualInputText = it },
                                                placeholder = { Text("e.g. Finish DBMS coding homework by Sunday 8 PM", fontSize = 12.sp) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("voice_simulator_input"),
                                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = SaaSPrimary,
                                                    focusedContainerColor = Color.White,
                                                    unfocusedContainerColor = Color.White
                                                )
                                            )
                                            Button(
                                                onClick = {
                                                    if (manualInputText.isNotBlank()) {
                                                        val task = AiEngine.parseVoiceInput(manualInputText.trim())
                                                        parsedTask = task
                                                        isReviewMode = true
                                                    }
                                                },
                                                enabled = manualInputText.isNotBlank(),
                                                colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(36.dp)
                                                    .testTag("voice_simulate_submit_button"),
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) {
                                                Text("Submit Simulated Voice command", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
