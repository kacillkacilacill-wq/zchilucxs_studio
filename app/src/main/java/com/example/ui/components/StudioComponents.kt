package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.security.StudioRole
import com.example.engine.ColorEngine
import com.example.engine.ExportFormat
import kotlin.math.roundToInt

fun Modifier.studioKeyboardShortcuts(
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onZoomOut: () -> Unit = {},
    onSave: () -> Unit = {},
    onExport: () -> Unit = {}
): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
        when (event.nativeKeyEvent.keyCode) {
            KeyEvent.KEYCODE_Z -> { onUndo(); true }
            KeyEvent.KEYCODE_Y -> { onRedo(); true }
            KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_PLUS -> { onZoomIn(); true }
            KeyEvent.KEYCODE_MINUS -> { onZoomOut(); true }
            KeyEvent.KEYCODE_S -> { onSave(); true }
            KeyEvent.KEYCODE_E -> { onExport(); true }
            else -> false
        }
    } else false
}

@Composable
fun StudioEditorToolbar(
    title: String,
    canUndo: Boolean,
    canRedo: Boolean,
    zoomLabel: String,
    isFullscreen: Boolean,
    onOpenMenu: (() -> Unit)? = null,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSaveProject: (() -> Unit)? = null,
    onExport: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenMenu != null) {
                    IconButton(
                        onClick = onOpenMenu,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toolbar_menu_button")
                    ) {
                        Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                )
                if (onSaveProject != null) {
                    IconButton(
                        onClick = onSaveProject,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toolbar_save_button")
                    ) {
                        Icon(
                            Icons.Filled.BookmarkAdd,
                            contentDescription = "Save project",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Button(
                    onClick = onExport,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("toolbar_export_button")
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = onZoomOut,
                    modifier = Modifier.testTag("editor_zoom_out_button")
                ) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = zoomLabel,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onZoomIn,
                    modifier = Modifier.testTag("editor_zoom_in_button")
                ) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                }
                IconButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("editor_reset_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset editing")
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("editor_fullscreen_button")
                ) {
                    Icon(
                        if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen preview"
                    )
                }
            }
        }
    }
}

@Composable
fun CheckerboardBackground(modifier: Modifier = Modifier) {
    val lightCell = Color(0xFF232B3A)
    val darkCell = Color(0xFF161C27)
    Canvas(modifier = modifier) {
        val cell = 20.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) lightCell else darkCell,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell)
                )
            }
        }
    }
}

@Composable
fun CompactSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueDisplay: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueDisplay,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
fun ColorSwatchPickerRow(
    label: String,
    selectedHex: String,
    onSelectHex: (String) -> Unit
) {
    var showCustomHexDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { showCustomHexDialog = true }) {
                Text(selectedHex.uppercase(), style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ColorEngine.PresetStudioColors.forEach { (name, hex) ->
                val color = ColorEngine.parseHex(hex)
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onSelectHex(hex) }
                        .testTag("swatch_$name")
                )
            }
        }
    }

    if (showCustomHexDialog) {
        var hexInput by remember { mutableStateOf(selectedHex) }
        AlertDialog(
            onDismissRequest = { showCustomHexDialog = false },
            title = { Text("Custom HEX Color") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { hexInput = it },
                        label = { Text("HEX (e.g. #2563EB)") },
                        singleLine = true
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ColorEngine.parseHex(hexInput))
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSelectHex(ColorEngine.toHex(ColorEngine.parseHex(hexInput)))
                    showCustomHexDialog = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomHexDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ExportImageDialog(
    defaultTitle: String,
    defaultFormat: ExportFormat,
    defaultQuality: Int,
    allowTransparentPng: Boolean = false,
    defaultWidth: Int? = null,
    defaultHeight: Int? = null,
    onDismiss: () -> Unit,
    onConfirmSaveToGallery: (fileName: String, format: ExportFormat, quality: Int) -> Unit,
    onConfirmShare: (fileName: String, format: ExportFormat, quality: Int) -> Unit,
    onConfirmSaveWithCustomSize: ((fileName: String, format: ExportFormat, quality: Int, width: Int, height: Int) -> Unit)? = null
) {
    var fileName by remember { mutableStateOf(defaultTitle) }
    var format by remember { mutableStateOf(defaultFormat) }
    var quality by remember { mutableFloatStateOf(defaultQuality.toFloat()) }
    var widthStr by remember { mutableStateOf((defaultWidth ?: 1080).toString()) }
    var heightStr by remember { mutableStateOf((defaultHeight ?: 1080).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Creation") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onConfirmSaveWithCustomSize != null && defaultWidth != null && defaultHeight != null) {
                    Text("Export Resolution (px)", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthStr,
                            onValueChange = { widthStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Width") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightStr,
                            onValueChange = { heightStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Height") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text("Format", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }
                if (allowTransparentPng && format != ExportFormat.PNG) {
                    Text(
                        text = "Tip: Use PNG to preserve transparent alpha channels.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (format != ExportFormat.PNG) {
                    CompactSliderRow(
                        label = "Export Quality",
                        value = quality,
                        valueRange = 20f..100f,
                        valueDisplay = "${quality.roundToInt()}%",
                        onValueChange = { quality = it }
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    onConfirmShare(fileName, format, quality.roundToInt())
                    onDismiss()
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                Button(
                    onClick = {
                        if (onConfirmSaveWithCustomSize != null && defaultWidth != null && defaultHeight != null) {
                            val w = (widthStr.toIntOrNull() ?: defaultWidth).coerceIn(128, 3072)
                            val h = (heightStr.toIntOrNull() ?: defaultHeight).coerceIn(128, 3072)
                            onConfirmSaveWithCustomSize(fileName, format, quality.roundToInt(), w, h)
                        } else {
                            onConfirmSaveToGallery(fileName, format, quality.roundToInt())
                        }
                        onDismiss()
                    },
                    modifier = Modifier.testTag("confirm_export_gallery_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SaveProjectDialog(
    defaultTitle: String,
    isMemberSignedIn: Boolean,
    onDismiss: () -> Unit,
    onSaveLocal: (String) -> Unit,
    onSaveCloud: ((String) -> Unit)? = null
) {
    var title by remember { mutableStateOf(defaultTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Project Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_project_title_input")
                )
                Text(
                    text = if (isMemberSignedIn) {
                        "Save locally to this device or sync to your Member Cloud account."
                    } else {
                        "Saves project locally on this device (Rp0 offline storage)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onSaveLocal(title)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("save_local_button")
                ) {
                    Text("Save Local")
                }
                if (isMemberSignedIn && onSaveCloud != null) {
                    Button(
                        onClick = {
                            onSaveCloud(title)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("save_cloud_button")
                    ) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Cloud")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StudioRoleBadge(role: StudioRole, modifier: Modifier = Modifier) {
    val bg = when (role) {
        StudioRole.OWNER -> MaterialTheme.colorScheme.primary
        StudioRole.ADMIN -> MaterialTheme.colorScheme.primaryContainer
        StudioRole.GUEST -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when (role) {
        StudioRole.OWNER -> MaterialTheme.colorScheme.onPrimary
        StudioRole.ADMIN -> MaterialTheme.colorScheme.primary
        StudioRole.GUEST -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (role) {
                    StudioRole.OWNER -> Icons.Filled.Security
                    StudioRole.ADMIN -> Icons.Filled.AdminPanelSettings
                    StudioRole.GUEST -> Icons.Filled.Person
                },
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(role.label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@Composable
fun StudioAccountAuthDialog(
    hasOwner: Boolean,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onClaimOwner: (username: String, displayName: String, password: String) -> Unit,
    onLogin: (username: String, password: String) -> Unit
) {
    var modeClaim by remember(hasOwner) { mutableStateOf(!hasOwner) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (modeClaim) "Claim Primary Owner Account" else "Studio Account Sign In"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (modeClaim) {
                        "No Owner has been set yet. Create your private Owner credentials now (stored with PBKDF2-SHA256 locally — no hardcoded defaults)."
                    } else {
                        "Sign in as Owner or an Owner-created Admin account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; localError = null },
                    label = { Text("Username or Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("studio_auth_username")
                )
                if (modeClaim) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Owner Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("studio_auth_display_name")
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; localError = null },
                    label = { Text("Password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("studio_auth_password")
                )
                if (modeClaim) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; localError = null },
                        label = { Text("Confirm Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val displayErr = localError ?: errorMessage
                if (!displayErr.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = displayErr,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoading,
                onClick = {
                    if (modeClaim) {
                        if (password != confirmPassword) {
                            localError = "Passwords do not match."
                        } else {
                            onClaimOwner(username, displayName, password)
                        }
                    } else {
                        onLogin(username, password)
                    }
                },
                modifier = Modifier.testTag("studio_auth_submit")
            ) {
                Text(if (modeClaim) "Claim Owner" else "Sign In")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StudioAccessDeniedCard(
    title: String,
    reason: String,
    onGoBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = "Access denied",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(40.dp)
                )
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onGoBack) {
                    Text("Return to Dashboard")
                }
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Sign in with Google"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(48.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}
