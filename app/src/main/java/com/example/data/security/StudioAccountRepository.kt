package com.example.data.security

import android.os.Build
import com.example.data.local.ActivityLogDao
import com.example.data.local.ActivityLogEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.StudioAccountDao
import com.example.data.local.StudioAccountEntity
import com.example.data.local.StudioSessionDao
import com.example.data.local.StudioSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Local-first Account & RBAC Repository enforcing strict Owner vs Admin separation.
 * - Zero hardcoded passwords.
 * - PBKDF2-HMAC-SHA256 salted password hashes.
 * - Only one Owner account can exist via first-run claim.
 * - Admins can ONLY be created/edited/activated/revoked by the authenticated Owner.
 */
class StudioAccountRepository(
    private val accountDao: StudioAccountDao,
    private val sessionDao: StudioSessionDao,
    private val activityLogDao: ActivityLogDao,
    private val settingsRepo: SettingsRepository
) {
    val accountsFlow: Flow<List<StudioAccountEntity>> = accountDao.observeAllAccounts()
    val hasOwnerFlow: Flow<Boolean> = accountDao.observeOwner().map { it != null }
    val activeSessionsFlow: Flow<List<StudioSessionEntity>> = sessionDao.observeActiveSessions()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = activityLogDao.observeRecent()

    suspend fun restoreActiveSession(sessionId: String): ActiveActor {
        if (sessionId.isBlank()) return ActiveActor.Guest
        val session = sessionDao.getActiveSession(sessionId) ?: return ActiveActor.Guest
        val account = accountDao.getById(session.accountId)
        if (account == null || !account.isActive) {
            sessionDao.deactivateSession(sessionId)
            settingsRepo.setActiveSessionId("")
            return ActiveActor.Guest
        }
        sessionDao.upsert(session.copy(lastActiveMillis = System.currentTimeMillis()))
        return account.toActiveActor(session.sessionId)
    }

    suspend fun claimOwnerAccount(
        username: String,
        displayName: String,
        password: String
    ): Result<ActiveActor> {
        val cleanUser = username.trim().lowercase()
        val cleanName = displayName.trim().ifBlank { "Studio Owner" }
        if (cleanUser.length < 3) return Result.failure(IllegalArgumentException("Username or email must be at least 3 characters."))
        if (password.length < 6) return Result.failure(IllegalArgumentException("Owner password must be at least 6 characters."))

        val existingOwner = accountDao.getOwnerOnce()
        if (existingOwner != null) {
            return Result.failure(IllegalStateException("An Owner account already exists and cannot be overwritten."))
        }
        val existingUsername = accountDao.getByUsername(cleanUser)
        if (existingUsername != null) {
            return Result.failure(IllegalStateException("Username is already registered."))
        }

        val now = System.currentTimeMillis()
        val hashed = PasswordHasher.hashPassword(password)
        val owner = StudioAccountEntity(
            id = "owner_${UUID.randomUUID()}",
            username = cleanUser,
            displayName = cleanName,
            role = StudioRole.OWNER.name,
            passwordHash = hashed.hashBase64,
            passwordSalt = hashed.saltBase64,
            permissionsCsv = AdminPermission.serialize(AdminPermission.entries.toSet()),
            isActive = true,
            createdAtMillis = now,
            updatedAtMillis = now,
            lastLoginMillis = now
        )
        accountDao.upsert(owner)
        val session = createSessionFor(owner)
        logAction(
            actor = owner.toActiveActor(session.sessionId),
            action = "OWNER_CLAIMED",
            target = owner.username,
            details = "Primary Owner account claimed and initialized.",
            severity = "SECURITY"
        )
        return Result.success(owner.toActiveActor(session.sessionId))
    }

    suspend fun login(username: String, password: String): Result<ActiveActor> {
        val cleanUser = username.trim().lowercase()
        if (cleanUser.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Username and password are required."))
        }

        val account = accountDao.getByUsername(cleanUser)
            ?: run {
                logAction(
                    actor = ActiveActor.Guest,
                    action = "LOGIN_FAILED",
                    target = cleanUser,
                    details = "Unknown username attempted login.",
                    severity = "SECURITY"
                )
                return Result.failure(IllegalArgumentException("Invalid username or password."))
            }

        val now = System.currentTimeMillis()
        if (account.lockedUntilMillis > now) {
            val secs = ((account.lockedUntilMillis - now) / 1000L).coerceAtLeast(1L)
            return Result.failure(IllegalStateException("Account temporarily locked due to failed attempts. Try again in ${secs}s."))
        }

        if (!account.isActive) {
            logAction(
                actor = ActiveActor.Guest,
                action = "LOGIN_BLOCKED_INACTIVE",
                target = account.username,
                details = "Disabled account attempted login.",
                severity = "SECURITY"
            )
            return Result.failure(IllegalStateException("This Admin account has been disabled by the Owner."))
        }

        val verified = PasswordHasher.verifyPassword(password, account.passwordHash, account.passwordSalt)
        if (!verified) {
            val attempts = account.failedAttempts + 1
            val lockUntil = if (attempts >= 5) now + 30_000L else 0L
            accountDao.upsert(account.copy(failedAttempts = attempts, lockedUntilMillis = lockUntil, updatedAtMillis = now))
            logAction(
                actor = ActiveActor.Guest,
                action = "LOGIN_FAILED",
                target = account.username,
                details = if (lockUntil > 0L) "5 failed attempts — 30s security cooldown activated." else "Incorrect password attempt #$attempts.",
                severity = "SECURITY"
            )
            return Result.failure(
                IllegalArgumentException(
                    if (lockUntil > 0L) "Too many failed attempts. Locked for 30 seconds." else "Invalid username or password."
                )
            )
        }

        val updated = account.copy(
            failedAttempts = 0,
            lockedUntilMillis = 0L,
            lastLoginMillis = now,
            updatedAtMillis = now
        )
        accountDao.upsert(updated)
        val session = createSessionFor(updated)
        val actor = updated.toActiveActor(session.sessionId)
        logAction(
            actor = actor,
            action = "LOGIN_SUCCESS",
            target = updated.username,
            details = "${actor.role.label} signed in successfully.",
            severity = "INFO"
        )
        return Result.success(actor)
    }

    suspend fun logout(actor: ActiveActor) {
        actor.sessionId?.let { sessionDao.deactivateSession(it) }
        settingsRepo.setActiveSessionId("")
        if (actor.role != StudioRole.GUEST) {
            logAction(
                actor = actor,
                action = "LOGOUT",
                target = actor.username,
                details = "${actor.role.label} ended active session.",
                severity = "INFO"
            )
        }
    }

    suspend fun createAdmin(
        actor: ActiveActor,
        username: String,
        displayName: String,
        password: String,
        permissions: Set<AdminPermission>
    ): Result<StudioAccountEntity> {
        if (!actor.isOwner) {
            logDenied(actor, "CREATE_ADMIN", username)
            return Result.failure(SecurityException("Only the Owner can create Admin accounts."))
        }
        val cleanUser = username.trim().lowercase()
        val cleanName = displayName.trim().ifBlank { cleanUser }
        if (cleanUser.length < 3) return Result.failure(IllegalArgumentException("Username must be at least 3 characters."))
        if (password.length < 6) return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        if (accountDao.getByUsername(cleanUser) != null) {
            return Result.failure(IllegalStateException("Username '$cleanUser' already exists."))
        }

        val now = System.currentTimeMillis()
        val hashed = PasswordHasher.hashPassword(password)
        val admin = StudioAccountEntity(
            id = "admin_${UUID.randomUUID()}",
            username = cleanUser,
            displayName = cleanName,
            role = StudioRole.ADMIN.name,
            passwordHash = hashed.hashBase64,
            passwordSalt = hashed.saltBase64,
            permissionsCsv = AdminPermission.serialize(permissions),
            isActive = true,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        accountDao.upsert(admin)
        logAction(
            actor = actor,
            action = "ADMIN_CREATED",
            target = admin.username,
            details = "Created Admin with ${permissions.size} permissions.",
            severity = "SECURITY"
        )
        return Result.success(admin)
    }

    suspend fun updateAdmin(
        actor: ActiveActor,
        adminId: String,
        newDisplayName: String,
        newPermissions: Set<AdminPermission>,
        isActive: Boolean,
        newPasswordOptional: String? = null
    ): Result<Unit> {
        if (!actor.isOwner) {
            logDenied(actor, "UPDATE_ADMIN", adminId)
            return Result.failure(SecurityException("Only the Owner can edit Admin accounts or permissions."))
        }
        val target = accountDao.getById(adminId)
            ?: return Result.failure(IllegalArgumentException("Account not found."))
        if (target.role == StudioRole.OWNER.name) {
            return Result.failure(SecurityException("Owner role cannot be modified via Admin Management."))
        }

        var updated = target.copy(
            displayName = newDisplayName.trim().ifBlank { target.displayName },
            permissionsCsv = AdminPermission.serialize(newPermissions),
            isActive = isActive,
            updatedAtMillis = System.currentTimeMillis()
        )
        if (!newPasswordOptional.isNullOrBlank()) {
            if (newPasswordOptional.length < 6) {
                return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
            }
            val hashed = PasswordHasher.hashPassword(newPasswordOptional)
            updated = updated.copy(passwordHash = hashed.hashBase64, passwordSalt = hashed.saltBase64)
        }
        accountDao.upsert(updated)
        if (!isActive) {
            sessionDao.deactivateSessionsForAccount(target.id)
        }
        logAction(
            actor = actor,
            action = if (isActive) "ADMIN_UPDATED" else "ADMIN_DISABLED",
            target = updated.username,
            details = "Active=$isActive, permissions=${newPermissions.size}",
            severity = "SECURITY"
        )
        return Result.success(Unit)
    }

    suspend fun revokeAdmin(actor: ActiveActor, adminId: String): Result<Unit> {
        if (!actor.isOwner) {
            logDenied(actor, "REVOKE_ADMIN", adminId)
            return Result.failure(SecurityException("Only the Owner can revoke Admin accounts."))
        }
        val target = accountDao.getById(adminId)
            ?: return Result.failure(IllegalArgumentException("Admin not found."))
        if (target.role == StudioRole.OWNER.name) {
            logDenied(actor, "DELETE_OWNER_BLOCKED", target.username)
            return Result.failure(SecurityException("Owner account cannot be deleted or revoked."))
        }
        sessionDao.deactivateSessionsForAccount(adminId)
        accountDao.deleteAdminById(adminId)
        logAction(
            actor = actor,
            action = "ADMIN_REVOKED",
            target = target.username,
            details = "Admin access permanently revoked.",
            severity = "SECURITY"
        )
        return Result.success(Unit)
    }

    suspend fun updateOwnProfile(
        actor: ActiveActor,
        newDisplayName: String,
        newUsername: String
    ): Result<ActiveActor> {
        if (actor.role == StudioRole.GUEST) {
            return Result.failure(IllegalStateException("Sign in first to update profile."))
        }
        val account = accountDao.getById(actor.accountId)
            ?: return Result.failure(IllegalStateException("Account record not found."))
        val cleanName = newDisplayName.trim().ifBlank { account.displayName }
        val cleanUser = newUsername.trim().lowercase().ifBlank { account.username }
        if (cleanUser != account.username && accountDao.getByUsername(cleanUser) != null) {
            return Result.failure(IllegalStateException("Username is already in use."))
        }
        val updated = account.copy(
            displayName = cleanName,
            username = cleanUser,
            updatedAtMillis = System.currentTimeMillis()
        )
        accountDao.upsert(updated)
        logAction(
            actor = actor,
            action = "PROFILE_UPDATED",
            target = updated.username,
            details = "Updated display name to ${updated.displayName}.",
            severity = "INFO"
        )
        return Result.success(updated.toActiveActor(actor.sessionId))
    }

    suspend fun changeOwnPassword(
        actor: ActiveActor,
        currentPassword: String,
        newPassword: String
    ): Result<Unit> {
        if (actor.role == StudioRole.GUEST) {
            return Result.failure(IllegalStateException("Guest accounts have no password."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val account = accountDao.getById(actor.accountId)
            ?: return Result.failure(IllegalStateException("Account not found."))
        if (!PasswordHasher.verifyPassword(currentPassword, account.passwordHash, account.passwordSalt)) {
            logAction(
                actor = actor,
                action = "PASSWORD_CHANGE_FAILED",
                target = account.username,
                details = "Incorrect current password supplied.",
                severity = "SECURITY"
            )
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        val hashed = PasswordHasher.hashPassword(newPassword)
        accountDao.upsert(
            account.copy(
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        logAction(
            actor = actor,
            action = "PASSWORD_CHANGED",
            target = account.username,
            details = "Account password rotated securely (PBKDF2-SHA256).",
            severity = "SECURITY"
        )
        return Result.success(Unit)
    }

    suspend fun terminateSession(actor: ActiveActor, sessionId: String): Result<Unit> {
        if (!actor.isOwner && actor.sessionId != sessionId) {
            logDenied(actor, "TERMINATE_SESSION", sessionId)
            return Result.failure(SecurityException("Insufficient permissions to terminate another user's session."))
        }
        sessionDao.deactivateSession(sessionId)
        if (actor.sessionId == sessionId) {
            settingsRepo.setActiveSessionId("")
        }
        logAction(
            actor = actor,
            action = "SESSION_TERMINATED",
            target = sessionId.take(8),
            details = "Active session invalidated.",
            severity = "SECURITY"
        )
        return Result.success(Unit)
    }

    suspend fun terminateAllSessions(actor: ActiveActor): Result<Unit> {
        if (!actor.isOwner) {
            logDenied(actor, "TERMINATE_ALL_SESSIONS", "all")
            return Result.failure(SecurityException("Only the Owner can terminate all sessions."))
        }
        sessionDao.deactivateAll()
        settingsRepo.setActiveSessionId("")
        logAction(
            actor = actor,
            action = "ALL_SESSIONS_TERMINATED",
            target = "all",
            details = "Owner revoked all active login sessions.",
            severity = "SECURITY"
        )
        return Result.success(Unit)
    }

    suspend fun clearActivityLogs(actor: ActiveActor): Result<Unit> {
        if (!actor.isOwner) {
            logDenied(actor, "CLEAR_LOGS", "activity_logs")
            return Result.failure(SecurityException("Only the Owner can clear audit logs."))
        }
        activityLogDao.clearAll()
        logAction(
            actor = actor,
            action = "LOGS_CLEARED",
            target = "activity_logs",
            details = "Owner cleared previous audit history.",
            severity = "SECURITY"
        )
        return Result.success(Unit)
    }

    suspend fun logAction(
        actor: ActiveActor,
        action: String,
        target: String,
        details: String,
        severity: String = "INFO"
    ) {
        activityLogDao.insert(
            ActivityLogEntity(
                id = UUID.randomUUID().toString(),
                actorId = actor.accountId,
                actorUsername = actor.username,
                actorRole = actor.role.name,
                action = action,
                target = target,
                details = details,
                severity = severity,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    private suspend fun logDenied(actor: ActiveActor, action: String, target: String) {
        logAction(
            actor = actor,
            action = "PERMISSION_DENIED",
            target = "$action:$target",
            details = "Blocked unauthorized action by ${actor.username} (${actor.role.label}).",
            severity = "SECURITY"
        )
    }

    private suspend fun createSessionFor(account: StudioAccountEntity): StudioSessionEntity {
        val now = System.currentTimeMillis()
        val label = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".trim().ifBlank { "Android Studio Device" }
        val session = StudioSessionEntity(
            sessionId = UUID.randomUUID().toString(),
            accountId = account.id,
            username = account.username,
            role = account.role,
            deviceLabel = label,
            createdAtMillis = now,
            lastActiveMillis = now,
            isActive = true
        )
        sessionDao.upsert(session)
        settingsRepo.setActiveSessionId(session.sessionId)
        return session
    }

    private fun StudioAccountEntity.toActiveActor(sessionId: String?): ActiveActor {
        val parsedRole = StudioRole.fromRaw(role)
        val perms = if (parsedRole == StudioRole.OWNER) {
            AdminPermission.entries.toSet()
        } else {
            AdminPermission.parse(permissionsCsv)
        }
        return ActiveActor(
            accountId = id,
            username = username,
            displayName = displayName,
            role = parsedRole,
            permissions = perms,
            isActive = isActive,
            sessionId = sessionId
        )
    }
}
