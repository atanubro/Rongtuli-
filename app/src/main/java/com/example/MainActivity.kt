package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.EditorToolTab
import com.example.ui.StudioViewModel
import com.example.ui.editor.EditorScreen
import com.example.ui.home.HomeScreen
import com.example.ui.projects.ProjectsScreen
import com.example.ui.projects.SavedImagesScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.PhotoStudioProTheme
import com.example.ui.tools.BatchProcessorScreen
import com.example.ui.tools.CollageScreen
import com.example.ui.tools.ConverterResizerScreen
import com.example.ui.tools.PassportScreen
import com.example.ui.tools.TemplatesScreen
import java.io.File

private enum class RootTab { STUDIO, PROJECTS, SAVED, SETTINGS }

private sealed interface StudioRoute {
    data object MainShell : StudioRoute
    data object Editor : StudioRoute
    data object Collage : StudioRoute
    data object Passport : StudioRoute
    data object BatchProcessor : StudioRoute
    data class BatchUtility(val mode: String) : StudioRoute
    data object Templates : StudioRoute
}

private data class PendingPickerIntent(
    val tool: EditorToolTab = EditorToolTab.ADJUST,
    val autoAction: String? = null
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoStudioProApp()
        }
    }
}

@Composable
fun PhotoStudioProApp(viewModel: StudioViewModel = viewModel()) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val savedExports by viewModel.savedExports.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val recoverableDraft by viewModel.recoverableDraft.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(RootTab.STUDIO) }
    var currentRoute by remember { mutableStateOf<StudioRoute>(StudioRoute.MainShell) }
    var pendingPicker by remember { mutableStateOf(PendingPickerIntent()) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            viewModel.openImageUri(
                uri = uri,
                initialTool = pendingPicker.tool,
                autoAction = pendingPicker.autoAction
            ) {
                currentRoute = StudioRoute.Editor
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            val captured = viewModel.getPendingCameraUri()
            if (captured != null) {
                viewModel.openImageUri(captured, EditorToolTab.ADJUST) {
                    currentRoute = StudioRoute.Editor
                }
            }
        } else {
            viewModel.showMessage("Camera capture cancelled")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = viewModel.createCameraCaptureUri()
            takePictureLauncher.launch(uri)
        } else {
            viewModel.showMessage("Camera permission denied — you can still pick any photo from Gallery")
        }
    }

    fun launchPhotoPicker(tool: EditorToolTab = EditorToolTab.ADJUST, autoAction: String? = null) {
        pendingPicker = PendingPickerIntent(tool, autoAction)
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = viewModel.createCameraCaptureUri()
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    PhotoStudioProTheme(
        themePreference = settings.theme,
        language = settings.language,
        textScale = settings.textScale
    ) {
        val strings = LocalStudioStrings.current

        Box(modifier = Modifier.fillMaxSize()) {
            when (val route = currentRoute) {
                StudioRoute.Editor -> {
                    EditorScreen(
                        viewModel = viewModel,
                        state = editorState,
                        settings = settings,
                        onBack = { currentRoute = StudioRoute.MainShell }
                    )
                }

                StudioRoute.Collage -> {
                    CollageScreen(
                        viewModel = viewModel,
                        onBack = { currentRoute = StudioRoute.MainShell },
                        onOpenInEditor = { currentRoute = StudioRoute.Editor }
                    )
                }

                StudioRoute.Passport -> {
                    PassportScreen(
                        viewModel = viewModel,
                        onBack = { currentRoute = StudioRoute.MainShell }
                    )
                }

                StudioRoute.BatchProcessor -> {
                    BatchProcessorScreen(
                        viewModel = viewModel,
                        onBack = { currentRoute = StudioRoute.MainShell },
                        onOpenProcessedInEditor = { file ->
                            viewModel.openImageUri(Uri.fromFile(file)) {
                                currentRoute = StudioRoute.Editor
                            }
                        }
                    )
                }

                is StudioRoute.BatchUtility -> {
                    ConverterResizerScreen(
                        initialMode = route.mode,
                        viewModel = viewModel,
                        onBack = { currentRoute = StudioRoute.MainShell }
                    )
                }

                StudioRoute.Templates -> {
                    TemplatesScreen(
                        viewModel = viewModel,
                        onBack = { currentRoute = StudioRoute.MainShell },
                        onTemplateCreated = { currentRoute = StudioRoute.Editor }
                    )
                }

                StudioRoute.MainShell -> {
                    val navItems: List<Triple<RootTab, String, Pair<ImageVector, ImageVector>>> = listOf(
                        Triple(RootTab.STUDIO, strings.navStudio, Icons.Filled.Home to Icons.Outlined.Home),
                        Triple(RootTab.PROJECTS, strings.navProjects, Icons.Filled.Folder to Icons.Outlined.Folder),
                        Triple(RootTab.SAVED, strings.navSaved, Icons.Filled.PhotoLibrary to Icons.Outlined.PhotoLibrary),
                        Triple(RootTab.SETTINGS, strings.navSettings, Icons.Filled.Settings to Icons.Outlined.Settings)
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar {
                                        navItems.forEach { (tab, label, icons) ->
                                            val selected = currentTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = { Icon(if (selected) icons.first else icons.second, contentDescription = label) },
                                                label = { Text(label) },
                                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                                if (useRail) {
                                    NavigationRail {
                                        navItems.forEach { (tab, label, icons) ->
                                            val selected = currentTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = { Icon(if (selected) icons.first else icons.second, contentDescription = label) },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    when (currentTab) {
                                        RootTab.STUDIO -> HomeScreen(
                                            projects = projects,
                                            savedExports = savedExports,
                                            recoverableDraft = recoverableDraft,
                                            onEditPhoto = { launchPhotoPicker(EditorToolTab.ADJUST) },
                                            onCameraCapture = { launchCamera() },
                                            onTrySample = {
                                                viewModel.openSamplePhoto(EditorToolTab.ADJUST) {
                                                    currentRoute = StudioRoute.Editor
                                                }
                                            },
                                            onOpenCollage = { currentRoute = StudioRoute.Collage },
                                            onOpenBgRemover = { launchPhotoPicker(EditorToolTab.BACKGROUND, "bg_remove") },
                                            onOpenBgChanger = { launchPhotoPicker(EditorToolTab.BACKGROUND, "bg_change") },
                                            onOpenObjectRemover = { launchPhotoPicker(EditorToolTab.DRAWING, "object_remove") },
                                            onOpenEnhancer = { launchPhotoPicker(EditorToolTab.ADJUST, "auto_enhance") },
                                            onOpenResizer = { currentRoute = StudioRoute.BatchUtility("resizer") },
                                            onOpenConverter = { currentRoute = StudioRoute.BatchUtility("converter") },
                                            onOpenCompressor = { currentRoute = StudioRoute.BatchUtility("compressor") },
                                            onOpenBatchProcessor = { currentRoute = StudioRoute.BatchProcessor },
                                            onOpenPassport = { currentRoute = StudioRoute.Passport },
                                            onOpenTextOnPhoto = { launchPhotoPicker(EditorToolTab.TEXT, "add_text") },
                                            onOpenTemplates = { currentRoute = StudioRoute.Templates },
                                            onOpenProject = { proj ->
                                                viewModel.openProject(proj) { currentRoute = StudioRoute.Editor }
                                            },
                                            onSeeAllProjects = { currentTab = RootTab.PROJECTS },
                                            onSeeAllSaved = { currentTab = RootTab.SAVED },
                                            onOpenSavedInEditor = { exp ->
                                                val f = File(exp.filePath)
                                                if (f.exists()) {
                                                    viewModel.openImageUri(Uri.fromFile(f)) {
                                                        currentRoute = StudioRoute.Editor
                                                    }
                                                }
                                            }
                                        )

                                        RootTab.PROJECTS -> ProjectsScreen(
                                            projects = projects,
                                            onOpenProject = { proj ->
                                                viewModel.openProject(proj) { currentRoute = StudioRoute.Editor }
                                            },
                                            onRenameProject = viewModel::renameProject,
                                            onDuplicateProject = viewModel::duplicateProject,
                                            onDeleteProject = viewModel::deleteProject,
                                            onExportBundle = viewModel::exportProjectBundle
                                        )

                                        RootTab.SAVED -> SavedImagesScreen(
                                            exports = savedExports,
                                            onEditSaved = { uri ->
                                                viewModel.openImageUri(uri) { currentRoute = StudioRoute.Editor }
                                            },
                                            onDeleteSaved = viewModel::deleteSavedExport
                                        )

                                        RootTab.SETTINGS -> SettingsScreen(
                                            settings = settings,
                                            cacheBytes = storageStats.first,
                                            storageBytes = storageStats.second,
                                            onLanguageChange = viewModel::setLanguage,
                                            onThemeChange = viewModel::setTheme,
                                            onFormatChange = viewModel::setDefaultFormat,
                                            onQualityChange = viewModel::setDefaultQuality,
                                            onAutoSaveChange = viewModel::setAutoSave,
                                            onTextScaleChange = viewModel::setTextScale,
                                            onClearCache = viewModel::clearCache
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
