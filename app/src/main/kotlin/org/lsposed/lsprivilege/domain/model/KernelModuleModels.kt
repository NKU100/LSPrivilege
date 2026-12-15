package org.lsposed.lsprivilege.domain.model

import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import java.io.File

enum class DaemonKind(val displayName: String) {
    KSUD("ksud"),
    APD("apd"),
}

data class KernelModuleCandidate(
    val loader: String,
    val asset: String,
    val sha256: String,
    val size: Long,
    val uapi: Int? = null,
)

data class KernelModulePlan(
    val candidates: List<KernelModuleCandidate>,
    val fallbackToLoaderDefault: Boolean,
) {
    fun candidateFor(loader: String, observedUapi: Int? = null): KernelModuleCandidate? =
        if (KernelModuleLoaders.requiresUapi(loader)) {
            observedUapi?.let { uapi ->
                candidates.singleOrNull { it.loader == loader && it.uapi == uapi }
            }
        } else {
            candidates.singleOrNull { it.loader == loader && it.uapi == null }
        }
}

data class RootLoadPlan(
    val managerPackage: String?,
    val daemon: File?,
    val daemonKind: DaemonKind?,
    val loader: String?,
    val candidate: KernelModuleCandidate?,
)

data class StagedKernelModule(
    val loader: String,
    val asset: String,
    val file: File,
    val sha256: String,
    val size: Long,
    val uapi: Int? = null,
)
