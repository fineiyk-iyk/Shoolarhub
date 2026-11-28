package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess

@Composable
fun CoursesAndDirectoryScreen(
    profile: UserProfile,
    courses: List<Course>,
    registrations: List<CourseRegistration>,
    faculties: List<Faculty>,
    departments: List<Department>,
    lecturers: List<Lecturer>,
    lectures: List<Lecture>,
    onRegisterCourse: (Course) -> Unit,
    onDropCourse: (registrationId: String, courseCode: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var semesterFilter by remember { mutableStateOf("ALL") }

    val registeredCourseIds = remember(registrations) {
        registrations.filter { it.status == "REGISTERED" }.map { it.courseId }.toSet()
    }
    val totalRegisteredUnits = remember(registrations) {
        registrations.filter { it.status == "REGISTERED" }.sumOf { it.creditUnit }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("My Courses") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Course Catalog") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Campus & Staff") })
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SearchInputField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = when (selectedTab) {
                    0 -> "Search registered courses..."
                    1 -> "Search course code or title..."
                    else -> "Search lecturers, offices, faculties, halls..."
                }
            )
            if (selectedTab != 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All", "First Semester" to "1st Sem", "Second Semester" to "2nd Sem").forEach { (key, label) ->
                        FilterChip(
                            selected = semesterFilter == key,
                            onClick = { semesterFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                val activeRegs = registrations.filter {
                    it.status == "REGISTERED" &&
                        (semesterFilter == "ALL" || it.semester == semesterFilter) &&
                        (searchQuery.isBlank() || it.courseCode.contains(searchQuery, true) || it.courseTitle.contains(searchQuery, true))
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ScholarCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Semester Registration Summary", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${profile.academicSession} • ${profile.semester}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "$totalRegisteredUnits Units",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("${activeRegs.size} courses", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (activeRegs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.MenuBook,
                                title = "No Registered Courses",
                                message = "Switch to the Course Catalog tab to enroll in courses for this semester.",
                                actionLabel = "Browse Catalog",
                                onAction = { selectedTab = 1 }
                            )
                        }
                    } else {
                        items(activeRegs, key = { it.id }) { reg ->
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(reg.courseCode, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    StatusBadge("CONFIRMED", EmeraldContainer, EmeraldSuccess)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(reg.courseTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${reg.creditUnit} Credit Units • ${reg.semester} • ${reg.academicSession}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(onClick = { onDropCourse(reg.id, reg.courseCode) }) {
                                        Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Drop Course")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val filteredCourses = courses.filter {
                    (semesterFilter == "ALL" || it.semester == semesterFilter) &&
                        (searchQuery.isBlank() || it.courseCode.contains(searchQuery, true) || it.courseTitle.contains(searchQuery, true))
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredCourses.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.School,
                                title = "No Courses Available",
                                message = "Courses created by your institution administrator will appear here."
                            )
                        }
                    } else {
                        items(filteredCourses, key = { it.id }) { course ->
                            val isRegistered = course.id in registeredCourseIds
                            val deptName = departments.firstOrNull { it.id == course.departmentId }?.departmentName.orEmpty()
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(course.courseCode, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text("${course.creditUnit} Units • ${course.level}", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(course.courseTitle, style = MaterialTheme.typography.titleMedium)
                                if (course.courseDescription.isNotBlank()) {
                                    Text(
                                        course.courseDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (deptName.isNotBlank()) {
                                    Text(
                                        "Department: $deptName • ${course.semester}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (isRegistered) {
                                        FilledTonalButton(onClick = { selectedTab = 0 }) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Registered")
                                        }
                                    } else {
                                        Button(onClick = { onRegisterCourse(course) }) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Register Course")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val filteredLecturers = lecturers.filter {
                    searchQuery.isBlank() || it.fullName.contains(searchQuery, true) ||
                        it.officeLocation.contains(searchQuery, true) || it.email.contains(searchQuery, true)
                }
                val filteredFaculties = faculties.filter {
                    searchQuery.isBlank() || it.facultyName.contains(searchQuery, true) || it.buildingName.contains(searchQuery, true)
                }
                val filteredDepts = departments.filter {
                    searchQuery.isBlank() || it.departmentName.contains(searchQuery, true) || it.officeLocation.contains(searchQuery, true)
                }
                val uniqueVenues = remember(lectures, searchQuery) {
                    lectures.map { "${it.building} — ${it.hall} ${it.roomNumber}".trim() }
                        .distinct()
                        .filter { it.isNotBlank() && (searchQuery.isBlank() || it.contains(searchQuery, true)) }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { SectionHeader("Lecturers Directory", "${filteredLecturers.size} staff members") }
                    if (filteredLecturers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.PersonSearch,
                                title = "No Lecturers Listed",
                                message = "Authorized lecturer profiles and office hours will appear here."
                            )
                        }
                    } else {
                        items(filteredLecturers, key = { it.id }) { lec ->
                            val dept = departments.firstOrNull { it.id == lec.departmentId }?.departmentName.orEmpty()
                            ScholarCard {
                                Text(lec.fullName, style = MaterialTheme.typography.titleMedium)
                                if (dept.isNotBlank()) {
                                    Text(dept, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Email: ${lec.email}", style = MaterialTheme.typography.bodySmall)
                                if (lec.phoneNumber.isNotBlank()) Text("Phone: ${lec.phoneNumber}", style = MaterialTheme.typography.bodySmall)
                                if (lec.officeLocation.isNotBlank()) Text("Office: ${lec.officeLocation}", style = MaterialTheme.typography.bodySmall)
                                if (lec.officeHours.isNotBlank()) Text("Office Hours: ${lec.officeHours}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item { SectionHeader("Faculties & Buildings", "${filteredFaculties.size} faculties") }
                    items(filteredFaculties, key = { it.id }) { fac ->
                        ScholarCard {
                            Text(fac.facultyName, style = MaterialTheme.typography.titleMedium)
                            if (fac.buildingName.isNotBlank()) Text("Building: ${fac.buildingName}", style = MaterialTheme.typography.bodySmall)
                            if (fac.deanName.isNotBlank()) Text("Dean: ${fac.deanName}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    item { SectionHeader("Departments & Offices", "${filteredDepts.size} departments") }
                    items(filteredDepts, key = { it.id }) { dept ->
                        ScholarCard {
                            Text(dept.departmentName, style = MaterialTheme.typography.titleMedium)
                            if (dept.hodName.isNotBlank()) Text("HOD: ${dept.hodName}", style = MaterialTheme.typography.bodySmall)
                            if (dept.officeLocation.isNotBlank()) Text("Office: ${dept.officeLocation}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (uniqueVenues.isNotEmpty()) {
                        item { SectionHeader("Lecture Buildings & Halls", "${uniqueVenues.size} active venues") }
                        items(uniqueVenues) { venue ->
                            ScholarCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(venue, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
