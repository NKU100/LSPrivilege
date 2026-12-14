package org.lsposed.lsprivilege.data

import org.lsposed.lsprivilege.data.ManagerScanner.Candidate
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ManagerScannerTest {
    private fun candidate(
        pkg: String,
        hasKsud: Boolean = true,
        builtin: Boolean = pkg in ManagerScanner.BUILTIN,
        label: String = pkg,
    ) = Candidate(pkg, label, hasKsud, builtin)

    @Test
    fun `resolvePackages keeps builtin order when nothing chosen`() {
        assertEquals(ManagerScanner.BUILTIN, ManagerScanner.resolvePackages(null))
        assertEquals(ManagerScanner.BUILTIN, ManagerScanner.resolvePackages(""))
        assertEquals(ManagerScanner.BUILTIN, ManagerScanner.resolvePackages("  "))
    }

    @Test
    fun `resolvePackages puts chosen builtin first`() {
        assertEquals(
            listOf(
                "me.weishu.kernelsu",
                "me.weishu.kernelsu.pr",
                "com.sukisu.ultra.pr",
                "com.sukisu.ultra",
                "com.sukisu.nova.pr",
                "com.sukisu.nova",
                "com.resukisu.resukisu",
                "org.bakasu.bakasu",
                "com.kowx712.supermanager",
                "me.bmax.apatch",
            ),
            ManagerScanner.resolvePackages("me.weishu.kernelsu"),
        )
    }

    @Test
    fun `builtin list covers SukiSU Ultra, its PR build, Nova, and APatch`() {
        assertTrue("com.sukisu.ultra" in ManagerScanner.BUILTIN)
        assertTrue("com.sukisu.ultra.pr" in ManagerScanner.BUILTIN)
        assertTrue("com.sukisu.nova" in ManagerScanner.BUILTIN)
        assertTrue("com.sukisu.nova.pr" in ManagerScanner.BUILTIN)
        assertTrue("me.bmax.apatch" in ManagerScanner.BUILTIN)
    }

    @Test
    fun `resolvePackages puts chosen custom package first`() {
        assertEquals(
            listOf("custom.pkg") + ManagerScanner.BUILTIN,
            ManagerScanner.resolvePackages("custom.pkg"),
        )
    }

    @Test
    fun `loader mapping distinguishes APatch from KernelSU daemons`() {
        assertEquals(KernelModuleLoaders.APATCH, ManagerScanner.loaderFor(File("libapd.so")))
        assertEquals(KernelModuleLoaders.APATCH, ManagerScanner.loaderFor(File("apd")))
        assertEquals(KernelModuleLoaders.KERNELSU, ManagerScanner.loaderFor(File("libksud.so")))
        assertEquals(KernelModuleLoaders.KERNELSU, ManagerScanner.loaderFor(null))
    }

    @Test
    fun `explicit daemon resolution checks only the selected package`() {
        assertEquals(
            listOf("me.bmax.apatch"),
            ManagerScanner.daemonPackages("me.bmax.apatch"),
        )
        assertEquals(ManagerScanner.BUILTIN, ManagerScanner.daemonPackages(null))
    }

    @Test
    fun `sort puts compatible builtins first then compatible then label order`() {
        val sorted = listOf(
            candidate("z.app", hasKsud = false, label = "Zeta"),
            candidate("me.weishu.kernelsu"),
            candidate("a.app", hasKsud = false, label = "Alpha"),
            candidate("m.app", hasKsud = true, label = "Mid"),
        ).sortedWith(ManagerScanner.sortComparator())
        assertEquals(
            listOf("me.weishu.kernelsu", "m.app", "a.app", "z.app"),
            sorted.map { it.packageName },
        )
    }
}
