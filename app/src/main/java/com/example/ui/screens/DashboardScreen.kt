package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalProjectEntity
import com.example.data.security.ActiveActor
import com.example.data.security.StudioRole
import com.example.engine.BannerTemplate
import com.example.engine.ColorEngine
import com.example.ui.components.StudioRoleBadge
import com.example.ui.navigation.AppRoutes
import com.example.ui.navigation.StudioDestination

@Composable
fun DashboardScreen(
    activeActor: ActiveActor = ActiveActor.Guest,
    hasOwner: Boolean = false,
    allowGuestEditors: Boolean = true,
    isMemberSignedIn: Boolean,
    memberName: String?,
    localProjects: List<LocalProjectEntity>,
    cloudProjectCount: Int,
    exportCount: Int = 0,
    onOpenMenu: (() -> Unit)?,
    onNavigate: (String) -> Unit,
    onOpenStudioAuth: () -> Unit = {},
    onLaunchBannerTemplate: (BannerTemplate) -> Unit,
    onOpenLocalProject: (LocalProjectEntity) -> Unit
) {
    val creativeTools = listOf(
        StudioDestination.PHOTO_EDITOR,
        StudioDestination.BANNER_MAKER,
        StudioDestination.TEXT_STUDIO,
        StudioDestination.BACKGROUND_STUDIO,
        StudioDestination.COLOR_STUDIO,
        StudioDestination.IMAGE_TOOLS
    ).filter { it.isVisibleFor(activeActor, allowGuestEditors) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (onOpenMenu != null) {
                        IconButton(
                            onClick = onOpenMenu,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("dashboard_menu_button")
                        ) {
                            Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                        }
                    }
                    Image(
                        painter = painterResource(id = R.drawable.ic_zchilucxs_logo),
                        contentDescription = "zChiLucxs Studio logo",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "zChiLucxs Studio",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isMemberSignedIn) "Cloud Sync: ${memberName ?: "Member"}" else "Rp0 Small-Scale Studio Edition",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                StudioRoleBadge(
                    role = activeActor.role,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            when (activeActor.role) {
                                StudioRole.OWNER -> onNavigate(AppRoutes.ROUTE_OWNER_DASHBOARD)
                                StudioRole.ADMIN -> onNavigate(AppRoutes.ROUTE_ADMIN_DASHBOARD)
                                StudioRole.GUEST -> onOpenStudioAuth()
                            }
                        }
                        .testTag("dashboard_account_pill")
                )
            }
        }

        // Studio Console Shortcut Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (activeActor.role) {
                                StudioRole.OWNER -> Icons.Filled.Security
                                StudioRole.ADMIN -> Icons.Filled.AdminPanelSettings
                                StudioRole.GUEST -> Icons.Filled.CloudDone
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (activeActor.role) {
                                StudioRole.OWNER -> "Owner Console Active (${activeActor.displayName})"
                                StudioRole.ADMIN -> "Admin Console (${activeActor.displayName})"
                                StudioRole.GUEST -> if (hasOwner) "Owner / Admin Sign In" else "Set Up Primary Owner Account"
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = when (activeActor.role) {
                                StudioRole.OWNER -> "Manage Admins, RBAC permissions, security logs & system policy."
                                StudioRole.ADMIN -> "${activeActor.permissions.size} permissions active. View your role dashboard & reports."
                                StudioRole.GUEST -> if (hasOwner) "Guests can edit locally. Admins/Owner can sign in for management dashboards." else "Claim the sole Owner role locally with your own password (Rp0)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            when (activeActor.role) {
                                StudioRole.OWNER -> onNavigate(AppRoutes.ROUTE_OWNER_DASHBOARD)
                                StudioRole.ADMIN -> onNavigate(AppRoutes.ROUTE_ADMIN_DASHBOARD)
                                StudioRole.GUEST -> onOpenStudioAuth()
                            }
                        },
                        modifier = Modifier.testTag("dashboard_role_console_button")
                    ) {
                        Text(
                            when (activeActor.role) {
                                StudioRole.OWNER -> "Console"
                                StudioRole.ADMIN -> "Console"
                                StudioRole.GUEST -> if (hasOwner) "Sign In" else "Claim"
                            }
                        )
                    }
                }
            }
        }

        // Hero Banner Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_studio),
                        contentDescription = "zChiLucxs Studio workspace hero artwork",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE6070A10),
                                        Color(0xAA0B0F17),
                                        Color(0x402563EB)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "ALL-IN-ONE CREATIVE ENGINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Edit Photos. Craft Banners.\nExport Crisp.",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (StudioDestination.PHOTO_EDITOR.isVisibleFor(activeActor, allowGuestEditors)) {
                                    Button(
                                        onClick = { onNavigate(AppRoutes.ROUTE_PHOTO_EDITOR) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.testTag("hero_photo_cta")
                                    ) {
                                        Text("Photo Editor")
                                    }
                                }
                                if (StudioDestination.BANNER_MAKER.isVisibleFor(activeActor, allowGuestEditors)) {
                                    OutlinedButton(
                                        onClick = { onNavigate(AppRoutes.ROUTE_BANNER_MAKER) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                    ) {
                                        Text("Banner Maker")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real Workspace Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Local Projects",
                    value = "${localProjects.size}",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoutes.ROUTE_PROJECTS) }
                )
                MetricTile(
                    label = if (isMemberSignedIn) "Cloud Synced" else "Saved Exports",
                    value = if (isMemberSignedIn) "$cloudProjectCount" else "$exportCount",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onNavigate(if (isMemberSignedIn) AppRoutes.ROUTE_PROJECTS else AppRoutes.ROUTE_IMAGE_TOOLS)
                    }
                )
                MetricTile(
                    label = "Active Tools",
                    value = "${creativeTools.size}",
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoutes.ROUTE_SETTINGS) }
                )
            }
        }

        // Creative Studio Modules Grid
        item {
            Text(
                text = "Creative Studios",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(10.dp))
            if (creativeTools.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Editor access is currently restricted for Guest mode by the Owner. Sign in as Owner or Admin to edit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth >= 700.dp) 3 else 2
                    val rows = creativeTools.chunked(columns)
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEach { dest ->
                                    StudioToolCard(
                                        destination = dest,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(dest.route) }
                                    )
                                }
                                if (rowItems.size < columns) {
                                    repeat(columns - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Banner Templates Carousel
        if (StudioDestination.BANNER_MAKER.isVisibleFor(activeActor, allowGuestEditors)) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick Banner Templates", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Open Maker",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onNavigate(AppRoutes.ROUTE_BANNER_MAKER) }
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(BannerTemplate.entries.filter { it != BannerTemplate.BLANK }) { tpl ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .width(185.dp)
                                .clickable { onLaunchBannerTemplate(tpl) }
                                .testTag("template_card_${tpl.name}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        StudioDestination.BANNER_MAKER.selectedIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(tpl.label, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    tpl.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Local Projects", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "See All",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onNavigate(AppRoutes.ROUTE_PROJECTS) }
                )
            }
            Spacer(Modifier.height(10.dp))
            if (localProjects.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            StudioDestination.PROJECTS.unselectedIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "No saved drafts yet. Edit a photo or banner and tap Save to store it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    localProjects.take(3).forEach { proj ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLocalProject(proj) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(ColorEngine.parseHex(proj.accentHex))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        proj.summaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open project",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioToolCard(
    destination: StudioDestination,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("dashboard_card_${destination.route}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = destination.selectedIcon,
                    contentDescription = destination.title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = destination.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = destination.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
