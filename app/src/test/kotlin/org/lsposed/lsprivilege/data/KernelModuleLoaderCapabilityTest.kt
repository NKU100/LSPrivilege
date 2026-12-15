package org.lsposed.lsprivilege.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.DaemonKind
import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.lsposed.lsprivilege.domain.model.RootLoadPlan
import java.io.File

class KernelModuleLoaderCapabilityTest {
    @Test
    fun `explicit module requires loader help capability`() {
        val logs = mutableListOf<String>()

        KernelModuleLoaderCapability.requireExplicitModule(
            plan = plan(),
            onLog = logs::add,
            runner = LoaderCapabilityRunner {
                LoaderCapabilityResult(
                    exitCode = 0,
                    output = "Options:\n      --module <MODULE>  Kernel module path\n",
                )
            },
        )

        assertEquals(
            listOf(
                "<k> checking loader capability: ksud late-load --module",
                "<k> loader capability verified: ksud late-load --module",
            ),
            logs,
        )
    }

    @Test
    fun `default loader path does not require an explicit module probe`() {
        var invoked = false

        KernelModuleLoaderCapability.requireExplicitModule(
            plan = plan(withCandidate = false),
            onLog = {},
            runner = LoaderCapabilityRunner {
                invoked = true
                LoaderCapabilityResult(0, "--module <MODULE>")
            },
        )

        assertFalse(invoked)
    }

    @Test
    fun `missing module option fails before the attack`() {
        val error = assertThrows(IllegalStateException::class.java) {
            KernelModuleLoaderCapability.requireExplicitModule(
                plan = plan(),
                onLog = {},
                runner = LoaderCapabilityRunner {
                    LoaderCapabilityResult(
                        exitCode = 0,
                        output = "Options:\n      --kmi <KMI>  Specify kernel KMI\n",
                    )
                },
            )
        }

        assertEquals("ksud does not support late-load --module", error.message)
    }

    @Test
    fun `nonzero capability probe result fails closed`() {
        val error = assertThrows(IllegalStateException::class.java) {
            KernelModuleLoaderCapability.requireExplicitModule(
                plan = plan(),
                onLog = {},
                runner = LoaderCapabilityRunner {
                    LoaderCapabilityResult(2, "--module <MODULE>")
                },
            )
        }

        assertEquals("ksud capability probe exited with code 2", error.message)
    }

    @Test
    fun `probe command is late-load help for the selected daemon`() {
        val daemon = File("/manager/libksud.so")

        assertEquals(
            listOf(daemon.absolutePath, "late-load", "--help"),
            KernelModuleLoaderCapability.commandFor(
                daemon,
                DaemonKind.KSUD,
            ),
        )
    }

    @Test
    fun `module option parser accepts clap value syntaxes`() {
        assertTrue(
            KernelModuleLoaderCapability.supportsExplicitModule(
                "      --module <MODULE>  Kernel module path",
            ),
        )
        assertTrue(
            KernelModuleLoaderCapability.supportsExplicitModule(
                "      --module=<MODULE>  Kernel module path",
            ),
        )
        assertFalse(
            KernelModuleLoaderCapability.supportsExplicitModule(
                "Kernel module path is loaded by the default command",
            ),
        )
    }

    private fun plan(withCandidate: Boolean = true) = RootLoadPlan(
        managerPackage = "me.weishu.kernelsu",
        daemon = File("/manager/libksud.so"),
        daemonKind = DaemonKind.KSUD,
        loader = KernelModuleLoaders.KERNELSU,
        candidate = if (withCandidate) {
            KernelModuleCandidate(
                loader = KernelModuleLoaders.KERNELSU,
                asset = "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko",
                sha256 = "1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d",
                size = 422208,
                uapi = 6,
            )
        } else {
            null
        },
    )
}
