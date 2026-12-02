package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalProjectDatabase
import com.example.data.local.LocalProjectEntity
import com.example.data.local.SavedPaletteEntity
import com.example.data.local.SettingsRepository
import com.example.data.local.StudioSettings
import com.example.data.security.ActiveActor
import com.example.data.security.AdminPermission
import com.example.data.security.PasswordHasher
import com.example.data.security.StudioAccountRepository
import com.example.data.security.StudioRole
import com.example.engine.BannerLayer
import com.example.engine.BannerProjectState
import com.example.engine.BannerRenderer
import com.example.engine.BannerTemplate
import com.example.engine.BannerTemplates
import com.example.engine.ColorEngine
import com.example.engine.PhotoAdjustments
import com.example.engine.PhotoProcessor
import com.example.engine.StickerType
import com.example.data.local.LocalBackupManager
import com.example.ui.viewmodel.CanvasSnapshotManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioV2FeatureTests {

    private lateinit var context: Context
    private lateinit var db: LocalProjectDatabase
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var accountRepo: StudioAccountRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, LocalProjectDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepo = SettingsRepository(context)
        accountRepo = StudioAccountRepository(
            accountDao = db.accountDao(),
            sessionDao = db.sessionDao(),
            activityLogDao = db.activityLogDao(),
            settingsRepo = settingsRepo
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun passwordHasher_usesRandomSaltsAndVerifiesCorrectly() {
        val h1 = PasswordHasher.hashPassword("SecretOwnerPass#99")
        val h2 = PasswordHasher.hashPassword("SecretOwnerPass#99")

        assertNotEquals(h1.saltBase64, h2.saltBase64)
        assertNotEquals(h1.hashBase64, h2.hashBase64)
        assertTrue(PasswordHasher.verifyPassword("SecretOwnerPass#99", h1.hashBase64, h1.saltBase64))
        assertTrue(PasswordHasher.verifyPassword("SecretOwnerPass#99", h2.hashBase64, h2.saltBase64))
        assertFalse(PasswordHasher.verifyPassword("WrongPassword", h1.hashBase64, h1.saltBase64))
    }

    @Test
    fun rbac_ownerClaimOnce_and_adminCannotEscalateOrRevokeOwner() = runBlocking {
        val ownerRes = accountRepo.claimOwnerAccount(
            username = "owner_zchi",
            displayName = "Chief Owner",
            password = "OwnerStrongPassword1!"
        )
        assertTrue(ownerRes.isSuccess)
        val owner = ownerRes.getOrThrow()
        assertEquals(StudioRole.OWNER, owner.role)

        // Second owner claim must fail
        val secondClaim = accountRepo.claimOwnerAccount(
            username = "attacker",
            displayName = "Attacker",
            password = "AnotherPassword1!"
        )
        assertTrue(secondClaim.isFailure)

        // Owner creates a scoped Admin
        val adminRes = accountRepo.createAdmin(
            actor = owner,
            username = "editor_amy",
            displayName = "Amy Editor",
            password = "AdminPass#2026",
            permissions = setOf(
                AdminPermission.ACCESS_DASHBOARD,
                AdminPermission.ACCESS_BANNER_MAKER
            )
        )
        assertTrue(adminRes.isSuccess)
        val adminEntity = adminRes.getOrThrow()

        // Admin signs in and has restricted permissions
        val adminLogin = accountRepo.login("editor_amy", "AdminPass#2026")
        assertTrue(adminLogin.isSuccess)
        val adminActor = adminLogin.getOrThrow()
        assertEquals(StudioRole.ADMIN, adminActor.role)
        assertTrue(adminActor.hasPermission(AdminPermission.ACCESS_BANNER_MAKER))
        assertFalse(adminActor.hasPermission(AdminPermission.ACCESS_PHOTO_EDITOR))

        // Admin cannot create, update, or revoke accounts (including Owner)
        val createAttempt = accountRepo.createAdmin(
            actor = adminActor,
            username = "rogue_admin",
            displayName = "Rogue",
            password = "RoguePass123",
            permissions = AdminPermission.entries.toSet()
        )
        assertTrue(createAttempt.isFailure)

        val revokeOwnerAttempt = accountRepo.revokeAdmin(adminActor, owner.accountId)
        assertTrue(revokeOwnerAttempt.isFailure)

        // Even Owner cannot delete/revoke Owner via revokeAdmin
        val ownerSelfRevoke = accountRepo.revokeAdmin(owner, owner.accountId)
        assertTrue(ownerSelfRevoke.isFailure)

        // Owner disables Admin -> Admin can no longer log in
        val disableRes = accountRepo.updateAdmin(
            actor = owner,
            adminId = adminEntity.id,
            newDisplayName = "Amy Editor",
            newPermissions = setOf(AdminPermission.ACCESS_DASHBOARD),
            isActive = false
        )
        assertTrue(disableRes.isSuccess)

        val blockedLogin = accountRepo.login("editor_amy", "AdminPass#2026")
        assertTrue(blockedLogin.isFailure)

        // Activity logs captured real security events
        val logs = db.activityLogDao().observeRecent().first()
        assertTrue(logs.any { it.action == "OWNER_CLAIMED" })
        assertTrue(logs.any { it.action == "ADMIN_CREATED" })
        assertTrue(logs.any { it.action == "PERMISSION_DENIED" })
        assertTrue(logs.any { it.action == "ADMIN_DISABLED" })
    }

    @Test
    fun loginLockout_blocksAccountAfterFiveFailedAttempts() = runBlocking {
        accountRepo.claimOwnerAccount("locktest", "Lock Owner", "ValidPass123").getOrThrow()

        repeat(4) {
            val res = accountRepo.login("locktest", "BadPass$it")
            assertTrue(res.isFailure)
        }
        val fifthFail = accountRepo.login("locktest", "BadPass5")
        assertTrue(fifthFail.isFailure)

        // Even the valid password should now be blocked by temporary cooldown
        val blockedEvenWithValidPass = accountRepo.login("locktest", "ValidPass123")
        assertTrue(blockedEvenWithValidPass.isFailure)
        assertTrue(blockedEvenWithValidPass.exceptionOrNull()?.message?.contains("locked", ignoreCase = true) == true)
    }

    @Test
    fun roomMigration_1_to_2_preservesExistingV1Projects() {
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper: SupportSQLiteOpenHelper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `local_projects` (
                                `id` TEXT NOT NULL,
                                `title` TEXT NOT NULL,
                                `editorType` TEXT NOT NULL,
                                `canvasWidth` INTEGER NOT NULL,
                                `canvasHeight` INTEGER NOT NULL,
                                `accentHex` TEXT NOT NULL,
                                `layerCount` INTEGER NOT NULL,
                                `summaryText` TEXT NOT NULL,
                                `payloadJson` TEXT NOT NULL,
                                `imageUriString` TEXT,
                                `updatedAtMillis` INTEGER NOT NULL,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `local_projects`
                            (`id`, `title`, `editorType`, `canvasWidth`, `canvasHeight`, `accentHex`, `layerCount`, `summaryText`, `payloadJson`, `imageUriString`, `updatedAtMillis`)
                            VALUES ('legacy_1', 'Legacy Banner', 'BANNER', 1080, 1080, '#2563EB', 3, 'Old v1 project', '{}', NULL, 1700000000000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawV1 = helper.writableDatabase
        rawV1.close()

        val migratedDb = Room.databaseBuilder(context, LocalProjectDatabase::class.java, dbName)
            .addMigrations(LocalProjectDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val loaded = migratedDb.projectDao().getById("legacy_1")
            assertNotNull(loaded)
            assertEquals("Legacy Banner", loaded?.title)
            assertEquals("General", loaded?.folder)
            assertEquals(false, loaded?.isDeleted)
            assertEquals("guest", loaded?.ownerUsername)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun snapshotManager_supportsMultiDragCommitCancelAndUndoRedo() {
        fun BannerProjectState.withLayerUpdated(id: String, transform: (BannerLayer) -> BannerLayer): BannerProjectState =
            copy(layers = layers.map { if (it.id == id) transform(it) else it })

        val initial = BannerTemplates.create(BannerTemplate.TECH_LAUNCH)
        val firstLayerId = initial.layers.first().id
        val secondLayerId = initial.layers.last().id
        val manager = CanvasSnapshotManager(initial)

        // Multi-step drag on layer 1 (simulates pointer drag deltas + lift)
        manager.beginGesture()
        manager.updateLive { st -> st.withLayerUpdated(firstLayerId) { it.copyCommon(x = 0.25f, y = 0.30f) } }
        manager.updateLive { st -> st.withLayerUpdated(firstLayerId) { it.copyCommon(x = 0.42f, y = 0.55f) } }
        manager.commitGestureSnapshot()

        assertTrue(manager.canUndo)
        assertEquals(0.42f, manager.liveState.layers.first { it.id == firstLayerId }.x, 0.001f)

        // Cancelled gesture rolls back cleanly to committed state
        manager.beginGesture()
        manager.updateLive { st -> st.withLayerUpdated(secondLayerId) { it.copyCommon(x = 0.88f, y = 0.88f) } }
        manager.cancelGesture()
        assertEquals(initial.layers.first { it.id == secondLayerId }.x, manager.liveState.layers.first { it.id == secondLayerId }.x, 0.001f)

        // Drag again on layer 2, commit, then undo & redo
        manager.beginGesture()
        manager.updateLive { st -> st.withLayerUpdated(secondLayerId) { it.copyCommon(x = 0.72f, y = 0.76f) } }
        manager.commitGestureSnapshot()

        manager.undo()
        assertEquals(0.42f, manager.liveState.layers.first { it.id == firstLayerId }.x, 0.001f)
        assertEquals(initial.layers.first { it.id == secondLayerId }.x, manager.liveState.layers.first { it.id == secondLayerId }.x, 0.001f)

        manager.redo()
        assertEquals(0.72f, manager.liveState.layers.first { it.id == secondLayerId }.x, 0.001f)

        // Deleting layer immediately must not leave orphaned null state
        manager.pushImmediate { st -> st.copy(layers = st.layers.filterNot { it.id == firstLayerId }) }
        assertTrue(manager.liveState.layers.none { it.id == firstLayerId })
        manager.undo()
        assertTrue(manager.liveState.layers.any { it.id == firstLayerId })
    }

    @Test
    fun bannerRenderer_snapsToCenterAndRendersStickersSafely() {
        val state = BannerTemplates.create(BannerTemplate.BLANK).copy(
            layers = listOf(
                BannerLayer.StickerLayer(
                    name = "Promo Sticker",
                    stickerType = StickerType.BADGE_SALE,
                    x = 0.505f,
                    y = 0.495f,
                    widthFraction = 0.35f,
                    heightFraction = 0.14f
                )
            )
        )
        val stickerId = state.layers.first().id
        val snap = BannerRenderer.computeSnapPosition(
            rawX = 0.506f,
            rawY = 0.494f,
            activeLayerId = stickerId,
            allLayers = state.layers,
            snapEnabled = true
        )
        assertEquals(0.5f, snap.x, 0.001f)
        assertEquals(0.5f, snap.y, 0.001f)

        // Should safely render even with tiny/zero requested dimensions (clamped internally)
        val bmp = BannerRenderer.render(
            context = context,
            state = state,
            targetWidth = 0,
            targetHeight = 0,
            showEditorGrid = true,
            selectedLayerId = stickerId,
            activeSnapGuides = snap
        )
        assertTrue(bmp.width >= 128)
        assertTrue(bmp.height >= 128)
        bmp.recycle()
    }

    @Test
    fun photoProcessor_and_colorEngine_processBitmapsLocally(): Unit = runBlocking {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(37, 99, 235))
        }
        val adj = PhotoAdjustments(
            curveShadows = 20f,
            curveMidtones = 15f,
            curveHighlights = -10f,
            hslHueShift = 25f,
            perspectiveH = 0.12f,
            duotoneEnabled = true,
            watermarkText = "zChiLucxs Studio"
        )
        val processed = PhotoProcessor.apply(src, adj, isPreview = false)
        assertTrue(processed.width > 0 && processed.height > 0)

        val extracted = ColorEngine.extractPaletteFromBitmap(src, maxColors = 4)
        assertTrue(extracted.isNotEmpty())
        src.recycle()
        processed.recycle()
    }

    @Test
    fun localBackupManager_fullBackupRoundTripPreservesProjectsAndPalettes() {
        val project = LocalProjectEntity(
            id = "proj_backup_1",
            title = "Summer Launch Banner",
            editorType = "BANNER",
            canvasWidth = 1080,
            canvasHeight = 1080,
            accentHex = "#2563EB",
            layerCount = 4,
            summaryText = "1080x1080 • 4 layers",
            payloadJson = BannerTemplates.create(BannerTemplate.TECH_LAUNCH).toJson(),
            imageUriString = null,
            updatedAtMillis = 1700000000000L,
            folder = "Campaigns",
            isFavorite = true,
            ownerUsername = "owner_zchi"
        )
        val palette = SavedPaletteEntity(
            id = "pal_1",
            name = "Cobalt Pulse",
            colorsCsv = "#0B0F17,#2563EB,#3B82F6",
            harmonyName = "TRIADIC",
            createdAtMillis = 1700000000000L
        )
        val json = LocalBackupManager.exportFullBackupJson(
            projects = listOf(project),
            palettes = listOf(palette),
            settings = StudioSettings()
        )
        val parsed = LocalBackupManager.parseFullBackupJson(json, ownerUsername = "owner_zchi")
        assertNotNull(parsed)
        assertEquals(1, parsed!!.first.size)
        assertEquals(1, parsed.second.size)
        assertEquals("Summer Launch Banner", parsed.first.first().title)
        assertEquals("Campaigns", parsed.first.first().folder)
        assertTrue(parsed.first.first().isFavorite)
        assertEquals("Cobalt Pulse", parsed.second.first().name)
    }
}
