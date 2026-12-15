package org.lsposed.lsprivilege.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.DaemonKind
import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.lsposed.lsprivilege.domain.model.KernelModulePlan
import java.io.File

class RootLoadPlanResolverTest {
    @Test
    fun `automatic selection skips managers without a matching candidate`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(kernelsuDaemon(), apatchDaemon()),
            modulePlan = plan(candidate(KernelModuleLoaders.APATCH)),
        )

        assertEquals(apatchDaemon().packageName, selected.managerPackage)
        assertEquals(DaemonKind.APD, selected.daemonKind)
        assertEquals(KernelModuleLoaders.APATCH, selected.loader)
        assertEquals(KernelModuleLoaders.APATCH, selected.candidate?.loader)
    }

    @Test
    fun `automatic fallback uses the first daemon only when allowed`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(kernelsuDaemon()),
            modulePlan = plan(candidate(KernelModuleLoaders.APATCH), fallback = true),
        )

        assertEquals(kernelsuDaemon().packageName, selected.managerPackage)
        assertEquals(DaemonKind.KSUD, selected.daemonKind)
        assertNull(selected.loader)
        assertNull(selected.candidate)
    }

    @Test
    fun `automatic selection fails closed without a matching candidate`() {
        assertThrows(IllegalStateException::class.java) {
            RootLoadPlanResolver.resolve(
                requestedPackage = null,
                daemons = listOf(kernelsuDaemon()),
                modulePlan = plan(candidate(KernelModuleLoaders.APATCH)),
            )
        }
    }

    @Test
    fun `explicit manager does not escape to another matching manager`() {
        assertThrows(IllegalStateException::class.java) {
            RootLoadPlanResolver.resolve(
                requestedPackage = kernelsuDaemon().packageName,
                daemons = listOf(kernelsuDaemon(), apatchDaemon()),
                modulePlan = plan(candidate(KernelModuleLoaders.APATCH)),
            )
        }
    }

    @Test
    fun `profile without module candidates preserves the first daemon`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(kernelsuDaemon(), apatchDaemon()),
            modulePlan = null,
        )

        assertEquals(kernelsuDaemon().packageName, selected.managerPackage)
        assertEquals(DaemonKind.KSUD, selected.daemonKind)
        assertNull(selected.loader)
        assertNull(selected.candidate)
    }

    @Test
    fun `automatic multi-loader plan selects the first installed matching manager`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(kernelsuDaemon(), apatchDaemon()),
            modulePlan = plan(
                candidate(KernelModuleLoaders.KERNELSU, uapi = 6),
                candidate(KernelModuleLoaders.APATCH),
            ),
        )

        assertEquals(kernelsuDaemon().packageName, selected.managerPackage)
        assertEquals(DaemonKind.KSUD, selected.daemonKind)
        assertEquals(KernelModuleLoaders.KERNELSU, selected.loader)
        assertEquals(6, selected.candidate?.uapi)
    }

    @Test
    fun `explicit manager selects its matching candidate from a multi-loader plan`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = apatchDaemon().packageName,
            daemons = listOf(kernelsuDaemon(), apatchDaemon()),
            modulePlan = plan(
                candidate(KernelModuleLoaders.KERNELSU, uapi = 6),
                candidate(KernelModuleLoaders.APATCH),
            ),
        )

        assertEquals(apatchDaemon().packageName, selected.managerPackage)
        assertEquals(DaemonKind.APD, selected.daemonKind)
        assertEquals(KernelModuleLoaders.APATCH, selected.loader)
        assertEquals(KernelModuleLoaders.APATCH, selected.candidate?.loader)
    }

    @Test
    fun `kernelSU candidate selection uses the observed uapi`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(kernelsuDaemon(uapi = 7)),
            modulePlan = plan(
                candidate(KernelModuleLoaders.KERNELSU, uapi = 6),
                candidate(KernelModuleLoaders.KERNELSU, uapi = 7),
            ),
        )

        assertEquals(DaemonKind.KSUD, selected.daemonKind)
        assertEquals(KernelModuleLoaders.KERNELSU, selected.loader)
        assertEquals(7, selected.candidate?.uapi)
    }

    @Test
    fun `unknown kernelSU uapi fails closed`() {
        assertThrows(IllegalStateException::class.java) {
            RootLoadPlanResolver.resolve(
                requestedPackage = null,
                daemons = listOf(kernelsuDaemon(uapi = 8)),
                modulePlan = plan(
                    candidate(KernelModuleLoaders.KERNELSU, uapi = 6),
                    candidate(KernelModuleLoaders.KERNELSU, uapi = 7),
                ),
            )
        }
    }

    @Test
    fun `kernelSU candidate requires an observed uapi`() {
        assertThrows(IllegalStateException::class.java) {
            RootLoadPlanResolver.resolve(
                requestedPackage = null,
                daemons = listOf(kernelsuDaemon(uapi = null)),
                modulePlan = plan(candidate(KernelModuleLoaders.KERNELSU, uapi = 7)),
            )
        }
    }

    @Test
    fun `downstream ksud daemon does not match a kernelSU candidate`() {
        val downstream = kernelsuDaemon(
            packageName = "com.sukisu.nova",
            loader = null,
            uapi = 6,
        )
        assertThrows(IllegalStateException::class.java) {
            RootLoadPlanResolver.resolve(
                requestedPackage = null,
                daemons = listOf(downstream),
                modulePlan = plan(candidate(KernelModuleLoaders.KERNELSU, uapi = 6)),
            )
        }
    }

    @Test
    fun `downstream ksud daemon may use the loader default when allowed`() {
        val downstream = kernelsuDaemon(
            packageName = "com.sukisu.nova",
            loader = null,
            uapi = 6,
        )
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(downstream),
            modulePlan = plan(candidate(KernelModuleLoaders.KERNELSU, uapi = 6), fallback = true),
        )

        assertEquals(downstream.packageName, selected.managerPackage)
        assertEquals(DaemonKind.KSUD, selected.daemonKind)
        assertNull(selected.loader)
        assertNull(selected.candidate)
    }

    @Test
    fun `invalid plan with duplicate selectors fails closed`() {
        assertThrows(IllegalArgumentException::class.java) {
            RootLoadPlanResolver.resolve(
                requestedPackage = null,
                daemons = listOf(kernelsuDaemon()),
                modulePlan = plan(
                    candidate(KernelModuleLoaders.KERNELSU, uapi = 7),
                    candidate(KernelModuleLoaders.KERNELSU, uapi = 7),
                ),
            )
        }
    }

    private fun kernelsuDaemon(
        packageName: String = "me.weishu.kernelsu",
        loader: String? = KernelModuleLoaders.KERNELSU,
        uapi: Int? = 6,
    ) = ManagerScanner.DaemonCandidate(
        packageName = packageName,
        binary = File("libksud.so"),
        daemonKind = DaemonKind.KSUD,
        loader = loader,
        uapi = uapi,
    )

    private fun apatchDaemon() = ManagerScanner.DaemonCandidate(
        packageName = "me.bmax.apatch",
        binary = File("libapd.so"),
        daemonKind = DaemonKind.APD,
        loader = KernelModuleLoaders.APATCH,
    )

    private fun candidate(
        loader: String,
        uapi: Int? = if (loader == KernelModuleLoaders.KERNELSU) 6 else null,
    ) = KernelModuleCandidate(
        loader = loader,
        asset = "kernel_modules/$loader/module.ko",
        sha256 = "1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d",
        size = 422208,
        uapi = uapi,
    )

    private fun plan(vararg candidates: KernelModuleCandidate, fallback: Boolean = false) =
        KernelModulePlan(candidates.toList(), fallback)
}
