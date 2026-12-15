package org.lsposed.lsprivilege.data

import android.app.Application
import org.json.JSONObject
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KernelModuleStagerTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val asset = "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko"
    private val sha256 = "1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d"
    private val size = 422208L

    @Test
    fun `asset is verified staged privately and metadata is written`() {
        val root = Files.createTempDirectory("kernel-module-stager").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            val logs = mutableListOf<String>()

            val staged = stager.stage(KernelModuleLoaders.KERNELSU, candidate(), logs::add)

            assertNotNull(staged)
            assertTrue(staged.file.isFile)
            assertEquals(size, staged.file.length())
            assertEquals(sha256, sha256(staged.file))
            assertEquals(
                "rw-------",
                PosixFilePermissions.toString(Files.getPosixFilePermissions(staged.file.toPath())),
            )
            assertTrue(logs.any { it.contains("kernel module staged") })

            val metadata = JSONObject(File(staged.file.parentFile, "kernel-module.json").readText())
            assertEquals("kernelsu", metadata.getString("loader"))
            assertEquals(6, metadata.getInt("uapi"))
            assertEquals(asset, metadata.getString("asset"))
            assertEquals(sha256, metadata.getString("sha256"))
            assertEquals(size, metadata.getLong("size"))
            assertEquals(staged.file.absolutePath, metadata.getString("path"))

            val reused = stager.stage(KernelModuleLoaders.KERNELSU, candidate(), logs::add)
            assertEquals(staged.file, reused.file)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `digest mismatch fails and leaves no staged artifact`() {
        val root = Files.createTempDirectory("kernel-module-bad-digest").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            val bad = candidate().copy(sha256 = "0".repeat(64))

            assertThrows(IllegalStateException::class.java) {
                stager.stage(KernelModuleLoaders.KERNELSU, bad) {}
            }

            val directory = File(root, "kernel_modules")
            assertEquals(emptyList<File>(), directory.listFiles().orEmpty().toList())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `asset larger than the declared size fails without a staged artifact`() {
        val root = Files.createTempDirectory("kernel-module-size-limit").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            val truncated = candidate().copy(size = size - 1, sha256 = "1".repeat(64))

            val error = assertThrows(IllegalStateException::class.java) {
                stager.stage(KernelModuleLoaders.KERNELSU, truncated) {}
            }

            assertTrue(error.cause?.message.orEmpty().contains("larger than declared"))
            assertEquals(emptyList<File>(), File(root, "kernel_modules").listFiles().orEmpty().toList())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `staged path symlink is replaced instead of followed`() {
        val root = Files.createTempDirectory("kernel-module-symlink").toFile()
        try {
            val directory = File(root, "kernel_modules").apply { mkdirs() }
            val source = File(root, "source.ko")
            context.assets.open(asset).use { input ->
                source.outputStream().use(input::copyTo)
            }
            val stagedPath = File(directory, "$sha256.ko")
            Files.createSymbolicLink(stagedPath.toPath(), source.toPath())

            val staged = KernelModuleStager(context, root)
                .stage(KernelModuleLoaders.KERNELSU, candidate()) {}

            assertTrue(!Files.isSymbolicLink(staged.file.toPath()))
            assertEquals(sha256, sha256(staged.file))
            assertTrue(source.isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `bundled module notice license and checksum are packaged`() {
        val notice = assetText("kernel_modules/NOTICE.md")
        val license = assetText("kernel_modules/LICENSE-KERNELSU-GPL-2.0.txt")
        val kernelPatchLicense = assetText("kernel_modules/LICENSE-KERNELPATCH-GPL-2.0.txt")
        val checksums = assetText("kernel_modules/SHA256SUMS")

        assertTrue(notice.contains("Source commit: `24d0b541"))
        assertTrue(notice.contains("Source commit: `45deccab55a5658c11156a186b459b1954b2c194"))
        assertTrue(notice.contains("KernelSU UAPI: `6`"))
        assertTrue(notice.contains("KernelSU UAPI: `7`"))
        assertTrue(notice.contains("Source commit: `48c21d79"))
        assertTrue(notice.contains("MODULE_LICENSE(\"GPL\")"))
        assertTrue(license.contains("GNU GENERAL PUBLIC LICENSE"))
        assertTrue(kernelPatchLicense.contains("GNU GENERAL PUBLIC LICENSE"))
        assertTrue(
            checksums.contains(
                "$sha256  ${asset.removePrefix("kernel_modules/")}",
            ),
        )
        assertTrue(
            checksums.contains(
                "60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227  " +
                    "kernelsu/android12-5.10-pico-ab176-uapi7.ko",
            ),
        )
        assertTrue(
            checksums.contains(
                "9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5  " +
                    "apatch/android12-5.10-pico-ab176.ko",
            ),
        )
    }

    @Test
    fun `missing binary asset fails without a staged artifact`() {
        val root = Files.createTempDirectory("kernel-module-missing-asset").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            val missing = candidate().copy(asset = "kernel_modules/kernelsu/missing.ko")

            assertThrows(IllegalStateException::class.java) {
                stager.stage(KernelModuleLoaders.KERNELSU, missing) {}
            }

            assertEquals(emptyList<File>(), File(root, "kernel_modules").listFiles().orEmpty().toList())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `candidate loader must match the selected loader`() {
        val root = Files.createTempDirectory("kernel-module-loader-mismatch").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            assertThrows(IllegalArgumentException::class.java) {
                stager.stage(KernelModuleLoaders.APATCH, candidate()) {}
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `kernelSU candidate requires uapi`() {
        val root = Files.createTempDirectory("kernel-module-missing-uapi").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            assertThrows(IllegalArgumentException::class.java) {
                stager.stage(
                    KernelModuleLoaders.KERNELSU,
                    candidate().copy(uapi = null),
                ) {}
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `apatch candidate rejects uapi`() {
        val root = Files.createTempDirectory("kernel-module-apatch-uapi").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            assertThrows(IllegalArgumentException::class.java) {
                stager.stage(
                    KernelModuleLoaders.APATCH,
                    candidate().copy(loader = KernelModuleLoaders.APATCH, uapi = 6),
                ) {}
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `staging directory is private and stale temporaries are removed`() {
        val root = Files.createTempDirectory("kernel-module-private").toFile()
        try {
            val directory = File(root, "kernel_modules").apply {
                mkdirs()
                Files.setPosixFilePermissions(
                    toPath(),
                    PosixFilePermissions.fromString("rwxr-xr-x"),
                )
            }
            val stale = File(directory, "kernel-module-stale.tmp").apply {
                writeText("stale")
                setLastModified(0)
            }
            val fresh = File(directory, "kernel-module-meta-fresh.tmp").apply {
                writeText("in flight")
            }

            KernelModuleStager(context, root)
                .stage(KernelModuleLoaders.KERNELSU, candidate()) {}

            assertEquals(
                "rwx------",
                PosixFilePermissions.toString(Files.getPosixFilePermissions(directory.toPath())),
            )
            assertFalse(stale.exists())
            assertTrue(fresh.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `candidate above the shared size limit is rejected before asset access`() {
        val root = Files.createTempDirectory("kernel-module-too-large").toFile()
        try {
            val stager = KernelModuleStager(context, root)
            val oversized = candidate().copy(size = 8L * 1024 * 1024 + 1)

            assertThrows(IllegalArgumentException::class.java) {
                stager.stage(KernelModuleLoaders.KERNELSU, oversized) {}
            }
            assertFalse(File(root, "kernel_modules").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun candidate() = KernelModuleCandidate("kernelsu", asset, sha256, size, uapi = 6)

    private fun assetText(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
