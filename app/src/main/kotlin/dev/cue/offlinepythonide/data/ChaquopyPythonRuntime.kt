package dev.cue.offlinepythonide.data

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.cue.offlinepythonide.domain.PythonRunResult
import dev.cue.offlinepythonide.domain.PythonRuntime
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Thread-safe, offline CPython bridge. Stop and timeout checks are cooperative at Python line events. */
class ExecutionCancellation {
    @Volatile private var requested = false
    fun requestStop() { requested = true }
    fun isCancelled(): Boolean = requested
}

@Singleton
class ChaquopyPythonRuntime @Inject constructor(
    @ApplicationContext private val context: Context,
) : PythonRuntime {
    private val interpreterLock = Mutex()
    private val activeTokens = ConcurrentHashMap<String, ExecutionCancellation>()

    override suspend fun execute(
        source: String,
        sessionId: String,
        projectRoot: String,
        inputLines: List<String>,
        timeoutMs: Long,
    ): PythonRunResult = withContext(Dispatchers.IO) {
        activeTokens[sessionId]?.requestStop()
        interpreterLock.withLock {
            val token = ExecutionCancellation()
            activeTokens[sessionId] = token
            try {
                ensureStarted()
                val builtins = Python.getInstance().getModule("builtins")
                installBootstrap(builtins)
                val started = System.nanoTime()
                val payload = builtins.callAttr(
                    "_cue_ide_execute",
                    source,
                    sessionId,
                    JSONArray(inputLines).toString(),
                    timeoutMs.coerceIn(250L, 120_000L),
                    token,
                    projectRoot,
                    packagesDirectory().absolutePath,
                    onlinePackagesDirectory().absolutePath,
                    "main.py",
                ).toString()
                val result = JSONObject(payload)
                PythonRunResult(
                    stdout = result.optString("stdout"),
                    stderr = result.optString("stderr"),
                    errorType = result.optString("error_type").takeIf { it.isNotBlank() },
                    durationMs = result.optLong("duration_ms", (System.nanoTime() - started) / 1_000_000),
                    truncated = result.optBoolean("truncated"),
                )
            } catch (failure: Throwable) {
                PythonRunResult(
                    stdout = "",
                    stderr = "${failure.javaClass.simpleName}: ${failure.message.orEmpty()}",
                    errorType = failure.javaClass.simpleName,
                )
            } finally {
                activeTokens.remove(sessionId, token)
            }
        }
    }

    override suspend fun installPackage(requirement: String): String = withContext(Dispatchers.IO) {
        val cleanRequirement = requirement.trim()
        require(cleanRequirement.length <= 240 && PACKAGE_REQUIREMENT.matches(cleanRequirement)) {
            "Enter a package name or a simple version constraint, such as requests or requests==2.32.4."
        }
        interpreterLock.withLock {
            ensureStarted()
            val builtins = Python.getInstance().getModule("builtins")
            installBootstrap(builtins)
            val base = packagesBaseDirectory().apply { mkdirs() }
            val installed = onlinePackagesDirectory()
            val staging = File(base, "pypi-staging")
            val backup = File(base, "pypi-backup")
            if (!installed.exists() && backup.exists()) {
                require(backup.renameTo(installed)) { "Could not restore the previously installed packages." }
            }
            if (installed.exists()) require(installed.isDirectory) { "The PyPI package location is not a directory." }
            backup.deleteRecursively()
            val pipWheel = bundledPipWheel()
            staging.deleteRecursively()
            try {
                if (installed.isDirectory) installed.copyRecursively(staging, overwrite = true) else staging.mkdirs()
                val previousDistributions = distributionDirectories(staging).map { it.name }.toSet()
                val payload = builtins.callAttr("_cue_ide_pip_install", cleanRequirement, staging.absolutePath, pipWheel.absolutePath).toString()
                val result = JSONObject(payload)
                val transcript = listOf(result.optString("stdout"), result.optString("stderr"))
                    .filter { it.isNotBlank() }.joinToString("\n").trim()
                require(result.optInt("return_code", 1) == 0) {
                    transcript.ifBlank { "pip could not install a compatible package." }
                }
                pruneSupersededDistributions(staging, previousDistributions)
                require(directorySize(staging, MAX_ONLINE_PACKAGES_BYTES) <= MAX_ONLINE_PACKAGES_BYTES) {
                    "Installed pure-Python packages exceed the 250 MB storage limit."
                }
                if (installed.exists()) require(installed.renameTo(backup)) { "Could not prepare the existing package set for update." }
                if (!staging.renameTo(installed)) {
                    if (backup.exists()) backup.renameTo(installed)
                    error("Could not finalize the package installation.")
                }
                backup.deleteRecursively()
                "Installed $cleanRequirement and its pure-Python dependencies. They are saved for offline use."
            } catch (failure: Throwable) {
                staging.deleteRecursively()
                if (!installed.exists() && backup.exists()) backup.renameTo(installed)
                throw failure
            } finally {
                staging.deleteRecursively()
                if (installed.exists()) backup.deleteRecursively()
            }
        }
    }

    override fun stop(sessionId: String) {
        activeTokens[sessionId]?.requestStop()
    }

    override suspend fun restart(sessionId: String): Unit = withContext(Dispatchers.IO) {
        activeTokens[sessionId]?.requestStop()
        interpreterLock.withLock {
            ensureStarted()
            val builtins = Python.getInstance().getModule("builtins")
            installBootstrap(builtins)
            builtins.callAttr("_cue_ide_reset", sessionId)
        }
        Unit
    }

    private fun installBootstrap(builtins: com.chaquo.python.PyObject) {
        val namespace = builtins.callAttr("vars", builtins)
        builtins.callAttr("exec", BOOTSTRAP, namespace, namespace)
    }

    private fun ensureStarted() {
        if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
    }

    private fun packagesBaseDirectory() = java.io.File(context.filesDir, "python-packages")
    private fun packagesDirectory() = java.io.File(packagesBaseDirectory(), "installed").apply { mkdirs() }
    private fun onlinePackagesDirectory() = java.io.File(packagesBaseDirectory(), "pypi")

    private fun bundledPipWheel(): File {
        val base = packagesBaseDirectory().apply { mkdirs() }
        val wheel = File(base, "pip-25.2-py3-none-any.whl")
        if (!wheel.isFile || wheel.length() <= 1_000_000L) {
            val staging = File(base, "pip-wheel.tmp")
            staging.delete()
            context.assets.open("pip-25.2-py3-none-any.whl").use { input ->
                staging.outputStream().use(input::copyTo)
            }
            require(staging.length() > 1_000_000L) { "Bundled pip runtime is missing or incomplete." }
            wheel.delete()
            require(staging.renameTo(wheel)) { "Could not prepare the bundled pip runtime." }
        }
        require(wheel.length() > 1_000_000L) { "Bundled pip runtime is missing or incomplete." }
        return wheel
    }

    private fun distributionDirectories(site: File): List<File> = site.listFiles()?.filter {
        it.isDirectory && it.name.endsWith(".dist-info", ignoreCase = true) && File(it, "METADATA").isFile
    }.orEmpty()

    private fun distributionName(directory: File): String? = File(directory, "METADATA").useLines { lines ->
        lines.firstOrNull { it.startsWith("Name:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun pruneSupersededDistributions(site: File, previousNames: Set<String>) {
        val distributions = distributionDirectories(site)
        val newlyAdded = distributions.filter { it.name !in previousNames }
            .mapNotNull { directory -> distributionName(directory)?.let { directory to canonicalDistributionName(it) } }
        if (newlyAdded.isEmpty()) return
        val replacements = newlyAdded.groupBy { it.second }.mapValues { (_, entries) -> entries.maxBy { it.first.lastModified() }.first }
        val obsolete = distributions.filter { directory ->
            val name = distributionName(directory)?.let(::canonicalDistributionName) ?: return@filter false
            name in replacements && directory != replacements[name]
        }
        if (obsolete.isEmpty()) return
        val retainedRecords = distributions.filterNot { it in obsolete }
            .flatMap(::recordedFiles).toSet()
        obsolete.forEach { directory ->
            recordedFiles(directory).filterNot { it in retainedRecords }.forEach { relative ->
                deleteRecordedFile(site, relative)
            }
            directory.deleteRecursively()
        }
    }

    private fun recordedFiles(distribution: File): List<String> =
        File(distribution, "RECORD").takeIf { it.isFile }?.readLines()?.mapNotNull(::firstCsvColumn).orEmpty()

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

    private fun deleteRecordedFile(site: File, relative: String) {
        val root = site.canonicalFile
        val file = File(root, relative).canonicalFile
        if (!file.path.startsWith(root.path + File.separator)) return
        if (file.isFile) file.delete()
        var parent = file.parentFile
        while (parent != null && parent.path.startsWith(root.path + File.separator) && parent.list()?.isEmpty() == true) {
            parent.delete()
            parent = parent.parentFile
        }
    }

    private fun canonicalDistributionName(value: String): String =
        value.lowercase(java.util.Locale.ROOT).replace(Regex("[-_.]+"), "-").trim('-')

    private fun directorySize(directory: File, limit: Long): Long {
        var total = 0L
        directory.walkTopDown().forEach { file ->
            if (file.isFile) {
                total += file.length()
                require(total <= limit) { "Installed pure-Python packages exceed the 250 MB storage limit." }
            }
        }
        return total
    }

    companion object {
        private const val MAX_ONLINE_PACKAGES_BYTES = 250L * 1024L * 1024L
        private val PACKAGE_REQUIREMENT = Regex(
            """^[A-Za-z0-9][A-Za-z0-9._-]*(?:\[[A-Za-z0-9_,.-]+\])?(?:\s*(?:===|==|~=|!=|<=|>=|<|>)\s*[A-Za-z0-9][A-Za-z0-9.*+!_-]*(?:\s*,\s*(?:===|==|~=|!=|<=|>=|<|>)\s*[A-Za-z0-9][A-Za-z0-9.*+!_-]*)*)?$""",
        )
        /** Python glue remains embedded in Kotlin; user-authored programs are passed to CPython at runtime. */
        private val BOOTSTRAP = """
import builtins as _cue_b, io as _cue_io, json as _cue_json, os as _cue_os
import sys as _cue_sys, time as _cue_time, traceback as _cue_tb
_cue_sessions = globals().setdefault('_cue_ide_sessions', {})
class _CueInterrupted(Exception):
    pass
class _CueLimitedWriter:
    def __init__(self, limit):
        self._stream = _cue_io.StringIO()
        self._limit = limit
        self._written = 0
        self.truncated = False
    def write(self, value):
        text = str(value)
        remain = max(0, self._limit - self._written)
        if remain:
            self._stream.write(text[:remain])
            self._written += min(remain, len(text))
        if len(text) > remain:
            self.truncated = True
        return len(text)
    def flush(self):
        return None
    def getvalue(self):
        return self._stream.getvalue()
def _cue_ide_execute(code, session_id, input_json, timeout_ms, cancel_signal, project_root, package_root, online_root, filename):
    start = _cue_time.monotonic()
    stdout = _CueLimitedWriter(512 * 1024)
    stderr = _CueLimitedWriter(512 * 1024)
    old_out, old_err, old_input, old_cwd = _cue_sys.stdout, _cue_sys.stderr, _cue_b.input, _cue_os.getcwd()
    old_trace = _cue_sys.gettrace()
    inputs = iter(_cue_json.loads(input_json))
    globals_dict = _cue_sessions.setdefault(str(session_id), {'__name__': '__main__', '__builtins__': _cue_b})
    globals_dict['__file__'] = _cue_os.path.join(project_root, filename)
    _cue_sys.stdout, _cue_sys.stderr = stdout, stderr
    def cue_input(prompt=''):
        if prompt:
            stdout.write(prompt)
        try:
            return next(inputs)
        except StopIteration:
            raise EOFError('No queued input is available; add input lines before running.')
    _cue_b.input = cue_input
    try:
        if _cue_os.path.isdir(project_root):
            _cue_os.chdir(project_root)
        if package_root and _cue_os.path.isdir(package_root):
            _cue_sys.path.insert(0, package_root)
            for entry in _cue_os.listdir(package_root):
                candidate = _cue_os.path.join(package_root, entry)
                if _cue_os.path.isdir(candidate):
                    _cue_sys.path.insert(0, candidate)
        if online_root and _cue_os.path.isdir(online_root):
            _cue_sys.path.insert(0, online_root)
        deadline = start + max(0.25, float(timeout_ms) / 1000.0)
        def cue_trace(frame, event, arg):
            if event == 'line' and frame.f_code.co_filename == filename:
                if cancel_signal.isCancelled():
                    raise _CueInterrupted('Execution stopped by user.')
                if _cue_time.monotonic() > deadline:
                    raise TimeoutError('Execution timed out.')
            return cue_trace
        _cue_sys.settrace(cue_trace)
        compiled = compile(code, filename, 'exec')
        exec(compiled, globals_dict, globals_dict)
        error_type = ''
    except BaseException as exc:
        error_type = type(exc).__name__
        stderr.write(_cue_tb.format_exc(limit=30))
    finally:
        _cue_sys.settrace(old_trace)
        _cue_b.input = old_input
        _cue_sys.stdout, _cue_sys.stderr = old_out, old_err
        try:
            _cue_os.chdir(old_cwd)
        except Exception:
            pass
        package_roots = (package_root, online_root)
        _cue_sys.path[:] = [p for p in _cue_sys.path if not any(p == root or (isinstance(p, str) and p.startswith(root + _cue_os.sep)) for root in package_roots if root)]
    return _cue_json.dumps({
        'stdout': stdout.getvalue(), 'stderr': stderr.getvalue(), 'error_type': error_type,
        'duration_ms': int((_cue_time.monotonic() - start) * 1000),
        'truncated': stdout.truncated or stderr.truncated,
    })
def _cue_ide_reset(session_id):
    _cue_sessions.pop(str(session_id), None)
def _cue_ide_pip_install(requirement, target, pip_archive):
    _cue_os.makedirs(target, exist_ok=True)
    out, err = _cue_io.StringIO(), _cue_io.StringIO()
    added_path = pip_archive not in _cue_sys.path
    if added_path:
        _cue_sys.path.insert(0, pip_archive)
    try:
        import contextlib as _cue_contextlib
        from pip._internal.cli.main import main as _cue_pip_main
        args = [
            'install', '--disable-pip-version-check', '--no-input', '--no-cache-dir', '--no-compile',
            '--upgrade', '--use-deprecated=legacy-certs', '--index-url', 'https://pypi.org/simple',
            '--only-binary=:all:', '--platform', 'any', '--implementation', 'py',
            '--python-version', '3.11', '--abi', 'none', '--timeout', '20', '--retries', '2',
            '--target', target, requirement,
        ]
        with _cue_contextlib.redirect_stdout(out), _cue_contextlib.redirect_stderr(err):
            return_code = _cue_pip_main(args)
    except BaseException as exc:
        return_code = 1
        err.write(type(exc).__name__ + ': ' + str(exc))
    finally:
        if added_path:
            try:
                _cue_sys.path.remove(pip_archive)
            except ValueError:
                pass
    return _cue_json.dumps({'return_code': return_code or 0, 'stdout': out.getvalue(), 'stderr': err.getvalue()})
""".trimIndent()
    }
}
