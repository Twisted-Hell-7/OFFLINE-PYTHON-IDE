package dev.cue.offlinepythonide.ui

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.cue.offlinepythonide.domain.IdeFile
import dev.cue.offlinepythonide.domain.InstalledPackage
import dev.cue.offlinepythonide.domain.PackageRepository
import dev.cue.offlinepythonide.domain.ProjectInfo
import dev.cue.offlinepythonide.domain.ProjectRepository
import dev.cue.offlinepythonide.domain.PythonRuntime
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

 data class IdeUiState(
    val projectName: String = "",
    val projects: List<ProjectInfo> = emptyList(),
    val files: List<IdeFile> = emptyList(),
    val currentFile: String = "main.py",
    val openTabs: List<String> = listOf("main.py"),
    val code: String = "",
    val output: String = "",
    val stderr: String = "",
    val errorType: String? = null,
    val runtimeMs: Long = 0,
    val isRunning: Boolean = false,
    val consoleVisible: Boolean = true,
    val inputDraft: String = "",
    val timeoutSeconds: Int = 10,
    val fontSize: Int = 15,
    val darkTheme: Boolean = true,
    val dynamicColors: Boolean = false,
    val installedPackages: List<InstalledPackage> = emptyList(),
    val busyMessage: String? = "Starting workspace…",
    val notice: String? = null,
)

@HiltViewModel
class IdeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projects: ProjectRepository,
    private val runtime: PythonRuntime,
    private val packages: PackageRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(IdeUiState())
    val state: StateFlow<IdeUiState> = _state.asStateFlow()
    private var saveJob: Job? = null
    private var activeSession = "default"

    init {
        context.getSharedPreferences("ide_preferences", Context.MODE_PRIVATE).also { prefs ->
            _state.update { it.copy(
                timeoutSeconds = prefs.getInt("timeout_seconds", 10).coerceIn(1, 120),
                fontSize = prefs.getInt("font_size", 15).coerceIn(11, 28),
                darkTheme = prefs.getBoolean("dark_theme", true),
                dynamicColors = prefs.getBoolean("dynamic_colors", false),
            ) }
        }
        viewModelScope.launch {
            runCatching {
                val project = projects.ensureWorkspace()
                activeSession = project.name
                val files = projects.listFiles()
                val code = runCatching { projects.readFile("main.py") }.getOrDefault("")
                _state.update { it.copy(projectName = project.name, projects = projects.listProjects(), files = files, currentFile = "main.py", openTabs = listOf("main.py"), code = code, busyMessage = null) }
                refreshPackages()
            }.onFailure { failure -> _state.update { it.copy(busyMessage = null, notice = failure.message ?: "Could not open workspace.") } }
        }
    }

    fun onCodeChanged(value: String) {
        _state.update { it.copy(code = value) }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(650)
            saveCurrent(showNotice = false)
        }
    }

    fun openFile(path: String) {
        viewModelScope.launch {
            saveCurrent(showNotice = false)
            runCatching { projects.readFile(path) }
                .onSuccess { code ->
                    _state.update { old -> old.copy(currentFile = path, code = code, openTabs = (old.openTabs - path) + path, notice = null) }
                }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Could not open file.") } }
        }
    }

    fun selectTab(path: String) = openFile(path)

    fun closeTab(path: String) {
        val remaining = _state.value.openTabs - path
        if (remaining.isEmpty()) return
        if (path == _state.value.currentFile) openFile(remaining.last())
        _state.update { it.copy(openTabs = remaining) }
    }

    fun saveNow() {
        saveJob?.cancel()
        viewModelScope.launch { saveCurrent(showNotice = true) }
    }

    private suspend fun saveCurrent(showNotice: Boolean) {
        val snapshot = _state.value
        if (snapshot.projectName.isBlank() || snapshot.currentFile.isBlank()) return
        runCatching { projects.saveFile(snapshot.currentFile, snapshot.code) }
            .onSuccess {
                if (showNotice) _state.update { it.copy(notice = "Saved ${snapshot.currentFile}") }
                _state.update { it.copy(files = projects.listFiles()) }
            }
            .onFailure { failure -> if (showNotice) _state.update { it.copy(notice = failure.message ?: "Save failed.") } }
    }

    fun createProject(name: String) {
        viewModelScope.launch {
            saveCurrent(showNotice = false)
            runCatching { projects.createProject(name) }
                .onSuccess { project ->
                    activeSession = project.name
                    val files = projects.listFiles()
                    val code = projects.readFile("main.py")
                    _state.update { it.copy(projectName = project.name, projects = projects.listProjects(), files = files, currentFile = "main.py", openTabs = listOf("main.py"), code = code, output = "", stderr = "", errorType = null, notice = "Project created.") }
                }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Could not create project.") } }
        }
    }

    fun openProject(name: String) {
        viewModelScope.launch {
            saveCurrent(showNotice = false)
            runCatching { projects.openProject(name) }
                .onSuccess { project ->
                    activeSession = project.name
                    val files = projects.listFiles()
                    val first = files.firstOrNull { !it.isDirectory && it.path.endsWith(".py") }?.path ?: "main.py"
                    val code = runCatching { projects.readFile(first) }.getOrDefault("")
                    _state.update { it.copy(projectName = project.name, files = files, currentFile = first, openTabs = listOf(first), code = code, output = "", stderr = "", errorType = null, notice = "Opened ${project.name}") }
                }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Could not open project.") } }
        }
    }

    fun createFile(path: String, isDirectory: Boolean = false) {
        viewModelScope.launch {
            runCatching { if (isDirectory) projects.createDirectory(path) else projects.createFile(path) }
                .onSuccess {
                    _state.update { it.copy(files = projects.listFiles(), notice = if (isDirectory) "Folder created." else "File created.") }
                    if (!isDirectory) openFile(path)
                }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Could not create item.") } }
        }
    }

    fun renameFile(path: String, newName: String) {
        viewModelScope.launch {
            runCatching { projects.rename(path, newName) }
                .onSuccess {
                    val newPath = path.substringBeforeLast('/', "").let { parent -> if (parent.isBlank()) newName else "$parent/$newName" }
                    _state.update { it.copy(files = projects.listFiles(), notice = "Renamed.") }
                    if (_state.value.currentFile == path) openFile(newPath)
                }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Rename failed.") } }
        }
    }

    fun deleteFile(path: String) {
        viewModelScope.launch {
            runCatching { projects.delete(path) }
                .onSuccess {
                    val files = projects.listFiles()
                    _state.update { it.copy(files = files, notice = "Deleted.") }
                    if (_state.value.currentFile == path || _state.value.currentFile.startsWith("$path/")) {
                        val fallback = files.firstOrNull { !it.isDirectory && it.path.endsWith(".py") }?.path ?: "main.py"
                        val content = runCatching { projects.readFile(fallback) }.getOrDefault("")
                        _state.update { it.copy(currentFile = fallback, code = content, openTabs = listOf(fallback)) }
                    }
                }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Delete failed.") } }
        }
    }

    fun importProjectFile(file: File) {
        viewModelScope.launch {
            runCatching { projects.importFile(file) }
                .onSuccess { path -> _state.update { it.copy(files = projects.listFiles(), notice = "Imported $path") }; openFile(path) }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Import failed.") } }
        }
    }

    fun runCode() {
        saveJob?.cancel()
        viewModelScope.launch {
            saveCurrent(showNotice = false)
            val snapshot = _state.value
            if (snapshot.isRunning) return@launch
            _state.update { it.copy(isRunning = true, consoleVisible = true, output = "", stderr = "", errorType = null, runtimeMs = 0, notice = null) }
            val input = snapshot.inputDraft.split('\n').filter { it.isNotEmpty() }
            runCatching {
                runtime.execute(snapshot.code, activeSession, projects.listProjects().firstOrNull { it.name == snapshot.projectName }?.path.orEmpty(), input, snapshot.timeoutSeconds * 1000L)
            }.onSuccess { result ->
                _state.update { it.copy(isRunning = false, output = result.stdout, stderr = result.stderr, errorType = result.errorType, runtimeMs = result.durationMs, inputDraft = "", notice = if (result.truncated) "Output was capped at 512 KB." else null) }
            }.onFailure { failure ->
                _state.update { it.copy(isRunning = false, stderr = failure.message.orEmpty(), errorType = failure.javaClass.simpleName) }
            }
        }
    }

    fun stopCode() {
        runtime.stop(activeSession)
        _state.update { it.copy(notice = "Stop requested…") }
    }

    fun restartInterpreter() {
        viewModelScope.launch {
            runtime.restart(activeSession)
            _state.update { it.copy(output = "", stderr = "", errorType = null, notice = "Interpreter session restarted.") }
        }
    }

    fun updateInputDraft(value: String) = _state.update { it.copy(inputDraft = value) }
    fun toggleConsole() = _state.update { it.copy(consoleVisible = !it.consoleVisible) }
    fun setConsoleVisible(visible: Boolean) = _state.update { it.copy(consoleVisible = visible) }
    fun setTimeout(seconds: Int) {
        val value = seconds.coerceIn(1, 120)
        _state.update { it.copy(timeoutSeconds = value) }
        context.getSharedPreferences("ide_preferences", Context.MODE_PRIVATE).edit { putInt("timeout_seconds", value) }
    }
    fun setFontSize(size: Int) {
        val value = size.coerceIn(11, 28)
        _state.update { it.copy(fontSize = value) }
        context.getSharedPreferences("ide_preferences", Context.MODE_PRIVATE).edit { putInt("font_size", value) }
    }
    fun setDarkTheme(dark: Boolean) {
        _state.update { it.copy(darkTheme = dark) }
        context.getSharedPreferences("ide_preferences", Context.MODE_PRIVATE).edit { putBoolean("dark_theme", dark) }
    }
    fun setDynamicColors(enabled: Boolean) {
        _state.update { it.copy(dynamicColors = enabled) }
        context.getSharedPreferences("ide_preferences", Context.MODE_PRIVATE).edit { putBoolean("dynamic_colors", enabled) }
    }

    fun installPackage(file: File) {
        viewModelScope.launch {
            _state.update { it.copy(busyMessage = "Installing offline package…") }
            runCatching { packages.installOfflineArchive(file) }
                .onSuccess { message -> refreshPackages(); _state.update { it.copy(busyMessage = null, notice = message) } }
                .onFailure { failure -> _state.update { it.copy(busyMessage = null, notice = failure.message ?: "Install failed.") } }
        }
    }

    fun installPackageFromPyPI(requirement: String) {
        viewModelScope.launch {
            _state.update { it.copy(busyMessage = "Connecting to PyPI and resolving dependencies…") }
            runCatching { runtime.installPackage(requirement) }
                .onSuccess { message -> refreshPackages(); _state.update { it.copy(busyMessage = null, notice = message) } }
                .onFailure { failure -> _state.update { it.copy(busyMessage = null, notice = failure.message ?: "PyPI install failed.") } }
        }
    }

    fun uninstallPackage(installedPackage: InstalledPackage) {
        viewModelScope.launch {
            runCatching { packages.uninstall(installedPackage) }
                .onSuccess { refreshPackages(); _state.update { it.copy(notice = "${installedPackage.name} removed.") } }
                .onFailure { failure -> _state.update { it.copy(notice = failure.message ?: "Uninstall failed.") } }
        }
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }
    fun showNotice(message: String) = _state.update { it.copy(notice = message) }

    private suspend fun refreshPackages() {
        _state.update { it.copy(installedPackages = packages.listInstalled()) }
    }

    override fun onCleared() {
        saveJob?.cancel()
        runtime.stop(activeSession)
        super.onCleared()
    }
}
