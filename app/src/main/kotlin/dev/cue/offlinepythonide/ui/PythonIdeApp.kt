package dev.cue.offlinepythonide.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class NavItem(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
fun PythonIdeApp(viewModel: IdeViewModel) {
    val ui by viewModel.state.collectAsState()
    val dark = ui.darkTheme
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val navItems = remember { listOf(NavItem("editor", "Editor", Icons.Outlined.Code), NavItem("files", "Projects", Icons.Outlined.FolderOpen), NavItem("packages", "Packages", Icons.Outlined.Inventory2), NavItem("settings", "Settings", Icons.Outlined.Settings)) }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "editor"

    val projectPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val target = withContext(Dispatchers.IO) {
                    File(context.cacheDir, "import-${System.currentTimeMillis()}-${uri.lastPathSegment?.substringAfterLast('/')?.takeLast(32) ?: "file"}").also { file ->
                        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use(input::copyTo) } ?: error("Could not read selected file.")
                    }
                }
                viewModel.importProjectFile(target)
            }.onFailure { viewModel.showNotice(it.message ?: "Import failed.") }
        }
    }
    val packagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val target = withContext(Dispatchers.IO) {
                    File(context.cacheDir, "package-${System.currentTimeMillis()}-${uri.lastPathSegment?.substringAfterLast('/')?.takeLast(40) ?: "archive"}").also { file ->
                        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use(input::copyTo) } ?: error("Could not read selected archive.")
                    }
                }
                viewModel.installPackage(target)
            }.onFailure { viewModel.showNotice(it.message ?: "Package import failed.") }
        }
    }

    LaunchedEffect(ui.notice) {
        ui.notice?.let { message ->
            snackbar.showSnackbar(message)
            viewModel.dismissNotice()
        }
    }
    val colors = when {
        ui.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }

    MaterialTheme(colorScheme = colors) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { navController.navigate(item.route) { popUpTo(navController.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            icon = { androidx.compose.material3.Icon(item.icon, contentDescription = null) },
                            label = { androidx.compose.material3.Text(item.label) },
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(navController = navController, startDestination = "editor", modifier = androidx.compose.ui.Modifier.padding(padding)) {
                composable("editor") {
                    EditorScreen(
                        state = ui,
                        onCodeChanged = viewModel::onCodeChanged,
                        onSave = viewModel::saveNow,
                        onRun = viewModel::runCode,
                        onStop = viewModel::stopCode,
                        onToggleConsole = viewModel::toggleConsole,
                        onConsoleVisible = viewModel::setConsoleVisible,
                        onOpenFile = viewModel::openFile,
                        onSelectTab = viewModel::selectTab,
                        onCloseTab = viewModel::closeTab,
                        onResetInterpreter = viewModel::restartInterpreter,
                        onRunInputChanged = viewModel::updateInputDraft,
                        onGoToFiles = { navController.navigate("files") },
                    )
                }
                composable("files") {
                    FilesScreen(
                        state = ui,
                        onCreateProject = viewModel::createProject,
                        onOpenProject = viewModel::openProject,
                        onCreateFile = viewModel::createFile,
                        onRename = viewModel::renameFile,
                        onDelete = viewModel::deleteFile,
                        onOpenFile = { path -> viewModel.openFile(path); navController.navigate("editor") },
                        onImport = { projectPicker.launch(arrayOf("*/*")) },
                    )
                }
                composable("packages") {
                    PackagesScreen(
                        packages = ui.installedPackages,
                        busy = ui.busyMessage,
                        onInstall = { packagePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        onInstallFromPyPI = viewModel::installPackageFromPyPI,
                        onUninstall = viewModel::uninstallPackage,
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        state = ui,
                        onDarkTheme = viewModel::setDarkTheme,
                        onDynamicColors = viewModel::setDynamicColors,
                        onFontSize = viewModel::setFontSize,
                        onTimeout = viewModel::setTimeout,
                    )
                }
            }
        }
    }
}
