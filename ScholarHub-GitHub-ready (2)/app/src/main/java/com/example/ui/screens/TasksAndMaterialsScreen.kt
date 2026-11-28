package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.UUID

@Composable
fun TasksAndMaterialsScreen(
    profile: UserProfile,
    courses: List<Course>,
    assessments: List<Assessment>,
    studentAssessmentSubs: List<AssessmentSubmission>,
    lecturerAssessmentSubs: List<AssessmentSubmission>,
    assignments: List<Assignment>,
    studentAssignmentSubs: List<AssignmentSubmission>,
    lecturerAssignmentSubs: List<AssignmentSubmission>,
    handouts: List<Handout>,
    favoriteMaterials: List<FavoriteMaterial>,
    onCreateAssessment: (Assessment, Map<String, String>) -> Unit,
    onReleaseAnswers: (String, Boolean) -> Unit,
    onSubmitAssessment: (Assessment, String, Map<String, String>) -> Unit,
    onGradeAssessment: (String, Int, String) -> Unit,
    onCreateAssignment: (Assignment) -> Unit,
    onSubmitAssignment: (Assignment, String, String, String, String) -> Unit,
    onGradeAssignment: (String, Int, String) -> Unit,
    onCreateHandout: (Handout) -> Unit,
    onDeleteHandout: (String) -> Unit,
    onToggleFavoriteHandout: (Handout, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isStaff = profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN, UserRole.LECTURER)

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var favoriteOnly by remember { mutableStateOf(false) }

    // Active quiz taking state
    var activeQuiz by remember { mutableStateOf<Assessment?>(null) }
    var quizAnswers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var currentQIndex by remember { mutableIntStateOf(0) }

    // Dialog states
    var showCreateAssessmentDialog by remember { mutableStateOf(false) }
    var showCreateAssignmentDialog by remember { mutableStateOf(false) }
    var showUploadHandoutDialog by remember { mutableStateOf(false) }
    var submitTargetAssignment by remember { mutableStateOf<Assignment?>(null) }
    var attachedFileUri by remember { mutableStateOf("") }
    var attachedFileName by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            attachedFileUri = uri.toString()
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) attachedFileName = cursor.getString(idx)
            }
            if (attachedFileName.isBlank()) attachedFileName = uri.lastPathSegment ?: "document.pdf"
        }
    }

    // Active interactive Quiz / Assessment Runner overlay
    if (activeQuiz != null) {
        val quiz = activeQuiz!!
        val questions = quiz.questions
        val currentQ = questions.getOrNull(currentQIndex)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(quiz.assessmentTitle, style = MaterialTheme.typography.titleLarge)
                    Text("${quiz.courseCode} • ${quiz.durationMinutes} mins • ${quiz.totalMarks} marks", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { activeQuiz = null; quizAnswers = emptyMap(); currentQIndex = 0 }) {
                    Text("Exit")
                }
            }

            if (currentQ != null) {
                LinearProgressIndicator(
                    progress = { (currentQIndex + 1).toFloat() / questions.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth()
                )
                ScholarCard {
                    Text("Question ${currentQIndex + 1} of ${questions.size} (${currentQ.marks} marks)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    Text(currentQ.prompt, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))

                    val selectedAns = quizAnswers[currentQ.id].orEmpty()
                    if (currentQ.type == "MCQ" || currentQ.type == "TRUE_FALSE") {
                        val opts = if (currentQ.type == "TRUE_FALSE" && currentQ.options.isEmpty()) listOf("True", "False") else currentQ.options
                        opts.forEachIndexed { idx, opt ->
                            val valueToSave = if (currentQ.type == "MCQ") idx.toString() else opt
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedAns == valueToSave,
                                    onClick = { quizAnswers = quizAnswers + (currentQ.id to valueToSave) }
                                )
                                Text(opt, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = selectedAns,
                            onValueChange = { quizAnswers = quizAnswers + (currentQ.id to it) },
                            label = { Text("Your Answer") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(
                        onClick = { if (currentQIndex > 0) currentQIndex-- },
                        enabled = currentQIndex > 0
                    ) { Text("Previous") }

                    if (currentQIndex < questions.lastIndex) {
                        Button(onClick = { currentQIndex++ }) { Text("Next") }
                    } else {
                        Button(onClick = {
                            onSubmitAssessment(quiz, profile.fullName, quizAnswers)
                            activeQuiz = null
                            quizAnswers = emptyMap()
                            currentQIndex = 0
                        }) { Text("Submit Assessment") }
                    }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Assessments") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Assignments") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Handouts") })
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    SearchInputField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = when (selectedTab) {
                            0 -> "Search tests & quizzes..."
                            1 -> "Search assignments..."
                            else -> "Search handouts by title or course..."
                        }
                    )
                }
                if (isStaff) {
                    FilledIconButton(onClick = {
                        when (selectedTab) {
                            0 -> showCreateAssessmentDialog = true
                            1 -> showCreateAssignmentDialog = true
                            else -> showUploadHandoutDialog = true
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create new")
                    }
                }
            }
            if (selectedTab == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !favoriteOnly, onClick = { favoriteOnly = false }, label = { Text("All Materials") })
                    FilterChip(selected = favoriteOnly, onClick = { favoriteOnly = true }, label = { Text("Favorites (${favoriteMaterials.size})") })
                }
            }
        }

        when (selectedTab) {
            0 -> {
                val filtered = assessments.filter {
                    (it.published || isStaff) &&
                        (searchQuery.isBlank() || it.assessmentTitle.contains(searchQuery, true) || it.courseCode.contains(searchQuery, true))
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Quiz,
                                title = "No Assessments Published",
                                message = "Quizzes, tests, and continuous assessments will appear here."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { assessment ->
                            val mySub = studentAssessmentSubs.firstOrNull { it.assessmentId == assessment.id }
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge("${assessment.courseCode} • ${assessment.assessmentType}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    if (mySub != null) {
                                        StatusBadge(mySub.status, EmeraldContainer, EmeraldSuccess)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(assessment.assessmentTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${assessment.questions.size} Questions • ${assessment.durationMinutes} mins • ${assessment.totalMarks} Marks • Due: ${assessment.deadline}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (mySub != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Score: ${mySub.obtainedMarks}/${mySub.totalMarks}" +
                                            if (mySub.lecturerFeedback.isNotBlank()) " • Feedback: ${mySub.lecturerFeedback}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                                    if (isStaff) {
                                        OutlinedButton(onClick = { onReleaseAnswers(assessment.id, !assessment.answersReleased) }) {
                                            Text(if (assessment.answersReleased) "Hide Answers" else "Release Answers")
                                        }
                                    }
                                    if (mySub == null) {
                                        Button(
                                            onClick = { activeQuiz = assessment; quizAnswers = emptyMap(); currentQIndex = 0 },
                                            enabled = assessment.questions.isNotEmpty()
                                        ) {
                                            Text("Start Assessment")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isStaff && lecturerAssessmentSubs.isNotEmpty()) {
                        item { SectionHeader("Student Submissions to Grade", "${lecturerAssessmentSubs.size} attempts") }
                        items(lecturerAssessmentSubs, key = { it.id }) { sub ->
                            var gradeInput by remember(sub.id) { mutableStateOf(sub.obtainedMarks.toString()) }
                            var feedbackInput by remember(sub.id) { mutableStateOf(sub.lecturerFeedback) }
                            ScholarCard {
                                Text("${sub.studentName} — ${sub.assessmentTitle}", style = MaterialTheme.typography.titleSmall)
                                Text("Answers: ${sub.answers}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = gradeInput,
                                        onValueChange = { gradeInput = it },
                                        label = { Text("Marks / ${sub.totalMarks}") },
                                        modifier = Modifier.width(120.dp),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = feedbackInput,
                                        onValueChange = { feedbackInput = it },
                                        label = { Text("Feedback") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Button(onClick = {
                                        onGradeAssessment(sub.id, gradeInput.toIntOrNull() ?: 0, feedbackInput)
                                    }) { Text("Save Grade") }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val filtered = assignments.filter {
                    searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.courseCode.contains(searchQuery, true)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Assignment,
                                title = "No Assignments Posted",
                                message = "Course assignments and deadlines will appear here."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            val sub = studentAssignmentSubs.firstOrNull { it.assignmentId == item.id }
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(item.courseCode, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                    StatusBadge(
                                        sub?.status ?: "PENDING",
                                        if (sub != null) EmeraldContainer else AmberContainer,
                                        if (sub != null) EmeraldSuccess else AmberWarning
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text(item.description, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(4.dp))
                                Text("Due: ${item.deadline} • Max Score: ${item.maximumScore}", style = MaterialTheme.typography.labelSmall)
                                if (sub != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Submitted: ${sub.submittedFileName.ifBlank { "Text Response" }} • Score: ${sub.score}/${item.maximumScore}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (sub.feedback.isNotBlank()) {
                                        Text("Feedback: ${sub.feedback}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Button(onClick = { submitTargetAssignment = item; attachedFileUri = ""; attachedFileName = "" }) {
                                        Text(if (sub == null) "Submit Assignment" else "Update Submission")
                                    }
                                }
                            }
                        }
                    }

                    if (isStaff && lecturerAssignmentSubs.isNotEmpty()) {
                        item { SectionHeader("Assignment Submissions to Grade", "${lecturerAssignmentSubs.size} files") }
                        items(lecturerAssignmentSubs, key = { it.id }) { sub ->
                            var scoreTxt by remember(sub.id) { mutableStateOf(sub.score.toString()) }
                            var fbTxt by remember(sub.id) { mutableStateOf(sub.feedback) }
                            ScholarCard {
                                Text("${sub.studentName} • ${sub.submittedFileName}", style = MaterialTheme.typography.titleSmall)
                                Text(sub.submissionText, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(scoreTxt, { scoreTxt = it }, label = { Text("Score") }, modifier = Modifier.width(100.dp), singleLine = true)
                                    OutlinedTextField(fbTxt, { fbTxt = it }, label = { Text("Feedback") }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Button(onClick = { onGradeAssignment(sub.id, scoreTxt.toIntOrNull() ?: 0, fbTxt) }) { Text("Save Grade") }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val favIds = remember(favoriteMaterials) { favoriteMaterials.map { it.materialId }.toSet() }
                val filtered = handouts.filter { h ->
                    val matchesFav = !favoriteOnly || h.id in favIds
                    val matchesSearch = searchQuery.isBlank() || h.title.contains(searchQuery, true) || h.courseCode.contains(searchQuery, true)
                    matchesFav && matchesSearch
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.FolderCopy,
                                title = "No Handouts Available",
                                message = "Lecture notes, slides, and PDF study materials will appear here."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { handout ->
                            val isFav = handout.id in favIds
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge("${handout.courseCode} • ${handout.fileType}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    IconButton(onClick = { onToggleFavoriteHandout(handout, isFav) }) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = "Toggle favorite",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Text(handout.title, style = MaterialTheme.typography.titleMedium)
                                if (handout.description.isNotBlank()) {
                                    Text(handout.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Uploaded by ${handout.uploaderName} • ${handout.semester}", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                                    if (isStaff) {
                                        OutlinedButton(onClick = { onDeleteHandout(handout.id) }) { Text("Delete") }
                                    }
                                    Button(onClick = {
                                        try {
                                            val uri = Uri.parse(handout.fileUrl)
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, if (handout.fileType == "PDF") "application/pdf" else "*/*")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, handout.title)
                                                putExtra(Intent.EXTRA_TEXT, "${handout.title} (${handout.courseCode})\n${handout.fileUrl}\n${handout.inlineContent}")
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Open or Save Handout"))
                                        }
                                    }) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open / Download")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Submit Assignment Dialog
    submitTargetAssignment?.let { target ->
        var textAns by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { submitTargetAssignment = null },
            title = { Text("Submit: ${target.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textAns,
                        onValueChange = { textAns = it },
                        label = { Text("Submission Notes / Answer") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(attachedFileName.ifBlank { "Attach Document / PDF" })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textAns.isNotBlank()) {
                            onSubmitAssignment(target, profile.fullName, textAns, attachedFileUri, attachedFileName)
                            submitTargetAssignment = null
                        }
                    }
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { submitTargetAssignment = null }) { Text("Cancel") } }
        )
    }

    // Create Assessment Dialog (Staff)
    if (showCreateAssessmentDialog) {
        var title by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("QUIZ") }
        var duration by remember { mutableStateOf("20") }
        var deadline by remember { mutableStateOf("2026-12-15") }
        var prompt by remember { mutableStateOf("") }
        var optA by remember { mutableStateOf("") }
        var optB by remember { mutableStateOf("") }
        var correctIdx by remember { mutableStateOf("0") }
        var selectedCourse by remember { mutableStateOf(courses.firstOrNull()) }
        var releaseNow by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showCreateAssessmentDialog = false },
            title = { Text("Create Assessment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Course: ${selectedCourse?.courseCode ?: "General"}")
                    OutlinedTextField(title, { title = it }, label = { Text("Assessment Title") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("QUIZ", "TEST", "CA").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(duration, { duration = it }, label = { Text("Mins") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(deadline, { deadline = it }, label = { Text("Deadline") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(prompt, { prompt = it }, label = { Text("Question 1 Prompt") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(optA, { optA = it }, label = { Text("Option A (0)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(optB, { optB = it }, label = { Text("Option B (1)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(correctIdx, { correctIdx = it }, label = { Text("Correct Option Index (0 or 1)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = releaseNow, onCheckedChange = { releaseNow = it })
                        Text("Auto-release answers after submission", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && prompt.isNotBlank() && selectedCourse != null) {
                        val qId = "q_${UUID.randomUUID().toString().take(8)}"
                        val q = AssessmentQuestion(qId, prompt, "MCQ", listOf(optA.ifBlank { "Option A" }, optB.ifBlank { "Option B" }), 10)
                        onCreateAssessment(
                            Assessment(
                                courseId = selectedCourse!!.id,
                                courseCode = selectedCourse!!.courseCode,
                                institutionId = profile.institutionId,
                                assessmentTitle = title,
                                assessmentType = type,
                                questions = listOf(q),
                                durationMinutes = duration.toIntOrNull() ?: 20,
                                totalMarks = 10,
                                passMarks = 5,
                                deadline = deadline,
                                published = true,
                                answersReleased = releaseNow
                            ),
                            mapOf(qId to correctIdx.trim())
                        )
                        showCreateAssessmentDialog = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showCreateAssessmentDialog = false }) { Text("Cancel") } }
        )
    }

    // Create Assignment Dialog (Staff)
    if (showCreateAssignmentDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var deadline by remember { mutableStateOf("2026-12-10") }
        var maxScore by remember { mutableStateOf("20") }
        val course = courses.firstOrNull()
        AlertDialog(
            onDismissRequest = { showCreateAssignmentDialog = false },
            title = { Text("Create Assignment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text("Instructions & Description") }, minLines = 3)
                    OutlinedTextField(deadline, { deadline = it }, label = { Text("Deadline (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(maxScore, { maxScore = it }, label = { Text("Maximum Score") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && desc.isNotBlank() && course != null) {
                        onCreateAssignment(
                            Assignment(
                                courseId = course.id,
                                courseCode = course.courseCode,
                                institutionId = profile.institutionId,
                                title = title,
                                description = desc,
                                deadline = deadline,
                                maximumScore = maxScore.toIntOrNull() ?: 20,
                                lecturerName = profile.fullName
                            )
                        )
                        showCreateAssignmentDialog = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showCreateAssignmentDialog = false }) { Text("Cancel") } }
        )
    }

    // Upload Handout Dialog (Staff)
    if (showUploadHandoutDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var urlInput by remember { mutableStateOf("") }
        val course = courses.firstOrNull()
        AlertDialog(
            onDismissRequest = { showUploadHandoutDialog = false },
            title = { Text("Upload Study Handout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Handout Title") }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text("Summary / Key Notes") }, minLines = 2)
                    OutlinedTextField(urlInput, { urlInput = it }, label = { Text("Document URL or Pick File Below") }, singleLine = true)
                    OutlinedButton(onClick = { filePickerLauncher.launch(arrayOf("application/pdf", "*/*")) }) {
                        Text(attachedFileName.ifBlank { "Pick PDF / File from Device" })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val finalUrl = attachedFileUri.ifBlank { urlInput }
                    if (title.isNotBlank() && finalUrl.isNotBlank() && course != null) {
                        onCreateHandout(
                            Handout(
                                courseId = course.id,
                                courseCode = course.courseCode,
                                institutionId = profile.institutionId,
                                semester = course.semester,
                                title = title,
                                description = desc,
                                fileUrl = finalUrl,
                                inlineContent = desc,
                                fileType = "PDF",
                                fileSize = 1024L,
                                uploaderName = profile.fullName
                            )
                        )
                        showUploadHandoutDialog = false
                    }
                }) { Text("Upload") }
            },
            dismissButton = { TextButton(onClick = { showUploadHandoutDialog = false }) { Text("Cancel") } }
        )
    }
}
