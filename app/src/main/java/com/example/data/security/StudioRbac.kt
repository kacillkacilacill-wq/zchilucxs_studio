package com.example.data.security

enum class StudioRole(val label: String) {
    GUEST("Guest"),
    ADMIN("Admin"),
    OWNER("Owner");

    companion object {
        fun fromRaw(raw: String?): StudioRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GUEST
    }
}

enum class AdminPermission(
    val label: String,
    val description: String
) {
    ACCESS_DASHBOARD("Dashboard", "View studio overview and templates"),
    ACCESS_PHOTO_EDITOR("Photo Editor", "Use lighting, color, FX, crop & frame tools"),
    ACCESS_BANNER_MAKER("Banner Maker", "Edit multi-layer banners and posters"),
    ACCESS_TEXT_STUDIO("Text Studio", "Create typography, curved text & presets"),
    ACCESS_BACKGROUND_STUDIO("Background Studio", "Generate gradients, patterns & textures"),
    ACCESS_COLOR_STUDIO("Color Studio", "Pick colors, extract palettes & duotone"),
    ACCESS_IMAGE_TOOLS("Image Tools", "Convert, compress, resize & inspect images"),
    ACCESS_PROJECT_MANAGEMENT("Project Management", "Create, rename, organize, duplicate & delete projects"),
    ACCESS_REPORTS("Reports", "View and export workspace analytics reports"),
    ACCESS_ACTIVITY_LOGS("Activity Logs", "Inspect studio audit & activity history"),
    ACCESS_SETTINGS("System Settings", "Modify workspace settings and cache");

    companion object {
        val defaultAdminPermissions: Set<AdminPermission> = setOf(
            ACCESS_DASHBOARD,
            ACCESS_PHOTO_EDITOR,
            ACCESS_BANNER_MAKER,
            ACCESS_TEXT_STUDIO,
            ACCESS_BACKGROUND_STUDIO,
            ACCESS_COLOR_STUDIO,
            ACCESS_IMAGE_TOOLS,
            ACCESS_PROJECT_MANAGEMENT
        )

        fun serialize(perms: Set<AdminPermission>): String =
            perms.joinToString(",") { it.name }

        fun parse(csv: String?): Set<AdminPermission> {
            if (csv.isNullOrBlank()) return emptySet()
            return csv.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.name == token.trim() } }
                .toSet()
        }
    }
}

data class ActiveActor(
    val accountId: String,
    val username: String,
    val displayName: String,
    val role: StudioRole,
    val permissions: Set<AdminPermission>,
    val isActive: Boolean = true,
    val sessionId: String? = null
) {
    fun hasPermission(permission: AdminPermission): Boolean {
        return when (role) {
            StudioRole.OWNER -> true
            StudioRole.ADMIN -> isActive && permissions.contains(permission)
            StudioRole.GUEST -> permission in setOf(
                AdminPermission.ACCESS_DASHBOARD,
                AdminPermission.ACCESS_PHOTO_EDITOR,
                AdminPermission.ACCESS_BANNER_MAKER,
                AdminPermission.ACCESS_TEXT_STUDIO,
                AdminPermission.ACCESS_BACKGROUND_STUDIO,
                AdminPermission.ACCESS_COLOR_STUDIO,
                AdminPermission.ACCESS_IMAGE_TOOLS,
                AdminPermission.ACCESS_PROJECT_MANAGEMENT,
                AdminPermission.ACCESS_SETTINGS
            )
        }
    }

    val isOwner: Boolean get() = role == StudioRole.OWNER
    val isAdmin: Boolean get() = role == StudioRole.ADMIN

    companion object {
        val Guest = ActiveActor(
            accountId = "guest",
            username = "guest",
            displayName = "Guest User",
            role = StudioRole.GUEST,
            permissions = AdminPermission.entries.toSet()
        )
    }
}
