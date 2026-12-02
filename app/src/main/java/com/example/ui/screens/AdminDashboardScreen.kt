package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ExportRecordEntity
import com.example.data.local.LocalProjectEntity
import com.example.data.security.ActiveActor
import com.example.data.security.AdminPermission
import com.example.data.security.StudioRole
import com.example.ui.components.StudioAccessDeniedCard
import com.example.ui.components.StudioRoleBadge
import com.example.ui.navigation.StudioDestination
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    TOOLS("Allowed Tools"),
    PROJECTS("Projects"),
    REPORTS("Reports"),
    LOGS("Activity Logs"),
    PROFILE("Profile"),
    SETTINGS("Account Settings")
}

@Composable
fun AdminDashboardScreen(
    actor: ActiveActor,
    projects: List<LocalProjectEntity>,
    exports: List<ExportRecordEntity>,
    logs: List<ActivityLogEntity>,
    reportMarkdown: String,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenProject: (LocalProjectEntity) -> Unit,
    onExportReportUri: (android.net.Uri, String) -> Unit,
    onUpdateProfile: (displayName: String, username: String) -> Unit,
    onChangePassword: (current: String, next: String) -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    if (actor.role != StudioRole.ADMIN && actor.role != StudioRole.OWNER) {
        StudioAccessDeniedCard(
            title = "Admin Sign-In Required",
            reason = "Please sign in with an Admin account created by the Owner to open the Admin Console.",
            onGoBack = onBack
        )
        return
    }

    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    val activeProjects = remember(projects) { projects.filter { !it.isDeleted } }
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    val reportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
        onResult = { uri -> if (uri != null) onExportReportUri(uri, reportMarkdown) }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenMenu != null) {
                        IconButton(onClick = onOpenMenu, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Admin Console", style = MaterialTheme.typography.titleLarge)
                            StudioRoleBadge(actor.role)
                        }
                        Text(
                            "${actor.displayName} (@${actor.username}) • ${actor.permissions.size} permissions granted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onLogout) {
                        Text("Sign Out")
                    }
                }
                ScrollableTabRow(selectedTabIndex = selectedTab.ordinal, edgePadding = 12.dp) {
                    AdminTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                AdminTab.OVERVIEW -> {
                    item {
                        AdminCard("Workspace Summary") {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Active Projects", style = MaterialTheme.typography.labelSmall)
                                    Text("${activeProjects.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Logged Exports", style = MaterialTheme.typography.labelSmall)
                                    Text("${exports.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Granted Perms", style = MaterialTheme.typography.labelSmall)
                                    Text("${actor.permissions.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Text(
                                "Admin permissions are managed exclusively by the Owner. Owner controls & other Admin accounts are protected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                AdminTab.TOOLS -> {
                    val toolDestinations = listOf(
                        StudioDestination.PHOTO_EDITOR,
                        StudioDestination.BANNER_MAKER,
                        StudioDestination.TEXT_STUDIO,
                        StudioDestination.BACKGROUND_STUDIO,
                        StudioDestination.COLOR_STUDIO,
                        StudioDestination.IMAGE_TOOLS
                    )
                    items(toolDestinations, key = { it.route }) { dest ->
                        val allowed = dest.isVisibleFor(actor, allowGuestEditors = true)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = allowed) { onNavigate(dest.route) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (allowed) dest.selectedIcon else Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = if (allowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dest.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (allowed) dest.subtitle else "Locked by Owner permission settings",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (allowed) {
                                    Text("Open", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                AdminTab.PROJECTS -> {
                    if (!actor.hasPermission(AdminPermission.ACCESS_PROJECT_MANAGEMENT)) {
                        item { LockedPermissionNotice(AdminPermission.ACCESS_PROJECT_MANAGEMENT) }
                    } else if (activeProjects.isEmpty()) {
                        item {
                            AdminCard("Projects") {
                                Text("No active local projects yet.")
                            }
                        }
                    } else {
                        items(activeProjects, key = { it.id }) { proj ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${proj.editorType} • Folder: ${proj.folder}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { onOpenProject(proj) }) { Text("Open") }
                                }
                            }
                        }
                    }
                }

                AdminTab.REPORTS -> {
                    if (!actor.hasPermission(AdminPermission.ACCESS_REPORTS)) {
                        item { LockedPermissionNotice(AdminPermission.ACCESS_REPORTS) }
                    } else {
                        item {
                            AdminCard("Workspace Report") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { reportLauncher.launch("zchilucxs_admin_report.md") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Export .MD")
                                    }
                                    OutlinedButton(onClick = {
                                        clipboard.setText(AnnotatedString(reportMarkdown))
                                        onShowMessage("Report copied to clipboard")
                                    }) {
                                        Text("Copy")
                                    }
                                }
                                Text(reportMarkdown, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                AdminTab.LOGS -> {
                    if (!actor.hasPermission(AdminPermission.ACCESS_ACTIVITY_LOGS)) {
                        item { LockedPermissionNotice(AdminPermission.ACCESS_ACTIVITY_LOGS) }
                    } else {
                        val ownAndGeneralLogs = logs.take(40)
                        if (ownAndGeneralLogs.isEmpty()) {
                            item {
                                AdminCard("Activity Logs") { Text("No activity logs yet.") }
                            }
                        } else {
                            items(ownAndGeneralLogs, key = { it.id }) { log ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${log.action} • ${log.target}", style = MaterialTheme.typography.titleSmall)
                                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "${log.actorUsername} • ${dateFmt.format(Date(log.timestampMillis))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.PROFILE -> {
                    item {
                        var displayName by remember(actor.displayName) { mutableStateOf(actor.displayName) }
                        var username by remember(actor.username) { mutableStateOf(actor.username) }
                        AdminCard("Admin Profile") {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Username / Email") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onUpdateProfile(displayName, username) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Profile")
                            }
                        }
                    }
                }

                AdminTab.SETTINGS -> {
                    item {
                        var currentPass by remember { mutableStateOf("") }
                        var newPass by remember { mutableStateOf("") }
                        AdminCard("Change Admin Password") {
                            OutlinedTextField(
                                value = currentPass,
                                onValueChange = { currentPass = it },
                                label = { Text("Current Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = newPass,
                                onValueChange = { newPass = it },
                                label = { Text("New Password (min 6 chars)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onChangePassword(currentPass, newPass)
                                    currentPass = ""
                                    newPass = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Update Password")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun LockedPermissionNotice(permission: AdminPermission) {
    AdminCard("Permission Not Granted") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(10.dp))
            Text(
                "The Owner has not granted \"${permission.label}\" to your Admin account.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
