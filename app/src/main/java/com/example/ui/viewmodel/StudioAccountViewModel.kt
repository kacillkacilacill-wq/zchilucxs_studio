package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ExportRecordEntity
import com.example.data.local.LocalBackupManager
import com.example.data.local.LocalProjectDatabase
import com.example.data.local.LocalProjectEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.StudioAccountEntity
import com.example.data.local.StudioLanguage
import com.example.data.local.StudioSessionEntity
import com.example.data.security.ActiveActor
import com.example.data.security.AdminPermission
import com.example.data.security.StudioAccountRepository
import com.example.data.security.StudioRole
import com.example.engine.BitmapUtils
import com.example.engine.StorageMetrics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudioAccountViewModel(application: Application) : AndroidViewModel(application) {

    private val db = LocalProjectDatabase.getInstance(application)
    private val settingsRepo = SettingsRepository(application)
    private val repo = StudioAccountRepository(
        accountDao = db.accountDao(),
        sessionDao = db.sessionDao(),
        activityLogDao = db.activityLogDao(),
        settingsRepo = settingsRepo
    )

    private val _activeActor = MutableStateFlow<ActiveActor>(ActiveActor.Guest)
    val activeActor: StateFlow<ActiveActor> = _activeActor.asStateFlow()

    val hasOwner: StateFlow<Boolean> = repo.hasOwnerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val accounts: StateFlow<List<StudioAccountEntity>> = repo.accountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeSessions: StateFlow<List<StudioSessionEntity>> = repo.activeSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repo.activityLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _storageMetrics = MutableStateFlow(StorageMetrics(0L, 0L, 0L, 0L, 0L, 1L))
    val storageMetrics: StateFlow<StorageMetrics> = _storageMetrics.asStateFlow()

    init {
        viewModelScope.launch {
            val savedSessionId = settingsRepo.settingsFlow.first().activeSessionId
            if (savedSessionId.isNotBlank()) {
                _activeActor.value = repo.restoreActiveSession(savedSessionId)
            }
            refreshStorageMetrics()
        }
    }

    fun refreshStorageMetrics() {
        viewModelScope.launch {
            _storageMetrics.value = BitmapUtils.calculateStorageMetrics(getApplication())
        }
    }

    fun claimOwnerAccount(
        username: String,
        displayName: String,
        password: String,
        onResult: (Result<ActiveActor>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.claimOwnerAccount(username, displayName, password)
            res.onSuccess { actor -> _activeActor.value = actor }
            onResult(res)
        }
    }

    fun login(
        username: String,
        password: String,
        onResult: (Result<ActiveActor>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.login(username, password)
            res.onSuccess { actor -> _activeActor.value = actor }
            onResult(res)
        }
    }

    fun logout(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.logout(_activeActor.value)
            _activeActor.value = ActiveActor.Guest
            onDone()
        }
    }

    fun createAdmin(
        username: String,
        displayName: String,
        password: String,
        permissions: Set<AdminPermission>,
        onResult: (Result<StudioAccountEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.createAdmin(_activeActor.value, username, displayName, password, permissions)
            onResult(res)
        }
    }

    fun updateAdmin(
        adminId: String,
        newDisplayName: String,
        newPermissions: Set<AdminPermission>,
        isActive: Boolean,
        newPasswordOptional: String?,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.updateAdmin(
                actor = _activeActor.value,
                adminId = adminId,
                newDisplayName = newDisplayName,
                newPermissions = newPermissions,
                isActive = isActive,
                newPasswordOptional = newPasswordOptional
            )
            onResult(res)
        }
    }

    fun revokeAdmin(adminId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.revokeAdmin(_activeActor.value, adminId))
        }
    }

    fun updateOwnProfile(
        newDisplayName: String,
        newUsername: String,
        onResult: (Result<ActiveActor>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.updateOwnProfile(_activeActor.value, newDisplayName, newUsername)
            res.onSuccess { updated -> _activeActor.value = updated }
            onResult(res)
        }
    }

    fun changeOwnPassword(
        currentPassword: String,
        newPassword: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(repo.changeOwnPassword(_activeActor.value, currentPassword, newPassword))
        }
    }

    fun terminateSession(sessionId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val wasMine = _activeActor.value.sessionId == sessionId
            val res = repo.terminateSession(_activeActor.value, sessionId)
            if (res.isSuccess && wasMine) {
                _activeActor.value = ActiveActor.Guest
            }
            onResult(res)
        }
    }

    fun terminateAllSessions(onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repo.terminateAllSessions(_activeActor.value)
            if (res.isSuccess) {
                _activeActor.value = ActiveActor.Guest
            }
            onResult(res)
        }
    }

    fun clearActivityLogs(onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repo.clearActivityLogs(_activeActor.value))
        }
    }

    fun recordEvent(action: String, target: String, details: String, severity: String = "INFO") {
        viewModelScope.launch {
            repo.logAction(_activeActor.value, action, target, details, severity)
        }
    }

    fun setAllowGuestEditors(allowed: Boolean) {
        viewModelScope.launch {
            if (_activeActor.value.isOwner) {
                settingsRepo.setAllowGuestEditors(allowed)
                repo.logAction(
                    _activeActor.value,
                    "SYSTEM_SETTING_UPDATED",
                    "allowGuestEditors",
                    "Guest editor access set to $allowed",
                    "SECURITY"
                )
            }
        }
    }

    fun setLanguage(language: StudioLanguage) {
        viewModelScope.launch { settingsRepo.setLanguage(language) }
    }

    fun setStorageWarnThresholdPct(pct: Int) {
        viewModelScope.launch { settingsRepo.setStorageWarnThresholdPct(pct) }
    }

    fun clearCacheFiles(onDone: (Long) -> Unit) {
        viewModelScope.launch {
            val freed = BitmapUtils.clearFileCache(getApplication())
            refreshStorageMetrics()
            repo.logAction(
                _activeActor.value,
                "CACHE_CLEARED",
                "app_cache",
                "Freed ${BitmapUtils.formatBytes(freed)} cache files"
            )
            onDone(freed)
        }
    }

    fun buildRealMarkdownReport(
        projects: List<LocalProjectEntity>,
        exports: List<ExportRecordEntity>,
        logs: List<ActivityLogEntity>,
        accounts: List<StudioAccountEntity>
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val activeProjects = projects.filter { !it.isDeleted }
        val trashProjects = projects.filter { it.isDeleted }
        val byEditor = activeProjects.groupBy { it.editorType }
        val totalExportBytes = exports.sumOf { it.byteSize }
        val securityEvents = logs.count { it.severity == "SECURITY" }
        val adminCount = accounts.count { it.role == StudioRole.ADMIN.name }
        val activeAdmins = accounts.count { it.role == StudioRole.ADMIN.name && it.isActive }
        val metrics = _storageMetrics.value

        return buildString {
            appendLine("# zChiLucxs Studio — Operational Report")
            appendLine("Generated: ${fmt.format(Date())}")
            appendLine("Generated by: ${_activeActor.value.displayName} (@${_activeActor.value.username}, ${_activeActor.value.role.label})")
            appendLine()
            appendLine("## 1. Account Summary")
            appendLine("- Owner Configured: ${accounts.any { it.role == StudioRole.OWNER.name }}")
            appendLine("- Admin Accounts: $adminCount total ($activeAdmins active)")
            appendLine("- Active Login Sessions: ${activeSessions.value.size}")
            appendLine()
            appendLine("## 2. Project Summary")
            appendLine("- Active Projects: ${activeProjects.size}")
            appendLine("- Favorites: ${activeProjects.count { it.isFavorite }}")
            appendLine("- In Trash: ${trashProjects.size}")
            byEditor.forEach { (type, list) ->
                appendLine("  - $type: ${list.size}")
            }
            appendLine()
            appendLine("## 3. Export & Storage Metrics")
            appendLine("- Recorded Exports: ${exports.size} (${BitmapUtils.formatBytes(totalExportBytes)} total)")
            appendLine("- Cache Usage: ${BitmapUtils.formatBytes(metrics.cacheBytes)}")
            appendLine("- Thumbnails & App Data: ${BitmapUtils.formatBytes(metrics.thumbnailsBytes + metrics.databaseBytes)}")
            appendLine("- Device Free Storage: ${BitmapUtils.formatBytes(metrics.availableDeviceBytes)} / ${BitmapUtils.formatBytes(metrics.totalDeviceBytes)}")
            appendLine()
            appendLine("## 4. Recent Audit & Security Events (Last 15)")
            appendLine("- Total Security Events Logged: $securityEvents")
            logs.take(15).forEach { log ->
                appendLine("- [${fmt.format(Date(log.timestampMillis))}] (${log.severity}) ${log.actorUsername}: ${log.action} -> ${log.target} — ${log.details}")
            }
        }
    }

    fun saveReportLocally(content: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val res = LocalBackupManager.saveReportFile(getApplication(), "zchilucxs_report", content)
            res.onSuccess { file ->
                repo.logAction(_activeActor.value, "REPORT_SAVED", file.name, "Saved Markdown report locally.")
                onResult(Result.success(file.absolutePath))
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    fun exportReportToUri(uri: Uri, content: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = LocalBackupManager.writeTextToUri(getApplication(), uri, content)
            res.onSuccess {
                repo.logAction(_activeActor.value, "REPORT_EXPORTED", "document", "Exported report via SAF.")
            }
            onResult(res)
        }
    }

    fun exportSettingsToUri(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val current = settingsRepo.settingsFlow.first()
            val res = LocalBackupManager.writeTextToUri(getApplication(), uri, current.toExportJson())
            res.onSuccess {
                repo.logAction(_activeActor.value, "SETTINGS_EXPORTED", "settings.json", "Exported workspace preferences.")
            }
            onResult(res)
        }
    }

    fun importSettingsFromUri(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val textRes = LocalBackupManager.readTextFromUri(getApplication(), uri)
            textRes.onSuccess { json ->
                if (settingsRepo.importSettingsJson(json)) {
                    repo.logAction(_activeActor.value, "SETTINGS_IMPORTED", "settings.json", "Imported workspace preferences.")
                    onResult(Result.success(Unit))
                } else {
                    onResult(Result.failure(IllegalArgumentException("Invalid settings JSON format.")))
                }
            }.onFailure { onResult(Result.failure(it)) }
        }
    }
}
