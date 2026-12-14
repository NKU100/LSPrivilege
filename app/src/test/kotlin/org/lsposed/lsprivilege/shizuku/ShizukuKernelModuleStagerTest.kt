package org.lsposed.lsprivilege.shizuku

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

class ShizukuKernelModuleStagerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `verified fd content becomes a private shell-owned staging file`() {
        val content = ByteArray(4096) { index -> ('A'.code + index % 23).toByte() }
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(content)
            .joinToString("") { "%02x".format(it) }
        val directory = temporaryFolder.newFolder("kernel-modules")

        val staged = ShizukuKernelModuleStager.stage(
            source = ByteArrayInputStream(content),
            expectedSha256 = sha256,
            expectedSize = content.size.toLong(),
            directory = directory,
        )

        assertEquals("$sha256.ko", staged.name)
        assertArrayEquals(content, staged.readBytes())
        assertEquals(
            "rw-------",
            PosixFilePermissions.toString(Files.getPosixFilePermissions(Paths.get(staged.absolutePath))),
        )
        assertEquals(listOf(staged.name), directory.list()?.sorted())
    }

    @Test
    fun `digest mismatch leaves no staged module`() {
        val content = "not the declared module".toByteArray()
        val directory = temporaryFolder.newFolder("bad-digest")

        assertThrows(IOException::class.java) {
            ShizukuKernelModuleStager.stage(
                source = ByteArrayInputStream(content),
                expectedSha256 = "0".repeat(64),
                expectedSize = content.size.toLong(),
                directory = directory,
            )
        }

        assertEquals(emptyList<String>(), directory.list()?.toList())
    }

    @Test
    fun `size mismatch leaves no staged module`() {
        val content = "short".toByteArray()
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(content)
            .joinToString("") { "%02x".format(it) }
        val directory = temporaryFolder.newFolder("bad-size")

        assertThrows(IOException::class.java) {
            ShizukuKernelModuleStager.stage(
                source = ByteArrayInputStream(content),
                expectedSha256 = sha256,
                expectedSize = content.size + 1L,
                directory = directory,
            )
        }

        assertEquals(emptyList<String>(), directory.list()?.toList())
    }
}
