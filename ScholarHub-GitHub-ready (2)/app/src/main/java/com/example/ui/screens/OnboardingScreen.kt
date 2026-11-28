package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Institution
import com.example.data.model.UserProfile
import com.example.ui.components.ScholarCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    defaultName: String,
    defaultEmail: String,
    institutions: List<Institution>,
    bootstrapClaimed: Boolean?,
    isBusy: Boolean,
    existingProfile: UserProfile? = null,
    onClaimSuperAdmin: (fullName: String, instName: String, instCode: String) -> Unit,
    onSaveStudentProfile: (
        fullName: String,
        phone: String,
        matric: String,
        instId: String,
        facultyId: String,
        deptId: String,
        programme: String,
        level: String,
        session: String,
        semester: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val canClaimFirstAdmin = bootstrapClaimed == false ||
        (institutions.isEmpty() && defaultEmail.equals("iykjoseph220@gmail.com", ignoreCase = true))

    var setupMode by remember(canClaimFirstAdmin, institutions.size) {
        mutableStateOf(if (institutions.isEmpty() && canClaimFirstAdmin) 1 else 0)
    }

    // Student fields
    var fullName by remember(defaultName) { mutableStateOf(existingProfile?.fullName?.ifBlank { defaultName } ?: defaultName) }
    var phone by remember { mutableStateOf(existingProfile?.phoneNumber.orEmpty()) }
    var matric by remember { mutableStateOf(existingProfile?.matricNumber.orEmpty()) }
    var selectedInstId by remember(institutions) {
        mutableStateOf(existingProfile?.institutionId?.ifBlank { institutions.firstOrNull()?.id.orEmpty() } ?: institutions.firstOrNull()?.id.orEmpty())
    }
    var programme by remember { mutableStateOf(existingProfile?.programme.orEmpty()) }
    var level by remember { mutableStateOf(existingProfile?.level ?: "100 Level") }
    var session by remember { mutableStateOf(existingProfile?.academicSession ?: "2026/2027") }
    var semester by remember { mutableStateOf(existingProfile?.semester ?: "First Semester") }
    var instExpanded by remember { mutableStateOf(false) }
    var levelExpanded by remember { mutableStateOf(false) }

    // First-admin fields
    var adminInstName by remember { mutableStateOf("") }
    var adminInstCode by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Complete Academic Setup") },
                actions = {
                    TextButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                        Spacer(Modifier.width(4.dp))
                        Text("Sign Out")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 600.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (canClaimFirstAdmin) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = setupMode == 0,
                        onClick = { setupMode = 0; validationError = null },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = { Icon(Icons.Rounded.School, contentDescription = null) }
                    ) {
                        Text("Student Setup")
                    }
                    SegmentedButton(
                        selected = setupMode == 1,
                        onClick = { setupMode = 1; validationError = null },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) }
                    ) {
                        Text("First Admin Setup")
                    }
                }
            }

            if (validationError != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (setupMode == 1 && canClaimFirstAdmin) {
                ScholarCard {
                    Text("First Super Administrator Bootstrap", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Initialize the first institution, grading scale, and Super Admin privileges for $defaultEmail. This lock can only be claimed once.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Administrator Full Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = adminInstName,
                        onValueChange = { adminInstName = it },
                        label = { Text("Institution Name (e.g. Crestview University)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = adminInstCode,
                        onValueChange = { adminInstCode = it },
                        label = { Text("Institution Code (e.g. CVU)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (fullName.isBlank() || adminInstName.isBlank() || adminInstCode.length < 2) {
                                validationError = "Please enter your name, institution name, and a valid code."
                            } else {
                                validationError = null
                                onClaimSuperAdmin(fullName, adminInstName, adminInstCode)
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("claim_admin_button")
                    ) {
                        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Text("Initialize Super Admin & Institution", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                ScholarCard {
                    Text("Student Profile Enrollment", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Connect your academic identity ($defaultEmail) to your institution.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))

                    if (institutions.isEmpty()) {
                        Text(
                            "No institutions have been initialized yet. Ask your institution administrator to initialize the platform first.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = instExpanded,
                            onExpandedChange = { instExpanded = it }
                        ) {
                            val selectedName = institutions.firstOrNull { it.id == selectedInstId }?.institutionName
                                ?: "Select Institution"
                            OutlinedTextField(
                                value = selectedName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Institution") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = instExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = instExpanded,
                                onDismissRequest = { instExpanded = false }
                            ) {
                                institutions.forEach { inst ->
                                    DropdownMenuItem(
                                        text = { Text("${inst.institutionName} (${inst.institutionCode})") },
                                        onClick = {
                                            selectedInstId = inst.id
                                            session = inst.activeSession
                                            semester = inst.activeSemester
                                            instExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = matric,
                            onValueChange = { matric = it },
                            label = { Text("Matriculation Number") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = programme,
                            onValueChange = { programme = it },
                            label = { Text("Programme (e.g. B.Sc. Computer Science)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))

                        ExposedDropdownMenuBox(
                            expanded = levelExpanded,
                            onExpandedChange = { levelExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = level,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Current Level") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = levelExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = levelExpanded,
                                onDismissRequest = { levelExpanded = false }
                            ) {
                                listOf("100 Level", "200 Level", "300 Level", "400 Level", "500 Level", "Postgraduate").forEach { lvl ->
                                    DropdownMenuItem(
                                        text = { Text(lvl) },
                                        onClick = { level = lvl; levelExpanded = false }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (fullName.isBlank() || selectedInstId.isBlank()) {
                                    validationError = "Please enter your full name and select an institution."
                                } else {
                                    validationError = null
                                    onSaveStudentProfile(
                                        fullName, phone, matric, selectedInstId,
                                        "", "", programme, level, session, semester
                                    )
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_profile_onboarding_button")
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text("Save & Enter ScholarHub", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
