package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ExportRecordEntity
import com.example.data.local.LocalProjectEntity
import com.example.data.local.StudioAccountEntity
import com.example.data.local.StudioSessionEntity
import com.example.data.local.StudioSettings
import com.example.data.security.ActiveActor
import com.example.data.security.AdminPermission
import com.example.data.security.StudioRole
import com.example.engine.BitmapUtils
import com.example.engine.ExportFormat
import com.example.engine.StorageMetrics
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.StudioAccessDeniedCard
import com.example.ui.components.StudioRoleBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class OwnerTab(val label: String) {
    OVERVIEW("Overview"),
    STATISTICS("Statistics"),
    ADMINS("Admin Management"),
    PROJECTS("Project Management"),
    LOGS("Activity Logs"),
    REPORTS("Reports"),
    SECURITY("Security Center"),
    SYSTEM("System Settings"),
    PROFILE("Owner Profile")
}

@Composable
fun OwnerDashboardScreen(
    actor: ActiveActor,
    accounts: List<StudioAccountEntity>,
    projects: List<LocalProjectEntity>,
    exports: List<ExportRecordEntity>,
    logs: List<ActivityLogEntity>,
    sessions: List<StudioSessionEntity>,
    storageMetrics: StorageMetrics,
    settings: StudioSettings,
    reportMarkdown: String,
    onOpenMenu: (() -> Unit)?,
    onBack: () -> Unit,
    onCreateAdmin: (username: String, displayName: String, password: String, perms: Set<AdminPermission>) -> Unit,
    onUpdateAdmin: (id: String, displayName: String, perms: Set<AdminPermission>, isActive: Boolean, newPass: String?) -> Unit,
    onRevokeAdmin: (String) -> Unit,
    onOpenProject: (LocalProjectEntity) -> Unit,
    onSoftDeleteProject: (String) -> Unit,
    onRestoreProject: (String) -> Unit,
    onPermanentDeleteProject: (String) -> Unit,
    onEmptyTrash: () -> Unit,
    onTerminateSession: (String) -> Unit,
    onTerminateAllSessions: () -> Unit,
    onClearLogs: () -> Unit,
    onSaveReportLocal: (String) -> Unit,
    onExportReportUri: (android.net.Uri, String) -> Unit,
    onAllowGuestChange: (Boolean) -> Unit,
    onAutosaveChange: (Boolean) -> Unit,
    onStorageThresholdChange: (Int) -> Unit,
    onExportFormatChange: (ExportFormat) -> Unit,
    onClearCache: () -> Unit,
    onUpdateProfile: (displayName: String, username: String) -> Unit,
    onChangePassword: (current: String, next: String) -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    if (!actor.isOwner) {
        StudioAccessDeniedCard(
            title = "Owner Authority Required",
            reason = "Only the verified Primary Owner account can open the Owner Console. Admins cannot elevate or access Owner controls.",
            onGoBack = onBack
        )
        return
    }

    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableStateOf(OwnerTab.OVERVIEW) }
    var showCreateAdminDialog by remember { mutableStateOf(false) }
    var editingAdmin by remember { mutableStateOf<StudioAccountEntity?>(null) }
    var confirmRevokeAdmin by remember { mutableStateOf<StudioAccountEntity?>(null) }

    val reportExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
        onResult = { uri -> if (uri != null) onExportReportUri(uri, reportMarkdown) }
    )

    val activeProjects = remember(projects) { projects.filter { !it.isDeleted } }
    val trashProjects = remember(projects) { projects.filter { it.isDeleted } }
    val admins = remember(accounts) { accounts.filter { it.role == StudioRole.ADMIN.name } }
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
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
                            Text("Owner Console", style = MaterialTheme.typography.titleLarge)
                            StudioRoleBadge(StudioRole.OWNER)
                        }
                        Text(
                            "${actor.displayName} (@${actor.username}) • Full System Authority",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onLogout) {
                        Text("Sign Out")
                    }
                }
                ScrollableTabRow(selectedTabIndex = selectedTab.ordinal, edgePadding = 12.dp) {
                    OwnerTab.entries.forEach { tab ->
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
                OwnerTab.OVERVIEW -> {
                    item {
                        Text("Real-Time Workspace Metrics", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OwnerKpiCard("Active Projects", "${activeProjects.size}", "In Room DB", Modifier.weight(1f))
                            OwnerKpiCard("Admin Accounts", "${admins.size}", "${admins.count { it.isActive }} Active", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OwnerKpiCard("Active Sessions", "${sessions.size}", "Verified tokens", Modifier.weight(1f))
                            OwnerKpiCard("Total Exports", "${exports.size}", BitmapUtils.formatBytes(exports.sumOf { it.byteSize }), Modifier.weight(1f))
                        }
                    }
                    item {
                        OwnerCard("Storage & Cost Status (Rp0 Tier)") {
                            Text(
                                "App Data + Thumbnails: ${BitmapUtils.formatBytes(storageMetrics.appUsedBytes)} • Device Used: ${storageMetrics.deviceUsagePercent}%",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            LinearProgressIndicator(
                                progress = { (storageMetrics.deviceUsagePercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                "Firebase Spark & Local Room Storage run at Rp0 operational cost. No paid APIs enabled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    item {
                        OwnerCard("Recent Activity Logs") {
                            if (logs.isEmpty()) {
                                Text("No logged events yet.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                logs.take(5).forEach { log ->
                                    Text(
                                        "• [${dateFmt.format(Date(log.timestampMillis))}] ${log.actorUsername}: ${log.action} (${log.target})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }

                OwnerTab.STATISTICS -> {
                    item {
                        val photoCount = activeProjects.count { it.editorType == "PHOTO" }
                        val bannerCount = activeProjects.count { it.editorType == "BANNER" }
                        val secCount = logs.count { it.severity == "SECURITY" }
                        val infoCount = logs.count { it.severity != "SECURITY" }

                        OwnerCard("Projects by Editor Engine (Actual Room Data)") {
                            val totalP = (photoCount + bannerCount).coerceAtLeast(1).toFloat()
                            BarBreakdownCanvas(
                                items = listOf(
                                    Triple("Photo Editor", photoCount, Color(0xFF3B82F6)),
                                    Triple("Banner Maker", bannerCount, Color(0xFF10B981)),
                                    Triple("In Trash", trashProjects.size, Color(0xFFF59E0B))
                                ),
                                maxVal = maxOf(photoCount, bannerCount, trashProjects.size, 1)
                            )
                            Text(
                                "Active Photo: $photoCount (${(photoCount * 100 / totalP).roundToInt()}%) • Active Banner: $bannerCount",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OwnerCard("Export & Security Event Breakdown") {
                            val pngCnt = exports.count { it.format.equals("PNG", true) }
                            val jpgCnt = exports.count { it.format.equals("JPG", true) }
                            val webpCnt = exports.count { it.format.equals("WEBP", true) }
                            BarBreakdownCanvas(
                                items = listOf(
                                    Triple("PNG Exports", pngCnt, Color(0xFF2563EB)),
                                    Triple("JPG Exports", jpgCnt, Color(0xFF0EA5E9)),
                                    Triple("WEBP Exports", webpCnt, Color(0xFF6366F1)),
                                    Triple("Security Logs", secCount, Color(0xFFEF4444)),
                                    Triple("Info Logs", infoCount, Color(0xFF22C55E))
                                ),
                                maxVal = maxOf(pngCnt, jpgCnt, webpCnt, secCount, infoCount, 1)
                            )
                        }
                    }
                }

                OwnerTab.ADMINS -> {
                    item {
                        Button(
                            onClick = { showCreateAdminDialog = true },
                            modifier = Modifier.fillMaxWidth().testTag("owner_create_admin_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Create New Admin Account")
                        }
                    }
                    if (admins.isEmpty()) {
                        item {
                            OwnerCard("No Admin Accounts") {
                                Text(
                                    "Create Admin accounts for trusted collaborators and assign exact permissions per tool or module.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(admins, key = { it.id }) { admin ->
                            val perms = AdminPermission.parse(admin.permissionsCsv)
                            val adminLogCount = logs.count { it.actorId == admin.id }
                            OwnerCard("${admin.displayName} (@${admin.username})") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (admin.isActive) "Active • ${perms.size} permissions • $adminLogCount actions"
                                        else "Disabled • Login blocked",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (admin.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                    Switch(
                                        checked = admin.isActive,
                                        onCheckedChange = { active ->
                                            onUpdateAdmin(admin.id, admin.displayName, perms, active, null)
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    perms.forEach { p ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                p.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { editingAdmin = admin },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit & Permissions")
                                    }
                                    OutlinedButton(
                                        onClick = { confirmRevokeAdmin = admin },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Revoke Admin", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Revoke")
                                    }
                                }
                            }
                        }
                    }
                }

                OwnerTab.PROJECTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("All Stored Projects (${projects.size})", style = MaterialTheme.typography.titleMedium)
                            if (trashProjects.isNotEmpty()) {
                                OutlinedButton(onClick = onEmptyTrash) {
                                    Text("Empty Trash (${trashProjects.size})")
                                }
                            }
                        }
                    }
                    if (projects.isEmpty()) {
                        item {
                            OwnerCard("No Local Projects") {
                                Text("Projects created by Owner, Admins, or Guest appear here.")
                            }
                        }
                    } else {
                        items(projects, key = { it.id }) { proj ->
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
                                        Text(
                                            if (proj.isDeleted) "[TRASH] ${proj.title}" else proj.title,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            "${proj.editorType} • Folder: ${proj.folder} • Owner: ${proj.ownerUsername}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!proj.isDeleted) {
                                        TextButton(onClick = { onOpenProject(proj) }) { Text("Open") }
                                        IconButton(onClick = { onSoftDeleteProject(proj.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Move to trash", tint = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        IconButton(onClick = { onRestoreProject(proj.id) }) {
                                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore")
                                        }
                                        IconButton(onClick = { onPermanentDeleteProject(proj.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete permanently", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OwnerTab.LOGS -> {
                    item {
                        var severityFilter by remember { mutableStateOf("ALL") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL", "SECURITY", "INFO").forEach { sev ->
                                    FilterChip(
                                        selected = severityFilter == sev,
                                        onClick = { severityFilter = sev },
                                        label = { Text(sev) }
                                    )
                                }
                            }
                            TextButton(onClick = onClearLogs) { Text("Clear") }
                        }
                        Spacer(Modifier.height(8.dp))
                        val filtered = if (severityFilter == "ALL") logs else logs.filter { it.severity == severityFilter }
                        if (filtered.isEmpty()) {
                            OwnerCard("No Activity Logs") {
                                Text("Actions and security events appear here in real time.")
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                filtered.take(80).forEach { log ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (log.severity == "SECURITY") MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                            else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("${log.action} • ${log.target}", style = MaterialTheme.typography.titleSmall)
                                                Text(log.severity, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                                            Text(
                                                "${log.actorUsername} (${log.actorRole}) • ${dateFmt.format(Date(log.timestampMillis))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OwnerTab.REPORTS -> {
                    item {
                        OwnerCard("Operational Markdown Report") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onSaveReportLocal(reportMarkdown) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Local")
                                }
                                OutlinedButton(
                                    onClick = { reportExportLauncher.launch("zchilucxs_owner_report.md") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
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
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = reportMarkdown,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                OwnerTab.SECURITY -> {
                    item {
                        OwnerCard("Security Guardrails") {
                            Text("• Password Hashing: PBKDF2WithHmacSHA256 (120,000 iterations + per-user random salt)")
                            Text("• Brute-Force Protection: 5 failed login attempts trigger a 30s lockout")
                            Text("• Owner Lock: Single primary Owner; Admins cannot edit or revoke Owner")
                            Text("• Firebase Plan: Spark Free Tier (Rp0) — no paid billing enabled")
                        }
                    }
                    item {
                        OwnerCard("Active Sessions (${sessions.size})") {
                            if (sessions.isEmpty()) {
                                Text("No active sessions.")
                            } else {
                                sessions.forEach { s ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${s.username} (${s.role})", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${s.deviceLabel} • ${dateFmt.format(Date(s.lastActiveMillis))}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = { onTerminateSession(s.sessionId) }) {
                                            Text("Revoke", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = onTerminateAllSessions,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Terminate All Active Sessions")
                                }
                            }
                        }
                    }
                }

                OwnerTab.SYSTEM -> {
                    item {
                        OwnerCard("Workspace Policy & Defaults") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allow Guest Access to Editors", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "When disabled, visitors must sign in as Owner or Admin to use editors.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = settings.allowGuestEditors, onCheckedChange = onAllowGuestChange)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Autosave Drafts", style = MaterialTheme.typography.bodyLarge)
                                Switch(checked = settings.autosaveEnabled, onCheckedChange = onAutosaveChange)
                            }
                            CompactSliderRow(
                                label = "Storage Warning Threshold",
                                value = settings.storageWarnThresholdPct.toFloat(),
                                valueRange = 50f..95f,
                                valueDisplay = "${settings.storageWarnThresholdPct}%",
                                onValueChange = { onStorageThresholdChange(it.roundToInt()) }
                            )
                            Text("Default Export Format", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExportFormat.entries.forEach { fmt ->
                                    FilterChip(
                                        selected = settings.defaultExportFormat == fmt,
                                        onClick = { onExportFormatChange(fmt) },
                                        label = { Text(fmt.label) }
                                    )
                                }
                            }
                            OutlinedButton(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
                                Text("Clear Temporary Cache (${BitmapUtils.formatBytes(storageMetrics.cacheBytes)})")
                            }
                        }
                    }
                }

                OwnerTab.PROFILE -> {
                    item {
                        var displayName by remember(actor.displayName) { mutableStateOf(actor.displayName) }
                        var username by remember(actor.username) { mutableStateOf(actor.username) }
                        var currentPass by remember { mutableStateOf("") }
                        var newPass by remember { mutableStateOf("") }

                        OwnerCard("Owner Profile") {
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
                        Spacer(Modifier.height(10.dp))
                        OwnerCard("Rotate Owner Password") {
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

    if (showCreateAdminDialog) {
        AdminEditorDialog(
            title = "Create Admin Account",
            initialUsername = "",
            initialDisplayName = "",
            initialPermissions = setOf(
                AdminPermission.ACCESS_DASHBOARD,
                AdminPermission.ACCESS_PHOTO_EDITOR,
                AdminPermission.ACCESS_BANNER_MAKER,
                AdminPermission.ACCESS_TEXT_STUDIO,
                AdminPermission.ACCESS_BACKGROUND_STUDIO,
                AdminPermission.ACCESS_COLOR_STUDIO,
                AdminPermission.ACCESS_IMAGE_TOOLS,
                AdminPermission.ACCESS_PROJECT_MANAGEMENT,
                AdminPermission.ACCESS_REPORTS,
                AdminPermission.ACCESS_SETTINGS
            ),
            requirePassword = true,
            usernameEditable = true,
            onDismiss = { showCreateAdminDialog = false },
            onSave = { u, dn, pass, perms ->
                onCreateAdmin(u, dn, pass.orEmpty(), perms)
                showCreateAdminDialog = false
            }
        )
    }

    editingAdmin?.let { admin ->
        AdminEditorDialog(
            title = "Edit Admin (@${admin.username})",
            initialUsername = admin.username,
            initialDisplayName = admin.displayName,
            initialPermissions = AdminPermission.parse(admin.permissionsCsv),
            requirePassword = false,
            usernameEditable = false,
            onDismiss = { editingAdmin = null },
            onSave = { _, dn, pass, perms ->
                onUpdateAdmin(admin.id, dn, perms, admin.isActive, pass)
                editingAdmin = null
            }
        )
    }

    confirmRevokeAdmin?.let { admin ->
        AlertDialog(
            onDismissRequest = { confirmRevokeAdmin = null },
            title = { Text("Revoke Admin Access?") },
            text = { Text("This permanently deletes @${admin.username} and invalidates all active sessions.") },
            confirmButton = {
                Button(
                    onClick = {
                        onRevokeAdmin(admin.id)
                        confirmRevokeAdmin = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Revoke") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRevokeAdmin = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OwnerKpiCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OwnerCard(title: String, content: @Composable () -> Unit) {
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
private fun BarBreakdownCanvas(
    items: List<Triple<String, Int, Color>>,
    maxVal: Int
) {
    val safeMax = maxVal.coerceAtLeast(1).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, count, color) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall)
                    Text("$count", style = MaterialTheme.typography.labelMedium, color = color)
                }
                Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                    drawRoundRect(
                        color = Color(0xFF1E293B),
                        topLeft = Offset.Zero,
                        size = size
                    )
                    val w = (count / safeMax).coerceIn(0f, 1f) * size.width
                    if (w > 0f) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset.Zero,
                            size = Size(w, size.height)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminEditorDialog(
    title: String,
    initialUsername: String,
    initialDisplayName: String,
    initialPermissions: Set<AdminPermission>,
    requirePassword: Boolean,
    usernameEditable: Boolean,
    onDismiss: () -> Unit,
    onSave: (username: String, displayName: String, password: String?, permissions: Set<AdminPermission>) -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }
    var displayName by remember { mutableStateOf(initialDisplayName) }
    var password by remember { mutableStateOf("") }
    var selectedPerms by remember { mutableStateOf(initialPermissions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (usernameEditable) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Admin Username or Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (requirePassword) "Initial Password (min 6)" else "Reset Password (optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Permissions Matrix", style = MaterialTheme.typography.titleSmall)
                AdminPermission.entries.forEach { perm ->
                    val checked = selectedPerms.contains(perm)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedPerms = if (checked) selectedPerms - perm else selectedPerms + perm
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                selectedPerms = if (it) selectedPerms + perm else selectedPerms - perm
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(perm.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(username, displayName, password.takeIf { it.isNotBlank() }, selectedPerms)
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
