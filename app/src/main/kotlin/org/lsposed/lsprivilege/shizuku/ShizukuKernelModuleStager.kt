package org.lsposed.lsprivilege.shizuku

import org.lsposed.lsprivilege.data.profile.ProfileResolver
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

internal object ShizukuKernelModuleStager {
    fun stage(
        source: InputStream,
        expectedSha256: String,
        expectedSize: Long,
        directory: File,
        onLog: (String) -> Unit = {},
    ): File {
        require(Sha256.matches(expectedSha256)) { "invalid kernel module SHA-256" }
        require(expectedSize in 1..ProfileResolver.MAX_KERNEL_MODULE_SIZE) {
            "invalid kernel module size"
        }
        check(directory.isDirectory || directory.mkdirs()) {
            "cannot create kernel module staging directory"
        }
        Files.setPosixFilePermissions(
            directory.toPath(),
            PosixFilePermissions.fromString("rwx------"),
        )

        val target = File(directory, "$expectedSha256.ko")
        val temp = File.createTempFile(".kernel-module-", ".tmp", directory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            FileOutputStream(temp).use { output ->
                val buffer = ByteArray(BufferSize)
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > expectedSize) {
                        throw IOException("kernel module is larger than declared")
                    }
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
                output.flush()
                output.fd.sync()
            }
            if (total != expectedSize) {
                throw IOException("kernel module size mismatch")
            }
            val actualSha256 = digest.digest().joinToString("") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
            if (actualSha256 != expectedSha256) {
                throw IOException("kernel module digest mismatch")
            }
            Files.setPosixFilePermissions(
                temp.toPath(),
                PosixFilePermissions.fromString("rw-------"),
            )
            moveAtomically(temp, target)
            onLog("<s> kernel module staged path=$target size=$total")
            return target
        } catch (error: Exception) {
            temp.delete()
            throw error
        }
    }

    private fun moveAtomically(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    private val Sha256 = Regex("[0-9a-f]{64}")
    private const val BufferSize = 64 * 1024
}
