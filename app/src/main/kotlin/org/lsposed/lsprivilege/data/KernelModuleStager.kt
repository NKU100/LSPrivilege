package org.lsposed.lsprivilege.data

import android.content.Context
import android.content.res.AssetManager
import org.json.JSONObject
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.data.profile.ProfileResolver
import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.lsposed.lsprivilege.domain.model.StagedKernelModule
import java.io.File
import java.io.FileOutputStream
import java.nio.channels.Channels
import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.OpenOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest

internal class KernelModuleStager(
    private val context: Context,
    private val filesDir: File,
) {
    fun stage(
        loader: String,
        candidate: KernelModuleCandidate,
        onLog: (String) -> Unit,
    ): StagedKernelModule {
        validateCandidate(candidate, loader)

        val directory = File(filesDir, DirectoryName)
        prepareDirectory(directory)
        val staleBefore = System.currentTimeMillis() - StaleTempAgeMillis
        directory.listFiles()
            ?.filter {
                it.isFile &&
                    it.name.startsWith("kernel-module-") &&
                    it.name.endsWith(".tmp") &&
                    it.lastModified() < staleBefore
            }
            ?.forEach(File::delete)
        val finalFile = File(directory, "${candidate.sha256}.ko")
        if (!matches(finalFile, candidate)) {
            stageAsset(candidate, directory, finalFile, onLog)
        } else {
            setPrivatePermissions(finalFile)
            onLog("<k> kernel module staging reused ${finalFile.absolutePath}")
        }
        check(matches(finalFile, candidate)) {
            "staged kernel module failed size or digest verification"
        }
        val staged = StagedKernelModule(
            loader = candidate.loader,
            asset = candidate.asset,
            file = finalFile,
            sha256 = candidate.sha256,
            size = candidate.size,
            uapi = candidate.uapi,
        )
        writeMetadata(directory, staged)
        onLog(
            "<k> kernel module staged loader=${staged.loader} uapi=${staged.uapi ?: "-"} " +
                "asset=${staged.asset} " +
                "sha256=${staged.sha256} size=${staged.size} path=${staged.file.absolutePath}",
        )
        return staged
    }

    private fun validateCandidate(candidate: KernelModuleCandidate, loader: String) {
        require(candidate.loader == loader) { "kernel module loader mismatch" }
        if (KernelModuleLoaders.requiresUapi(candidate.loader)) {
            require(candidate.uapi != null && candidate.uapi > 0) {
                "kernel module uapi is invalid"
            }
        } else {
            require(candidate.uapi == null) { "kernel module uapi is not supported" }
        }
        require(candidate.asset.startsWith(AssetPrefix)) { "kernel module asset is outside $AssetPrefix" }
        require(!candidate.asset.contains("..") && !candidate.asset.contains('\\')) {
            "kernel module asset contains an unsafe path"
        }
        require(Sha256.matches(candidate.sha256)) { "kernel module SHA-256 is invalid" }
        require(candidate.size in 1..ProfileResolver.MAX_KERNEL_MODULE_SIZE) {
            "kernel module size is invalid"
        }
    }

    private fun stageAsset(
        candidate: KernelModuleCandidate,
        directory: File,
        finalFile: File,
        onLog: (String) -> Unit,
    ) {
        val temp = File.createTempFile("kernel-module-", ".tmp", directory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            context.assets.open(candidate.asset, AssetManager.ACCESS_STREAMING).use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(BufferSize)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        check(total <= candidate.size) {
                            "kernel module asset is larger than declared"
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }
            val actualSha256 = digest.digest().toHex()
            check(total == candidate.size) { "kernel module asset size mismatch" }
            check(actualSha256 == candidate.sha256) { "kernel module asset digest mismatch" }
            setPrivatePermissions(temp)
            moveAtomically(temp, finalFile)
            onLog("<k> kernel module asset verified and staged ${candidate.asset}")
        } catch (error: Exception) {
            temp.delete()
            throw IllegalStateException("kernel module staging failed for ${candidate.asset}", error)
        }
    }

    private fun matches(file: File, candidate: KernelModuleCandidate): Boolean {
        val path = file.toPath()
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) ||
            file.length() != candidate.size
        ) {
            return false
        }
        return runCatching { sha256(file) == candidate.sha256 }.getOrDefault(false)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val channel = Files.newByteChannel(
            file.toPath(),
            setOf<OpenOption>(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS),
        )
        Channels.newInputStream(channel).use { input ->
            val buffer = ByteArray(BufferSize)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun writeMetadata(directory: File, staged: StagedKernelModule) {
        val metadata = JSONObject()
            .put("loader", staged.loader)
            .put("uapi", staged.uapi ?: JSONObject.NULL)
            .put("asset", staged.asset)
            .put("sha256", staged.sha256)
            .put("size", staged.size)
            .put("path", staged.file.absolutePath)
            .put("staged_at", System.currentTimeMillis())
        val temp = File.createTempFile("kernel-module-meta-", ".tmp", directory)
        val target = File(directory, MetadataName)
        try {
            FileOutputStream(temp).use { output ->
                output.write(metadata.toString().toByteArray(StandardCharsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            setPrivatePermissions(temp)
            moveAtomically(temp, target)
        } catch (error: Exception) {
            temp.delete()
            android.util.Log.w("LSPrivilege", "kernel module metadata write failed", error)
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

    private fun setPrivatePermissions(file: File) {
        runCatching {
            Files.setPosixFilePermissions(
                file.toPath(),
                PosixFilePermissions.fromString("rw-------"),
            )
        }.getOrElse { error ->
            throw IllegalStateException("cannot secure ${file.absolutePath}", error)
        }
    }

    private fun prepareDirectory(directory: File) {
        check(directory.isDirectory || directory.mkdirs()) {
            "cannot create kernel module staging directory"
        }
        runCatching {
            Files.setPosixFilePermissions(
                directory.toPath(),
                PosixFilePermissions.fromString("rwx------"),
            )
        }.getOrElse { error ->
            throw IllegalStateException("cannot secure ${directory.absolutePath}", error)
        }
    }

    private fun ByteArray.toHex(): String {
        val digits = "0123456789abcdef"
        val output = CharArray(size * 2)
        for (index in indices) {
            val value = this[index].toInt() and 0xff
            output[index * 2] = digits[value ushr 4]
            output[index * 2 + 1] = digits[value and 0x0f]
        }
        return String(output)
    }

    private companion object {
        const val DirectoryName = "kernel_modules"
        const val MetadataName = "kernel-module.json"
        const val AssetPrefix = "kernel_modules/"
        const val BufferSize = 64 * 1024
        const val StaleTempAgeMillis = 10L * 60 * 1000
        val Sha256 = Regex("[0-9a-f]{64}")
    }
}
