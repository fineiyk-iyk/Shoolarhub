package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.SupportTicket
import com.example.data.model.UserProfile
import com.example.data.repository.ThemeMode
import com.example.data.repository.UserPreferences
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ProfileAndSettingsScreen(
    profile: UserProfile,
    preferences: UserPreferences,
    notifications: List<AppNotification>,
    supportTickets: List<SupportTicket>,
    onMarkNotificationRead: (String) -> Unit,
    onUpdateProfile: (fullName: String, phone: String, matric: String, programme: String, level: String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit,
    onSubmitTicket: (SupportTicket) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var notifCategory by remember { mutableStateOf("ALL") }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Alerts (${notifications.count { !it.readStatus }})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Profile") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Settings") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Support") })
        }

        when (selectedTab) {
            0 -> {
                val filtered = notifications.filter { notifCategory == "ALL" || it.notificationType == notifCategory }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL", "EXAM", "LECTURE", "PAYMENT", "ANNOUNCEMENT").forEach { cat ->
                                FilterChip(
                                    selected = notifCategory == cat,
                                    onClick = { notifCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.NotificationsNone,
                                title = "Notification Centre Empty",
                                message = "Reminders, exam alerts, and official announcements will appear here."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { n ->
                            ScholarCard(onClick = { if (!n.readStatus) onMarkNotificationRead(n.id) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(n.notificationType, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    if (!n.readStatus) {
                                        StatusBadge("UNREAD", AmberContainer, AmberWarning)
                                    } else {
                                        Text("Read", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(n.title, style = MaterialTheme.typography.titleSmall)
                                Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            1 -> {
                var fullName by remember(profile) { mutableStateOf(profile.fullName) }
                var phone by remember(profile) { mutableStateOf(profile.phoneNumber) }
                var matric by remember(profile) { mutableStateOf(profile.matricNumber) }
                var programme by remember(profile) { mutableStateOf(profile.programme) }
                var level by remember(profile) { mutableStateOf(profile.level) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScholarCard {
                            Text("Academic Identity", style = MaterialTheme.typography.titleLarge)
                            Text("${profile.email} • Role: ${profile.role}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(fullName, { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(matric, { matric = it }, label = { Text("Matriculation / Staff ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(phone, { phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(programme, { programme = it }, label = { Text("Programme") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(level, { level = it }, label = { Text("Level") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { onUpdateProfile(fullName, phone, matric, programme, level) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Profile Changes", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Session & Security", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Your account is protected via Google Sign-In and Firebase Authentication. Password resets and 2FA are managed securely through your Google Account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sign_out_button"),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sign Out of ScholarHub")
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScholarCard {
                            Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = preferences.themeMode == mode,
                                        onClick = { onSetThemeMode(mode) },
                                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Reminder Categories", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            ReminderSwitchRow("Lecture Reminders", preferences.lectureReminders) { onToggleReminder("lecture", it) }
                            ReminderSwitchRow("Examination Reminders", preferences.examReminders) { onToggleReminder("exam", it) }
                            ReminderSwitchRow("Exam 7 Days Before", preferences.examReminder7d) { onToggleReminder("exam7d", it) }
                            ReminderSwitchRow("Exam 3 Days Before", preferences.examReminder3d) { onToggleReminder("exam3d", it) }
                            ReminderSwitchRow("Exam 1 Day Before", preferences.examReminder1d) { onToggleReminder("exam1d", it) }
                            ReminderSwitchRow("Exam 1 Hour Before", preferences.examReminder1h) { onToggleReminder("exam1h", it) }
                            ReminderSwitchRow("Assignment Deadlines", preferences.assignmentReminders) { onToggleReminder("assignment", it) }
                            ReminderSwitchRow("Reading Goal Reminders", preferences.readingReminders) { onToggleReminder("reading", it) }
                            ReminderSwitchRow("Fee & Payment Alerts", preferences.paymentReminders) { onToggleReminder("payment", it) }
                        }
                    }
                }
            }

            else -> {
                var subject by remember { mutableStateOf("") }
                var category by remember { mutableStateOf("ACADEMIC") }
                var message by remember { mutableStateOf("") }

                val faqs = listOf(
                    "How do I register for semester courses?" to "Open the Courses tab, browse the Course Catalog, and tap Register Course. Your credit units update immediately.",
                    "How are official results separated from personal estimates?" to "Official results carry an OFFICIAL PUBLISHED green badge and can only be issued by authorized administrators.",
                    "Why is my fee payment showing Awaiting Verification?" to "Every payment reference is verified by your institution finance administrator before a verified receipt is issued."
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { SectionHeader("Frequently Asked Questions") }
                    items(faqs) { (q, a) ->
                        ScholarCard {
                            Text(q, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(a, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Submit Support Ticket / Complaint", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ACADEMIC", "TECHNICAL", "FEES", "GENERAL").forEach { c ->
                                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                                }
                            }
                            OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(message, { message = it }, label = { Text("Describe issue or complaint") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                if (subject.isNotBlank() && message.length >= 5) {
                                    onSubmitTicket(
                                        SupportTicket(
                                            studentName = profile.fullName,
                                            institutionId = profile.institutionId,
                                            subject = subject,
                                            category = category,
                                            message = message
                                        )
                                    )
                                    subject = ""; message = ""
                                }
                            }) { Text("Submit Request") }
                        }
                    }

                    if (supportTickets.isNotEmpty()) {
                        item { SectionHeader("My Support Requests") }
                        items(supportTickets, key = { it.id }) { tk ->
                            ScholarCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tk.subject, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    StatusBadge(
                                        tk.status,
                                        if (tk.status == "RESOLVED") EmeraldContainer else AmberContainer,
                                        if (tk.status == "RESOLVED") EmeraldSuccess else AmberWarning
                                    )
                                }
                                Text(tk.message, style = MaterialTheme.typography.bodySmall)
                                if (tk.adminResponse.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Admin Reply: ${tk.adminResponse}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderSwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
