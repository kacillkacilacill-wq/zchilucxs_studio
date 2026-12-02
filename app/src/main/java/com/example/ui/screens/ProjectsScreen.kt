package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.auth.signOutMember
import com.example.data.cloud.CloudProject
import com.example.data.cloud.UiState
import com.example.data.local.LocalProjectEntity
import com.example.engine.BitmapUtils
import com.example.engine.ColorEngine
import com.example.ui.components.GoogleSignInButton

private enum class ProjectFilterMode(val label: String) {
    ALL("All"),
    PHOTO("Photo"),
    BANNER("Banner"),
    FAVORITES("Favorites"),
    TRASH("Trash")
}

private enum class ProjectSortMode(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    TITLE("Title A-Z")
}

@Composable
fun ProjectsScreen(
    isMemberSignedIn: Boolean,
    memberName: String?,
    memberEmail: String?,
    localProjects: List<LocalProjectEntity>,
    trashProjects: List<LocalProjectEntity> = emptyList(),
    cloudProjectsState: UiState<List<CloudProject>>?,
    onOpenMenu: (() -> Unit)?,
    onAuthSuccess: () -> Unit,
    onCreateNewBlankBanner: () -> Unit = {},
    onOpenLocalProject: (LocalProjectEntity) -> Unit,
    onRenameLocalProject: (String, String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit = { _, _ -> },
    onMoveToFolder: (String, String) -> Unit = { _, _ -> },
    onDuplicateLocalProject: (LocalProjectEntity) -> Unit = {},
    onDeleteLocalProject: (String) -> Unit,
    onRestoreLocalProject: (String) -> Unit = {},
    onPermanentDeleteLocalProject: (String) -> Unit = {},
    onEmptyTrash: () -> Unit = {},
    onExportSingleProject: (Uri, LocalProjectEntity) -> Unit = { _, _ -> },
    onImportSingleProject: (Uri) -> Unit = {},
    onExportFullBackup: (Uri) -> Unit = {},
    onImportFullBackup: (Uri) -> Unit = {},
    onUploadLocalToCloud: (LocalProjectEntity) -> Unit,
    onOpenCloudProject: (CloudProject) -> Unit,
    onRenameCloudProject: (String, String) -> Unit,
    onDeleteCloudProject: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableIntStateOf(if (isMemberSignedIn) 1 else 0) }
    var renameTarget by remember { mutableStateOf<Triple<Boolean, String, String>?>(null) }
    var folderTarget by remember { mutableStateOf<LocalProjectEntity?>(null) }
    var exportTargetProject by remember { mutableStateOf<LocalProjectEntity?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(ProjectFilterMode.ALL) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var sortMode by remember { mutableStateOf(ProjectSortMode.NEWEST) }

    val singleProjectExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = exportTargetProject
        exportTargetProject = null
        if (uri != null && target != null) {
            onExportSingleProject(uri, target)
        }
    }

    val singleProjectImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSingleProject(uri)
    }

    val fullBackupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportFullBackup(uri)
    }

    val fullBackupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportFullBackup(uri)
    }

    val folders = remember(localProjects) {
        localProjects.map { it.folder }.distinct().sorted()
    }

    val displayedLocal = remember(localProjects, trashProjects, searchQuery, filterMode, selectedFolder, sortMode) {
        val pool = when (filterMode) {
            ProjectFilterMode.TRASH -> trashProjects
            ProjectFilterMode.ALL -> localProjects
            ProjectFilterMode.PHOTO -> localProjects.filter { it.editorType == "PHOTO" }
            ProjectFilterMode.BANNER -> localProjects.filter { it.editorType == "BANNER" }
            ProjectFilterMode.FAVORITES -> localProjects.filter { it.isFavorite }
        }
        val folderFiltered = if (selectedFolder != null && filterMode != ProjectFilterMode.TRASH) {
            pool.filter { it.folder.equals(selectedFolder, ignoreCase = true) }
        } else pool

        val q = searchQuery.trim().lowercase()
        val searched = if (q.isBlank()) folderFiltered else {
            folderFiltered.filter {
                it.title.lowercase().contains(q) ||
                    it.summaryText.lowercase().contains(q) ||
                    it.folder.lowercase().contains(q)
            }
        }
        when (sortMode) {
            ProjectSortMode.NEWEST -> searched.sortedByDescending { it.updatedAtMillis }
            ProjectSortMode.OLDEST -> searched.sortedBy { it.updatedAtMillis }
            ProjectSortMode.TITLE -> searched.sortedBy { it.title.lowercase() }
        }
    }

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
                        IconButton(
                            onClick = onOpenMenu,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Text("My Projects", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (isMemberSignedIn) "Member Cloud + Local • ${memberEmail ?: memberName}" else "Local Storage & Offline Backup",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isMemberSignedIn) {
                        OutlinedButton(
                            onClick = {
                                signOutMember(credentialManager, scope) {
                                    onShowMessage("Signed out to Guest Mode")
                                }
                            },
                            modifier = Modifier.testTag("projects_sign_out_button")
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Local (${localProjects.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Cloud Member") }
                    )
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick Actions & Backup Bar
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCreateNewBlankBanner,
                            modifier = Modifier.testTag("projects_new_blank_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Blank Canvas")
                        }
                        OutlinedButton(onClick = {
                            singleProjectImportLauncher.launch(arrayOf("application/json", "*/*"))
                        }) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import Project")
                        }
                        OutlinedButton(onClick = {
                            fullBackupExportLauncher.launch("zchilucxs_backup_${System.currentTimeMillis()}.json")
                        }) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Full Backup")
                        }
                        OutlinedButton(onClick = {
                            fullBackupImportLauncher.launch(arrayOf("application/json", "*/*"))
                        }) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore Backup")
                        }
                    }
                }

                // Search, Filters, Folder & Sort
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search projects, folders, details…") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProjectFilterMode.entries.forEach { mode ->
                            val label = if (mode == ProjectFilterMode.TRASH) "Trash (${trashProjects.size})" else mode.label
                            FilterChip(
                                selected = filterMode == mode,
                                onClick = { filterMode = mode },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (folders.size > 1 && filterMode != ProjectFilterMode.TRASH) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedFolder == null,
                                onClick = { selectedFolder = null },
                                label = { Text("All Folders") }
                            )
                            folders.forEach { folder ->
                                FilterChip(
                                    selected = selectedFolder == folder,
                                    onClick = { selectedFolder = if (selectedFolder == folder) null else folder },
                                    label = { Text(folder) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProjectSortMode.entries.forEach { sm ->
                            FilterChip(
                                selected = sortMode == sm,
                                onClick = { sortMode = sm },
                                label = { Text("Sort: ${sm.label}") }
                            )
                        }
                    }
                }

                if (filterMode == ProjectFilterMode.TRASH && trashProjects.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = {
                                onEmptyTrash()
                                onShowMessage("Trash emptied")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("Empty Trash (${trashProjects.size})")
                        }
                    }
                }

                if (displayedLocal.isEmpty()) {
                    item {
                        EmptyProjectsCard(
                            title = if (filterMode == ProjectFilterMode.TRASH) "Trash is Empty" else "No Matching Projects",
                            subtitle = if (filterMode == ProjectFilterMode.TRASH) {
                                "Deleted projects stay in Trash until restored or permanently deleted."
                            } else {
                                "Save any Photo Edit or Banner design from the editor toolbar, or import a .json backup."
                            }
                        )
                    }
                } else {
                    items(displayedLocal, key = { it.id }) { proj ->
                        val thumb by produceState<Bitmap?>(initialValue = null, proj.thumbnailPath) {
                            value = BitmapUtils.loadThumbnailBitmap(proj.thumbnailPath)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !proj.isDeleted) { onOpenLocalProject(proj) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val thumbBmp = thumb
                                    if (thumbBmp != null) {
                                        Image(
                                            bitmap = thumbBmp.asImageBitmap(),
                                            contentDescription = proj.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ColorEngine.parseHex(proj.accentHex).copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(ColorEngine.parseHex(proj.accentHex))
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${proj.editorType} • ${proj.folder} • ${proj.summaryText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!proj.isDeleted) {
                                        IconButton(onClick = { onToggleFavorite(proj.id, !proj.isFavorite) }) {
                                            Icon(
                                                imageVector = if (proj.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                                                contentDescription = "Favorite",
                                                tint = if (proj.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (proj.isDeleted) {
                                        TextButton(onClick = {
                                            onRestoreLocalProject(proj.id)
                                            onShowMessage("Restored \"${proj.title}\"")
                                        }) {
                                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore")
                                        }
                                        TextButton(onClick = {
                                            onPermanentDeleteLocalProject(proj.id)
                                            onShowMessage("Permanently deleted")
                                        }) {
                                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete Forever", color = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        if (isMemberSignedIn) {
                                            IconButton(onClick = { onUploadLocalToCloud(proj) }) {
                                                Icon(Icons.Filled.CloudUpload, contentDescription = "Sync to Cloud")
                                            }
                                        }
                                        IconButton(onClick = { folderTarget = proj }) {
                                            Icon(Icons.Filled.DriveFileMove, contentDescription = "Move to Folder")
                                        }
                                        IconButton(onClick = {
                                            onDuplicateLocalProject(proj)
                                            onShowMessage("Duplicated \"${proj.title}\"")
                                        }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate project")
                                        }
                                        IconButton(onClick = {
                                            exportTargetProject = proj
                                            val safe = proj.title.replace(Regex("[^A-Za-z0-9_-]"), "_").lowercase()
                                            singleProjectExportLauncher.launch("${safe}.zchilucxs.json")
                                        }) {
                                            Icon(Icons.Filled.Download, contentDescription = "Export JSON")
                                        }
                                        IconButton(onClick = {
                                            renameTarget = Triple(false, proj.id, proj.title)
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Rename project")
                                        }
                                        IconButton(onClick = { onDeleteLocalProject(proj.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Move to trash", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Cloud Member Tab
            if (!isMemberSignedIn) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.PersonOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Sign In for Member Cloud Sync", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You can keep using all editors locally with Rp0 offline storage. Sign in with Google to sync projects to Firebase Firestore.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    GoogleSignInButton(
                        onAuthSuccess = {
                            onAuthSuccess()
                            onShowMessage("Signed in as Member")
                        },
                        onAuthError = onShowMessage,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (cloudProjectsState) {
                        null, is UiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        cloudProjectsState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            if (cloudProjectsState.data.isEmpty()) {
                                item {
                                    EmptyProjectsCard(
                                        title = "No Cloud Projects Yet",
                                        subtitle = "Tap Save in Photo Editor or Banner Maker and choose Save Cloud, or upload a Local Draft."
                                    )
                                }
                            } else {
                                items(cloudProjectsState.data, key = { it.id }) { cp ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenCloudProject(cp) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Filled.CloudDone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(cp.title, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "${cp.editorType} • ${cp.summaryText}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = {
                                                renameTarget = Triple(true, cp.id, cp.title)
                                            }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Rename cloud project")
                                            }
                                            IconButton(onClick = { onDeleteCloudProject(cp.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete cloud project", tint = MaterialTheme.colorScheme.error)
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
    }

    renameTarget?.let { (isCloud, id, currentTitle) ->
        var newName by remember(id) { mutableStateOf(currentTitle) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Project Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (isCloud) onRenameCloudProject(id, newName)
                    else onRenameLocalProject(id, newName)
                    renameTarget = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    folderTarget?.let { target ->
        var folderName by remember(target.id) { mutableStateOf(target.folder) }
        AlertDialog(
            onDismissRequest = { folderTarget = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("General", "Client Work", "Social Media", "Templates").forEach { preset ->
                            FilterChip(
                                selected = folderName == preset,
                                onClick = { folderName = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onMoveToFolder(target.id, folderName)
                    folderTarget = null
                    onShowMessage("Moved to \"$folderName\"")
                }) {
                    Text("Move")
                }
            },
            dismissButton = {
                TextButton(onClick = { folderTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EmptyProjectsCard(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
