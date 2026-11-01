package dev.cue.offlinepythonide.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.cue.offlinepythonide.domain.InstalledPackage
import dev.cue.offlinepythonide.domain.PackageRepository
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class OfflinePackageRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : PackageRepository {
    private val root get() = File(context.filesDir, "python-packages/installed")
    private val onlineRoot get() = File(context.filesDir, "python-packages/pypi")

    override suspend fun listInstalled(): List<InstalledPackage> = withContext(Dispatchers.IO) {
        root.mkdirs()
        onlineRoot.mkdirs()
        val local = root.listFiles()?.filter { it.isDirectory }?.mapNotNull { dir ->
            val meta = File(dir, "cue-package.properties")
            if (!meta.isFile) null else {
                val values = meta.readLines().mapNotNull { line ->
                    line.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] }
                }.toMap()
                InstalledPackage(values["name"] ?: dir.name, values["version"] ?: "local", dir.absolutePath)
            }
        }.orEmpty()
        val fromPyPI = onlineRoot.listFiles()?.filter { it.isDirectory && it.name.endsWith(".dist-info", ignoreCase = true) }
            ?.mapNotNull(::readDistributionMetadata).orEmpty()
        (local + fromPyPI).distinctBy { it.location }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    override suspend fun installOfflineArchive(archive: File): String = withContext(Dispatchers.IO) {
        require(archive.isFile) { "Package archive not found." }
        require(archive.length() <= MAX_ARCHIVE_BYTES) { "Archive exceeds the 100 MB safety limit." }
        val isWheel = archive.name.endsWith(".whl", ignoreCase = true)
        require(isWheel || archive.name.endsWith(".zip", ignoreCase = true)) { "Offline install supports .whl and .zip files." }
        var name = archive.name.substringBeforeLast('.').substringBeforeLast('-').replace('_', '-')
        var version = "local"
        if (isWheel) {
            val wheelName = archive.name.substringBeforeLast('.')
            val parts = wheelName.split('-')
            require(parts.size >= 5 && parts.takeLast(3).let { it[0].startsWith("py") && it[1] == "none" && it[2] == "any" }) {
                "Only pure-Python wheels tagged py*-none-any are supported offline. Native Android wheels need a compatible ABI build."
            }
            name = parts.first().replace('_', '-')
            version = parts.getOrNull(1) ?: version
        }
        require(name.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) { "Invalid package name." }
        val safeName = canonicalPackageName(name)
        val target = File(root, safeName)
        require(!target.exists()) { "Package $name is already installed; uninstall it first to replace it." }
        root.mkdirs()
        val staging = File(root, ".$safeName-${System.nanoTime()}.tmp").apply { mkdirs() }
        try {
            ZipFile(archive).use { zip ->
                var total = 0L
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    total += entry.size.coerceAtLeast(0)
                    require(total <= MAX_UNPACKED_BYTES) { "Unpacked package exceeds the 250 MB safety limit." }
                    val relative = entry.name.replace('\\', '/')
                    require(relative.isNotBlank() && !relative.startsWith('/') && relative.split('/').none { it == ".." }) { "Archive contains an unsafe path." }
                    val output = File(staging, relative).canonicalFile
                    require(output.path.startsWith(staging.canonicalPath + File.separator)) { "Archive path escapes its install folder." }
                    output.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input -> output.outputStream().use { out -> input.copyTo(out) } }
                }
            }
            File(staging, "cue-package.properties").writeText("name=$name\nversion=$version\n")
            require(staging.renameTo(target)) { "Could not finalize package install." }
            "$name $version installed from a local archive. Native extensions and dependency resolution are not included."
        } catch (failure: Throwable) {
            staging.deleteRecursively()
            throw failure
        }
    }

    override suspend fun uninstall(installedPackage: InstalledPackage) = withContext(Dispatchers.IO) {
        root.mkdirs()
        onlineRoot.mkdirs()
        val location = File(installedPackage.location).canonicalFile
        val localRoot = root.canonicalFile
        val pypiRoot = onlineRoot.canonicalFile
        when {
            location.parentFile == localRoot && File(location, "cue-package.properties").isFile -> {
                require(location.deleteRecursively()) { "Could not remove package." }
            }
            location.parentFile == pypiRoot && location.name.endsWith(".dist-info", ignoreCase = true) -> {
                val metadata = readDistributionMetadata(location)
                require(metadata != null && canonicalPackageName(metadata.name) == canonicalPackageName(installedPackage.name)) { "Package not found." }
                uninstallPyPIDistribution(location)
            }
            else -> error("Package location is not managed by this app.")
        }
    }

    private fun readDistributionMetadata(directory: File): InstalledPackage? {
        val metadata = File(directory, "METADATA")
        if (!metadata.isFile) return null
        var name: String? = null
        var version: String? = null
        metadata.useLines { lines ->
            lines.forEach { line ->
                when {
                    line.startsWith("Name:", ignoreCase = true) && name == null -> name = line.substringAfter(':').trim()
                    line.startsWith("Version:", ignoreCase = true) && version == null -> version = line.substringAfter(':').trim()
                }
            }
        }
        val packageName = name?.takeIf { it.isNotBlank() } ?: return null
        val packageVersion = version?.takeIf { it.isNotBlank() } ?: return null
        return InstalledPackage(packageName, packageVersion, directory.absolutePath)
    }

    private fun uninstallPyPIDistribution(distribution: File) {
        val site = onlineRoot.canonicalFile
        val record = File(distribution, "RECORD")
        require(record.isFile) { "Package has no wheel RECORD; refusing an unsafe removal." }
        val protectedFiles = site.listFiles()?.filter {
            it.isDirectory && it != distribution && it.name.endsWith(".dist-info", ignoreCase = true)
        }?.flatMap { other ->
            File(other, "RECORD").takeIf(File::isFile)?.readLines()?.mapNotNull(::firstCsvColumn).orEmpty()
        }?.toSet().orEmpty()
        val files = record.readLines().mapNotNull(::firstCsvColumn)
        files.forEach { relative ->
            if (relative.isBlank() || relative in protectedFiles) return@forEach
            val file = File(site, relative).canonicalFile
            if (!file.path.startsWith(site.path + File.separator)) return@forEach
            if (file.isFile) file.delete()
            var parent = file.parentFile
            while (parent != null && parent.path.startsWith(site.path + File.separator) && parent.list()?.isEmpty() == true) {
                parent.delete()
                parent = parent.parentFile
            }
        }
        require(distribution.deleteRecursively()) { "Could not remove package metadata." }
    }

    private fun firstCsvColumn(row: String): String? {
        if (row.isEmpty()) return null
        val result = StringBuilder()
        var index = 0
        var quoted = false
        if (row[0] == '"') {
            quoted = true
            index = 1
        }
        while (index < row.length) {
            val character = row[index]
            if (quoted && character == '"') {
                if (index + 1 < row.length && row[index + 1] == '"') {
                    result.append('"')
                    index += 2
                    continue
                }
                quoted = false
            } else if (!quoted && character == ',') {
                break
            } else {
                result.append(character)
            }
            index++
        }
        return result.toString().takeIf { it.isNotBlank() }
    }

    private fun canonicalPackageName(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("[-_.]+"), "-").trim('-')

    companion object {
        private const val MAX_ARCHIVE_BYTES = 100L * 1024L * 1024L
        private const val MAX_UNPACKED_BYTES = 250L * 1024L * 1024L
    }
}
