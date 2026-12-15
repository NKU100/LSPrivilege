package org.lsposed.lsprivilege.data

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.DaemonKind
import java.io.File

/** Finds root-manager candidates and orders them for ksud resolution. */
object ManagerScanner {
    const val PREF_KEY = "manager_package"
    private const val KERNELSU_PACKAGE = "me.weishu.kernelsu"
    private const val APATCH_PACKAGE = "me.bmax.apatch"

    /** Built-in KernelSU-family and APatch managers, priority order. */
    val BUILTIN = listOf(
        "me.weishu.kernelsu.pr",
        "me.weishu.kernelsu",
        "com.sukisu.ultra.pr",
        "com.sukisu.ultra",
        "com.sukisu.nova.pr",
        "com.sukisu.nova",
        "com.resukisu.resukisu",
        "org.bakasu.bakasu",
        "com.kowx712.supermanager",
        "me.bmax.apatch",
    )

    private val DAEMON_LIBS = listOf("libksud.so", "libapd.so")

    // SukiSU Nova (the renamed SukiSU Ultra) stopped shipping a fixed-name
    // ksud: its daemon lives in a randomized `lib*.so`. Identify Nova's
    // library by the ksud source-path marker instead of the file name.
    private val NOVA_PACKAGES = setOf("com.sukisu.nova", "com.sukisu.nova.pr")
    private val KSUD_MARKER = "userspace/ksud/src".toByteArray()
    private const val NOVA_LIB_MAX_BYTES = 64L * 1024 * 1024

    /** Returns the first supported manager daemon binary in [nativeLibDir], or null. */
    fun findDaemonBinary(nativeLibDir: String?): File? =
        nativeLibDir?.takeIf { it.isNotBlank() }?.let { dir ->
            DAEMON_LIBS.firstNotNullOfOrNull { File(dir, it).takeIf(File::isFile) }
        }

    /**
     * Fixed-name daemon first. For SukiSU Nova packages, fall back to locating
     * the randomized-ksud library by its marker (streamed, capped at 64 MB).
     */
    fun findDaemonBinary(packageName: String, nativeLibDir: String?): File? {
        findDaemonBinary(nativeLibDir)?.let { return it }
        if (packageName !in NOVA_PACKAGES || nativeLibDir.isNullOrBlank()) return null
        return File(nativeLibDir).listFiles { f ->
            f.isFile && f.name.startsWith("lib") && f.name.endsWith(".so") && f.length() <= NOVA_LIB_MAX_BYTES
        }?.firstOrNull { it.containsKsudMarker() }
    }

    private fun File.containsKsudMarker(): Boolean = runCatching {
        inputStream().use { input ->
            val marker = KSUD_MARKER
            var carry = ByteArray(marker.size - 1)
            var carryLen = 0
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) return false
                val chunk = if (carryLen > 0) carry.copyOf(carryLen) + buf.copyOf(n) else buf.copyOf(n)
                if ((0..(chunk.size - marker.size)).any { s ->
                        marker.indices.all { marker[it] == chunk[s + it] }
                    }
                ) return true
                carryLen = minOf(marker.size - 1, chunk.size)
                chunk.copyInto(carry, 0, chunk.size - carryLen)
            }
            @Suppress("UNREACHABLE_CODE") false
        }
    }.getOrDefault(false)

    data class DaemonCandidate(
        val packageName: String,
        val binary: File,
        val daemonKind: DaemonKind,
        val loader: String?,
        val uapi: Int? = null,
    )

    fun daemonKindFor(binary: File?): DaemonKind =
        if (isApatch(binary)) DaemonKind.APD else DaemonKind.KSUD

    /**
     * Profile-driven KernelSU candidates target the release package only.
     * KernelSU PR builds use per-run certificates, while downstream forks use
     * divergent UAPI extensions and keep the loader-default path.
     */
    fun moduleLoaderFor(packageName: String, binary: File?): String? = when {
        isApatch(binary) -> if (packageName == APATCH_PACKAGE) KernelModuleLoaders.APATCH else null
        packageName == KERNELSU_PACKAGE -> KernelModuleLoaders.KERNELSU
        else -> null
    }

    internal fun daemonPackages(chosen: String?): List<String> =
        chosen?.trim()?.takeIf { it.isNotEmpty() }?.let(::listOf) ?: BUILTIN

    fun resolveDaemonCandidates(
        pm: PackageManager,
        chosen: String?,
    ): List<DaemonCandidate> =
        daemonPackages(chosen).mapNotNull { pkg ->
            runCatching {
                findDaemonBinary(pkg, pm.getApplicationInfo(pkg, 0).nativeLibraryDir)
                    ?.let { binary ->
                        DaemonCandidate(
                            packageName = pkg,
                            binary = binary,
                            daemonKind = daemonKindFor(binary),
                            loader = moduleLoaderFor(pkg, binary),
                        )
                    }
            }.getOrNull()
        }

    /** First manager daemon binary (`libksud.so` / `libapd.so`, or Nova's
     * randomized ksud) in strict selection order. */
    fun resolveDaemonBinary(pm: PackageManager, chosen: String?): File? =
        resolveDaemonCandidates(pm, chosen).firstOrNull()?.binary

    /** Require a caller-provided daemon path to be the selected package's
     * canonical native-library daemon, not an arbitrary executable path. */
    fun daemonBelongsToPackage(
        pm: PackageManager,
        packageName: String?,
        daemonPath: String?,
    ): Boolean {
        val selected = packageName?.trim().orEmpty()
        if (selected.isEmpty() || daemonPath.isNullOrBlank()) return false
        return runCatching {
            val nativeLibraryDir =
                File(pm.getApplicationInfo(selected, 0).nativeLibraryDir).canonicalFile
            val expected = findDaemonBinary(selected, nativeLibraryDir.path)?.canonicalFile
                ?: return@runCatching false
            val requested = File(daemonPath).canonicalFile
            requested.isFile && requested == expected
        }.getOrDefault(false)
    }

    /** True when [binary] is APatch's apd daemon (`libapd.so` / `apd`). */
    fun isApatch(binary: File?): Boolean =
        binary?.name == "libapd.so" || binary?.name == "apd"

    data class Candidate(
        val packageName: String,
        val label: String,
        val hasKsud: Boolean,
        val builtin: Boolean,
    )

    /**
     * All non-system apps, compatible first. Relies on QUERY_ALL_PACKAGES;
     * if that permission is ever dropped, filter to BUILTIN here.
     */
    @Suppress("DEPRECATION")
    fun scan(pm: PackageManager, selfPackage: String): List<Candidate> =
        pm.getInstalledPackages(0)
            .asSequence()
            .mapNotNull { pi -> pi.applicationInfo?.let { pi to it } }
            .filter { (pi, _) -> pi.packageName != selfPackage }
            .filter { (_, ai) -> (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { (pi, ai) ->
                Candidate(
                    packageName = pi.packageName,
                    label = ai.loadLabel(pm).toString(),
                    hasKsud = findDaemonBinary(pi.packageName, ai.nativeLibraryDir) != null,
                    builtin = pi.packageName in BUILTIN,
                )
            }
            .sortedWith(sortComparator())
            .toList()

    /** Pure sort, extracted so it is testable without a PackageManager. */
    fun sortComparator() = compareByDescending<Candidate> { it.builtin && it.hasKsud }
        .thenByDescending { it.hasKsud }
        .thenBy { it.label.lowercase() }

    /** Chosen package first, then the rest of the built-ins in priority order. */
    fun resolvePackages(chosen: String?): List<String> =
        if (chosen.isNullOrBlank()) BUILTIN
        else listOf(chosen) + BUILTIN.filter { it != chosen }
}
