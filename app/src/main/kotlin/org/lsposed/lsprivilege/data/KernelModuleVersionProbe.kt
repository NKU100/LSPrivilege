package org.lsposed.lsprivilege.data

import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders

internal object KernelModuleVersionProbe {
    private val UapiPattern = Regex("""\(uapi:\s*(\d+)\)""")

    fun probeUapi(
        daemon: ManagerScanner.DaemonCandidate,
        onLog: (String) -> Unit,
        runner: LoaderCapabilityRunner = ProcessProbeRunner,
    ): Int? {
        if (daemon.loader != KernelModuleLoaders.KERNELSU) return null
        val result = try {
            runner.run(listOf(daemon.binary.absolutePath, "--version"))
        } catch (error: Exception) {
            onLog("<k> ksud version probe failed: ${error.message}")
            return null
        }
        if (result.exitCode != 0) {
            onLog("<k> ksud version probe exited with code ${result.exitCode}")
            return null
        }
        val uapi = parseUapi(result.output)
        if (uapi == null) {
            onLog("<k> ksud version probe did not report uapi")
        }
        return uapi
    }

    internal fun parseUapi(output: String): Int? =
        UapiPattern.find(output)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
}
