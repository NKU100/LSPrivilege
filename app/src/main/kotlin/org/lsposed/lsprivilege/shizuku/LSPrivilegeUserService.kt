package org.lsposed.lsprivilege.shizuku

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.ParcelFileDescriptor.AutoCloseInputStream
import android.os.Process
import androidx.annotation.Keep
import org.lsposed.lsprivilege.data.ManagerScanner
import org.lsposed.lsprivilege.data.NativeProfileDocument
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean

@Keep
class LSPrivilegeUserService(private val context: Context) : ILSPrivilegeUserService.Stub() {
    private val running = AtomicBoolean(false)

    private companion object {
        const val StatusMarker = "\u001ePRIV_STATUS"
        const val StatusAck = "\u001ePRIV_STATUS_ACK\n"
        const val StatusDisabled = "\u001ePRIV_STATUS_DISABLED"
    }

    override fun runExploit(
        primaryCpu: Int,
        consumerCpu: Int,
        safeMode: Boolean,
        forceAttack: Boolean,
        profileBlob: ByteArray,
        debugDir: String?,
        callback: ILSPrivilegeCallback,
        statusCallback: ILSPrivilegeStatusCallback,
    ) = startRun(
        primaryCpu,
        consumerCpu,
        safeMode,
        forceAttack,
        profileBlob,
        debugDir,
        null,
        null,
        callback,
        statusCallback,
    )

    override fun runExploitAsManager(
        primaryCpu: Int,
        consumerCpu: Int,
        safeMode: Boolean,
        forceAttack: Boolean,
        profileBlob: ByteArray,
        debugDir: String?,
        managerPackage: String?,
        callback: ILSPrivilegeCallback,
        statusCallback: ILSPrivilegeStatusCallback,
    ) = startRun(
        primaryCpu,
        consumerCpu,
        safeMode,
        forceAttack,
        profileBlob,
        debugDir,
        managerPackage,
        null,
        callback,
        statusCallback,
    )

    override fun runExploitWithKernelModuleAsManager(
        primaryCpu: Int,
        consumerCpu: Int,
        safeMode: Boolean,
        forceAttack: Boolean,
        profileBlob: ByteArray,
        debugDir: String?,
        managerPackage: String?,
        daemonPath: String?,
        loader: String,
        kernelModuleFd: ParcelFileDescriptor,
        kernelModuleSha256: String,
        kernelModuleSize: Long,
        callback: ILSPrivilegeCallback,
        statusCallback: ILSPrivilegeStatusCallback,
    ) {
        val fd = runCatching { kernelModuleFd.detachFd() }.getOrElse { error ->
            runCatching { kernelModuleFd.close() }
            callback.onLog("<s> error: cannot receive kernel module fd: ${error.message}")
            callback.onComplete(1)
            return
        }
        val module = KernelModuleRequest(
            fd = ParcelFileDescriptor.adoptFd(fd),
            sha256 = kernelModuleSha256,
            size = kernelModuleSize,
            daemonPath = daemonPath,
            loader = loader,
        )
        startRun(
            primaryCpu,
            consumerCpu,
            safeMode,
            forceAttack,
            profileBlob,
            debugDir,
            managerPackage,
            module,
            callback,
            statusCallback,
        )
    }

    private fun startRun(
        primaryCpu: Int,
        consumerCpu: Int,
        safeMode: Boolean,
        forceAttack: Boolean,
        profileBlob: ByteArray,
        debugDir: String?,
        managerPackage: String?,
        kernelModule: KernelModuleRequest?,
        callback: ILSPrivilegeCallback,
        statusCallback: ILSPrivilegeStatusCallback,
    ) {
        if (!running.compareAndSet(false, true)) {
            kernelModule?.close()
            callback.onLog("<s> error: another LSPrivilege process is already running")
            callback.onComplete(1)
            return
        }
        Thread({
            var stagedModule: File? = null
            val exitCode = try {
                runCatching {
                    require(Process.myUid() == Process.SHELL_UID) {
                        "Shizuku UserService uid=${Process.myUid()}, expected ${Process.SHELL_UID}"
                    }
                    val status = File("/proc/self/status").readText()
                    require(Regex("(?m)^Seccomp:\\s*0$").containsMatchIn(status)) {
                        "Shizuku UserService is still seccomp-filtered"
                    }
                    val release = System.getProperty("os.version", "").orEmpty()
                    require(profileBlob.size >= 16) { "profile blob is too short" }
                    // PROFILE-SUGGEST-01: recommend_shizuku is a suggestion; the
                    // blob's meta section carries it, and the app already chose the
                    // Shizuku path, so it is logged, never a gate.
                    if (NativeProfileDocument.fromBinary(profileBlob)?.recommendShizuku != 1u) {
                        callback.onLog("<s> kernel does not require Shizuku; running on user request")
                    }

                    val binary = File(context.applicationInfo.nativeLibraryDir, "liblsprivilege.so")
                    require(binary.isFile) { "missing LSPrivilege binary: ${binary.absolutePath}" }

                    val workDir = File("/data/local/tmp/lsprivilege").apply {
                        require(isDirectory || mkdirs()) { "cannot create $absolutePath" }
                    }
                    callback.onLog("<s> Shizuku ready: uid=${Process.myUid()} Seccomp=0")
                    callback.onLog("<s> kernel: $release")
                    if (kernelModule != null) {
                        val moduleDirectory = File(workDir, "kernel_modules")
                        stagedModule = AutoCloseInputStream(kernelModule.fd).use { input ->
                            ShizukuKernelModuleStager.stage(
                                source = input,
                                expectedSha256 = kernelModule.sha256,
                                expectedSize = kernelModule.size,
                                directory = moduleDirectory,
                                onLog = callback::onLog,
                            )
                        }
                        callback.onLog(
                            "<s> kernel module received over AIDL PFD path=${stagedModule.absolutePath}",
                        )
                    }
                    val selectedManager = managerPackage?.trim()?.takeIf(String::isNotEmpty)
                    val requestedDaemon =
                        kernelModule?.daemonPath?.takeIf(String::isNotBlank)?.let(::File)
                    if (kernelModule != null) {
                        require(selectedManager != null) {
                            "manager package is missing for ${kernelModule.loader}"
                        }
                        require(
                            ManagerScanner.daemonBelongsToPackage(
                                context.packageManager,
                                selectedManager,
                                requestedDaemon?.absolutePath,
                            ),
                        ) {
                            "daemon path does not belong to Manager $selectedManager"
                        }
                    }
                    val ksudPath = requestedDaemon
                        ?: ManagerScanner.resolveDaemonBinary(
                            context.packageManager,
                            selectedManager,
                        )
                    if (kernelModule != null) {
                        require(kernelModule.loader in KernelModuleLoaders.supported) {
                            "unsupported kernel module loader ${kernelModule.loader}"
                        }
                        require(ksudPath?.isFile == true) {
                            "resolved daemon is unavailable for ${kernelModule.loader}"
                        }
                        val manager = requireNotNull(selectedManager) {
                            "manager package is missing for ${kernelModule.loader}"
                        }
                        require(ManagerScanner.moduleLoaderFor(manager, ksudPath) == kernelModule.loader) {
                            "resolved daemon loader does not match ${kernelModule.loader}"
                        }
                    }
                    val isApatch = kernelModule?.loader == KernelModuleLoaders.APATCH ||
                        ManagerScanner.isApatch(ksudPath)
                    val daemonTag = if (isApatch) "[apd]" else "[ksu]"
                    if (ksudPath != null) {
                        callback.onLog(
                            "<s> ${if (isApatch) "apd" else "ksud"} resolved: " +
                                "${ksudPath.absolutePath} loader=${kernelModule?.loader ?: "auto"}",
                        )
                    } else {
                        callback.onLog("<s> warning: ksud/apd not found")
                    }
                    val nativeLog = File(workDir, ".lsprivilege_native.log").apply { writeText("") }
                    // U01-S14: per-run KernelSU/APatch log so a previous run's markers can
                    // never satisfy the handoff probe; the native process receives
                    // the resolved path via LSPRIVILEGE_KSU_LOG.
                    val ksuLog = File(workDir, "lsprivilege-ksu-${System.currentTimeMillis()}.log")
                    // v2: safe_mode lives in the meta section; there is no fixed
                    // slot offset, so the blob is rescanned and rewritten.
                    val effectiveBlob = if (safeMode) {
                        NativeProfileDocument.patchSafeMode(profileBlob) ?: profileBlob
                    } else {
                        profileBlob
                    }
                    val argv = mutableListOf(
                        binary.absolutePath,
                        "--lsprivilege-app-call",
                        "--enable-status-record",
                    )
                    if (forceAttack) {
                        argv += "--force-attack"
                    }
                    if (!debugDir.isNullOrEmpty()) {
                        argv += listOf("--dump-kernel-log", debugDir)
                    }
                    stagedModule?.let { module ->
                        argv += listOf(
                            "--kernel-module", module.absolutePath,
                            "--kernel-module-sha256", kernelModule!!.sha256,
                            "--kernel-module-size", kernelModule.size.toString(),
                        )
                    }
                    callback.onLog("<b> starting native: ${binary.absolutePath}")
                    ProcessBuilder(argv)
                        .directory(workDir)
                        .redirectErrorStream(true)
                        .redirectOutput(nativeLog)
                        .apply {
                            environment()["LSPRIVILEGE_HOME"] = workDir.absolutePath
                            environment()["TMPDIR"] = workDir.absolutePath
                            environment()["HOME"] = workDir.absolutePath
                            environment()["LSPRIVILEGE_KSU_LOG"] = ksuLog.absolutePath
                            if (ksudPath != null) {
                                environment()["LSPRIVILEGE_KSUD"] = ksudPath.absolutePath
                            }
                        }
                        .start()
                        .let { process ->
                            val stdinOut = process.outputStream
                            /* Length-prefixed PRIV1; stdin stays open for the ACK. */
                            runCatching {
                                val length = effectiveBlob.size
                                stdinOut.write(
                                    byteArrayOf(
                                        (length ushr 24).toByte(),
                                        (length ushr 16).toByte(),
                                        (length ushr 8).toByte(),
                                        length.toByte(),
                                    ),
                                )
                                stdinOut.write(effectiveBlob)
                                stdinOut.flush()
                            }
                            // The native process writes its log to a file and this
                            // tailer forwards lines asynchronously. Reading a pipe
                            // here applied backpressure inside the PI race window
                            // (every line also costs a binder round trip), which
                            // stalled the route and ended in a kernel panic.
                            val tailer = Thread({
                                relayLog(nativeLog, ksuLog, daemonTag, callback, statusCallback, stdinOut)
                            }, "lsprivilege-shizuku-tailer").apply {
                                isDaemon = true
                                start()
                            }
                            val exitCode = process.waitFor()
                            callback.onLog("<b> native exited code=$exitCode")
                            Thread.sleep(200)
                            tailer.interrupt()
                            tailer.join(1000)
                            exitCode
                        }
                }.getOrElse { error ->
                    runCatching { callback.onLog("<s> error: ${error.message}") }
                    1
                }
            } finally {
                kernelModule?.close()
                stagedModule?.let { module ->
                    if (module.delete()) {
                        runCatching { callback.onLog("<s> kernel module staging removed") }
                    }
                }
            }
            running.set(false)
            runCatching { callback.onComplete(exitCode) }
        }, "lsprivilege-shizuku-runner").start()
    }

    private data class KernelModuleRequest(
        val fd: ParcelFileDescriptor,
        val sha256: String,
        val size: Long,
        val daemonPath: String?,
        val loader: String,
    ) {
        fun close() = runCatching { fd.close() }
    }

    /** Forward complete native log lines without ever blocking the native
     * process; the file is the transport, binder is only the display path. */
    /** Forwards status events to the app (persist) and ACKs the native process;
     *  returns true when the line was a status event. */
    private fun handleStatusLine(
        line: String,
        statusCallback: ILSPrivilegeStatusCallback,
        stdinOut: java.io.OutputStream,
    ): Boolean {
        if (!line.startsWith(StatusMarker)) return false
        if (line.contains(StatusDisabled)) {
            runCatching { statusCallback.onStatus("", "disabled") }
            return true
        }
        val parts = line.removePrefix(StatusMarker).trim().split(' ')
        if (parts.size >= 2) {
            runCatching { statusCallback.onStatus(parts[0], parts[1]) }
            runCatching {
                stdinOut.write(StatusAck.toByteArray(Charsets.UTF_8))
                stdinOut.flush()
            }
        }
        return true
    }

    private fun drainCompleteLines(
        file: File,
        offset: Long,
        pending: StringBuilder,
        onLine: (String) -> Unit,
    ): Long {
        if (!file.isFile) return offset
        var cur = offset
        RandomAccessFile(file, "r").use { handle ->
            if (cur > handle.length()) {
                cur = 0
                pending.clear()
            }
            handle.seek(cur)
            while (true) {
                val byte = handle.read()
                if (byte == -1) break
                if (byte == '\n'.code) {
                    val line = pending.toString()
                    pending.clear()
                    cur = handle.filePointer
                    if (line.isNotEmpty()) onLine(line)
                } else {
                    pending.append(byte.toChar())
                }
            }
        }
        return cur
    }

    private fun relayLog(
        logFile: File,
        ksuLogFile: File,
        daemonTag: String,
        callback: ILSPrivilegeCallback,
        statusCallback: ILSPrivilegeStatusCallback,
        stdinOut: java.io.OutputStream,
    ) {
        var offset = 0L
        val pending = StringBuilder()
        var ksuOffset = 0L
        val ksuPending = StringBuilder()
        while (!Thread.currentThread().isInterrupted) {
            try {
                offset = drainCompleteLines(logFile, offset, pending) { line ->
                    if (!handleStatusLine(line, statusCallback, stdinOut)) {
                        runCatching { callback.onLog(line) }
                    }
                }
                ksuOffset = drainCompleteLines(ksuLogFile, ksuOffset, ksuPending) { line ->
                    runCatching { callback.onLog("$daemonTag $line") }
                }
                Thread.sleep(100)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            } catch (_: Exception) {
                try {
                    Thread.sleep(200)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return
                }
            }
        }
    }

    override fun destroy() {
        if (!running.get()) kotlin.system.exitProcess(0)
    }
}
