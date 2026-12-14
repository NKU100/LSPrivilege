package org.lsposed.lsprivilege.domain.model

import java.io.File

data class KernelModuleCandidate(
    val loader: String,
    val asset: String,
    val sha256: String,
    val size: Long,
)

data class KernelModulePlan(
    val candidates: List<KernelModuleCandidate>,
    val fallbackToLoaderDefault: Boolean,
) {
    fun candidateFor(loader: String): KernelModuleCandidate? =
        candidates.singleOrNull { it.loader == loader }
}

data class RootLoadPlan(
    val managerPackage: String?,
    val daemon: File?,
    val loader: String?,
    val candidate: KernelModuleCandidate?,
)

data class StagedKernelModule(
    val loader: String,
    val asset: String,
    val file: File,
    val sha256: String,
    val size: Long,
)
