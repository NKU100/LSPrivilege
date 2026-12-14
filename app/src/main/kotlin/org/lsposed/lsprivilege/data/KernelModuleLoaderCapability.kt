package org.lsposed.lsprivilege.data

import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.RootLoadPlan
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

private const val ProbeTimeoutSeconds = 5L
private const val MaxProbeOutputBytes = 64 * 1024

internal data class LoaderCapabilityResult(
    val exitCode: Int,
    val output: String,
)

internal fun interface LoaderCapabilityRunner {
    fun run(command: List<String>): LoaderCapabilityResult
}

/**
 * Verifies that the selected loader advertises the explicit-module arguments
 * used later by the root script. The probe is read-only and runs before W1.
 */
internal object KernelModuleLoaderCapability {
    private val ModuleOption = Regex(
        "(?m)^\\s*--module(?:\\s+<[^>\\r\\n]+>|=\\S+|\\s|$)",
    )

    fun requireExplicitModule(
        plan: RootLoadPlan,
        onLog: (String) -> Unit,
        runner: LoaderCapabilityRunner = ProcessLoaderCapabilityRunner,
    ) {
        if (plan.candidate == null) return

        val daemon = requireNotNull(plan.daemon) {
            "kernel module loader daemon is unavailable"
        }
        val loader = requireNotNull(plan.loader) {
            "kernel module loader is unavailable"
        }
        val displayName = daemonName(loader)
        onLog("<k> checking loader capability: $displayName late-load --module")
        val result = try {
            runner.run(commandFor(daemon, loader))
        } catch (error: IOException) {
            throw IllegalStateException(
                "$displayName capability probe could not start: ${error.message}",
                error,
            )
        }
        check(result.exitCode == 0) {
            "$displayName capability probe exited with code ${result.exitCode}"
        }
        check(supportsExplicitModule(result.output)) {
            "$displayName does not support late-load --module"
        }
        onLog("<k> loader capability verified: $displayName late-load --module")
    }

    internal fun commandFor(daemon: File, loader: String): List<String> {
        daemonName(loader)
        return listOf(daemon.absolutePath, "late-load", "--help")
    }

    internal fun supportsExplicitModule(output: String): Boolean =
        ModuleOption.containsMatchIn(output)

    private fun daemonName(loader: String): String = when (loader) {
        KernelModuleLoaders.KERNELSU -> "ksud"
        KernelModuleLoaders.APATCH -> "apd"
        else -> error("unsupported kernel module loader: $loader")
    }
}

private object ProcessLoaderCapabilityRunner : LoaderCapabilityRunner {
    override fun run(command: List<String>): LoaderCapabilityResult {
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()
        val output = ByteArrayOutputStream()
        val reader = Thread(
            {
                process.inputStream.use { input ->
                    val buffer = ByteArray(4096)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        val remaining = MaxProbeOutputBytes - output.size()
                        if (remaining > 0) {
                            output.write(buffer, 0, minOf(count, remaining))
                        }
                    }
                }
            },
            "loader-capability-probe",
        ).apply {
            isDaemon = true
            start()
        }

        try {
            check(process.waitFor(ProbeTimeoutSeconds, TimeUnit.SECONDS)) {
                "loader capability probe timed out"
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
        reader.join(1000)
        if (reader.isAlive) {
            runCatching { process.inputStream.close() }
        }
        return LoaderCapabilityResult(
            exitCode = process.exitValue(),
            output = output.toByteArray().toString(StandardCharsets.UTF_8),
        )
    }
}
