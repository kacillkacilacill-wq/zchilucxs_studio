package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.local.StudioLanguage
import com.example.data.local.StudioSettings
import com.example.data.security.ActiveActor
import com.example.data.security.AdminPermission
import com.example.data.security.StudioRole
import com.example.engine.BannerLayer
import com.example.engine.BannerProjectState
import com.example.engine.BannerRenderer
import com.example.engine.BannerTemplate
import com.example.engine.BannerTemplates
import com.example.engine.ColorEngine
import com.example.engine.PaletteHarmony
import com.example.engine.PhotoAdjustments
import com.example.engine.StickerType
import com.example.ui.viewmodel.CanvasSnapshotManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPureJvmTests {

    @Test
    fun rbacPermissions_enforceOwnerAdminAndGuestBoundaries() {
        val guest = ActiveActor.Guest
        assertFalse(guest.isOwner)
        assertFalse(guest.isAdmin)
        assertTrue(guest.hasPermission(AdminPermission.ACCESS_BANNER_MAKER))
        assertFalse(guest.hasPermission(AdminPermission.ACCESS_ACTIVITY_LOGS))

        val scopedAdmin = ActiveActor(
            accountId = "admin_1",
            username = "amy",
            displayName = "Amy",
            role = StudioRole.ADMIN,
            permissions = setOf(AdminPermission.ACCESS_DASHBOARD, AdminPermission.ACCESS_BANNER_MAKER),
            isActive = true
        )
        assertTrue(scopedAdmin.isAdmin)
        assertFalse(scopedAdmin.isOwner)
        assertTrue(scopedAdmin.hasPermission(AdminPermission.ACCESS_BANNER_MAKER))
        assertFalse(scopedAdmin.hasPermission(AdminPermission.ACCESS_PHOTO_EDITOR))
        assertFalse(scopedAdmin.hasPermission(AdminPermission.ACCESS_REPORTS))

        val inactiveAdmin = scopedAdmin.copy(isActive = false)
        assertFalse(inactiveAdmin.hasPermission(AdminPermission.ACCESS_BANNER_MAKER))

        val owner = ActiveActor(
            accountId = "owner_1",
            username = "owner",
            displayName = "Owner",
            role = StudioRole.OWNER,
            permissions = emptySet(),
            isActive = true
        )
        assertTrue(owner.isOwner)
        AdminPermission.entries.forEach { perm ->
            assertTrue(owner.hasPermission(perm))
        }
    }

    @Test
    fun snapshotManager_handlesMultiDragCommitCancelDeleteAndUndoRedo() {
        fun BannerProjectState.withLayerUpdated(id: String, transform: (BannerLayer) -> BannerLayer): BannerProjectState =
            copy(layers = layers.map { if (it.id == id) transform(it) else it })

        val initial = BannerTemplates.create(BannerTemplate.TECH_LAUNCH)
        val firstId = initial.layers.first().id
        val secondId = initial.layers.last().id
        val manager = CanvasSnapshotManager(initial)

        // Simulate multi-drag deltas then release
        manager.beginGesture()
        manager.updateLive { st -> st.withLayerUpdated(firstId) { it.copyCommon(x = 0.28f, y = 0.34f) } }
        manager.updateLive { st -> st.withLayerUpdated(firstId) { it.copyCommon(x = 0.44f, y = 0.56f) } }
        manager.commitGestureSnapshot()

        assertTrue(manager.canUndo)
        assertEquals(0.44f, manager.liveState.layers.first { it.id == firstId }.x, 0.001f)

        // Cancel gesture rolls back without corrupting history
        manager.beginGesture()
        manager.updateLive { st -> st.withLayerUpdated(secondId) { it.copyCommon(x = 0.91f, y = 0.91f) } }
        manager.cancelGesture()
        assertEquals(
            initial.layers.first { it.id == secondId }.x,
            manager.liveState.layers.first { it.id == secondId }.x,
            0.001f
        )

        // Drag second layer, commit, undo, redo, delete, undo
        manager.beginGesture()
        manager.updateLive { st -> st.withLayerUpdated(secondId) { it.copyCommon(x = 0.72f, y = 0.78f) } }
        manager.commitGestureSnapshot()

        manager.undo()
        assertEquals(0.44f, manager.liveState.layers.first { it.id == firstId }.x, 0.001f)
        assertEquals(
            initial.layers.first { it.id == secondId }.x,
            manager.liveState.layers.first { it.id == secondId }.x,
            0.001f
        )

        manager.redo()
        assertEquals(0.72f, manager.liveState.layers.first { it.id == secondId }.x, 0.001f)

        manager.pushImmediate { st -> st.copy(layers = st.layers.filterNot { it.id == firstId }) }
        assertTrue(manager.liveState.layers.none { it.id == firstId })
        manager.undo()
        assertTrue(manager.liveState.layers.any { it.id == firstId })
    }

    @Test
    fun bannerSnapComputation_snapsToCenterAndNeighborLayers() {
        val sticker = BannerLayer.StickerLayer(
            id = "s1",
            name = "Sticker",
            stickerType = StickerType.BADGE_NEW,
            x = 0.20f,
            y = 0.25f
        )
        val text = BannerLayer.TextLayer(
            id = "t1",
            name = "Headline",
            x = 0.50f,
            y = 0.75f
        )
        val snapCenter = BannerRenderer.computeSnapPosition(
            rawX = 0.505f,
            rawY = 0.254f,
            activeLayerId = "s1",
            allLayers = listOf(sticker, text),
            snapEnabled = true
        )
        assertEquals(0.50f, snapCenter.x, 0.001f)
        assertEquals(0.25f, snapCenter.y, 0.001f)
        assertTrue(snapCenter.verticalGuides.isNotEmpty())
        assertTrue(snapCenter.horizontalGuides.isNotEmpty())
    }

    @Test
    fun colorEngine_presetsAndBannerLayerDuplicate_preserveSafeBounds() {
        assertTrue(ColorEngine.PresetStudioColors.isNotEmpty())
        assertTrue(ColorEngine.PresetStudioColors.any { it.second.equals("#2563EB", ignoreCase = true) })

        val original = BannerLayer.TextLayer(
            id = "orig_1",
            name = "Hero",
            x = 0.90f,
            y = 0.90f,
            groupId = "grp_1"
        )
        val dup = original.duplicate()
        assertFalse(dup.id == original.id)
        assertTrue(dup.x <= 0.92f)
        assertTrue(dup.y <= 0.92f)
        assertEquals(null, dup.groupId)
    }

    @Test
    fun adminPermissionCsvSerialization_and_studioSettingsDefaults() {
        val perms = setOf(AdminPermission.ACCESS_DASHBOARD, AdminPermission.ACCESS_REPORTS)
        val csv = AdminPermission.serialize(perms)
        assertEquals(perms, AdminPermission.parse(csv))

        val settings = StudioSettings(language = StudioLanguage.ID)
        assertEquals(StudioLanguage.ID, settings.language)
        assertTrue(settings.allowGuestEditors)
    }
}
