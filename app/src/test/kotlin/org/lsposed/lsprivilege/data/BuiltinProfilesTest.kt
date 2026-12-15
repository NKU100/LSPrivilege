package org.lsposed.lsprivilege.data

import android.app.Application
import androidx.core.content.edit
import org.lsposed.lsprivilege.domain.model.CpuPair
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.nio.file.Files

/**
 * Black-box end-to-end test over every bundled profile: resolve it through the
 * controller, require a clean document, and verify the route-scoped UI
 * projection and the v2 round trip. This is the test that catches "a builtin
 * profile no longer loads after a schema/format change".
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BuiltinProfilesTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val pair = CpuPair(primary = 0, consumer = 1)
    private val picoRelease = "5.10.198-perf-g49587cd7a509-ab176"

    private data class Entry(val release: String, val file: String)

    private fun builtinEntries(): List<Entry> {
        val index = HoconSupport.parseValue(
            AssetConfigLoader(context).load("kernel_profiles/index.conf"),
        ).asValueMap() ?: error("index.conf is not an object")
        return index["profiles"].asValueList().orEmpty()
            .mapNotNull { it.asValueMap() }
            .mapNotNull { entry ->
                val release = entry["release"] as? String ?: return@mapNotNull null
                val file = entry["file"] as? String ?: return@mapNotNull null
                Entry(release, file)
            }
            .filterNot { it.release.endsWith("-template") }
    }

    @Test
    fun `PICO profile exposes a typed kernel module plan`() {
        val plan = BuiltinProfileCatalog(context).kernelModulePlan(picoRelease)

        assertNotNull(plan)
        assertEquals(false, plan!!.fallbackToLoaderDefault)
        assertEquals(3, plan.candidates.size)
        assertEquals(listOf("kernelsu", "kernelsu", "apatch"), plan.candidates.map { it.loader })

        val kernelsuUapi6 = plan.candidates[0]
        assertEquals("kernelsu", kernelsuUapi6.loader)
        assertEquals(6, kernelsuUapi6.uapi)
        assertEquals(
            "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko",
            kernelsuUapi6.asset,
        )
        assertEquals(
            "1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d",
            kernelsuUapi6.sha256,
        )
        assertEquals(422208L, kernelsuUapi6.size)

        val kernelsuUapi7 = plan.candidates[1]
        assertEquals("kernelsu", kernelsuUapi7.loader)
        assertEquals(7, kernelsuUapi7.uapi)
        assertEquals(
            "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko",
            kernelsuUapi7.asset,
        )
        assertEquals(
            "60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227",
            kernelsuUapi7.sha256,
        )
        assertEquals(447584L, kernelsuUapi7.size)

        val apatch = plan.candidates[2]
        assertEquals("apatch", apatch.loader)
        assertNull(apatch.uapi)
        assertEquals(
            "kernel_modules/apatch/android12-5.10-pico-ab176.ko",
            apatch.asset,
        )
        assertEquals(
            "9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5",
            apatch.sha256,
        )
        assertEquals(178496L, apatch.size)
    }

    @Test
    fun `runtime module plan rejects an invalid candidate instead of dropping it`() {
        val profile = valueMapOf(
            "fallback_to_loader_default" to false,
            "kernel_modules" to valueListOf(
                valueMapOf(
                    "loader" to "unsupported",
                    "asset" to "kernel_modules/unsupported/module.ko",
                    "sha256" to "0".repeat(64),
                    "size" to 1,
                ),
            ),
        )

        assertThrows(IllegalArgumentException::class.java) {
            parseKernelModulePlan(profile)
        }
    }

    @Test
    fun `runtime module plan rejects a size above the shared limit`() {
        val profile = valueMapOf(
            "fallback_to_loader_default" to true,
            "kernel_modules" to valueListOf(
                valueMapOf(
                    "loader" to "kernelsu",
                    "uapi" to 6,
                    "asset" to "kernel_modules/kernelsu/module.ko",
                    "sha256" to "0".repeat(64),
                    "size" to 8L * 1024 * 1024 + 1,
                ),
            ),
        )

        assertThrows(IllegalArgumentException::class.java) {
            parseKernelModulePlan(profile)
        }
    }

    @Test
    fun `runtime module plan rejects a kernelSU candidate without uapi`() {
        val profile = valueMapOf(
            "fallback_to_loader_default" to false,
            "kernel_modules" to valueListOf(
                valueMapOf(
                    "loader" to "kernelsu",
                    "asset" to "kernel_modules/kernelsu/module.ko",
                    "sha256" to "0".repeat(64),
                    "size" to 1,
                ),
            ),
        )

        assertThrows(IllegalArgumentException::class.java) {
            parseKernelModulePlan(profile)
        }
    }

    @Test
    fun `every builtin profile resolves cleanly and round trips`() = runBlocking {
        val root = Files.createTempDirectory("builtin-profiles").toFile()
        try {
            val controller = AndroidProfileConfigController(
                context = context,
                filesDir = root,
                userProfiles = UserProfileStore(
                    directory = root.resolve("user_profiles"),
                    assetLoader = AssetConfigLoader(context),
                ),
                preferences = context.getSharedPreferences("builtin-profiles", 0)
                    .also { it.edit().clear().commit() },
            )

            val entries = builtinEntries()
            assertTrue("index.conf lists no builtin profiles", entries.isNotEmpty())
            for (entry in entries) {
                val config = controller.load(entry.release, pair)
                assertTrue("${entry.release}: profile did not resolve", config.hasProfile)
                assertEquals(
                    "${entry.release}: invalid fields ${config.invalidPaths}",
                    emptySet<String>(),
                    config.invalidPaths,
                )
                val rendered = controller.renderResolved(entry.release, pair)
                assertNotNull("${entry.release}: profile did not render", rendered)
                assertFalse(
                    "${entry.release}: kernel_modules leaked into rendered profile",
                    rendered!!.contains("kernel_modules"),
                )
                assertFalse(
                    "${entry.release}: loader fallback leaked into rendered profile",
                    rendered.contains("fallback_to_loader_default"),
                )
                val route = config.route
                assertNotNull("${entry.release}: route unresolved", route)

                /* The general list offers the active route (and its fallback)
                 * tuning, and nothing from another route. */
                val allowed = setOfNotNull(
                    route,
                    config.fallbackTo?.takeIf { it != "none" },
                )
                val routePaths = config.general.map { it.path }
                    .filter { it.startsWith("execution.routes.") }
                for (path in routePaths) {
                    val owner = path.removePrefix("execution.routes.").substringBefore('.')
                    assertTrue(
                        "${entry.release}: $path belongs to $owner, expected $allowed",
                        owner in allowed,
                    )
                }

                /* The resolved document re-encodes and decodes identically. */
                val bytes = controller.nativeDocument(config)
                assertNotNull("${entry.release}: no native document", bytes)
                val profile = Profile.fromBinary(bytes!!)
                assertNotNull("${entry.release}: native document failed to decode", profile)
                assertEquals(entry.release, profile!!.release)
                assertEquals(route, profile.route.token)
            }
        } finally {
            root.deleteRecursively()
        }
    }

    private fun leafPaths(nodes: List<org.lsposed.lsprivilege.domain.model.ProfileFieldNode>): List<String> =
        nodes.flatMap { node ->
            if (node.isGroup) leafPaths(node.children) else listOf(node.path)
        }

    @Test
    fun `advanced editor exposes the complete route and shared geometry`() = runBlocking {
        val root = Files.createTempDirectory("editor-fields").toFile()
        try {
            val controller = AndroidProfileConfigController(
                context = context,
                filesDir = root,
                userProfiles = UserProfileStore(
                    directory = root.resolve("user_profiles"),
                    assetLoader = AssetConfigLoader(context),
                ),
                preferences = context.getSharedPreferences("editor-fields", 0)
                    .also { it.edit().clear().commit() },
            )
            for (entry in builtinEntries()) {
                val config = controller.load(entry.release, pair)
                val paths = leafPaths(config.roots)
                assertTrue("${entry.release}: kernel_phys_load missing", "kernel_phys_load" in paths)
                for (field in listOf(
                    "prio", "normal_prio", "sched_task_group", "pi_lock", "pi_waiters",
                    "pi_top_task", "pi_blocked_on", "pid", "tgid", "atomic_flags", "real_cred",
                    "cred", "comm", "tasks", "seccomp",
                )) {
                    assertTrue("${entry.release}: task_struct.$field missing", "task_struct.$field" in paths)
                }
                for (field in listOf("copy_size", "caps_count", "ref0_offset", "ref3_image")) {
                    assertTrue("${entry.release}: cred.$field missing", "cred.$field" in paths)
                }
                for (field in listOf(
                    "init_task", "init_cred", "empty_zero_page", "root_task_group",
                    "slide_nfulnl_logger", "slide_boot_id",
                )) {
                    assertTrue("${entry.release}: offset.$field missing", "offset.$field" in paths)
                }
                assertTrue("${entry.release}: kernelsnitch.collisions missing",
                    "kernelsnitch.collisions" in paths)
                assertTrue("${entry.release}: route branch missing",
                    paths.any { it.startsWith("route.") })
                /* Execution tuning belongs to the general page, never here. */
                assertTrue("${entry.release}: execution leaked into advanced tree",
                    paths.none { it.startsWith("execution") })
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `PICO profile recommends Zygote and the ordinal CPU pair`() {
        val release = "5.10.198-perf-g49587cd7a509-ab176"
        val catalog = BuiltinProfileCatalog(context)
        assertEquals(CpuPair(primary = 0, consumer = 1), catalog.recommendedCpuPair(release))
        assertTrue(release in catalog.recommendZygote)
        assertTrue(release !in catalog.recommendShizuku)
    }

    @Test
    fun `legacy shared defaults stay in sync with the bundled 6x templates`() {
        val loader = AssetConfigLoader(context)
        val cred = HoconSupport.parseValue(loader.load("kernel_profiles/credential-6x.conf"))
            .asValueMap()!!["cred"].asValueMap()!!
        val snitch = HoconSupport.parseValue(loader.load("kernel_profiles/kernelsnitch-6x.conf"))
            .asValueMap()!!["kernelsnitch"].asValueMap()!!

        /* LegacyProfileConverter seeds these values into imported reports and
         * carries its own copies; changing the assets requires updating it. */
        assertEquals(136L, (cred["copy_size"] as Number).toLong())
        assertEquals(48L, (cred["caps_offset"] as Number).toLong())
        assertEquals(5L, (cred["caps_count"] as Number).toLong())
        assertEquals(1L, (cred["usage_value"] as Number).toLong())
        assertEquals(-1L, (cred["caps_value"] as Number).toLong())
        assertEquals(4L, (snitch["collisions"] as Number).toLong())
    }

    @Test
    fun `builtin profile exposes its recommended cpu pair`() {
        val catalog = BuiltinProfileCatalog(context)
        assertEquals(
            CpuPair(primary = 4, consumer = 5),
            catalog.recommendedCpuPair("6.1.134-android14-11-maybe-dirty"),
        )
        assertNull(catalog.recommendedCpuPair("missing-release"))
    }
}
