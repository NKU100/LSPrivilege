package org.lsposed.lsprivilege.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.DaemonKind
import java.io.File
import java.io.IOException

class KernelModuleVersionProbeTest {
    @Test
    fun `parses kernelSU uapi versions from ksud output`() {
        assertEquals(
            6,
            KernelModuleVersionProbe.parseUapi(
                "ksud 3.3.1-70-g24d0b541 (uapi: 6)\n",
            ),
        )
        assertEquals(
            7,
            KernelModuleVersionProbe.parseUapi(
                "warning: x\nksud 3.3.2-8-g45deccab (uapi: 7)\n",
            ),
        )
    }

    @Test
    fun `rejects missing or out of range uapi output`() {
        assertNull(KernelModuleVersionProbe.parseUapi("ksud 3.3.2"))
        assertNull(KernelModuleVersionProbe.parseUapi("ksud (uapi: 0)"))
        assertNull(KernelModuleVersionProbe.parseUapi("ksud (uapi: 999999999999999999999)"))
    }

    @Test
    fun `probe runs version command for official kernelSU daemon`() {
        val daemon = daemon()
        var command: List<String>? = null

        val uapi = KernelModuleVersionProbe.probeUapi(
            daemon = daemon,
            onLog = {},
            runner = LoaderCapabilityRunner {
                command = it
                LoaderCapabilityResult(0, "ksud 3.3.2-8-g45deccab (uapi: 7)")
            },
        )

        assertEquals(7, uapi)
        assertEquals(listOf(daemon.binary.absolutePath, "--version"), command)
    }

    @Test
    fun `probe skips daemons outside kernelSU module family`() {
        var invoked = false
        val result = KernelModuleVersionProbe.probeUapi(
            daemon = daemon(loader = null),
            onLog = {},
            runner = LoaderCapabilityRunner {
                invoked = true
                LoaderCapabilityResult(0, "ksud (uapi: 6)")
            },
        )

        assertNull(result)
        assertEquals(false, invoked)
    }

    @Test
    fun `probe fails closed on nonzero exit`() {
        val logs = mutableListOf<String>()
        val result = KernelModuleVersionProbe.probeUapi(
            daemon = daemon(),
            onLog = logs::add,
            runner = LoaderCapabilityRunner { LoaderCapabilityResult(2, "") },
        )

        assertNull(result)
        assertTrue(logs.any { it.contains("exited with code 2") })
    }

    @Test
    fun `probe fails closed when daemon cannot start`() {
        val logs = mutableListOf<String>()
        val result = KernelModuleVersionProbe.probeUapi(
            daemon = daemon(),
            onLog = logs::add,
            runner = LoaderCapabilityRunner { throw IOException("denied") },
        )

        assertNull(result)
        assertTrue(logs.any { it.contains("failed") })
    }

    private fun daemon(loader: String? = KernelModuleLoaders.KERNELSU) =
        ManagerScanner.DaemonCandidate(
            packageName = "me.weishu.kernelsu",
            binary = File("/manager/libksud.so"),
            daemonKind = DaemonKind.KSUD,
            loader = loader,
        )
}
