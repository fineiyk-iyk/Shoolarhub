package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.*
import com.example.domain.GpaCalculator
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ResultsAndFinanceScreen(
    profile: UserProfile,
    systemSettings: SystemSettings?,
    courses: List<Course>,
    results: List<ResultRecord>,
    payments: List<PaymentRecord>,
    onSavePersonalEstimate: (ResultRecord) -> Unit,
    onDeletePersonalEstimate: (String) -> Unit,
    onSubmitPaymentRef: (paymentId: String, reference: String, dateStr: String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var recordFilter by remember { mutableStateOf("ALL") } // ALL, OFFICIAL, PERSONAL_ESTIMATE
    var showAddEstimateDialog by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val scale = systemSettings?.gradingScale ?: SystemSettings.defaultGradingScale5()
    val maxScale = systemSettings?.maxGpaScale ?: 5.0

    val officialResults = remember(results) { results.filter { it.recordSource == "OFFICIAL" } }
    val officialSummary = remember(officialResults) { GpaCalculator.calculateGpa(officialResults) }
    val combinedSummary = remember(results) { GpaCalculator.calculateGpa(results) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Results & GPA") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("GPA Planner") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Fees & Dues") })
        }

        when (selectedTab) {
            0 -> {
                val filteredResults = results.filter { recordFilter == "ALL" || it.recordSource == recordFilter }
                val bySemester = remember(results) {
                    results.groupBy { "${it.academicSession} • ${it.semester}" }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ScholarCard(
                                modifier = Modifier.weight(1f),
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text("Official CGPA", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${String.format(Locale.US, "%.2f", officialSummary.gpa)} / ${maxScale.toInt()}.0",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("${officialSummary.totalCredits} Official Credits", style = MaterialTheme.typography.bodySmall)
                            }
                            ScholarCard(
                                modifier = Modifier.weight(1f),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            ) {
                                Text("Combined Est. GPA", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "${String.format(Locale.US, "%.2f", combinedSummary.gpa)} / ${maxScale.toInt()}.0",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("${combinedSummary.totalCredits} Total Credits", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (bySemester.isNotEmpty()) {
                        item {
                            val primary = MaterialTheme.colorScheme.primary
                            ScholarCard {
                                Text("Semester GPA Comparison", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(10.dp))
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(95.dp)
                                ) {
                                    val entries = bySemester.entries.toList().take(5)
                                    val barW = (size.width / (entries.size * 2f)).coerceAtMost(50f)
                                    val spacing = size.width / entries.size
                                    entries.forEachIndexed { idx, (_, recs) ->
                                        val gpa = GpaCalculator.calculateGpa(recs).gpa
                                        val ratio = (gpa / maxScale).toFloat().coerceIn(0.05f, 1f)
                                        val h = size.height * ratio
                                        val x = idx * spacing + (spacing - barW) / 2f
                                        drawRoundRect(
                                            color = primary,
                                            topLeft = Offset(x, size.height - h),
                                            size = Size(barW, h),
                                            cornerRadius = CornerRadius(10f, 10f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                bySemester.forEach { (semLabel, recs) ->
                                    val sGpa = GpaCalculator.calculateGpa(recs)
                                    Text(
                                        "$semLabel: GPA ${String.format(Locale.US, "%.2f", sGpa.gpa)} (${sGpa.totalCredits} units)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showAddEstimateDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Score Est.")
                            }
                            Button(
                                onClick = {
                                    GpaCalculator.exportTranscriptPdf(context, profile, results, officialOnly = false).fold(
                                        onSuccess = { file ->
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(share, "Export Academic Record PDF"))
                                            exportMessage = "PDF generated: ${file.name}"
                                        },
                                        onFailure = { exportMessage = it.localizedMessage ?: "PDF export failed" }
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export PDF")
                            }
                        }
                        if (exportMessage != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(exportMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL" to "All", "OFFICIAL" to "Official", "PERSONAL_ESTIMATE" to "Estimates").forEach { (key, label) ->
                                FilterChip(selected = recordFilter == key, onClick = { recordFilter = key }, label = { Text(label) })
                            }
                        }
                    }

                    if (filteredResults.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.WorkspacePremium,
                                title = "No Examination Records",
                                message = "Official institutional results or your personal score estimates will appear here."
                            )
                        }
                    } else {
                        items(filteredResults, key = { it.id }) { res ->
                            val isOfficial = res.recordSource == "OFFICIAL"
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(
                                        res.courseCode,
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    StatusBadge(
                                        if (isOfficial) "OFFICIAL PUBLISHED" else "PERSONAL ESTIMATE",
                                        if (isOfficial) EmeraldContainer else AmberContainer,
                                        if (isOfficial) EmeraldSuccess else AmberWarning
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(res.courseTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "CA: ${res.continuousAssessmentScore} • Exam: ${res.examinationScore} • Total: ${res.totalScore} • Grade: ${res.grade} (${res.gradePoint} GP, ${res.creditUnit} Units)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text("${res.academicSession} • ${res.semester}", style = MaterialTheme.typography.labelSmall)
                                if (!isOfficial) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { onDeletePersonalEstimate(res.id) }) {
                                            Text("Remove Estimate", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                var plannedCourses by remember { mutableStateOf(listOf(Triple("Course 1", 3, scale.first().gradePoint))) }
                var newCourseName by remember { mutableStateOf("") }
                var newUnit by remember { mutableStateOf("3") }
                var newSelectedGrade by remember { mutableStateOf(scale.first()) }

                val projected = remember(combinedSummary, plannedCourses) {
                    GpaCalculator.projectPlannerGpa(
                        existingCredits = combinedSummary.totalCredits,
                        existingCgpa = combinedSummary.gpa,
                        hypotheticalCourses = plannedCourses.map { it.second to it.third }
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScholarCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)) {
                            Text("Projected Cumulative GPA", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${String.format(Locale.US, "%.2f", projected.gpa)} / ${maxScale.toInt()}.0",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Current: ${String.format(Locale.US, "%.2f", combinedSummary.gpa)} (${combinedSummary.totalCredits} units) → Projected: ${projected.totalCredits} units",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Add Hypothetical Course", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(newCourseName, { newCourseName = it }, label = { Text("Course Code") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(newUnit, { newUnit = it }, label = { Text("Units") }, modifier = Modifier.width(84.dp), singleLine = true)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Target Grade", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                scale.forEach { entry ->
                                    FilterChip(
                                        selected = newSelectedGrade.grade == entry.grade,
                                        onClick = { newSelectedGrade = entry },
                                        label = { Text("${entry.grade} (${entry.gradePoint})") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    val unit = newUnit.toIntOrNull() ?: 3
                                    plannedCourses = plannedCourses + Triple(
                                        newCourseName.ifBlank { "Course ${plannedCourses.size + 1}" },
                                        unit,
                                        newSelectedGrade.gradePoint
                                    )
                                    newCourseName = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Add to Projection")
                            }
                        }
                    }

                    items(plannedCourses.withIndex().toList()) { (idx, item) ->
                        ScholarCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(item.first, style = MaterialTheme.typography.titleSmall)
                                    Text("${item.second} Credit Units • Target GP: ${item.third}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = {
                                    plannedCourses = plannedCourses.filterIndexed { i, _ -> i != idx }
                                }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val totalDue = remember(payments) { payments.filter { it.paymentStatus != "VERIFIED" }.sumOf { it.amount } }
                val totalPaid = remember(payments) { payments.filter { it.paymentStatus == "VERIFIED" }.sumOf { it.amount } }
                val currency = payments.firstOrNull()?.currency ?: "NGN"

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Outstanding Balance", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "$currency ${String.format(Locale.US, "%.0f", totalDue)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (totalDue > 0) AmberWarning else EmeraldSuccess
                                )
                            }
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Verified Paid", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    "$currency ${String.format(Locale.US, "%.0f", totalPaid)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess
                                )
                            }
                        }
                    }

                    if (payments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                title = "No Fee Obligations",
                                message = "Tuition fees, faculty dues, and departmental charges assigned to you will appear here."
                            )
                        }
                    } else {
                        items(payments, key = { it.id }) { pay ->
                            val (bg, fg) = when (pay.paymentStatus) {
                                "VERIFIED" -> EmeraldContainer to EmeraldSuccess
                                "REJECTED" -> CrimsonContainer to CrimsonError
                                else -> AmberContainer to AmberWarning
                            }
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(pay.paymentType, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    StatusBadge(pay.paymentStatus.replace("_", " "), bg, fg)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(pay.paymentDescription, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${pay.currency} ${String.format(Locale.US, "%.2f", pay.amount)} • ${pay.academicSession} (${pay.semester})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (pay.deadline.isNotBlank()) {
                                    Text("Deadline: ${pay.deadline}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (pay.paymentReference.isNotBlank()) {
                                    Text("Ref: ${pay.paymentReference} (${pay.paymentDate})", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (pay.paymentStatus == "PENDING" || pay.paymentStatus == "REJECTED") {
                                        Button(onClick = { paymentTarget = pay }) {
                                            Text("Submit Payment Reference")
                                        }
                                    } else if (pay.paymentStatus == "VERIFIED") {
                                        OutlinedButton(onClick = {
                                            val receipt = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Payment Receipt - ${pay.paymentDescription}")
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "SCHOLARHUB VERIFIED RECEIPT\nStudent: ${pay.studentName}\nType: ${pay.paymentType}\nAmount: ${pay.currency} ${pay.amount}\nRef: ${pay.paymentReference}\nDate: ${pay.paymentDate}\nStatus: VERIFIED"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(receipt, "Share Payment Receipt"))
                                        }) {
                                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("View / Share Receipt")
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

    // Add Personal Score Estimate Dialog
    if (showAddEstimateDialog) {
        var courseCode by remember { mutableStateOf(courses.firstOrNull()?.courseCode.orEmpty()) }
        var courseTitle by remember { mutableStateOf(courses.firstOrNull()?.courseTitle.orEmpty()) }
        var unitsStr by remember { mutableStateOf("3") }
        var caStr by remember { mutableStateOf("24") }
        var examStr by remember { mutableStateOf("54") }

        AlertDialog(
            onDismissRequest = { showAddEstimateDialog = false },
            title = { Text("Add Personal Score Estimate") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(courseCode, { courseCode = it }, label = { Text("Course Code") }, singleLine = true)
                    OutlinedTextField(courseTitle, { courseTitle = it }, label = { Text("Course Title") }, singleLine = true)
                    OutlinedTextField(unitsStr, { unitsStr = it }, label = { Text("Credit Units") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(caStr, { caStr = it }, label = { Text("CA Score") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(examStr, { examStr = it }, label = { Text("Exam Score") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val ca = caStr.toDoubleOrNull() ?: 0.0
                    val ex = examStr.toDoubleOrNull() ?: 0.0
                    val total = (ca + ex).coerceIn(0.0, 100.0)
                    val matchedScale = GpaCalculator.gradeFromScore(total, scale)
                    if (courseCode.isNotBlank() && courseTitle.isNotBlank()) {
                        onSavePersonalEstimate(
                            ResultRecord(
                                institutionId = profile.institutionId,
                                courseId = courses.firstOrNull { it.courseCode.equals(courseCode, true) }?.id ?: "custom",
                                courseCode = courseCode,
                                courseTitle = courseTitle,
                                continuousAssessmentScore = ca,
                                examinationScore = ex,
                                totalScore = total,
                                grade = matchedScale.grade,
                                gradePoint = matchedScale.gradePoint,
                                creditUnit = unitsStr.toIntOrNull() ?: 3,
                                academicSession = profile.academicSession,
                                semester = profile.semester,
                                recordSource = "PERSONAL_ESTIMATE",
                                publicationStatus = "DRAFT"
                            )
                        )
                        showAddEstimateDialog = false
                    }
                }) { Text("Save Estimate") }
            },
            dismissButton = { TextButton(onClick = { showAddEstimateDialog = false }) { Text("Cancel") } }
        )
    }

    // Submit Payment Reference Dialog
    paymentTarget?.let { target ->
        var refCode by remember { mutableStateOf("") }
        val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Verify Fee Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter your bank transfer or gateway transaction reference for ${target.paymentDescription} (${target.currency} ${target.amount}). Status remains pending until an administrator verifies it.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = refCode,
                        onValueChange = { refCode = it },
                        label = { Text("Payment Reference (min 4 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (refCode.trim().length >= 4) {
                        onSubmitPaymentRef(target.id, refCode, todayStr)
                        paymentTarget = null
                    }
                }) { Text("Submit for Verification") }
            },
            dismissButton = { TextButton(onClick = { paymentTarget = null }) { Text("Cancel") } }
        )
    }
}
