package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.auth.signOutMember
import com.example.data.local.StudioLanguage
import com.example.data.local.StudioSettings
import com.example.data.security.ActiveActor
import com.example.data.security.StudioRole
import com.example.engine.BitmapUtils
import com.example.engine.ExportFormat
import com.example.engine.StorageMetrics
import com.example.ui.components.CompactSliderRow
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.StudioRoleBadge
import com.example.ui.navigation.AppRoutes
import com.example.ui.theme.ThemePreference
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    activeActor: ActiveActor = ActiveActor.Guest,
    hasOwner: Boolean = false,
    storageMetrics: StorageMetrics = StorageMetrics(0L, 0L, 0L, 0L, 0L, 1L),
    isMemberSignedIn: Boolean,
    memberName: String?,
    memberEmail: String?,
    onOpenMenu: (() -> Unit)?,
    onNavigate: (String) -> Unit = {},
    onOpenStudioAuth: () -> Unit = {},
    onStudioLogout: () -> Unit = {},
    onThemeChange: (ThemePreference) -> Unit,
    onLanguageChange: (StudioLanguage) -> Unit = {},
    onExportFormatChange: (ExportFormat) -> Unit,
    onExportQualityChange: (Int) -> Unit,
    onShowGridChange: (Boolean) -> Unit,
    onAutosaveChange: (Boolean) -> Unit,
    onClearAutosaveCache: () -> Unit,
    onClearStorageCache: () -> Unit = {},
    onExportSettingsJson: (Uri) -> Unit = {},
    onImportSettingsJson: (Uri) -> Unit = {},
    onAuthSuccess: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportSettingsJson(uri) }

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportSettingsJson(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenMenu != null) {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                    }
                }
                Column(modifier = Modifier.padding(horizontal = 6.dp)) {
                    Text("Settings", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Accounts, storage monitor, language, export defaults & JSON backup",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Local Studio Role / Owner & Admin Auth Card
            item {
                SettingsSectionCard(title = "Studio Role & Local Access") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeActor.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (activeActor.role == StudioRole.GUEST) {
                                    if (hasOwner) "Guest access • Sign in for Owner/Admin tools" else "No Owner claimed yet"
                                } else "@${activeActor.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StudioRoleBadge(activeActor.role)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (activeActor.role) {
                            StudioRole.OWNER -> {
                                Button(
                                    onClick = { onNavigate(AppRoutes.ROUTE_OWNER_DASHBOARD) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Owner Console")
                                }
                                OutlinedButton(
                                    onClick = onStudioLogout,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Sign Out")
                                }
                            }
                            StudioRole.ADMIN -> {
                                Button(
                                    onClick = { onNavigate(AppRoutes.ROUTE_ADMIN_DASHBOARD) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Admin Console")
                                }
                                OutlinedButton(
                                    onClick = onStudioLogout,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Sign Out")
                                }
                            }
                            StudioRole.GUEST -> {
                                Button(
                                    onClick = onOpenStudioAuth,
                                    modifier = Modifier.fillMaxWidth().testTag("settings_studio_auth_button")
                                ) {
                                    Text(if (hasOwner) "Owner / Admin Sign In" else "Claim Primary Owner Account")
                                }
                            }
                        }
                    }
                }
            }

            // Firebase Cloud Member Section
            item {
                SettingsSectionCard(title = "Member Cloud Sync (Firebase Free Tier)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isMemberSignedIn) Icons.Filled.CloudDone else Icons.Filled.PersonOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMemberSignedIn) (memberName ?: "Member") else "Local Offline First (Rp0)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isMemberSignedIn) (memberEmail ?: "Cloud sync enabled") else "All editors work offline at Rp0. Google Sign-In adds Firestore project sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (isMemberSignedIn) {
                        OutlinedButton(
                            onClick = {
                                signOutMember(credentialManager, scope) {
                                    onShowMessage("Signed out of Member Cloud")
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_button")
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out Google Sync")
                        }
                    } else {
                        GoogleSignInButton(
                            onAuthSuccess = {
                                onAuthSuccess()
                                onShowMessage("Signed in for Cloud Sync")
                            },
                            onAuthError = onShowMessage,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Storage & Memory Inspector
            item {
                SettingsSectionCard(title = "Storage Monitor (Local Device)") {
                    val isNearLimit = storageMetrics.deviceUsagePercent >= settings.storageWarnThresholdPct
                    if (isNearLimit) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Storage usage is at ${storageMetrics.deviceUsagePercent}% (threshold ${settings.storageWarnThresholdPct}%). Clear cache to free space.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Free ${BitmapUtils.formatBytes(storageMetrics.availableDeviceBytes)} of ${BitmapUtils.formatBytes(storageMetrics.totalDeviceBytes)} (${storageMetrics.deviceUsagePercent}% used)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (storageMetrics.deviceUsagePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Cache: ${BitmapUtils.formatBytes(storageMetrics.cacheBytes)} • Thumbnails & DB: ${BitmapUtils.formatBytes(storageMetrics.thumbnailsBytes + storageMetrics.databaseBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onClearStorageCache,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear App Cache Files")
                    }
                }
            }

            // Theme & Language Section
            item {
                SettingsSectionCard(title = "Appearance & Language") {
                    Text("Studio Color Theme", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = settings.themePreference == pref,
                                onClick = { onThemeChange(pref) },
                                label = { Text(pref.label) }
                            )
                        }
                    }
                    Text("Interface Language", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                }
            }

            // Export Preferences & JSON Portability
            item {
                SettingsSectionCard(title = "Export & Workspace Defaults") {
                    Text("Default Export Format", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = settings.defaultExportFormat == fmt,
                                onClick = { onExportFormatChange(fmt) },
                                label = { Text(fmt.label) }
                            )
                        }
                    }
                    CompactSliderRow(
                        label = "Default Quality",
                        value = settings.defaultExportQuality.toFloat(),
                        valueRange = 20f..100f,
                        valueDisplay = "${settings.defaultExportQuality}%",
                        onValueChange = { onExportQualityChange(it.roundToInt()) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Show Banner Grid & Guides", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.showGridByDefault, onCheckedChange = onShowGridChange)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Temporary Autosave Drafts", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = settings.autosaveEnabled, onCheckedChange = onAutosaveChange)
                    }
                    OutlinedButton(
                        onClick = {
                            onClearAutosaveCache()
                            onShowMessage("Cleared temporary autosave cache")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Temporary Autosave Cache")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { exportSettingsLauncher.launch("zchilucxs_settings.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export Config")
                        }
                        OutlinedButton(
                            onClick = { importSettingsLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import Config")
                        }
                    }
                }
            }

            // Keyboard Shortcuts Guide
            item {
                SettingsSectionCard(title = "Keyboard Shortcuts (Tablets & Desktops)") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Supported in all editors with hardware keyboards", style = MaterialTheme.typography.bodySmall)
                    }
                    ShortcutRow("Ctrl + Z", "Undo last edit")
                    ShortcutRow("Ctrl + Y", "Redo edit")
                    ShortcutRow("Ctrl + + / -", "Zoom In / Zoom Out")
                    ShortcutRow("Ctrl + S", "Save Project")
                    ShortcutRow("Ctrl + E", "Export Image")
                }
            }

            // About & Rp0 Notice
            item {
                SettingsSectionCard(title = "About zChiLucxs Studio") {
                    Text("zChiLucxs Studio • Small Scale Edition", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Local-First Creative Suite running at Rp0 operational cost (Room + DataStore + Android Canvas/Bitmap + optional Firebase Spark Free Tier).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun ShortcutRow(keys: String, action: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(action, style = MaterialTheme.typography.bodySmall)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                keys,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
