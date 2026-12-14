package org.lsposed.lsprivilege.domain.model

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
