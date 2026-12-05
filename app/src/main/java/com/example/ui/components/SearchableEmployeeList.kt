package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Department
import com.example.data.Employee
import com.example.data.EmploymentStatus
import com.example.data.HrmsFormatters
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.UiState

/**
 * Reusable searchable list of employees fetched from Firestore, displaying each
 * employee's name, designation ([Employee.roleTitle]), department, and status.
 */
@Composable
fun SearchableEmployeeList(
    employeesState: UiState<List<Employee>>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedDepartment: Department?,
    onDepartmentChange: (Department?) -> Unit,
    onEmployeeClick: (Employee) -> Unit,
    onAddEmployeeClick: (() -> Unit)? = null,
    showDepartmentFilters: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(start = 20.dp, end = 20.dp, bottom = 92.dp),
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Search bar & optional department filter chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.employees_search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search_employees)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("clear_employee_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_search_input")
            )

            if (showDepartmentFilters) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedDepartment == null,
                            onClick = { onDepartmentChange(null) },
                            label = { Text(stringResource(R.string.employees_all_departments)) },
                            modifier = Modifier.testTag("department_filter_all")
                        )
                    }
                    items(Department.entries) { dept ->
                        FilterChip(
                            selected = selectedDepartment == dept,
                            onClick = {
                                onDepartmentChange(if (selectedDepartment == dept) null else dept)
                            },
                            label = { Text(dept.label) },
                            modifier = Modifier.testTag("department_filter_${dept.name.lowercase()}")
                        )
                    }
                }
            }
        }

        when (employeesState) {
            is UiState.Loading -> LoadingPanel()
            is UiState.Error -> {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    InlineErrorBanner(message = employeesState.message)
                }
            }
            is UiState.Success -> {
                val allEmployees = employeesState.data
                val filteredEmployees = remember(allEmployees, searchQuery, selectedDepartment) {
                    val normalizedQuery = searchQuery.trim().lowercase()
                    allEmployees.filter { emp ->
                        val matchesDept = selectedDepartment == null || emp.departmentEnum() == selectedDepartment
                        val matchesQuery = normalizedQuery.isEmpty() ||
                            emp.fullName.lowercase().contains(normalizedQuery) ||
                            emp.roleTitle.lowercase().contains(normalizedQuery) ||
                            emp.departmentEnum().label.lowercase().contains(normalizedQuery) ||
                            emp.employeeCode.lowercase().contains(normalizedQuery) ||
                            emp.email.lowercase().contains(normalizedQuery)
                        matchesDept && matchesQuery
                    }
                }

                if (allEmployees.isEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Groups,
                            title = stringResource(R.string.employees_empty_title),
                            description = stringResource(R.string.employees_empty_description),
                            actionLabel = onAddEmployeeClick?.let { stringResource(R.string.action_add_employee) },
                            onActionClick = onAddEmployeeClick,
                            actionTestTag = "empty_add_employee_button"
                        )
                    }
                } else if (filteredEmployees.isEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Search,
                            title = stringResource(R.string.employees_no_matches_title),
                            description = stringResource(R.string.employees_no_matches_description),
                            actionLabel = stringResource(R.string.employees_reset_filters),
                            onActionClick = {
                                onSearchQueryChange("")
                                onDepartmentChange(null)
                            },
                            actionTestTag = "reset_employee_filters_button"
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val countLabel = if (filteredEmployees.size == allEmployees.size) {
                            "${allEmployees.size} employee${if (allEmployees.size == 1) "" else "s"}"
                        } else {
                            "Showing ${filteredEmployees.size} of ${allEmployees.size} employees"
                        }
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("employee_results_count")
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("employee_list"),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredEmployees, key = { it.id }) { employee ->
                            EmployeeListItem(
                                employee = employee,
                                onClick = { onEmployeeClick(employee) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmployeeListItem(
    employee: Employee,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusTone = when (employee.statusEnum()) {
        EmploymentStatus.ACTIVE -> BadgeTone.POSITIVE
        EmploymentStatus.ON_LEAVE -> BadgeTone.WARNING
        EmploymentStatus.ONBOARDING -> BadgeTone.INFO
        EmploymentStatus.OFFBOARDED -> BadgeTone.NEUTRAL
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("employee_card_${employee.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InitialsAvatar(
                name = employee.fullName,
                department = employee.departmentEnum(),
                size = 48.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = employee.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusBadge(label = employee.statusEnum().label, tone = statusTone)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = employee.roleTitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${employee.departmentEnum().label} • ${employee.employeeCode}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${HrmsFormatters.formatCurrencyCents(employee.monthlySalaryCents)}/mo",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
