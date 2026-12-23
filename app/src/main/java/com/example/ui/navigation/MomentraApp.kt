package com.example.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.ClipsDeckScreen
import com.example.ui.screens.EditorPickerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProfileSection
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.StudioEditorScreen
import com.example.ui.theme.AmbientStudioBackground
import com.example.ui.theme.FloatingGlassBar
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.MomentraMotion
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SurfaceDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.pressScale
import com.example.ui.theme.staggeredEntrance
import com.example.ui.viewmodel.AnalysisAndClipsViewModel
import com.example.ui.viewmodel.AppContainer
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.HomeProjectsViewModel

object MomentraRoutes {
    const val HOME = "home"
    const val AI_STUDIO = "ai_studio"
    const val PROJECTS = "projects"
    const val EDITOR_PICKER = "editor_picker"
    const val PROFILE = "profile"
    const val ANALYSIS = "analysis/{projectId}"
    const val CLIPS = "clips/{projectId}"
    const val EDITOR = "editor/{clipId}"

    fun analysis(projectId: Long) = "analysis/$projectId"
    fun clips(projectId: Long) = "clips/$projectId"
    fun editor(clipId: Long) = "editor/$clipId"
}

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    TopDestination(MomentraRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopDestination(MomentraRoutes.AI_STUDIO, "AI Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    TopDestination(MomentraRoutes.PROJECTS, "Projects", Icons.Filled.Folder, Icons.Outlined.Folder),
    TopDestination(MomentraRoutes.EDITOR_PICKER, "Editor", Icons.Filled.ContentCut, Icons.Outlined.ContentCut),
    TopDestination(MomentraRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

@Composable
fun MomentraApp(container: AppContainer) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: MomentraRoutes.HOME

    val factory = remember(container) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return when {
                    modelClass.isAssignableFrom(HomeProjectsViewModel::class.java) -> HomeProjectsViewModel(container) as T
                    modelClass.isAssignableFrom(AnalysisAndClipsViewModel::class.java) -> AnalysisAndClipsViewModel(container) as T
                    modelClass.isAssignableFrom(EditorViewModel::class.java) -> EditorViewModel(container) as T
                    else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
                }
            }
        }
    }

    val homeVm: HomeProjectsViewModel = viewModel(factory = factory)
    val analysisVm: AnalysisAndClipsViewModel = viewModel(factory = factory)
    val editorVm: EditorViewModel = viewModel(factory = factory)

    val projects by homeVm.projects.collectAsStateWithLifecycle()
    val allClips by homeVm.allClips.collectAsStateWithLifecycle()
    val exports by homeVm.exports.collectAsStateWithLifecycle()
    val totalClips by homeVm.totalClips.collectAsStateWithLifecycle()
    val preferences by homeVm.preferences.collectAsStateWithLifecycle()
    val isOnline by homeVm.isOnline.collectAsStateWithLifecycle()
    val capabilities by homeVm.capabilities.collectAsStateWithLifecycle()
    val cacheBytes by homeVm.cacheBytes.collectAsStateWithLifecycle()
    val importState by homeVm.importState.collectAsStateWithLifecycle()
    val statusMessage by homeVm.statusMessage.collectAsStateWithLifecycle()
    val analysisStage by analysisVm.stage.collectAsStateWithLifecycle()

    var activeClipId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingEditorTab by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingOpenExport by rememberSaveable { mutableStateOf(false) }
    var requestedToolHint by rememberSaveable { mutableStateOf<String?>(null) }
    var profileInitialSection by remember { mutableStateOf(ProfileSection.EXPORTS) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            homeVm.clearStatusMessage()
        }
    }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            homeVm.onVideoSelected(context, uri)
        }
    }
    val launchVideoPicker: () -> Unit = {
        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }

    val topRouteSet = remember { topDestinations.map { it.route }.toSet() }
    val showChrome = currentRoute in topRouteSet

    fun navigateTopTab(route: String) {
        if (route == MomentraRoutes.EDITOR_PICKER) {
            val currentActive = activeClipId?.takeIf { id -> allClips.any { it.id == id } }
            if (currentActive != null) {
                pendingEditorTab = null
                pendingOpenExport = false
                navController.navigate(MomentraRoutes.editor(currentActive)) {
                    launchSingleTop = true
                }
                return
            }
            requestedToolHint = null
        }
        navController.navigate(route) {
            popUpTo(MomentraRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val reducedMotion = LocalReducedMotion.current

    AmbientStudioBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = if (showChrome && !useNavRail) 86.dp else 8.dp)
                    )
                }
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = showChrome && useNavRail,
                            enter = if (reducedMotion) fadeIn(snap())
                            else slideInHorizontally(
                                initialOffsetX = { -it / 2 },
                                animationSpec = MomentraMotion.fluidSpring(false)
                            ) + fadeIn(tween(200)),
                            exit = if (reducedMotion) fadeOut(snap())
                            else slideOutHorizontally(
                                targetOffsetX = { -it / 2 },
                                animationSpec = tween(180)
                            ) + fadeOut(tween(150))
                        ) {
                            NavigationRail(
                                containerColor = SurfaceDeep.copy(alpha = 0.90f),
                                contentColor = TextPrimary,
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                topDestinations.forEachIndexed { index, dest ->
                                    val selected = currentRoute == dest.route
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected && !reducedMotion) 1.08f else 1f,
                                        animationSpec = MomentraMotion.fluidSpring(reducedMotion),
                                        label = "rail_icon_scale"
                                    )
                                    val iconTint by animateColorAsState(
                                        targetValue = if (selected) SignalCoral else TextMuted,
                                        animationSpec = MomentraMotion.gentleTween(reducedMotion, 200),
                                        label = "rail_icon_tint"
                                    )
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopTab(dest.route) },
                                        icon = {
                                            Crossfade(
                                                targetState = selected,
                                                animationSpec = if (reducedMotion) snap() else tween(160),
                                                label = "rail_icon_fade"
                                            ) { isSelected ->
                                                Icon(
                                                    if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label,
                                                    tint = iconTint,
                                                    modifier = Modifier.graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                    }
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier
                                            .staggeredEntrance(index = index, offsetXDp = -8f, offsetYDp = 0f)
                                            .testTag("rail_${dest.route}"),
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = SignalCoral,
                                            selectedTextColor = SignalCoral,
                                            indicatorColor = SignalCoral.copy(alpha = 0.16f),
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        )
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .then(if (!showChrome) Modifier.navigationBarsPadding() else Modifier)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = MomentraRoutes.HOME
                            ) {
                                composable(MomentraRoutes.HOME) {
                                    HomeScreen(
                                        projects = projects,
                                        exports = exports,
                                        totalClips = totalClips,
                                        analysisStage = analysisStage,
                                        isOnline = isOnline,
                                        capabilities = capabilities,
                                        defaultStoryPref = preferences.defaultStoryPreference,
                                        defaultAspectRatio = preferences.defaultAspectRatio,
                                        importState = importState,
                                        onPickVideo = launchVideoPicker,
                                        onOpenProject = { id -> navController.navigate(MomentraRoutes.clips(id)) },
                                        onOpenAiStudioTab = { navigateTopTab(MomentraRoutes.AI_STUDIO) },
                                        onOpenProjectsTab = { navigateTopTab(MomentraRoutes.PROJECTS) },
                                        onOpenExportsHistory = {
                                            profileInitialSection = ProfileSection.EXPORTS
                                            navigateTopTab(MomentraRoutes.PROFILE)
                                        },
                                        onQuickTool = { toolKey ->
                                            val targetClipId = activeClipId?.takeIf { id -> allClips.any { it.id == id } }
                                                ?: allClips.firstOrNull()?.id
                                            val wantsExport = toolKey == "EXPORT"
                                            val tabKey = if (wantsExport) null else toolKey
                                            if (targetClipId != null) {
                                                activeClipId = targetClipId
                                                pendingEditorTab = tabKey
                                                pendingOpenExport = wantsExport
                                                navController.navigate(MomentraRoutes.editor(targetClipId))
                                            } else if (projects.isNotEmpty()) {
                                                pendingEditorTab = tabKey
                                                pendingOpenExport = wantsExport
                                                requestedToolHint = toolKey.lowercase().replaceFirstChar { it.uppercase() }
                                                navController.navigate(MomentraRoutes.EDITOR_PICKER) {
                                                    popUpTo(MomentraRoutes.HOME) { saveState = true }
                                                    launchSingleTop = true
                                                }
                                            } else {
                                                launchVideoPicker()
                                            }
                                        },
                                        onDismissImport = { homeVm.dismissImportSheet() },
                                        onConfirmImport = { title, storyPref, ratio, runAi ->
                                            homeVm.createProjectFromImport(
                                                title = title,
                                                storyPreference = storyPref,
                                                aspectRatio = ratio,
                                                runAiNow = runAi
                                            ) { projectId, clipId, openAnalysis ->
                                                if (openAnalysis) {
                                                    navController.navigate(MomentraRoutes.analysis(projectId))
                                                } else if (clipId != null) {
                                                    activeClipId = clipId
                                                    pendingEditorTab = null
                                                    pendingOpenExport = false
                                                    navController.navigate(MomentraRoutes.editor(clipId))
                                                } else {
                                                    navController.navigate(MomentraRoutes.clips(projectId))
                                                }
                                            }
                                        }
                                    )
                                }

                                composable(MomentraRoutes.AI_STUDIO) {
                                    AiStudioScreen(
                                        projects = projects,
                                        allClips = allClips,
                                        isOnline = isOnline,
                                        stage = analysisStage,
                                        onPickVideo = launchVideoPicker,
                                        onRunAnalysis = { projectId ->
                                            navController.navigate(MomentraRoutes.analysis(projectId))
                                        },
                                        onCancelAnalysis = { analysisVm.cancelAnalysis() },
                                        onOpenFullAnalysis = { projectId ->
                                            navController.navigate(MomentraRoutes.analysis(projectId))
                                        },
                                        onOpenClipEditor = { clipId, tabKey ->
                                            activeClipId = clipId
                                            pendingEditorTab = tabKey
                                            pendingOpenExport = false
                                            navController.navigate(MomentraRoutes.editor(clipId))
                                        },
                                        onCreateManualClip = { projectId ->
                                            analysisVm.createManualClip(projectId) { clipId ->
                                                activeClipId = clipId
                                                pendingEditorTab = null
                                                pendingOpenExport = false
                                                navController.navigate(MomentraRoutes.editor(clipId))
                                            }
                                        },
                                        onDuplicateClip = analysisVm::duplicateClip,
                                        onDeleteClip = { clipId ->
                                            if (activeClipId == clipId) activeClipId = null
                                            analysisVm.deleteClip(clipId)
                                        }
                                    )
                                }

                                composable(MomentraRoutes.PROJECTS) {
                                    ProjectsScreen(
                                        projects = projects,
                                        onPickVideo = launchVideoPicker,
                                        onOpenProject = { id -> navController.navigate(MomentraRoutes.clips(id)) },
                                        onRenameProject = homeVm::renameProject,
                                        onDeleteProject = homeVm::deleteProject
                                    )
                                }

                                composable(MomentraRoutes.EDITOR_PICKER) {
                                    EditorPickerScreen(
                                        projects = projects,
                                        clips = allClips,
                                        requestedToolHint = requestedToolHint,
                                        onPickVideo = launchVideoPicker,
                                        onSelectClip = { clipId ->
                                            activeClipId = clipId
                                            requestedToolHint = null
                                            navController.navigate(MomentraRoutes.editor(clipId))
                                        },
                                        onCreateManualClipFromProject = { projectId ->
                                            analysisVm.createManualClip(projectId) { clipId ->
                                                activeClipId = clipId
                                                requestedToolHint = null
                                                navController.navigate(MomentraRoutes.editor(clipId))
                                            }
                                        }
                                    )
                                }

                                composable(MomentraRoutes.PROFILE) {
                                    LaunchedEffect(Unit) { homeVm.refreshDiagnostics() }
                                    ProfileScreen(
                                        initialSection = profileInitialSection,
                                        projectCount = projects.size,
                                        clipCount = totalClips,
                                        exports = exports,
                                        preferences = preferences,
                                        capabilities = capabilities,
                                        isOnline = isOnline,
                                        cacheBytes = cacheBytes,
                                        onDeleteExport = homeVm::deleteExport,
                                        onUpdateAspectRatio = homeVm::updateDefaultAspectRatio,
                                        onUpdateStoryPreference = homeVm::updateDefaultStoryPreference,
                                        onUpdatePrefer1080p = homeVm::updatePrefer1080p,
                                        onUpdateBurnCaptions = homeVm::updateBurnCaptions,
                                        onUpdateSafeZone = homeVm::updateSafeZoneGuides,
                                        onClearCache = homeVm::clearTempCache
                                    )
                                }

                                composable(
                                    route = MomentraRoutes.ANALYSIS,
                                    arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                                ) { entry ->
                                    val projectId = entry.arguments?.getLong("projectId") ?: return@composable
                                    val project by analysisVm.observeProject(projectId).collectAsStateWithLifecycle(initialValue = null)
                                    val chunks by analysisVm.observeChunks(projectId).collectAsStateWithLifecycle(initialValue = emptyList())

                                    LaunchedEffect(projectId) {
                                        analysisVm.startOrResumeAnalysis(projectId)
                                    }

                                    AnalysisScreen(
                                        project = project,
                                        chunks = chunks,
                                        stage = analysisStage,
                                        onStartOrRetry = { analysisVm.startOrResumeAnalysis(projectId) },
                                        onCancel = { analysisVm.cancelAnalysis() },
                                        onOpenClipsDeck = {
                                            navController.navigate(MomentraRoutes.clips(projectId)) {
                                                popUpTo(MomentraRoutes.ANALYSIS) { inclusive = true }
                                            }
                                        },
                                        onOpenManualEditor = {
                                            analysisVm.cancelAnalysis()
                                            analysisVm.createManualClip(projectId) { clipId ->
                                                activeClipId = clipId
                                                pendingEditorTab = null
                                                pendingOpenExport = false
                                                navController.navigate(MomentraRoutes.editor(clipId)) {
                                                    popUpTo(MomentraRoutes.ANALYSIS) { inclusive = true }
                                                }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = MomentraRoutes.CLIPS,
                                    arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                                ) { entry ->
                                    val projectId = entry.arguments?.getLong("projectId") ?: return@composable
                                    val project by analysisVm.observeProject(projectId).collectAsStateWithLifecycle(initialValue = null)
                                    val clips by analysisVm.observeClips(projectId).collectAsStateWithLifecycle(initialValue = emptyList())

                                    ClipsDeckScreen(
                                        project = project,
                                        clips = clips,
                                        onBack = { navController.popBackStack() },
                                        onRunAiAnalysis = { navController.navigate(MomentraRoutes.analysis(projectId)) },
                                        onCreateManualClip = {
                                            analysisVm.createManualClip(projectId) { clipId ->
                                                activeClipId = clipId
                                                pendingEditorTab = null
                                                pendingOpenExport = false
                                                navController.navigate(MomentraRoutes.editor(clipId))
                                            }
                                        },
                                        onOpenClipEditor = { clipId ->
                                            activeClipId = clipId
                                            pendingEditorTab = null
                                            pendingOpenExport = false
                                            navController.navigate(MomentraRoutes.editor(clipId))
                                        },
                                        onDuplicateClip = analysisVm::duplicateClip,
                                        onDeleteClip = { clipId ->
                                            if (activeClipId == clipId) activeClipId = null
                                            analysisVm.deleteClip(clipId)
                                        }
                                    )
                                }

                                composable(
                                    route = MomentraRoutes.EDITOR,
                                    arguments = listOf(navArgument("clipId") { type = NavType.LongType })
                                ) { entry ->
                                    val clipId = entry.arguments?.getLong("clipId") ?: return@composable
                                    val launchTab = remember(clipId) { pendingEditorTab }
                                    val launchExport = remember(clipId) { pendingOpenExport }
                                    LaunchedEffect(clipId) {
                                        activeClipId = clipId
                                        editorVm.loadClip(clipId)
                                        pendingEditorTab = null
                                        pendingOpenExport = false
                                    }

                                    val project by editorVm.project.collectAsStateWithLifecycle()
                                    val clip by editorVm.clip.collectAsStateWithLifecycle()
                                    val projectClips by editorVm.projectClips.collectAsStateWithLifecycle()
                                    val segments by editorVm.segments.collectAsStateWithLifecycle()
                                    val cues by editorVm.cues.collectAsStateWithLifecycle()
                                    val style by editorVm.style.collectAsStateWithLifecycle()
                                    val editEffects by editorVm.editEffects.collectAsStateWithLifecycle()
                                    val presets by editorVm.presets.collectAsStateWithLifecycle()
                                    val filmstrip by editorVm.filmstrip.collectAsStateWithLifecycle()
                                    val canUndo by editorVm.canUndo.collectAsStateWithLifecycle()
                                    val canRedo by editorVm.canRedo.collectAsStateWithLifecycle()
                                    val edCapabilities by editorVm.capabilities.collectAsStateWithLifecycle()
                                    val exportState by editorVm.exportState.collectAsStateWithLifecycle()
                                    val toast by editorVm.toastMessage.collectAsStateWithLifecycle()

                                    StudioEditorScreen(
                                        project = project,
                                        clip = clip,
                                        projectClips = projectClips,
                                        segments = segments,
                                        cues = cues,
                                        style = style,
                                        editEffects = editEffects,
                                        presets = presets,
                                        filmstrip = filmstrip,
                                        canUndo = canUndo,
                                        canRedo = canRedo,
                                        capabilities = edCapabilities,
                                        exportState = exportState,
                                        defaultPrefer1080p = preferences.prefer1080p,
                                        defaultBurnCaptions = preferences.burnCaptionsByDefault,
                                        showSafeZonesInitial = preferences.showSafeZoneGuides,
                                        initialTabKey = launchTab,
                                        openExportOnLaunch = launchExport,
                                        toastMessage = toast,
                                        onClearToast = editorVm::clearToast,
                                        onBack = { navController.popBackStack() },
                                        onUndo = editorVm::undo,
                                        onRedo = editorVm::redo,
                                        onSwitchClip = { targetId ->
                                            activeClipId = targetId
                                            editorVm.loadClip(targetId)
                                        },
                                        onTrimSegment = editorVm::trimSegment,
                                        onSplitAtPlayhead = editorVm::splitAtVirtualPosition,
                                        onDeleteSegment = editorVm::deleteSegment,
                                        onMoveSegment = editorVm::moveSegment,
                                        onAppendSegment = editorVm::appendSegmentFromSource,
                                        onAddCue = editorVm::addManualCue,
                                        onUpdateCue = editorVm::updateCueTextAndTiming,
                                        onNudgeCue = editorVm::nudgeCue,
                                        onSplitCue = editorVm::splitCue,
                                        onMergeCueNext = editorVm::mergeCueWithNext,
                                        onDeleteCue = editorVm::deleteCue,
                                        onBuildSrt = editorVm::buildSrtText,
                                        onUpdateStyle = editorVm::updateStyle,
                                        onUpdateEditEffects = editorVm::updateEditEffects,
                                        onUpdateAspectAndCrop = editorVm::updateAspectAndCrop,
                                        onStartExport = editorVm::startExport,
                                        onCancelExport = editorVm::cancelExport,
                                        onResetExport = editorVm::resetExportState
                                    )
                                }
                            }
                        }
                    }

                    // Tier 1 Floating Glass Bottom Navigation Bar (Phones)
                    AnimatedVisibility(
                        visible = showChrome && !useNavRail,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        enter = if (reducedMotion) fadeIn(snap())
                        else slideInVertically(
                            initialOffsetY = { it / 2 },
                            animationSpec = MomentraMotion.fluidSpring(false)
                        ) + fadeIn(tween(220)),
                        exit = if (reducedMotion) fadeOut(snap())
                        else slideOutVertically(
                            targetOffsetY = { it / 2 },
                            animationSpec = tween(180)
                        ) + fadeOut(tween(150))
                    ) {
                        val selectedIndex = topDestinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
                        FloatingGlassBar(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("glass_bottom_nav"),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val slotWidth = maxWidth / topDestinations.size.toFloat()
                                val pillOffset by animateDpAsState(
                                    targetValue = slotWidth * selectedIndex,
                                    animationSpec = MomentraMotion.fluidSpring(reducedMotion),
                                    label = "nav_sliding_pill_offset"
                                )

                                // Fluid sliding Signal Coral capsule behind active tab
                                Box(
                                    modifier = Modifier
                                        .offset(x = pillOffset)
                                        .width(slotWidth)
                                        .height(54.dp)
                                        .padding(horizontal = 2.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SignalCoral.copy(alpha = 0.14f))
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    topDestinations.forEachIndexed { index, dest ->
                                        val selected = currentRoute == dest.route
                                        val interaction = remember { MutableInteractionSource() }
                                        val iconTint by animateColorAsState(
                                            targetValue = if (selected) SignalCoral else TextMuted,
                                            animationSpec = MomentraMotion.gentleTween(reducedMotion, 200),
                                            label = "nav_icon_tint"
                                        )
                                        val labelTint by animateColorAsState(
                                            targetValue = if (selected) TextPrimary else TextSecondary,
                                            animationSpec = MomentraMotion.gentleTween(reducedMotion, 200),
                                            label = "nav_label_tint"
                                        )
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (selected && !reducedMotion) 1.09f else 1f,
                                            animationSpec = MomentraMotion.fluidSpring(reducedMotion),
                                            label = "nav_icon_scale"
                                        )
                                        val iconLift by animateDpAsState(
                                            targetValue = if (selected && !reducedMotion) (-1.5).dp else 0.dp,
                                            animationSpec = MomentraMotion.fluidSpring(reducedMotion),
                                            label = "nav_icon_lift"
                                        )
                                        val indicatorWidth by animateDpAsState(
                                            targetValue = if (selected) 16.dp else 0.dp,
                                            animationSpec = MomentraMotion.fluidSpring(reducedMotion),
                                            label = "nav_dot_width"
                                        )
                                        val indicatorAlpha by animateFloatAsState(
                                            targetValue = if (selected) 1f else 0f,
                                            animationSpec = MomentraMotion.gentleTween(reducedMotion, 180),
                                            label = "nav_dot_alpha"
                                        )

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(54.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .staggeredEntrance(index = index, offsetYDp = 8f, scaleFrom = 0.94f)
                                                .pressScale(interactionSource = interaction, pressedScale = 0.91f)
                                                .clickable(
                                                    interactionSource = interaction,
                                                    indication = ripple(color = SignalCoral.copy(alpha = 0.25f))
                                                ) { navigateTopTab(dest.route) }
                                                .testTag("nav_${dest.route}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(y = iconLift)
                                                    .graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                    }
                                            ) {
                                                Crossfade(
                                                    targetState = selected,
                                                    animationSpec = if (reducedMotion) snap() else tween(160),
                                                    label = "nav_icon_crossfade"
                                                ) { isSelected ->
                                                    Icon(
                                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = dest.label,
                                                        tint = iconTint,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = labelTint,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(width = indicatorWidth, height = 2.5.dp)
                                                    .graphicsLayer { alpha = indicatorAlpha }
                                                    .clip(CircleShape)
                                                    .background(SignalCoral)
                                            )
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
