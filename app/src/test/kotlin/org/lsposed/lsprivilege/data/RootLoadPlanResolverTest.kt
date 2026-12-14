package org.lsposed.lsprivilege.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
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
        assertEquals(KernelModuleLoaders.KERNELSU, selected.loader)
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
        assertEquals(KernelModuleLoaders.KERNELSU, selected.loader)
        assertNull(selected.candidate)
    }

    @Test
    fun `automatic multi-loader plan selects the first installed matching manager`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = null,
            daemons = listOf(kernelsuDaemon(), apatchDaemon()),
            modulePlan = plan(
                candidate(KernelModuleLoaders.KERNELSU),
                candidate(KernelModuleLoaders.APATCH),
            ),
        )

        assertEquals(kernelsuDaemon().packageName, selected.managerPackage)
        assertEquals(KernelModuleLoaders.KERNELSU, selected.loader)
        assertEquals(KernelModuleLoaders.KERNELSU, selected.candidate?.loader)
    }

    @Test
    fun `explicit manager selects its matching candidate from a multi-loader plan`() {
        val selected = RootLoadPlanResolver.resolve(
            requestedPackage = apatchDaemon().packageName,
            daemons = listOf(kernelsuDaemon(), apatchDaemon()),
            modulePlan = plan(
                candidate(KernelModuleLoaders.KERNELSU),
                candidate(KernelModuleLoaders.APATCH),
            ),
        )

        assertEquals(apatchDaemon().packageName, selected.managerPackage)
        assertEquals(KernelModuleLoaders.APATCH, selected.loader)
        assertEquals(KernelModuleLoaders.APATCH, selected.candidate?.loader)
    }

    private fun kernelsuDaemon() = ManagerScanner.DaemonCandidate(
        packageName = "me.weishu.kernelsu",
        binary = File("libksud.so"),
        loader = KernelModuleLoaders.KERNELSU,
    )

    private fun apatchDaemon() = ManagerScanner.DaemonCandidate(
        packageName = "me.bmax.apatch",
        binary = File("libapd.so"),
        loader = KernelModuleLoaders.APATCH,
    )

    private fun candidate(loader: String) = KernelModuleCandidate(
        loader = loader,
        asset = "kernel_modules/$loader/android12-5.10-pico-ab176.ko",
        sha256 = "1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d",
        size = 422208,
    )

    private fun plan(vararg candidates: KernelModuleCandidate, fallback: Boolean = false) =
        KernelModulePlan(candidates.toList(), fallback)
}
