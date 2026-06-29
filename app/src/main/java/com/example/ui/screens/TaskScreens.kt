package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Task
import com.example.model.TaskStep
import com.example.utils.AiEngine
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
private fun getGeoTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFF0F172A),
    unfocusedTextColor = Color(0xFF0F172A),
    focusedLabelColor = SaaSPrimary,
    unfocusedLabelColor = Color(0xFF475569),
    focusedBorderColor = SaaSPrimary,
    unfocusedBorderColor = Color(0xFFCBD5E1),
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)

private fun createTempImageUri(context: android.content.Context): android.net.Uri {
    val tempFile = java.io.File(context.cacheDir, "scan_${System.currentTimeMillis()}.jpg")
    return androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        tempFile
    )
}

@Composable
fun AddTaskScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var estimatedEffort by remember { mutableStateOf("60") } // default 60 mins
    var importance by remember { mutableIntStateOf(3) }
    var effortRisk by remember { mutableIntStateOf(3) }
    var goalMatch by remember { mutableIntStateOf(3) }

    var assignmentText by remember { mutableStateOf("") }
    var attachmentType by remember { mutableStateOf("None") } // "None", "Text", "Image", "PDF"
    var attachmentUri by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }

    val context = androidx.compose.ui.platform.LocalContext.current

    var tempCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var isScanningDoc by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempCameraUri != null) {
            viewModel.scanImageAndExtractText(
                imageUri = tempCameraUri!!,
                context = context,
                onStart = {
                    isScanningDoc = true
                    scanError = null
                },
                onSuccess = { extractedText ->
                    isScanningDoc = false
                    assignmentText = extractedText
                    attachmentType = "Image"
                    attachmentUri = tempCameraUri.toString()
                    attachmentName = "camera_scan_" + System.currentTimeMillis() + ".jpg"
                },
                onError = { error ->
                    isScanningDoc = false
                    scanError = error
                }
            )
        }
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                val uri = createTempImageUri(context)
                tempCameraUri = uri
                cameraLauncher.launch(uri)
            } catch (e: Exception) {
                scanError = "Failed to create temporary file for camera: ${e.message}"
            }
        } else {
            scanError = "Camera permission is required to scan assignments."
        }
    }

    val imagePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            attachmentType = "Image"
            attachmentUri = uri.toString()
            attachmentName = "image_" + System.currentTimeMillis() + ".jpg"
        }
    }

    val pdfPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            viewModel.scanPdfAndExtractText(
                pdfUri = uri,
                context = context,
                onStart = {
                    isScanningDoc = true
                    scanError = null
                },
                onSuccess = { extractedText ->
                    isScanningDoc = false
                    assignmentText = extractedText
                    attachmentType = "PDF"
                    attachmentUri = uri.toString()
                    attachmentName = "document_" + System.currentTimeMillis() + ".pdf"
                },
                onError = { error ->
                    isScanningDoc = false
                    scanError = error
                }
            )
        }
    }

    val customCategories by viewModel.customCategories.collectAsState()
    var selectedCategory by remember { mutableStateOf("Study") }
    var deadlineDaysOffset by remember { mutableIntStateOf(1) } // Default tomorrow
    var deadlineTimeText by remember { mutableStateOf("18:00") } // Default 6 PM

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf("#FF3B82F6") }

    LaunchedEffect(customCategories) {
        if (customCategories.isNotEmpty() && selectedCategory !in customCategories.map { it.name }) {
            selectedCategory = customCategories.first().name
        }
    }

    val dayShortcuts = listOf(
        "Today" to 0,
        "Tomorrow" to 1,
        "In 2 Days" to 2,
        "In 3 Days" to 3,
        "In 7 Days" to 7
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("add_task_back")
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A))
            }
            Text(
                text = "Add Urgent Task",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
            Spacer(modifier = Modifier.width(48.dp)) // Equalizer
        }

        // Form Fields
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Task Title (e.g. DBMS assignment)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_task_title"),
            shape = RoundedCornerShape(12.dp),
            colors = getGeoTextFieldColors()
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Short Description") },
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .testTag("add_task_description"),
            shape = RoundedCornerShape(12.dp),
            colors = getGeoTextFieldColors()
        )

        // Estimated Effort
        OutlinedTextField(
            value = estimatedEffort,
            onValueChange = { estimatedEffort = it },
            label = { Text("Effort (mins)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_task_effort"),
            shape = RoundedCornerShape(12.dp),
            colors = getGeoTextFieldColors()
        )

        // Custom Category Selection Section
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Category Type", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                Text(
                    text = "+ Add Custom",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SaaSPrimary,
                    modifier = Modifier
                        .clickable { showAddCategoryDialog = true }
                        .testTag("add_custom_category_trigger")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                items(customCategories) { category ->
                    val isSelected = selectedCategory == category.name
                    val categoryColor = try {
                        Color(android.graphics.Color.parseColor(category.colorHex))
                    } catch (e: Exception) {
                        SaaSPrimary
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category.name },
                        label = { Text(category.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = categoryColor.copy(alpha = 0.15f),
                            selectedLabelColor = categoryColor
                        ),
                        modifier = Modifier.testTag("select_chip_${category.name}")
                    )
                }
            }
        }

        // Deadline Date Shortcuts
        Column {
            Text("Deadline Offset", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dayShortcuts.forEach { (label, offset) ->
                    val selected = deadlineDaysOffset == offset
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) SaaSPrimary else Color(0xFFF1F5F9))
                            .clickable { deadlineDaysOffset = offset }
                            .testTag("offset_chip_$offset"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else Color(0xFF475569)
                        )
                    }
                }
            }
        }

        // Deadline Time Picker Style
        OutlinedTextField(
            value = deadlineTimeText,
            onValueChange = { deadlineTimeText = it },
            label = { Text("Deadline Hour (24h style, e.g. 18:00)") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_task_time"),
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = getGeoTextFieldColors()
        )

        // Rating metrics: Importance, Effort Risk, Goal Match
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("AI Priority Calibration (1 to 5)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))

            // Importance Slider
            RatingBar(
                label = "Importance (Value Impact)",
                value = importance,
                onValueChange = { importance = it },
                testTagPrefix = "importance"
            )

            // Effort Risk Slider
            RatingBar(
                label = "Effort Risk (Friction / Complexity)",
                value = effortRisk,
                onValueChange = { effortRisk = it },
                testTagPrefix = "effort"
            )

            // Goal Match Slider
            RatingBar(
                label = "Goal Alignment (Vision Match)",
                value = goalMatch,
                onValueChange = { goalMatch = it },
                testTagPrefix = "goal_match"
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // --- Academic Assignment & Attachments Section ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("assignment_attachments_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Attachment,
                        contentDescription = null,
                        tint = SaaSPrimary
                    )
                    Text(
                        text = "Academic Assignment & Attachments",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                }

                Text(
                    text = "Upload an assignment document, paste text questions, or attach an image to solve it automatically with step-by-step AI tutor explanations.",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    lineHeight = 16.sp
                )

                // Scan Document with Camera Button
                Button(
                    onClick = {
                        permissionLauncher.launch(android.Manifest.permission.CAMERA)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_camera_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaaSPrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Scan Document with Camera",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Scan Assignment with Camera (OCR)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isScanningDoc) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(color = SaaSPrimary, modifier = Modifier.size(28.dp))
                        Text(
                            text = "AI Scanner is performing OCR...",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SaaSPrimary
                        )
                        Text(
                            text = "Extracting questions & text from your physical document image.",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                scanError?.let { err ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                            Text(text = err, color = Color(0xFF991B1B), fontSize = 11.sp, lineHeight = 14.sp)
                        }
                    }
                }

                // Paste Text Option
                OutlinedTextField(
                    value = assignmentText,
                    onValueChange = { assignmentText = it },
                    label = { Text("Paste Assignment Text / Questions") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .testTag("assignment_text_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = getGeoTextFieldColors()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Upload Image Button
                    Button(
                        onClick = { imagePickerLauncher.launch("image/*") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_image_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (attachmentType == "Image") SaaSPrimary.copy(alpha = 0.1f) else Color(0xFFF1F5F9),
                            contentColor = if (attachmentType == "Image") SaaSPrimary else Color(0xFF475569)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (attachmentType == "Image") "Image Attached" else "Add Image",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Upload PDF Button
                    Button(
                        onClick = { pdfPickerLauncher.launch("application/pdf") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_pdf_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (attachmentType == "PDF") SaaSPrimary.copy(alpha = 0.1f) else Color(0xFFF1F5F9),
                            contentColor = if (attachmentType == "PDF") SaaSPrimary else Color(0xFF475569)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (attachmentType == "PDF") "PDF Attached" else "Add PDF",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // If something is attached, display a clear preview / status chip
                if (attachmentType != "None") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (attachmentType == "Image") Icons.Default.Image else Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = SaaSPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (attachmentType == "Image") "Attached image homework" else "Attached PDF document",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF334155),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    attachmentType = "None"
                                    attachmentUri = ""
                                    attachmentName = ""
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove attachment",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Save Action
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        // Resolve deadline epoch millis
                        val calendar = Calendar.getInstance()
                        calendar.add(Calendar.DAY_OF_YEAR, deadlineDaysOffset)
                        val timeParts = deadlineTimeText.split(":")
                        val hrs = timeParts.getOrNull(0)?.toIntOrNull() ?: 18
                        val mins = timeParts.getOrNull(1)?.toIntOrNull() ?: 0
                        calendar.set(Calendar.HOUR_OF_DAY, hrs)
                        calendar.set(Calendar.MINUTE, mins)
                        calendar.set(Calendar.SECOND, 0)
    
                        val deadlineEpoch = calendar.timeInMillis
                        val calculatedPriority = AiEngine.calculatePriority(
                            deadlineTime = deadlineEpoch,
                            importance = importance,
                            effortRisk = effortRisk,
                            goalMatch = goalMatch
                        )
    
                        val task = Task(
                            title = title,
                            description = description,
                            deadlineTime = deadlineEpoch,
                            importance = importance,
                            effortRisk = effortRisk,
                            estimatedEffort = estimatedEffort.toIntOrNull() ?: 60,
                            goalMatch = goalMatch,
                            category = selectedCategory,
                            stepsRaw = "", // Initial empty steps
                            priorityScore = calculatedPriority.first,
                            priorityLevel = calculatedPriority.second,
                            priorityReason = calculatedPriority.third,
                            assignmentText = assignmentText,
                            attachmentType = attachmentType,
                            attachmentUri = attachmentUri
                        )
    
                        viewModel.addTask(task)
                        onNavigateBack()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_task_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Prioritize & Save Task", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    
        if (showAddCategoryDialog) {
            AlertDialog(
                onDismissRequest = { showAddCategoryDialog = false },
                title = { Text("New Custom Category", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text("Category Name (e.g. Finance)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_category_name_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
    
                        Column {
                            Text("Select Color Theme", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val presets = listOf(
                                    "#FF3B82F6", // Blue
                                    "#FF6366F1", // Indigo
                                    "#FF10B981", // Emerald
                                    "#FFF43F5E", // Rose
                                    "#FFF59E0B", // Amber
                                    "#FFA855F7", // Purple
                                    "#FF06B6D4"  // Cyan
                                )
                                presets.forEach { hex ->
                                    val color = Color(android.graphics.Color.parseColor(hex))
                                    val isColorSelected = selectedColorHex == hex
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (isColorSelected) 3.dp else 0.dp,
                                                color = if (isColorSelected) Color.White else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColorHex = hex }
                                            .testTag("color_preset_$hex"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isColorSelected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newCategoryName.isNotBlank()) {
                                viewModel.addCustomCategory(newCategoryName.trim(), selectedColorHex)
                                selectedCategory = newCategoryName.trim()
                                newCategoryName = ""
                                showAddCategoryDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                        modifier = Modifier.testTag("create_custom_category_button")
                    ) {
                        Text("Create")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddCategoryDialog = false }) {
                        Text("Cancel", color = Color(0xFF64748B))
                    }
                },
                shape = RoundedCornerShape(20.dp)
            )
        }
}

@Composable
fun RatingBar(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    testTagPrefix: String
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
            Text("$value / 5", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = SaaSPrimary)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (i in 1..5) {
                val selected = i <= value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) SaaSPrimary.copy(alpha = 0.15f * i) else Color(0xFFF1F5F9))
                        .clickable { onValueChange(i) }
                        .testTag("${testTagPrefix}_rate_$i"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Default.Star else Icons.Outlined.Star,
                        contentDescription = null,
                        tint = if (selected) SaaSPrimary else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TaskDetailsScreen(
    taskId: Int,
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val tasks by viewModel.tasks.collectAsState()
    val task = tasks.find { it.id == taskId }

    if (task == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Task not found.", color = Color(0xFF64748B))
        }
        return
    }

    val steps = viewModel.parseSteps(task.stepsRaw)
    val deadlineDate = Date(task.deadlineTime)
    val sdf = SimpleDateFormat("EEEE, MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())
    val formattedDeadline = sdf.format(deadlineDate)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        // Back Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.testTag("task_details_back")
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A))
            }
            Text(
                text = "Task Decomposer",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A)
            )
            IconButton(onClick = { 
                viewModel.deleteTask(task)
                onNavigateBack()
            }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFEF4444))
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Priority Dashboard Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0F172A),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when (task.priorityLevel) {
                                            "Critical" -> Color(0xFFFEE2E2)
                                            "High" -> Color(0xFFFFEDD5)
                                            "Medium" -> Color(0xFFEFF6FF)
                                            else -> Color(0xFFF1F5F9)
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = task.priorityLevel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when (task.priorityLevel) {
                                        "Critical" -> Color(0xFFEF4444)
                                        "High" -> Color(0xFFF97316)
                                        "Medium" -> Color(0xFF3B82F6)
                                        else -> Color(0xFF64748B)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = task.description.ifBlank { "No description provided." },
                            fontSize = 14.sp,
                            color = Color(0xFF475569),
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Divider(color = Color(0xFFF1F5F9))

                        Spacer(modifier = Modifier.height(12.dp))

                        // Score metrics indicators
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Deadline Urgency", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                Text("Score: ${task.priorityScore}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Category Tag", fontSize = 11.sp, color = Color(0xFF94A3B8))
                                Text(task.category, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SaaSPrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Alarm, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Due: $formattedDeadline",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }
            }

            // AI Explanation Alert
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SaaSPrimary.copy(alpha = 0.2f)))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SaaSPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = task.priorityReason,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1E3A8A),
                            lineHeight = 18.sp,
                            modifier = Modifier.testTag("priority_reason")
                        )
                    }
                }
            }

            // --- Academic Assignment Solver Card ---
            item {
                var assignmentTextState by remember { mutableStateOf(task.assignmentText) }
                var attachmentTypeState by remember { mutableStateOf(task.attachmentType) }
                var attachmentUriState by remember { mutableStateOf(task.attachmentUri) }
                var isSolving by remember { mutableStateOf(false) }
                var solverError by remember { mutableStateOf<String?>(null) }
                var solvedResult by remember { mutableStateOf(task.solvedAnswer) }
                val context = androidx.compose.ui.platform.LocalContext.current

                var detailTempCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
                var detailIsScanningDoc by remember { mutableStateOf(false) }
                var detailScanError by remember { mutableStateOf<String?>(null) }

                val detailCameraLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.TakePicture()
                ) { success ->
                    if (success && detailTempCameraUri != null) {
                        viewModel.scanImageAndExtractText(
                            imageUri = detailTempCameraUri!!,
                            context = context,
                            onStart = {
                                detailIsScanningDoc = true
                                detailScanError = null
                            },
                            onSuccess = { extractedText ->
                                detailIsScanningDoc = false
                                assignmentTextState = extractedText
                                attachmentTypeState = "Image"
                                attachmentUriState = detailTempCameraUri.toString()
                                viewModel.updateTask(task.copy(
                                    assignmentText = extractedText,
                                    attachmentType = "Image",
                                    attachmentUri = detailTempCameraUri.toString()
                                ))
                            },
                            onError = { error ->
                                detailIsScanningDoc = false
                                detailScanError = error
                            }
                        )
                    }
                }

                val detailPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    if (isGranted) {
                        try {
                            val uri = createTempImageUri(context)
                            detailTempCameraUri = uri
                            detailCameraLauncher.launch(uri)
                        } catch (e: Exception) {
                            detailScanError = "Failed to create temporary file for camera: ${e.message}"
                        }
                    } else {
                        detailScanError = "Camera permission is required to scan assignments."
                    }
                }

                val detailImageLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                ) { uri: android.net.Uri? ->
                    if (uri != null) {
                        attachmentTypeState = "Image"
                        attachmentUriState = uri.toString()
                        viewModel.updateTask(task.copy(attachmentType = "Image", attachmentUri = uri.toString()))
                    }
                }

                val detailPdfLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                ) { uri: android.net.Uri? ->
                    if (uri != null) {
                        viewModel.scanPdfAndExtractText(
                            pdfUri = uri,
                            context = context,
                            onStart = {
                                detailIsScanningDoc = true
                                detailScanError = null
                            },
                            onSuccess = { extractedText ->
                                detailIsScanningDoc = false
                                assignmentTextState = extractedText
                                attachmentTypeState = "PDF"
                                attachmentUriState = uri.toString()
                                viewModel.updateTask(task.copy(
                                    assignmentText = extractedText,
                                    attachmentType = "PDF",
                                    attachmentUri = uri.toString()
                                ))
                            },
                            onError = { error ->
                                detailIsScanningDoc = false
                                detailScanError = error
                            }
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_assignment_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = SaaSPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Academic Assignment Solver",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0F172A)
                            )
                        }

                        Text(
                            text = "Solve complex questions, verify math proofs, explain code, or deconstruct homework problems step-by-step with your elite AI tutor.",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B),
                            lineHeight = 16.sp
                        )

                        if (assignmentTextState.isBlank() && attachmentTypeState == "None") {
                            Text(
                                text = "No assignment files attached yet. Choose an option to import details:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )

                            // Scan Document button for details page
                            Button(
                                onClick = {
                                    detailPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("details_scan_camera_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Scan with Camera", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Assignment with Camera (OCR)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }

                            if (detailIsScanningDoc) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CircularProgressIndicator(color = SaaSPrimary, modifier = Modifier.size(28.dp))
                                    Text(
                                        text = "AI Scanner is performing OCR...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SaaSPrimary
                                    )
                                }
                            }

                            detailScanError?.let { err ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                                    border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                        Text(text = err, color = Color(0xFF991B1B), fontSize = 11.sp)
                                    }
                                }
                            }

                            Divider(color = Color(0xFFF1F5F9))

                            OutlinedTextField(
                                value = assignmentTextState,
                                onValueChange = { 
                                    assignmentTextState = it
                                    viewModel.updateTask(task.copy(assignmentText = it))
                                },
                                label = { Text("Paste assignment details, code, or questions here") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(90.dp)
                                    .testTag("details_pasted_text"),
                                shape = RoundedCornerShape(12.dp),
                                colors = getGeoTextFieldColors()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { detailImageLauncher.launch("image/*") },
                                    modifier = Modifier.weight(1f).testTag("details_add_image"),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color(0xFF475569)),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Photo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { detailPdfLauncher.launch("application/pdf") },
                                    modifier = Modifier.weight(1f).testTag("details_add_pdf"),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color(0xFF475569)),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Assignment Materials:",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF334155)
                                )

                                if (assignmentTextState.isNotBlank()) {
                                    Text(
                                        text = "Pasted Questions: \"$assignmentTextState\"",
                                        fontSize = 12.sp,
                                        color = Color(0xFF475569),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (attachmentTypeState != "None") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (attachmentTypeState == "Image") Icons.Default.Image else Icons.Default.PictureAsPdf,
                                            contentDescription = null,
                                            tint = SaaSPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (attachmentTypeState == "Image") "Attached screenshot or image" else "Attached PDF homework",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SaaSPrimary
                                        )
                                    }
                                }

                                Text(
                                    text = "Clear or change materials",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEF4444),
                                    modifier = Modifier
                                        .clickable {
                                            assignmentTextState = ""
                                            attachmentTypeState = "None"
                                            attachmentUriState = ""
                                            viewModel.updateTask(task.copy(assignmentText = "", attachmentType = "None", attachmentUri = "", solvedAnswer = ""))
                                            solvedResult = ""
                                        }
                                        .testTag("clear_materials_button")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        if (isSolving) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = SaaSPrimary, modifier = Modifier.size(36.dp))
                                Text(
                                    text = "AI Academic Assistant is thinking...",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SaaSPrimary
                                )
                                Text(
                                    text = "Analyzing attached files and formulating step-by-step solutions.",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    viewModel.solveTaskAssignment(
                                        task = task,
                                        context = context,
                                        onStart = {
                                            isSolving = true
                                            solverError = null
                                        },
                                        onSuccess = { answer ->
                                            isSolving = false
                                            solvedResult = answer
                                        },
                                        onError = { error ->
                                            isSolving = false
                                            solverError = error
                                        }
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("solve_assignment_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (solvedResult.isNotBlank()) "Re-Solve Assignment with AI" else "Solve Assignment with AI Tutor",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        solverError?.let { err ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                    Text(text = err, color = Color(0xFF991B1B), fontSize = 12.sp, lineHeight = 16.sp)
                                }
                            }
                        }

                        if (solvedResult.isNotBlank()) {
                            Divider(color = Color(0xFFF1F5F9))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Verified AI Tutor Solution",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF065F46)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            val clip = android.content.ClipData.newPlainText("Assignment Answer", solvedResult)
                                            clipboard.setPrimaryClip(clip)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy answer",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = solvedResult,
                                            fontSize = 13.sp,
                                            color = Color(0xFF1E293B),
                                            lineHeight = 20.sp,
                                            modifier = Modifier.testTag("assignment_solved_answer_text")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pomodoro Focus Timer Card
            item {
                PomodoroTimerCard(
                    task = task,
                    viewModel = viewModel,
                    modifier = Modifier.testTag("pomodoro_timer_card")
                )
            }

            // Action Steps Title
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Actionable Steps Checklist",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "${steps.count { it.isCompleted }}/${steps.size} complete",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SaaSPrimary
                    )
                }
            }

            if (steps.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.PivotTableChart, contentDescription = null, tint = SaaSPrimary, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Big deadlines can feel overwhelming. Let the AI decompose this task into digestible steps.",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            } else {
                items(steps) { step ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleStepCompleted(task.id, step.id) }
                            .testTag("step_row_${step.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (step.isCompleted) Color(0xFFECFDF5) else Color.White
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (step.isCompleted) Color(0xFF10B981) else Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (step.isCompleted) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (step.isCompleted) Color(0xFF065F46) else Color(0xFF1E293B)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${step.durationMin} minutes allocated",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Decompose Trigger Button
        Button(
            onClick = { viewModel.breakTaskIntoSteps(task.id) },
            colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .height(52.dp)
                .testTag("break_into_steps_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (steps.isEmpty()) "Break into Action Steps" else "Regenerate Steps (AI Decomposer)",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TodayPlanScreen(viewModel: MainViewModel) {
    val tasks by viewModel.tasks.collectAsState()
    
    // Core parameters from settings
    val startTime = viewModel.dailyStartTime
    val endTime = viewModel.dailyEndTime
    val bufferPercentage = viewModel.dailyBufferPercentage

    val pendingTasks = tasks.filter { it.status == "Pending" }.sortedBy { it.deadlineTime }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Text(
            text = "Structured Daily Planner",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )
        Text(
            text = "Intelligent hour slots packed with breaks & buffers (Calibration: $startTime to $endTime)",
            fontSize = 12.sp,
            color = Color(0xFF64748B),
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        if (pendingTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No pending tasks. Relax and enjoy your buffer slots!", fontSize = 14.sp, color = Color(0xFF64748B))
                }
            }
        } else {
            // Build visual schedule
            val scheduleBlocks = remember(pendingTasks, startTime, endTime, bufferPercentage) {
                generateDailyPlanner(pendingTasks, startTime, endTime, bufferPercentage)
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                items(scheduleBlocks) { block ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_block_${block.time}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = when (block.type) {
                                PlannerBlockType.TASK -> Color.White
                                PlannerBlockType.BREAK -> Color(0xFFECFDF5) // Light green
                                PlannerBlockType.BUFFER -> Color(0xFFFEF3C7) // Light yellow
                            }
                        ),
                        border = if (block.type != PlannerBlockType.TASK) {
                            CardDefaults.outlinedCardBorder().copy(
                                brush = androidx.compose.ui.graphics.SolidColor(
                                    if (block.type == PlannerBlockType.BREAK) Color(0xFF10B981).copy(alpha = 0.2f)
                                    else Color(0xFFF59E0B).copy(alpha = 0.2f)
                                )
                            )
                        } else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Hour indicator block
                            Box(
                                modifier = Modifier
                                    .size(64.dp, 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = block.time,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF475569)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Details
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = block.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E293B)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = when (block.type) {
                                        PlannerBlockType.TASK -> "Focus Block • ${block.durationMin} mins"
                                        PlannerBlockType.BREAK -> "Mindfulness Break • Relax & hydrate"
                                        PlannerBlockType.BUFFER -> "Flex Buffer Slot • Buffer risk control"
                                    },
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            if (block.type != PlannerBlockType.TASK) {
                                Icon(
                                    imageVector = if (block.type == PlannerBlockType.BREAK) Icons.Default.SelfImprovement else Icons.Default.Timeline,
                                    contentDescription = null,
                                    tint = if (block.type == PlannerBlockType.BREAK) Color(0xFF10B981) else Color(0xFFF59E0B),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Simple logic generator for schedule planner
enum class PlannerBlockType { TASK, BREAK, BUFFER }
data class PlannerBlock(
    val time: String,
    val title: String,
    val durationMin: Int,
    val type: PlannerBlockType
)

fun generateDailyPlanner(
    tasks: List<Task>,
    startTimeText: String,
    endTimeText: String,
    bufferPercent: Int
): List<PlannerBlock> {
    val blocks = mutableListOf<PlannerBlock>()
    
    // Parse hours
    val startHour = startTimeText.split(":").firstOrNull()?.toIntOrNull() ?: 9
    val endHour = endTimeText.split(":").firstOrNull()?.toIntOrNull() ?: 18
    
    var currentHour = startHour
    var index = 0

    while (currentHour < endHour && index < tasks.size) {
        val task = tasks[index]
        
        // 1. Task Block
        blocks.add(
            PlannerBlock(
                time = String.format(Locale.getDefault(), "%02d:00", currentHour),
                title = "Focus: ${task.title}",
                durationMin = task.estimatedEffort.coerceAtMost(60),
                type = PlannerBlockType.TASK
            )
        )
        currentHour++
        
        // 2. Break Block
        if (currentHour < endHour) {
            blocks.add(
                PlannerBlock(
                    time = String.format(Locale.getDefault(), "%02d:00", currentHour),
                    title = "Relaxation Break",
                    durationMin = 15,
                    type = PlannerBlockType.BREAK
                )
            )
            currentHour++
        }

        // 3. Buffer block if high risk
        if (task.priorityLevel == "Critical" && currentHour < endHour) {
            blocks.add(
                PlannerBlock(
                    time = String.format(Locale.getDefault(), "%02d:00", currentHour),
                    title = "AI Schedule Buffer Block",
                    durationMin = 20,
                    type = PlannerBlockType.BUFFER
                )
            )
            currentHour++
        }

        index++
    }

    // Fill remaining hours with buffer slot if database has space
    while (currentHour < endHour) {
        blocks.add(
            PlannerBlock(
                time = String.format(Locale.getDefault(), "%02d:00", currentHour),
                title = "Workspace Buffer Block",
                durationMin = 45,
                type = PlannerBlockType.BUFFER
            )
        )
        currentHour++
    }

    return blocks
}

@Composable
fun CalendarScreen(viewModel: MainViewModel) {
    var voiceInputText by remember { mutableStateOf("") }
    var voiceMessageFeedback by remember { mutableStateOf<String?>(null) }

    val presetCommands = listOf(
        "Remind me to submit DBMS assignment by Friday 6 PM",
        "Add a high importance presentation slides tomorrow at 11 AM",
        "Remind me to clean my study desk today at 5 PM"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Calendar & Voice Input",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        )

        // Mock Calendar Grid Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("June 2026", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1E293B))
                    Icon(Icons.Default.DateRange, contentDescription = null, tint = SaaSPrimary)
                }
                
                Spacer(modifier = Modifier.height(12.dp))

                // Days Row header
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach {
                        Text(it, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Calendar Numbers
                val days = (21..27).toList()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    days.forEach { day ->
                        val isToday = day == 24 // Let's mock today as 24th
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isToday) SaaSPrimary else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$day",
                                fontSize = 12.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isToday) Color.White else Color(0xFF334155)
                            )
                        }
                    }
                }
            }
        }

        // Mock Busy Slots section
        Text("Today's Busy Slots", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("10:00 - 11:30 | DBMS Lecture (Standard)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFF59E0B)))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("15:00 - 15:45 | Scrum Sync Presentation (Work)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                }
            }
        }

        // Voice Input Simulation Box
        Text("AI NLP Voice Task Parser", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(SaaSSecondary.copy(alpha = 0.3f)))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = SaaSSecondary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Voice Assistant Simulator", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF0369A1))
                }

                Text(
                    "Speak or type to add. The NLP engine extracts deadlines, categories, and priority weights instantly.",
                    fontSize = 11.sp,
                    color = Color(0xFF0284C7),
                    lineHeight = 16.sp
                )

                OutlinedTextField(
                    value = voiceInputText,
                    onValueChange = { voiceInputText = it },
                    placeholder = { Text("Say something or type command...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_text_input"),
                    shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        IconButton(onClick = {
                            if (voiceInputText.isNotBlank()) {
                                viewModel.addVoiceParsedTask(voiceInputText)
                                voiceMessageFeedback = "Success! Saved Task: \"${voiceInputText}\""
                                voiceInputText = ""
                            }
                        }) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = SaaSSecondary)
                        }
                    },
                    colors = getGeoTextFieldColors()
                )

                // Voice feedback alert
                AnimatedVisibility(
                    visible = voiceMessageFeedback != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFD1FAE5))
                            .padding(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = voiceMessageFeedback ?: "",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF065F46),
                                modifier = Modifier.testTag("voice_feedback")
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { voiceMessageFeedback = null },
                                modifier = Modifier.size(18.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = Color(0xFF065F46), modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }

                // Preset Chips for simulation
                Text("Tap a simulation phrase to auto-test:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presetCommands.forEach { phrase ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .clickable {
                                    voiceInputText = phrase
                                }
                                .padding(8.dp)
                                .testTag("preset_${phrase.take(15).replace(" ", "_")}")
                        ) {
                            Text(phrase, fontSize = 11.sp, color = Color(0xFF334155), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PomodoroTimerCard(
    task: Task,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var isTimerRunning by remember { mutableStateOf(false) }
    var currentMode by remember { mutableStateOf("Work") } // "Work", "Break", "LongBreak"
    
    // Preset durations (in seconds)
    val workDuration = 25 * 60
    val breakDuration = 5 * 60
    val longBreakDuration = 15 * 60

    var totalSeconds by remember { mutableStateOf(workDuration) }
    var secondsRemaining by remember { mutableStateOf(workDuration) }
    var showCompletionDialog by remember { mutableStateOf(false) }

    // Coroutine countdown effect
    LaunchedEffect(isTimerRunning) {
        if (isTimerRunning) {
            while (secondsRemaining > 0) {
                delay(1000L)
                if (secondsRemaining > 0) {
                    secondsRemaining--
                }
            }
            isTimerRunning = false
            if (currentMode == "Work") {
                viewModel.updateTask(task.copy(completedPomodoros = task.completedPomodoros + 1))
            }
            showCompletionDialog = true
        }
    }

    // Helper to change mode
    fun changeMode(mode: String, duration: Int) {
        isTimerRunning = false
        currentMode = mode
        totalSeconds = duration
        secondsRemaining = duration
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = SaaSPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Focus Pomodoro",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                }
                
                // Completed sessions pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SaaSPrimary.copy(alpha = 0.1f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Sessions: ${task.completedPomodoros} 🍅",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SaaSPrimary,
                        modifier = Modifier.testTag("pomodoro_completed_sessions_text")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Mode Selector Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Focus (25m) chip
                FilterChip(
                    selected = currentMode == "Work",
                    onClick = { changeMode("Work", workDuration) },
                    label = { Text("Focus (25m)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SaaSPrimary.copy(alpha = 0.15f),
                        selectedLabelColor = SaaSPrimary
                    ),
                    modifier = Modifier.weight(1.5f).testTag("pomodoro_mode_work_button")
                )
                
                // Short Break (5m) chip
                FilterChip(
                    selected = currentMode == "Break",
                    onClick = { changeMode("Break", breakDuration) },
                    label = { Text("Break (5m)", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF10B981).copy(alpha = 0.15f),
                        selectedLabelColor = Color(0xFF10B981)
                    ),
                    modifier = Modifier.weight(1.5f).testTag("pomodoro_mode_break_button")
                )

                // Long Break (15m) chip
                FilterChip(
                    selected = currentMode == "LongBreak",
                    onClick = { changeMode("LongBreak", longBreakDuration) },
                    label = { Text("Long Break", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF3B82F6).copy(alpha = 0.15f),
                        selectedLabelColor = Color(0xFF3B82F6)
                    ),
                    modifier = Modifier.weight(1.5f).testTag("pomodoro_mode_long_break_button")
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Timer Circular Dial & Time Remaining
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(150.dp)
            ) {
                // Progress circle background
                CircularProgressIndicator(
                    progress = 1f,
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFFF1F5F9),
                    strokeWidth = 8.dp
                )
                // Progress indicator
                CircularProgressIndicator(
                    progress = if (totalSeconds > 0) secondsRemaining.toFloat() / totalSeconds.toFloat() else 0f,
                    modifier = Modifier.fillMaxSize(),
                    color = if (currentMode == "Work") SaaSPrimary else if (currentMode == "Break") Color(0xFF10B981) else Color(0xFF3B82F6),
                    strokeWidth = 8.dp
                )

                // Countdown display MM:SS
                val mins = secondsRemaining / 60
                val secs = secondsRemaining % 60
                val timeStr = String.format("%02d:%02d", mins, secs)

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeStr,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.testTag("pomodoro_timer_display")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (currentMode == "Work") "STAY FOCUSED" else "TAKE A BREAK",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF64748B),
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Adjust -1 min button
                IconButton(
                    onClick = {
                        if (secondsRemaining > 60) {
                            secondsRemaining -= 60
                            totalSeconds = maxOf(totalSeconds - 60, 60)
                        }
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF1F5F9))
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Subtract Minute",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Play / Pause central button
                FloatingActionButton(
                    onClick = { isTimerRunning = !isTimerRunning },
                    containerColor = if (isTimerRunning) Color(0xFFF1F5F9) else SaaSPrimary,
                    contentColor = if (isTimerRunning) SaaSPrimary else Color.White,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("pomodoro_play_pause_button"),
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp)
                ) {
                    Icon(
                        imageVector = if (isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isTimerRunning) "Pause focus session" else "Start focus session",
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Reset button
                IconButton(
                    onClick = {
                        isTimerRunning = false
                        val defDuration = when (currentMode) {
                            "Work" -> workDuration
                            "Break" -> breakDuration
                            else -> longBreakDuration
                        }
                        totalSeconds = defDuration
                        secondsRemaining = defDuration
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF1F5F9))
                        .testTag("pomodoro_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset timer",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Adjust +1 min button
                IconButton(
                    onClick = {
                        secondsRemaining += 60
                        totalSeconds += 60
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF1F5F9))
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add Minute",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // "Skip/Fast Forward to complete" button to make it extremely testable
            TextButton(
                onClick = {
                    isTimerRunning = false
                    secondsRemaining = 0
                    if (currentMode == "Work") {
                        viewModel.updateTask(task.copy(completedPomodoros = task.completedPomodoros + 1))
                    }
                    showCompletionDialog = true
                },
                modifier = Modifier.testTag("pomodoro_skip_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FastForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = SaaSPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Fast Forward / Complete",
                    fontSize = 11.sp,
                    color = SaaSPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showCompletionDialog) {
        AlertDialog(
            onDismissRequest = { showCompletionDialog = false },
            title = {
                Text(
                    text = if (currentMode == "Work") "🍅 Focus Session Completed!" else "☕ Break Completed!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = if (currentMode == "Work") {
                        "Congratulations! You completed a focus session for \"${task.title}\". Keep up the amazing momentum!"
                    } else {
                        "Your break has completed. Ready to start another focus session?"
                    },
                    fontSize = 14.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCompletionDialog = false
                        // Automatically switch to break after work, and vice-versa
                        if (currentMode == "Work") {
                            changeMode("Break", breakDuration)
                        } else {
                            changeMode("Work", workDuration)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SaaSPrimary),
                    modifier = Modifier.testTag("pomodoro_completion_confirm")
                ) {
                    Text(if (currentMode == "Work") "Start Break" else "Start Focusing")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCompletionDialog = false }) {
                    Text("OK", color = Color(0xFF64748B))
                }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }
}
