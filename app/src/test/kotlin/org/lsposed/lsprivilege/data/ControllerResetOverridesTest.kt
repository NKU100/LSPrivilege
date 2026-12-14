package org.lsposed.lsprivilege.data

import android.app.Application
import androidx.core.content.edit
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
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ControllerResetOverridesTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val release = "5.10.198-perf-g49587cd7a509-ab176"
    private val pair = CpuPair(primary = 0, consumer = 1)

    @Test
    fun `resetting sparse overrides recovers from builtin-only fields`() = runBlocking {
        val root = Files.createTempDirectory("controller-invalid-override").toFile()
        try {
            val preferences = context.getSharedPreferences("controller-invalid-override", 0)
                .also { it.edit().clear().commit() }
            val controller = AndroidProfileConfigController(
                context = context,
                filesDir = root,
                userProfiles = UserProfileStore(
                    directory = root.resolve("user_profiles"),
                    assetLoader = AssetConfigLoader(context),
                ),
                preferences = preferences,
            )
            preferences.edit {
                putString(
                    "debug_profile_overrides",
                    """
                        "$release" {
                          kernel_modules = []
                          fallback_to_loader_default = false
                        }
                    """.trimIndent(),
                )
            }

            val invalid = controller.load(release, pair)
            assertFalse(invalid.hasProfile)
            assertNull(controller.nativeDocument(invalid))

            val recovered = controller.reset(release, pair)
            assertTrue(recovered.hasProfile)
            assertEquals(emptySet<String>(), recovered.invalidPaths)
            assertNotNull(controller.nativeDocument(recovered))
        } finally {
            root.deleteRecursively()
        }
    }
}
