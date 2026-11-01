package dev.cue.offlinepythonide.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.cue.offlinepythonide.domain.IdeFile
import dev.cue.offlinepythonide.domain.ProjectInfo
import dev.cue.offlinepythonide.domain.ProjectRepository
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class FileProjectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProjectRepository {
    private val workspace get() = File(context.filesDir, "workspace/projects")
    private val preferences get() = context.getSharedPreferences("ide_state", Context.MODE_PRIVATE)
    private val activeName get() = preferences.getString("active_project", null)

    override suspend fun ensureWorkspace(): ProjectInfo = withContext(Dispatchers.IO) {
        workspace.mkdirs()
        val name = activeName?.takeIf { validProjectName(it) && File(workspace, it).isDirectory } ?: "FirstProject"
        val root = File(workspace, name).apply { mkdirs() }
        val main = File(root, "main.py")
        if (!main.exists()) main.writeText("# Welcome to your offline Python workspace\nprint('Hello from Python!')\n", StandardCharsets.UTF_8)
        preferences.edit { putString("active_project", name) }
        info(root)
    }

    override suspend fun listProjects(): List<ProjectInfo> = withContext(Dispatchers.IO) {
        workspace.mkdirs()
        workspace.listFiles()?.filter { it.isDirectory && validProjectName(it.name) }
            ?.map(::info)?.sortedByDescending { it.modifiedAt }.orEmpty()
    }

    override suspend fun createProject(name: String): ProjectInfo = withContext(Dispatchers.IO) {
        val safe = sanitizeProjectName(name)
        require(safe.isNotBlank()) { "Enter a project name using letters, numbers, spaces, _ or -." }
        val root = File(workspace, safe)
        require(root.mkdirs()) { "A project named $safe already exists." }
        File(root, "main.py").writeText("print('Hello from $safe!')\n", StandardCharsets.UTF_8)
        preferences.edit { putString("active_project", safe) }
        info(root)
    }

    override suspend fun openProject(name: String): ProjectInfo = withContext(Dispatchers.IO) {
        require(validProjectName(name)) { "Invalid project name." }
        val root = File(workspace, name)
        require(root.isDirectory) { "Project not found." }
        preferences.edit { putString("active_project", name) }
        info(root)
    }

    override suspend fun listFiles(): List<IdeFile> = withContext(Dispatchers.IO) {
        val root = currentRoot()
        val result = ArrayList<IdeFile>()
        fun visit(directory: File) {
            directory.listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })?.forEach { file ->
                if (file.name == ".packages") return@forEach
                result += IdeFile(file.relativeTo(root).invariantSeparatorsPath, file.name, file.isDirectory, file.length(), file.lastModified())
                if (file.isDirectory) visit(file)
            }
        }
        visit(root)
        result
    }

    override suspend fun readFile(path: String): String = withContext(Dispatchers.IO) {
        val file = resolve(path)
        require(file.isFile) { "File not found." }
        require(file.length() <= MAX_EDIT_BYTES) { "This file is larger than the editor's 10 MB safety limit." }
        file.readText(StandardCharsets.UTF_8)
    }

    override suspend fun saveFile(path: String, content: String): Unit = withContext(Dispatchers.IO) {
        val file = resolve(path)
        require(content.toByteArray(StandardCharsets.UTF_8).size <= MAX_EDIT_BYTES) { "This file is larger than the editor's 10 MB safety limit." }
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, ".${file.name}.saving")
        temp.writeText(content, StandardCharsets.UTF_8)
        if (file.exists() && !file.delete()) { temp.delete(); error("Could not replace ${file.name}.") }
        if (!temp.renameTo(file)) { temp.copyTo(file, overwrite = true); temp.delete() }
        file.setLastModified(System.currentTimeMillis())
        Unit
    }

    override suspend fun createFile(path: String) = withContext(Dispatchers.IO) {
        val file = resolve(path)
        file.parentFile?.mkdirs()
        require(file.createNewFile()) { "That file already exists." }
    }

    override suspend fun createDirectory(path: String) = withContext(Dispatchers.IO) {
        val directory = resolve(path)
        require(directory.mkdirs()) { "Could not create folder; it may already exist." }
    }

    override suspend fun rename(path: String, newName: String) = withContext(Dispatchers.IO) {
        require(newName.matches(Regex("[A-Za-z0-9_. -]{1,100}")) && newName != "." && newName != "..") { "Use a simple file or folder name." }
        val original = resolve(path)
        val target = File(original.parentFile, newName)
        require(!target.exists()) { "A file with that name already exists." }
        require(original.renameTo(target)) { "Rename failed." }
    }

    override suspend fun delete(path: String) = withContext(Dispatchers.IO) {
        val file = resolve(path)
        require(file != currentRoot() && file != File(currentRoot(), ".packages")) { "This folder cannot be deleted." }
        require(file.deleteRecursively()) { "Delete failed." }
    }

    override suspend fun importFile(file: File): String = withContext(Dispatchers.IO) {
        require(file.isFile) { "Choose a file to import." }
        require(file.length() <= MAX_EDIT_BYTES) { "Files over 10 MB are not imported into the editor." }
        val name = file.name.replace(Regex("[^A-Za-z0-9_. -]"), "_").take(100).ifBlank { "import.py" }
        var target = resolve(name)
        var suffix = 1
        while (target.exists()) {
            val base = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "").let { if (it == name) "" else ".$it" }
            target = resolve("$base-$suffix$ext")
            suffix++
        }
        target.parentFile?.mkdirs()
        file.copyTo(target)
        target.relativeTo(currentRoot()).invariantSeparatorsPath
    }

    private fun currentRoot(): File {
        val name = activeName?.takeIf(::validProjectName) ?: "FirstProject"
        val root = File(workspace, name).canonicalFile
        workspace.mkdirs()
        root.mkdirs()
        return root
    }

    private fun resolve(relativePath: String): File {
        require(relativePath.isNotBlank() && !relativePath.startsWith('/') && '\\' !in relativePath) { "Invalid relative path." }
        val root = currentRoot().canonicalFile
        val result = File(root, relativePath).canonicalFile
        require(result.path.startsWith(root.path + File.separator)) { "Path escapes the project folder." }
        return result
    }

    private fun info(root: File) = ProjectInfo(root.name, root.canonicalPath, root.lastModified())
    private fun validProjectName(name: String) = name.matches(Regex("[A-Za-z0-9_-]{1,48}"))
    private fun sanitizeProjectName(name: String) = name.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(48)

    companion object { private const val MAX_EDIT_BYTES = 10L * 1024L * 1024L }
}
