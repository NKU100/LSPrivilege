package org.lsposed.lsprivilege.data

import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.lsposed.lsprivilege.domain.model.KernelModulePlan
import org.lsposed.lsprivilege.domain.model.RootLoadPlan

internal object RootLoadPlanResolver {
    fun resolve(
        requestedPackage: String?,
        daemons: List<ManagerScanner.DaemonCandidate>,
        modulePlan: KernelModulePlan?,
    ): RootLoadPlan {
        modulePlan?.candidates
            ?.groupBy { it.loader }
            ?.forEach { (loader, candidates) ->
                require(candidates.size == 1) {
                    "multiple kernel module candidates for $loader"
                }
            }

        val requested = requestedPackage?.trim()?.takeIf { it.isNotEmpty() }
        val scopedDaemons = if (requested == null) {
            daemons
        } else {
            daemons.filter { it.packageName == requested }
        }
        if (scopedDaemons.isEmpty()) {
            if (requested != null || modulePlan != null) {
                error(
                    if (requested == null) {
                        "no root manager daemon is available for the kernel module profile"
                    } else {
                        "selected root manager has no usable daemon: $requested"
                    },
                )
            }
            return RootLoadPlan(null, null, null, null)
        }
        if (modulePlan == null) {
            return scopedDaemons.first().toRootLoadPlan()
        }

        for (daemon in scopedDaemons) {
            val candidate = modulePlan.candidateFor(daemon.loader)
            if (candidate != null) {
                return daemon.toRootLoadPlan(candidate)
            }
        }
        if (!modulePlan.fallbackToLoaderDefault) {
            error(
                "profile requires a kernel module candidate for one of " +
                    scopedDaemons.map { it.loader }.distinct().joinToString(),
            )
        }
        return scopedDaemons.first().toRootLoadPlan()
    }

    private fun ManagerScanner.DaemonCandidate.toRootLoadPlan(
        candidate: KernelModuleCandidate? = null,
    ) = RootLoadPlan(
        managerPackage = packageName,
        daemon = binary,
        loader = loader,
        candidate = candidate,
    )
}
