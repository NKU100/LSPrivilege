package org.lsposed.lsprivilege.data

import android.app.Application
import androidx.core.content.edit
import kotlinx.coroutines.runBlocking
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
class FlatWaiterProfileValidationTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val sonyRelease = "5.10.236-android12-9-00014-gb97c62c4e7d1-ab13436420"

    private fun report(
        release: String,
        compact: Boolean,
        prioOffset: Int,
    ): String {
        val source = AssetConfigLoader(context).load("kernel_profiles/$sonyRelease.conf")
            .replace(sonyRelease, release)
            .replace(
                "kernel_major = 5\n",
                "kernel_major = 5\nwaiter_prio_off = $prioOffset\n",
            )
        if (!compact) return source
        return source.replace(
            "  select_stack {\n    waiter_shift = -2",
            "  select_stack {\n    waiter_shift = -2\n    compact_waiter = 1",
        )
    }

    private suspend fun invalidPathsFor(
        name: String,
        profileRelease: String,
        report: String,
    ): Set<String> {
        val root = Files.createTempDirectory(name).toFile()
        try {
            val store = UserProfileStore(
                directory = root.resolve("user_profiles"),
                assetLoader = AssetConfigLoader(context),
            )
            store.save("$name.conf", report)
            val controller = AndroidProfileConfigController(
                context = context,
                filesDir = root,
                userProfiles = store,
                preferences = context.getSharedPreferences(name, 0)
                    .also { it.edit().clear().commit() },
            )
            val pair = CpuPair(primary = 0, consumer = 1)
            controller.selectUserProfile("$name.conf", profileRelease, pair)
            return controller.load(profileRelease, pair).invalidPaths
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `flat waiter profile validates`() = runBlocking {
        val release = "5.10.999-flat-valid"
        val invalid = invalidPathsFor(
            "flat-valid",
            release,
            report(release, compact = true, prioOffset = 0x40),
        )
        assertTrue("invalid=$invalid", invalid.isEmpty())
    }

    @Test
    fun `flat waiter profile without compact flag is invalid`() = runBlocking {
        val release = "5.10.999-flat-missing-compact"
        val invalid = invalidPathsFor(
            "flat-missing-compact",
            release,
            report(release, compact = false, prioOffset = 0x40),
        )
        assertTrue(
            "compact flag was not surfaced: $invalid",
            "route.select_stack.compact_waiter" in invalid,
        )
    }

    @Test
    fun `unknown waiter priority offset is invalid`() = runBlocking {
        val release = "5.10.999-flat-bad-prio"
        val invalid = invalidPathsFor(
            "flat-bad-prio",
            release,
            report(release, compact = true, prioOffset = 0x48),
        )
        assertTrue(
            "priority offset was not surfaced: $invalid",
            "waiter_prio_off" in invalid,
        )
    }
}
