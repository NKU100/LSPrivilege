package org.lsposed.lsprivilege.data

import android.app.Application
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.lsposed.lsprivilege.domain.model.CpuPair
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ControllerKernelModuleIsolationTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val release = "5.10.198-perf-g49587cd7a509-ab176"
    private val pair = CpuPair(primary = 0, consumer = 1)

    @Test
    fun `valid builtin candidate survives export save and reimport without leaking`() = runBlocking {
        val root = Files.createTempDirectory("controller-module-isolation").toFile()
        try {
            val store = UserProfileStore(
                directory = root.resolve("user_profiles"),
                assetLoader = AssetConfigLoader(context),
            )
            val controller = AndroidProfileConfigController(
                context = context,
                filesDir = root,
                userProfiles = store,
                preferences = context.getSharedPreferences("controller-module-isolation", 0)
                    .also { it.edit().clear().commit() },
            )

            val config = controller.load(release, pair)
            assertTrue(config.hasProfile)
            assertEquals(emptySet<String>(), config.invalidPaths)
            assertFalse(config.roots.any { it.path in BuiltinOnlyProfileFields })

            val rendered = requireNotNull(controller.renderResolved(release, pair))
            assertBuiltinFieldsAbsent(rendered)

            val exported = File(root, "exported.conf").apply { writeText("") }
            assertTrue(controller.export(release, pair, exported.toUri().toString()))
            assertBuiltinFieldsAbsent(exported.readText())

            assertTrue(controller.saveModified(release, pair))
            val saved = store.list().single { it.name.endsWith("-modified.conf") }
            val savedText = requireNotNull(store.rawText(saved.name))
            assertBuiltinFieldsAbsent(savedText)

            controller.selectUserProfile(saved.name, release, pair)
            val reimported = controller.load(release, pair)
            assertTrue(reimported.hasProfile)
            assertEquals(emptySet<String>(), reimported.invalidPaths)
            assertEquals(config.route, reimported.route)
            assertNotNull(controller.nativeDocument(reimported))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `imported builtin-only fields fail closed in the controller`() = runBlocking {
        val root = Files.createTempDirectory("controller-invalid-module").toFile()
        try {
            val store = UserProfileStore(
                directory = root.resolve("user_profiles"),
                assetLoader = AssetConfigLoader(context),
            )
            val controller = AndroidProfileConfigController(
                context = context,
                filesDir = root,
                userProfiles = store,
                preferences = context.getSharedPreferences("controller-invalid-module", 0)
                    .also { it.edit().clear().commit() },
            )
            val valid = requireNotNull(controller.renderResolved(release, pair))
            val invalidName = store.save(
                "invalid-module.conf",
                valid + """

                    kernel_modules = [
                      {
                        loader = "kernelsu"
                        asset = "kernel_modules/apatch/invalid.ko"
                        sha256 = "bad"
                        size = 0
                      }
                    ]
                    fallback_to_loader_default = false
                """.trimIndent(),
            )
            controller.selectUserProfile(invalidName, release, pair)

            val config = controller.load(release, pair)
            assertFalse(config.hasProfile)
            assertNull(controller.nativeDocument(config))
            assertNull(controller.renderResolved(release, pair))
            assertFalse(controller.saveModified(release, pair))

            val exported = File(root, "invalid-export.conf").apply { writeText("") }
            assertFalse(controller.export(release, pair, exported.toUri().toString()))
            assertEquals("", exported.readText())

            val recovered = controller.selectUserProfile(null, release, pair)
            assertTrue(recovered.hasProfile)
            assertEquals(emptySet<String>(), recovered.invalidPaths)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun assertBuiltinFieldsAbsent(text: String) {
        val document = requireNotNull(HoconSupport.parseValue(text).asValueMap())
        assertFalse(document.containsKey("kernel_modules"))
        assertFalse(document.containsKey("fallback_to_loader_default"))
    }
}
