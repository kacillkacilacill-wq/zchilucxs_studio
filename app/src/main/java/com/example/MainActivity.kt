package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.authStateFlow
import com.example.data.cloud.CloudProject
import com.example.data.cloud.CloudProjectRepository
import com.example.data.cloud.ProjectEditorType
import com.example.data.cloud.UiState
import com.example.data.security.ActiveActor
import com.example.data.security.StudioRole
import com.example.engine.BannerProjectState
import com.example.engine.BitmapUtils
import com.example.engine.PhotoAdjustments
import com.example.ui.components.StudioAccessDeniedCard
import com.example.ui.components.StudioAccountAuthDialog
import com.example.ui.navigation.AppRoutes
import com.example.ui.navigation.StudioDestination
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BackgroundStudioScreen
import com.example.ui.screens.BannerMakerScreen
import com.example.ui.screens.ColorStudioScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ImageToolsScreen
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TextStudioScreen
import com.example.ui.theme.ZChiLucxsTheme
import com.example.ui.viewmodel.CloudProjectsViewModel
import com.example.ui.viewmodel.StudioAccountViewModel
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZChiLucxsStudioApp()
        }
    }
}

@Composable
fun ZChiLucxsStudioApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studioViewModel: StudioViewModel = viewModel()
    val accountViewModel: StudioAccountViewModel = viewModel()
    val settings by studioViewModel.settings.collectAsStateWithLifecycle()

    // Reactive Firebase Auth state — Guest Mode works seamlessly when currentUser == null
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    // Silent Credential Manager sign-in check on startup
    LaunchedEffect(Unit) {
        val cm = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    ZChiLucxsTheme(themePreference = settings.themePreference) {
        val uid = currentUser?.uid
        if (uid != null) {
            key(uid) {
                val cloudViewModel: CloudProjectsViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            CloudProjectsViewModel(
                                repository = CloudProjectRepository(db),
                                currentUserId = uid,
                                displayName = currentUser?.displayName ?: "Studio Member",
                                email = currentUser?.email
                            )
                        }
                    }
                )
                StudioShell(
                    studioViewModel = studioViewModel,
                    accountViewModel = accountViewModel,
                    cloudViewModel = cloudViewModel,
                    isMemberSignedIn = true,
                    memberName = currentUser?.displayName ?: "Member",
                    memberEmail = currentUser?.email
                )
            }
        } else {
            StudioShell(
                studioViewModel = studioViewModel,
                accountViewModel = accountViewModel,
                cloudViewModel = null,
                isMemberSignedIn = false,
                memberName = null,
                memberEmail = null
            )
        }
    }
}

@Composable
private fun StudioShell(
    studioViewModel: StudioViewModel,
    accountViewModel: StudioAccountViewModel,
    cloudViewModel: CloudProjectsViewModel?,
    isMemberSignedIn: Boolean,
    memberName: String?,
    memberEmail: String?
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.ROUTE_DASHBOARD

    val settings by studioViewModel.settings.collectAsStateWithLifecycle()
    val allLocalProjects by studioViewModel.allLocalProjects.collectAsStateWithLifecycle()
    val localProjects by studioViewModel.localProjects.collectAsStateWithLifecycle()
    val trashProjects by studioViewModel.trashProjects.collectAsStateWithLifecycle()
    val savedPalettes by studioViewModel.savedPalettes.collectAsStateWithLifecycle()
    val exportHistory by studioViewModel.exportHistory.collectAsStateWithLifecycle()

    val activeActor by accountViewModel.activeActor.collectAsStateWithLifecycle()
    val hasOwner by accountViewModel.hasOwner.collectAsStateWithLifecycle()
    val accounts by accountViewModel.accounts.collectAsStateWithLifecycle()
    val activeSessions by accountViewModel.activeSessions.collectAsStateWithLifecycle()
    val activityLogs by accountViewModel.activityLogs.collectAsStateWithLifecycle()
    val storageMetrics by accountViewModel.storageMetrics.collectAsStateWithLifecycle()

    var showStudioAuthDialog by remember { mutableStateOf(false) }
    var studioAuthError by remember { mutableStateOf<String?>(null) }
    var studioAuthLoading by remember { mutableStateOf(false) }

    val cloudProjectsState: UiState<List<CloudProject>>? = if (cloudViewModel != null) {
        cloudViewModel.projectsState.collectAsStateWithLifecycle().value
    } else {
        null
    }

    val photoSourceBitmap by studioViewModel.photoSourceBitmap.collectAsStateWithLifecycle()
    val photoAdjustments by studioViewModel.photoAdjustments.collectAsStateWithLifecycle()
    val photoCanUndo by studioViewModel.photoCanUndo.collectAsStateWithLifecycle()
    val photoCanRedo by studioViewModel.photoCanRedo.collectAsStateWithLifecycle()

    val bannerState by studioViewModel.bannerState.collectAsStateWithLifecycle()
    val selectedBannerLayerId by studioViewModel.selectedBannerLayerId.collectAsStateWithLifecycle()
    val bannerSnapGuides by studioViewModel.bannerSnapGuides.collectAsStateWithLifecycle()
    val bannerBgBitmap by studioViewModel.bannerBgBitmap.collectAsStateWithLifecycle()
    val bannerLayerBitmaps by studioViewModel.bannerLayerBitmaps.collectAsStateWithLifecycle()
    val bannerCanUndo by studioViewModel.bannerCanUndo.collectAsStateWithLifecycle()
    val bannerCanRedo by studioViewModel.bannerCanRedo.collectAsStateWithLifecycle()

    val textState by studioViewModel.textState.collectAsStateWithLifecycle()
    val textCanUndo by studioViewModel.textCanUndo.collectAsStateWithLifecycle()
    val textCanRedo by studioViewModel.textCanRedo.collectAsStateWithLifecycle()

    val bgState by studioViewModel.bgState.collectAsStateWithLifecycle()
    val bgCustomBitmap by studioViewModel.bgCustomBitmap.collectAsStateWithLifecycle()
    val bgCanUndo by studioViewModel.bgCanUndo.collectAsStateWithLifecycle()
    val bgCanRedo by studioViewModel.bgCanRedo.collectAsStateWithLifecycle()

    val colorState by studioViewModel.colorState.collectAsStateWithLifecycle()
    val colorSampleBitmap by studioViewModel.colorSampleBitmap.collectAsStateWithLifecycle()
    val colorCanUndo by studioViewModel.colorCanUndo.collectAsStateWithLifecycle()
    val colorCanRedo by studioViewModel.colorCanRedo.collectAsStateWithLifecycle()

    val imageToolsState by studioViewModel.imageToolsState.collectAsStateWithLifecycle()
    val toolsSourceBitmap by studioViewModel.toolsSourceBitmap.collectAsStateWithLifecycle()
    val toolsCanUndo by studioViewModel.toolsCanUndo.collectAsStateWithLifecycle()
    val toolsCanRedo by studioViewModel.toolsCanRedo.collectAsStateWithLifecycle()
    val batchStatus by studioViewModel.batchStatus.collectAsStateWithLifecycle()

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        if (route != currentRoute) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val visibleDestinations = remember(activeActor, settings.allowGuestEditors) {
        StudioDestination.entries.filter { it.isVisibleFor(activeActor, settings.allowGuestEditors) }
    }

    val bottomNavDestinations = remember(visibleDestinations) {
        val core = listOf(
            StudioDestination.DASHBOARD,
            StudioDestination.PHOTO_EDITOR,
            StudioDestination.BANNER_MAKER,
            StudioDestination.IMAGE_TOOLS,
            StudioDestination.PROJECTS
        ).filter { it in visibleDestinations }
        if (core.size >= 3) core else visibleDestinations.take(5)
    }

    val recordExportWithLog: (String, com.example.engine.ExportFormat, Int, Int, Long, String, String) -> Unit =
        { name, fmt, w, h, bytes, uriStr, source ->
            studioViewModel.recordExportHistory(name, fmt, w, h, bytes, uriStr, source)
            accountViewModel.recordEvent(
                action = "EXPORT_IMAGE",
                target = name,
                details = "$source • ${fmt.label} ${w}x$h (${BitmapUtils.formatBytes(bytes)})"
            )
            accountViewModel.refreshStorageMetrics()
        }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 680.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            bottomNavDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.title
                                        )
                                    },
                                    label = {
                                        Text(
                                            dest.shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(8.dp))
                            Image(
                                painter = painterResource(id = R.drawable.ic_zchilucxs_logo),
                                contentDescription = "zChiLucxs Studio",
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(10.dp))
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                visibleDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.title
                                            )
                                        },
                                        label = { Text(dest.shortLabel, maxLines = 1) },
                                        modifier = Modifier.testTag("rail_nav_${dest.route}")
                                    )
                                }
                            }
                        }
                    }

                    val openDrawerCallback: (() -> Unit)? = if (isWideScreen) {
                        null
                    } else {
                        { scope.launch { drawerState.open() } }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.ROUTE_DASHBOARD,
                        enterTransition = { fadeIn(animationSpec = tween(200)) },
                        exitTransition = { fadeOut(animationSpec = tween(200)) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        composable(AppRoutes.ROUTE_DASHBOARD) {
                            val cloudCount = (cloudProjectsState as? UiState.Success)?.data?.size ?: 0
                            DashboardScreen(
                                activeActor = activeActor,
                                hasOwner = hasOwner,
                                allowGuestEditors = settings.allowGuestEditors,
                                isMemberSignedIn = isMemberSignedIn,
                                memberName = memberName,
                                localProjects = localProjects,
                                cloudProjectCount = cloudCount,
                                exportCount = exportHistory.size,
                                onOpenMenu = openDrawerCallback,
                                onNavigate = navigateTo,
                                onOpenStudioAuth = {
                                    studioAuthError = null
                                    showStudioAuthDialog = true
                                },
                                onLaunchBannerTemplate = { tpl ->
                                    studioViewModel.applyBannerTemplate(tpl)
                                    navigateTo(AppRoutes.ROUTE_BANNER_MAKER)
                                },
                                onOpenLocalProject = { proj ->
                                    val editorType = studioViewModel.openLocalProject(proj)
                                    navigateTo(
                                        if (editorType == ProjectEditorType.PHOTO) AppRoutes.ROUTE_PHOTO_EDITOR
                                        else AppRoutes.ROUTE_BANNER_MAKER
                                    )
                                }
                            )
                        }

                        composable(AppRoutes.ROUTE_PHOTO_EDITOR) {
                            if (StudioDestination.PHOTO_EDITOR.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                PhotoEditorScreen(
                                    sourceBitmap = photoSourceBitmap,
                                    adjustments = photoAdjustments,
                                    canUndo = photoCanUndo,
                                    canRedo = photoCanRedo,
                                    settings = settings,
                                    isMemberSignedIn = isMemberSignedIn,
                                    onOpenMenu = openDrawerCallback,
                                    onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                    onLoadPhotoUri = { uri, err -> studioViewModel.loadPhotoFromUri(uri, err) },
                                    onUpdateAdjustments = { fn -> studioViewModel.updatePhotoAdjustments(fn) },
                                    onUndo = { studioViewModel.undoPhoto() },
                                    onRedo = { studioViewModel.redoPhoto() },
                                    onReset = { studioViewModel.resetPhoto() },
                                    onSaveLocal = { title ->
                                        studioViewModel.saveLocalPhotoProject(
                                            title = title,
                                            ownerUsername = activeActor.username
                                        )
                                        accountViewModel.recordEvent("SAVE_PROJECT", title, "Photo project saved locally")
                                        accountViewModel.refreshStorageMetrics()
                                    },
                                    onSaveCloud = cloudViewModel?.let { cvm ->
                                        { title, adj, w, h ->
                                            scope.launch {
                                                val res = cvm.saveProject(
                                                    existingId = null,
                                                    title = title,
                                                    editorType = ProjectEditorType.PHOTO,
                                                    canvasWidth = w,
                                                    canvasHeight = h,
                                                    accentHex = adj.borderColorHex,
                                                    layerCount = 1,
                                                    summaryText = "Preset: ${adj.filterPreset.label} • Crop: ${adj.cropAspect.label}",
                                                    config = adj.toConfigMap()
                                                )
                                                res.onSuccess {
                                                    accountViewModel.recordEvent("SAVE_CLOUD", title, "Photo project synced to Firestore")
                                                    showMessage("Saved to Cloud Member Projects")
                                                }.onFailure { showMessage("Cloud save failed: ${it.localizedMessage}") }
                                            }
                                        }
                                    },
                                    onRecordExport = recordExportWithLog,
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Photo Editor Restricted",
                                    reason = "Your account lacks Photo Editor access.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_BANNER_MAKER) {
                            if (StudioDestination.BANNER_MAKER.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                BannerMakerScreen(
                                    bannerState = bannerState,
                                    selectedLayerId = selectedBannerLayerId,
                                    snapGuides = bannerSnapGuides,
                                    bgBitmap = bannerBgBitmap,
                                    layerBitmaps = bannerLayerBitmaps,
                                    canUndo = bannerCanUndo,
                                    canRedo = bannerCanRedo,
                                    settings = settings,
                                    isMemberSignedIn = isMemberSignedIn,
                                    onOpenMenu = openDrawerCallback,
                                    onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                    onUpdateBanner = { fn -> studioViewModel.updateBanner(fn) },
                                    onBeginGesture = { studioViewModel.beginBannerGesture() },
                                    onDragLayerLive = { id, dx, dy -> studioViewModel.dragBannerLayerLive(id, dx, dy) },
                                    onUpdateLayerLive = { id, fn -> studioViewModel.updateBannerLayerLive(id, fn) },
                                    onCommitLiveEdit = { studioViewModel.commitBannerLiveEdit() },
                                    onSelectLayer = { id -> studioViewModel.selectBannerLayer(id) },
                                    onApplyTemplate = { tpl -> studioViewModel.applyBannerTemplate(tpl) },
                                    onApplyPreset = { preset -> studioViewModel.applyCanvasPreset(preset) },
                                    onAddLayer = { layer -> studioViewModel.addBannerLayer(layer) },
                                    onDuplicateSelected = { studioViewModel.duplicateSelectedBannerLayer() },
                                    onDeleteLayer = { id -> studioViewModel.deleteBannerLayer(id) },
                                    onMoveLayerOrder = { id, d -> studioViewModel.moveBannerLayerOrder(id, d) },
                                    onToggleGroup = { id -> studioViewModel.toggleLayerGroupWithNeighbors(id) },
                                    onAlignAllCenter = { studioViewModel.alignAllLayersCenter() },
                                    onLoadBgImage = { uri, err -> studioViewModel.loadBannerBgImage(uri, err) },
                                    onAddImageLayer = { uri, lbl, err -> studioViewModel.addBannerImageLayer(uri, lbl, err) },
                                    onUndo = { studioViewModel.undoBanner() },
                                    onRedo = { studioViewModel.redoBanner() },
                                    onReset = { studioViewModel.resetBanner() },
                                    onSaveLocal = { title ->
                                        studioViewModel.saveLocalBannerProject(
                                            title = title,
                                            ownerUsername = activeActor.username
                                        )
                                        accountViewModel.recordEvent("SAVE_PROJECT", title, "Banner project saved locally")
                                        accountViewModel.refreshStorageMetrics()
                                    },
                                    onSaveCloud = cloudViewModel?.let { cvm ->
                                        { title, st ->
                                            scope.launch {
                                                val res = cvm.saveProject(
                                                    existingId = null,
                                                    title = title,
                                                    editorType = ProjectEditorType.BANNER,
                                                    canvasWidth = st.activeWidth,
                                                    canvasHeight = st.activeHeight,
                                                    accentHex = st.bgGradientEndHex,
                                                    layerCount = st.layers.size,
                                                    summaryText = "${st.preset.label} • ${st.activeWidth}×${st.activeHeight} • ${st.layers.size} layers",
                                                    config = st.toConfigMap()
                                                )
                                                res.onSuccess {
                                                    accountViewModel.recordEvent("SAVE_CLOUD", title, "Banner synced to Firestore")
                                                    showMessage("Banner synced to Cloud")
                                                }.onFailure { showMessage("Cloud sync failed: ${it.localizedMessage}") }
                                            }
                                        }
                                    },
                                    onRecordExport = recordExportWithLog,
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Banner Maker Restricted",
                                    reason = "Your account lacks Banner Maker access.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_TEXT_STUDIO) {
                            if (StudioDestination.TEXT_STUDIO.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                TextStudioScreen(
                                    state = textState,
                                    canUndo = textCanUndo,
                                    canRedo = textCanRedo,
                                    settings = settings,
                                    onOpenMenu = openDrawerCallback,
                                    onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                    onUpdate = { fn -> studioViewModel.updateTextStudio(fn) },
                                    onUndo = { studioViewModel.undoText() },
                                    onRedo = { studioViewModel.redoText() },
                                    onReset = { studioViewModel.resetText() },
                                    onSendToBannerMaker = {
                                        studioViewModel.sendTextToBannerMaker()
                                        navigateTo(AppRoutes.ROUTE_BANNER_MAKER)
                                    },
                                    onRecordExport = recordExportWithLog,
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Text Studio Restricted",
                                    reason = "Your account lacks Text Studio access.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_BACKGROUND_STUDIO) {
                            if (StudioDestination.BACKGROUND_STUDIO.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                BackgroundStudioScreen(
                                    state = bgState,
                                    customBitmap = bgCustomBitmap,
                                    canUndo = bgCanUndo,
                                    canRedo = bgCanRedo,
                                    settings = settings,
                                    onOpenMenu = openDrawerCallback,
                                    onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                    onUpdate = { fn -> studioViewModel.updateBgStudio(fn) },
                                    onLoadCustomImage = { uri, err -> studioViewModel.loadBgStudioImage(uri, err) },
                                    onUndo = { studioViewModel.undoBg() },
                                    onRedo = { studioViewModel.redoBg() },
                                    onReset = { studioViewModel.resetBg() },
                                    onRecordExport = recordExportWithLog,
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Background Studio Restricted",
                                    reason = "Your account lacks Background Studio access.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_COLOR_STUDIO) {
                            if (StudioDestination.COLOR_STUDIO.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                ColorStudioScreen(
                                    state = colorState,
                                    sampleBitmap = colorSampleBitmap,
                                    savedPalettes = savedPalettes,
                                    canUndo = colorCanUndo,
                                    canRedo = colorCanRedo,
                                    settings = settings,
                                    onOpenMenu = openDrawerCallback,
                                    onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                    onUpdate = { fn -> studioViewModel.updateColorStudio(fn) },
                                    onLoadSampleUri = { uri, err -> studioViewModel.loadColorSampleUri(uri, err) },
                                    onExtractFromPhoto = { studioViewModel.extractPaletteFromCurrentPhoto() },
                                    onSavePalette = { name, cols, harm -> studioViewModel.savePalette(name, cols, harm) },
                                    onDeletePalette = { id -> studioViewModel.deletePalette(id) },
                                    onRecordExport = recordExportWithLog,
                                    onUndo = { studioViewModel.undoColor() },
                                    onRedo = { studioViewModel.redoColor() },
                                    onReset = { studioViewModel.resetColor() },
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Color Studio Restricted",
                                    reason = "Your account lacks Color Studio access.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_IMAGE_TOOLS) {
                            if (StudioDestination.IMAGE_TOOLS.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                ImageToolsScreen(
                                    state = imageToolsState,
                                    sourceBitmap = toolsSourceBitmap,
                                    exportHistory = exportHistory,
                                    batchStatus = batchStatus,
                                    canUndo = toolsCanUndo,
                                    canRedo = toolsCanRedo,
                                    onOpenMenu = openDrawerCallback,
                                    onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                    onLoadUri = { uri, err -> studioViewModel.loadToolsUri(uri, err) },
                                    onUpdate = { fn -> studioViewModel.updateImageTools(fn) },
                                    onBatchConvert = { uris, fmt, q, pct, done ->
                                        studioViewModel.batchConvertImages(uris, fmt, q, pct) { ok, total ->
                                            accountViewModel.recordEvent("BATCH_EXPORT", "$ok/$total files", "Batch converted to ${fmt.label}")
                                            done(ok, total)
                                        }
                                    },
                                    onRecordExport = recordExportWithLog,
                                    onClearExportHistory = { studioViewModel.clearExportHistory() },
                                    onUndo = { studioViewModel.undoTools() },
                                    onRedo = { studioViewModel.redoTools() },
                                    onReset = { studioViewModel.resetTools() },
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Image Tools Restricted",
                                    reason = "Your account lacks Image Tools access.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_PROJECTS) {
                            if (StudioDestination.PROJECTS.isVisibleFor(activeActor, settings.allowGuestEditors)) {
                                ProjectsScreen(
                                    isMemberSignedIn = isMemberSignedIn,
                                    memberName = memberName,
                                    memberEmail = memberEmail,
                                    localProjects = localProjects,
                                    trashProjects = trashProjects,
                                    cloudProjectsState = cloudProjectsState,
                                    onOpenMenu = openDrawerCallback,
                                    onAuthSuccess = {},
                                    onCreateNewBlankBanner = {
                                        studioViewModel.createNewBlankBannerProject()
                                        navigateTo(AppRoutes.ROUTE_BANNER_MAKER)
                                    },
                                    onOpenLocalProject = { proj ->
                                        val type = studioViewModel.openLocalProject(proj)
                                        navigateTo(
                                            if (type == ProjectEditorType.PHOTO) AppRoutes.ROUTE_PHOTO_EDITOR
                                            else AppRoutes.ROUTE_BANNER_MAKER
                                        )
                                    },
                                    onRenameLocalProject = { id, name ->
                                        studioViewModel.renameLocalProject(id, name)
                                        accountViewModel.recordEvent("RENAME_PROJECT", id, "Renamed to $name")
                                    },
                                    onToggleFavorite = { id, fav -> studioViewModel.toggleProjectFavorite(id, fav) },
                                    onMoveToFolder = { id, folder -> studioViewModel.moveProjectToFolder(id, folder) },
                                    onDuplicateLocalProject = { proj -> studioViewModel.duplicateLocalProject(proj) },
                                    onDeleteLocalProject = { id ->
                                        studioViewModel.deleteLocalProject(id)
                                        accountViewModel.recordEvent("TRASH_PROJECT", id, "Moved project to Trash")
                                        showMessage("Moved project to Trash")
                                    },
                                    onRestoreLocalProject = { id ->
                                        studioViewModel.restoreLocalProject(id)
                                        accountViewModel.recordEvent("RESTORE_PROJECT", id, "Restored from Trash")
                                    },
                                    onPermanentDeleteLocalProject = { id ->
                                        studioViewModel.permanentlyDeleteLocalProject(id)
                                        accountViewModel.recordEvent("DELETE_PROJECT", id, "Permanently deleted project", "SECURITY")
                                    },
                                    onEmptyTrash = {
                                        studioViewModel.emptyTrash()
                                        accountViewModel.recordEvent("EMPTY_TRASH", "trash", "Emptied project trash", "SECURITY")
                                    },
                                    onExportSingleProject = { uri, proj ->
                                        studioViewModel.exportSingleProjectToUri(uri, proj) { res ->
                                            res.onSuccess { showMessage("Exported \"${proj.title}\" JSON") }
                                                .onFailure { showMessage("Export failed: ${it.localizedMessage}") }
                                        }
                                    },
                                    onImportSingleProject = { uri ->
                                        studioViewModel.importSingleProjectFromUri(uri, activeActor.username) { res ->
                                            res.onSuccess { p ->
                                                accountViewModel.recordEvent("IMPORT_PROJECT", p.title, "Imported project JSON")
                                                showMessage("Imported \"${p.title}\"")
                                            }.onFailure { showMessage("Import failed: ${it.localizedMessage}") }
                                        }
                                    },
                                    onExportFullBackup = { uri ->
                                        studioViewModel.exportFullBackupToUri(uri) { res ->
                                            res.onSuccess {
                                                accountViewModel.recordEvent("BACKUP_EXPORT", "full_backup.json", "Exported workspace backup")
                                                showMessage("Full backup saved")
                                            }.onFailure { showMessage("Backup failed: ${it.localizedMessage}") }
                                        }
                                    },
                                    onImportFullBackup = { uri ->
                                        studioViewModel.importFullBackupFromUri(uri, activeActor.username) { res ->
                                            res.onSuccess { imported ->
                                                accountViewModel.recordEvent(
                                                    "BACKUP_IMPORT",
                                                    "full_backup.json",
                                                    "Imported ${imported.projectsImported} projects & ${imported.palettesImported} palettes"
                                                )
                                                showMessage("Restored ${imported.projectsImported} projects & ${imported.palettesImported} palettes")
                                            }.onFailure { showMessage("Restore failed: ${it.localizedMessage}") }
                                        }
                                    },
                                    onUploadLocalToCloud = { proj ->
                                        val cvm = cloudViewModel
                                        if (cvm == null) {
                                            showMessage("Sign in with Google first to sync to Cloud.")
                                        } else {
                                            scope.launch {
                                                val type = ProjectEditorType.fromRaw(proj.editorType)
                                                val configMap = if (type == ProjectEditorType.PHOTO) {
                                                    PhotoAdjustments.fromJson(proj.payloadJson).toConfigMap()
                                                } else {
                                                    BannerProjectState.fromJson(proj.payloadJson).toConfigMap()
                                                }
                                                cvm.saveProject(
                                                    existingId = null,
                                                    title = proj.title,
                                                    editorType = type,
                                                    canvasWidth = proj.canvasWidth,
                                                    canvasHeight = proj.canvasHeight,
                                                    accentHex = proj.accentHex,
                                                    layerCount = proj.layerCount,
                                                    summaryText = proj.summaryText,
                                                    config = configMap
                                                ).onSuccess {
                                                    showMessage("Uploaded \"${proj.title}\" to Cloud")
                                                }.onFailure {
                                                    showMessage("Cloud upload failed: ${it.localizedMessage}")
                                                }
                                            }
                                        }
                                    },
                                    onOpenCloudProject = { cp ->
                                        val type = studioViewModel.openCloudProject(cp)
                                        navigateTo(
                                            if (type == ProjectEditorType.PHOTO) AppRoutes.ROUTE_PHOTO_EDITOR
                                            else AppRoutes.ROUTE_BANNER_MAKER
                                        )
                                    },
                                    onRenameCloudProject = { id, name ->
                                        cloudViewModel?.let { cvm ->
                                            scope.launch {
                                                cvm.renameProject(id, name)
                                                    .onFailure { showMessage("Rename failed: ${it.localizedMessage}") }
                                            }
                                        }
                                    },
                                    onDeleteCloudProject = { id ->
                                        cloudViewModel?.let { cvm ->
                                            scope.launch {
                                                cvm.deleteProject(id)
                                                    .onSuccess { showMessage("Cloud project deleted") }
                                                    .onFailure { showMessage("Delete failed: ${it.localizedMessage}") }
                                            }
                                        }
                                    },
                                    onShowMessage = showMessage
                                )
                            } else {
                                StudioAccessDeniedCard(
                                    title = "Project Management Restricted",
                                    reason = "Your account lacks Project Management permission.",
                                    onGoBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) }
                                )
                            }
                        }

                        composable(AppRoutes.ROUTE_OWNER_DASHBOARD) {
                            val reportMd = remember(allLocalProjects, exportHistory, activityLogs, accounts, storageMetrics) {
                                accountViewModel.buildRealMarkdownReport(allLocalProjects, exportHistory, activityLogs, accounts)
                            }
                            OwnerDashboardScreen(
                                actor = activeActor,
                                accounts = accounts,
                                projects = allLocalProjects,
                                exports = exportHistory,
                                logs = activityLogs,
                                sessions = activeSessions,
                                storageMetrics = storageMetrics,
                                settings = settings,
                                reportMarkdown = reportMd,
                                onOpenMenu = openDrawerCallback,
                                onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                onCreateAdmin = { u, d, p, perms ->
                                    accountViewModel.createAdmin(u, d, p, perms) { res ->
                                        res.onSuccess { showMessage("Created Admin @${it.username}") }
                                            .onFailure { showMessage(it.message ?: "Failed to create Admin") }
                                    }
                                },
                                onUpdateAdmin = { id, d, perms, active, newPass ->
                                    accountViewModel.updateAdmin(id, d, perms, active, newPass) { res ->
                                        res.onSuccess { showMessage("Updated Admin account") }
                                            .onFailure { showMessage(it.message ?: "Update failed") }
                                    }
                                },
                                onRevokeAdmin = { id ->
                                    accountViewModel.revokeAdmin(id) { res ->
                                        res.onSuccess { showMessage("Admin access revoked") }
                                            .onFailure { showMessage(it.message ?: "Revoke failed") }
                                    }
                                },
                                onOpenProject = { proj ->
                                    val type = studioViewModel.openLocalProject(proj)
                                    navigateTo(
                                        if (type == ProjectEditorType.PHOTO) AppRoutes.ROUTE_PHOTO_EDITOR
                                        else AppRoutes.ROUTE_BANNER_MAKER
                                    )
                                },
                                onSoftDeleteProject = { id -> studioViewModel.deleteLocalProject(id) },
                                onRestoreProject = { id -> studioViewModel.restoreLocalProject(id) },
                                onPermanentDeleteProject = { id -> studioViewModel.permanentlyDeleteLocalProject(id) },
                                onEmptyTrash = { studioViewModel.emptyTrash() },
                                onTerminateSession = { sid ->
                                    accountViewModel.terminateSession(sid) { res ->
                                        res.onSuccess { showMessage("Session terminated") }
                                    }
                                },
                                onTerminateAllSessions = {
                                    accountViewModel.terminateAllSessions { res ->
                                        res.onSuccess {
                                            showMessage("All sessions terminated")
                                            navigateTo(AppRoutes.ROUTE_DASHBOARD)
                                        }
                                    }
                                },
                                onClearLogs = {
                                    accountViewModel.clearActivityLogs { res ->
                                        res.onSuccess { showMessage("Activity log archive cleared") }
                                    }
                                },
                                onSaveReportLocal = { md ->
                                    accountViewModel.saveReportLocally(md) { res ->
                                        res.onSuccess { path -> showMessage("Report saved: $path") }
                                            .onFailure { showMessage("Save failed: ${it.localizedMessage}") }
                                    }
                                },
                                onExportReportUri = { uri, md ->
                                    accountViewModel.exportReportToUri(uri, md) { res ->
                                        res.onSuccess { showMessage("Report exported") }
                                            .onFailure { showMessage("Export failed: ${it.localizedMessage}") }
                                    }
                                },
                                onAllowGuestChange = { accountViewModel.setAllowGuestEditors(it) },
                                onAutosaveChange = { studioViewModel.setAutosaveEnabled(it) },
                                onStorageThresholdChange = { accountViewModel.setStorageWarnThresholdPct(it) },
                                onExportFormatChange = { studioViewModel.setDefaultExportFormat(it) },
                                onClearCache = {
                                    accountViewModel.clearCacheFiles { freed ->
                                        showMessage("Cleared ${BitmapUtils.formatBytes(freed)} cache")
                                    }
                                },
                                onUpdateProfile = { name, uname ->
                                    accountViewModel.updateOwnProfile(name, uname) { res ->
                                        res.onSuccess { showMessage("Owner profile updated") }
                                            .onFailure { showMessage(it.message ?: "Update failed") }
                                    }
                                },
                                onChangePassword = { cur, next ->
                                    accountViewModel.changeOwnPassword(cur, next) { res ->
                                        res.onSuccess { showMessage("Owner password updated") }
                                            .onFailure { showMessage(it.message ?: "Password change failed") }
                                    }
                                },
                                onLogout = {
                                    accountViewModel.logout {
                                        showMessage("Signed out of Owner Console")
                                        navigateTo(AppRoutes.ROUTE_DASHBOARD)
                                    }
                                },
                                onShowMessage = showMessage
                            )
                        }

                        composable(AppRoutes.ROUTE_ADMIN_DASHBOARD) {
                            val reportMd = remember(allLocalProjects, exportHistory, activityLogs, accounts, storageMetrics) {
                                accountViewModel.buildRealMarkdownReport(allLocalProjects, exportHistory, activityLogs, accounts)
                            }
                            AdminDashboardScreen(
                                actor = activeActor,
                                projects = allLocalProjects,
                                exports = exportHistory,
                                logs = activityLogs,
                                reportMarkdown = reportMd,
                                onOpenMenu = openDrawerCallback,
                                onBack = { navigateTo(AppRoutes.ROUTE_DASHBOARD) },
                                onNavigate = navigateTo,
                                onOpenProject = { proj ->
                                    val type = studioViewModel.openLocalProject(proj)
                                    navigateTo(
                                        if (type == ProjectEditorType.PHOTO) AppRoutes.ROUTE_PHOTO_EDITOR
                                        else AppRoutes.ROUTE_BANNER_MAKER
                                    )
                                },
                                onExportReportUri = { uri, md ->
                                    accountViewModel.exportReportToUri(uri, md) { res ->
                                        res.onSuccess { showMessage("Report exported") }
                                            .onFailure { showMessage("Export failed: ${it.localizedMessage}") }
                                    }
                                },
                                onUpdateProfile = { name, uname ->
                                    accountViewModel.updateOwnProfile(name, uname) { res ->
                                        res.onSuccess { showMessage("Admin profile updated") }
                                            .onFailure { showMessage(it.message ?: "Update failed") }
                                    }
                                },
                                onChangePassword = { cur, next ->
                                    accountViewModel.changeOwnPassword(cur, next) { res ->
                                        res.onSuccess { showMessage("Password updated") }
                                            .onFailure { showMessage(it.message ?: "Password change failed") }
                                    }
                                },
                                onLogout = {
                                    accountViewModel.logout {
                                        showMessage("Signed out of Admin Console")
                                        navigateTo(AppRoutes.ROUTE_DASHBOARD)
                                    }
                                },
                                onShowMessage = showMessage
                            )
                        }

                        composable(AppRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                activeActor = activeActor,
                                hasOwner = hasOwner,
                                storageMetrics = storageMetrics,
                                isMemberSignedIn = isMemberSignedIn,
                                memberName = memberName,
                                memberEmail = memberEmail,
                                onOpenMenu = openDrawerCallback,
                                onNavigate = navigateTo,
                                onOpenStudioAuth = {
                                    studioAuthError = null
                                    showStudioAuthDialog = true
                                },
                                onStudioLogout = {
                                    accountViewModel.logout {
                                        showMessage("Signed out to Guest Mode")
                                    }
                                },
                                onThemeChange = { studioViewModel.setTheme(it) },
                                onLanguageChange = { accountViewModel.setLanguage(it) },
                                onExportFormatChange = { studioViewModel.setDefaultExportFormat(it) },
                                onExportQualityChange = { studioViewModel.setDefaultExportQuality(it) },
                                onShowGridChange = { studioViewModel.setShowGridByDefault(it) },
                                onAutosaveChange = { studioViewModel.setAutosaveEnabled(it) },
                                onClearAutosaveCache = { studioViewModel.clearAutosaveCache() },
                                onClearStorageCache = {
                                    accountViewModel.clearCacheFiles { freed ->
                                        showMessage("Freed ${BitmapUtils.formatBytes(freed)} of cache")
                                    }
                                },
                                onExportSettingsJson = { uri ->
                                    accountViewModel.exportSettingsToUri(uri) { res ->
                                        res.onSuccess { showMessage("Settings exported") }
                                            .onFailure { showMessage("Export failed: ${it.localizedMessage}") }
                                    }
                                },
                                onImportSettingsJson = { uri ->
                                    accountViewModel.importSettingsFromUri(uri) { res ->
                                        res.onSuccess { showMessage("Settings imported") }
                                            .onFailure { showMessage("Import failed: ${it.localizedMessage}") }
                                    }
                                },
                                onAuthSuccess = {},
                                onShowMessage = showMessage
                            )
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            mainContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(300.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_zchilucxs_logo),
                                    contentDescription = "zChiLucxs Studio logo",
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("zChiLucxs Studio", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        when (activeActor.role) {
                                            StudioRole.OWNER -> "Owner • ${activeActor.displayName}"
                                            StudioRole.ADMIN -> "Admin • ${activeActor.displayName}"
                                            StudioRole.GUEST -> if (isMemberSignedIn) "Member • Cloud Sync" else "Guest Mode"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            visibleDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationDrawerItem(
                                    label = { Text(dest.title) },
                                    selected = selected,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        navigateTo(dest.route)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = null
                                        )
                                    },
                                    modifier = Modifier
                                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                                        .testTag("drawer_nav_${dest.route}")
                                )
                            }
                        }
                    }
                },
                content = mainContent
            )
        }
    }

    if (showStudioAuthDialog) {
        StudioAccountAuthDialog(
            hasOwner = hasOwner,
            isLoading = studioAuthLoading,
            errorMessage = studioAuthError,
            onDismiss = { showStudioAuthDialog = false },
            onClaimOwner = { uname, dname, pass ->
                studioAuthLoading = true
                studioAuthError = null
                accountViewModel.claimOwnerAccount(uname, dname, pass) { res ->
                    studioAuthLoading = false
                    res.onSuccess { actor ->
                        showStudioAuthDialog = false
                        showMessage("Primary Owner claimed (@${actor.username})")
                        navigateTo(AppRoutes.ROUTE_OWNER_DASHBOARD)
                    }.onFailure { err ->
                        studioAuthError = err.message ?: "Failed to claim Owner account."
                    }
                }
            },
            onLogin = { uname, pass ->
                studioAuthLoading = true
                studioAuthError = null
                accountViewModel.login(uname, pass) { res ->
                    studioAuthLoading = false
                    res.onSuccess { actor ->
                        showStudioAuthDialog = false
                        showMessage("Signed in as ${actor.role.label} (${actor.displayName})")
                        when (actor.role) {
                            StudioRole.OWNER -> navigateTo(AppRoutes.ROUTE_OWNER_DASHBOARD)
                            StudioRole.ADMIN -> navigateTo(AppRoutes.ROUTE_ADMIN_DASHBOARD)
                            StudioRole.GUEST -> {}
                        }
                    }.onFailure { err ->
                        studioAuthError = err.message ?: "Sign in failed."
                    }
                }
            }
        )
    }
}
