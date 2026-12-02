package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoFilter
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.security.ActiveActor
import com.example.data.security.AdminPermission
import com.example.data.security.StudioRole

object AppRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_PHOTO_EDITOR = "photo_editor"
    const val ROUTE_BANNER_MAKER = "banner_maker"
    const val ROUTE_TEXT_STUDIO = "text_studio"
    const val ROUTE_BACKGROUND_STUDIO = "background_studio"
    const val ROUTE_COLOR_STUDIO = "color_studio"
    const val ROUTE_IMAGE_TOOLS = "image_tools"
    const val ROUTE_PROJECTS = "projects"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_OWNER_DASHBOARD = "owner_dashboard"
    const val ROUTE_ADMIN_DASHBOARD = "admin_dashboard"
}

enum class StudioDestination(
    val route: String,
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val requiredPermission: AdminPermission? = null
) {
    DASHBOARD(
        route = AppRoutes.ROUTE_DASHBOARD,
        title = "Dashboard",
        shortLabel = "Home",
        subtitle = "Studio overview & templates",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        requiredPermission = AdminPermission.ACCESS_DASHBOARD
    ),
    PHOTO_EDITOR(
        route = AppRoutes.ROUTE_PHOTO_EDITOR,
        title = "Photo Editor",
        shortLabel = "Photo",
        subtitle = "Light, color, curves, perspective & FX",
        selectedIcon = Icons.Filled.PhotoFilter,
        unselectedIcon = Icons.Outlined.PhotoFilter,
        requiredPermission = AdminPermission.ACCESS_PHOTO_EDITOR
    ),
    BANNER_MAKER(
        route = AppRoutes.ROUTE_BANNER_MAKER,
        title = "Banner Maker",
        shortLabel = "Banner",
        subtitle = "Multi-layer canvas, stickers, groups & snap",
        selectedIcon = Icons.Filled.AutoAwesomeMosaic,
        unselectedIcon = Icons.Outlined.AutoAwesomeMosaic,
        requiredPermission = AdminPermission.ACCESS_BANNER_MAKER
    ),
    TEXT_STUDIO(
        route = AppRoutes.ROUTE_TEXT_STUDIO,
        title = "Text Studio",
        shortLabel = "Text",
        subtitle = "8 fonts, presets, multi-text & curved arc",
        selectedIcon = Icons.Filled.TextFields,
        unselectedIcon = Icons.Outlined.TextFields,
        requiredPermission = AdminPermission.ACCESS_TEXT_STUDIO
    ),
    BACKGROUND_STUDIO(
        route = AppRoutes.ROUTE_BACKGROUND_STUDIO,
        title = "Background Studio",
        shortLabel = "Backdrop",
        subtitle = "Solid, gradient, pattern, texture & alpha",
        selectedIcon = Icons.Filled.Layers,
        unselectedIcon = Icons.Outlined.Layers,
        requiredPermission = AdminPermission.ACCESS_BACKGROUND_STUDIO
    ),
    COLOR_STUDIO(
        route = AppRoutes.ROUTE_COLOR_STUDIO,
        title = "Color Studio",
        shortLabel = "Color",
        subtitle = "Color wheel, extractor, palettes & duotone",
        selectedIcon = Icons.Filled.Palette,
        unselectedIcon = Icons.Outlined.Palette,
        requiredPermission = AdminPermission.ACCESS_COLOR_STUDIO
    ),
    IMAGE_TOOLS(
        route = AppRoutes.ROUTE_IMAGE_TOOLS,
        title = "Image Tools",
        shortLabel = "Tools",
        subtitle = "Batch converter, crop, compare & history",
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
        requiredPermission = AdminPermission.ACCESS_IMAGE_TOOLS
    ),
    PROJECTS(
        route = AppRoutes.ROUTE_PROJECTS,
        title = "My Projects",
        shortLabel = "Projects",
        subtitle = "Folders, trash, JSON backup & cloud sync",
        selectedIcon = Icons.Filled.FolderSpecial,
        unselectedIcon = Icons.Outlined.FolderSpecial,
        requiredPermission = AdminPermission.ACCESS_PROJECT_MANAGEMENT
    ),
    OWNER_DASHBOARD(
        route = AppRoutes.ROUTE_OWNER_DASHBOARD,
        title = "Owner Console",
        shortLabel = "Owner",
        subtitle = "Highest authority, Admins, security & logs",
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security,
        requiredPermission = null
    ),
    ADMIN_DASHBOARD(
        route = AppRoutes.ROUTE_ADMIN_DASHBOARD,
        title = "Admin Console",
        shortLabel = "Admin",
        subtitle = "Role tools, reports & activity workspace",
        selectedIcon = Icons.Filled.AdminPanelSettings,
        unselectedIcon = Icons.Outlined.AdminPanelSettings,
        requiredPermission = null
    ),
    SETTINGS(
        route = AppRoutes.ROUTE_SETTINGS,
        title = "Settings",
        shortLabel = "Settings",
        subtitle = "Account, theme, storage & JSON backup",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        requiredPermission = AdminPermission.ACCESS_SETTINGS
    );

    fun isVisibleFor(actor: ActiveActor, allowGuestEditors: Boolean): Boolean {
        return when (this) {
            OWNER_DASHBOARD -> actor.isOwner
            ADMIN_DASHBOARD -> actor.role == StudioRole.ADMIN
            DASHBOARD, SETTINGS -> true
            PROJECTS -> when (actor.role) {
                StudioRole.OWNER -> true
                StudioRole.ADMIN -> actor.hasPermission(AdminPermission.ACCESS_PROJECT_MANAGEMENT)
                StudioRole.GUEST -> true
            }
            else -> when (actor.role) {
                StudioRole.OWNER -> true
                StudioRole.ADMIN -> requiredPermission == null || actor.hasPermission(requiredPermission)
                StudioRole.GUEST -> allowGuestEditors
            }
        }
    }

    companion object {
        fun fromRoute(route: String?): StudioDestination =
            entries.firstOrNull { it.route == route } ?: DASHBOARD
    }
}
