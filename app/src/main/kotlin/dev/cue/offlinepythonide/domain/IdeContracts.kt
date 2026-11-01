package dev.cue.offlinepythonide.domain

import java.io.File

 data class ProjectInfo(val name: String, val path: String, val modifiedAt: Long)
data class IdeFile(val path: String, val name: String, val isDirectory: Boolean, val sizeBytes: Long, val modifiedAt: Long)
data class PythonRunResult(
    val stdout: String,
    val stderr: String,
    val errorType: String? = null,
    val durationMs: Long = 0,
    val truncated: Boolean = false,
) {
    val succeeded: Boolean get() = errorType == null
}
data class InstalledPackage(val name: String, val version: String, val location: String)

interface ProjectRepository {
    suspend fun ensureWorkspace(): ProjectInfo
    suspend fun listProjects(): List<ProjectInfo>
    suspend fun createProject(name: String): ProjectInfo
    suspend fun openProject(name: String): ProjectInfo
    suspend fun listFiles(): List<IdeFile>
    suspend fun readFile(path: String): String
    suspend fun saveFile(path: String, content: String)
    suspend fun createFile(path: String)
    suspend fun createDirectory(path: String)
    suspend fun rename(path: String, newName: String)
    suspend fun delete(path: String)
    suspend fun importFile(file: File): String
}

interface PythonRuntime {
    suspend fun execute(source: String, sessionId: String, projectRoot: String, inputLines: List<String>, timeoutMs: Long): PythonRunResult
    fun stop(sessionId: String)
    suspend fun restart(sessionId: String)
    suspend fun installPackage(requirement: String): String
}

interface PackageRepository {
    suspend fun listInstalled(): List<InstalledPackage>
    suspend fun installOfflineArchive(archive: File): String
    suspend fun uninstall(installedPackage: InstalledPackage)
}
