package org.lsposed.lsprivilege.data

import org.lsposed.lsprivilege.data.profile.KernelModuleLoaders
import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.lsposed.lsprivilege.domain.model.KernelModulePlan
import org.lsposed.lsprivilege.domain.model.RootLoadPlan

internal object RootLoadPlanResolver {
    fun resolve(
        requestedPackage: String?,
        daemons: List<ManagerScanner.DaemonCandidate>,
        modulePlan: KernelModulePlan?,
    ): RootLoadPlan {
        validateModulePlan(modulePlan)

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
            return RootLoadPlan(null, null, null, null, null)
        }
        if (modulePlan == null) {
            return scopedDaemons.first().toRootLoadPlan()
        }

        for (daemon in scopedDaemons) {
            val loader = daemon.loader ?: continue
            val candidate = modulePlan.candidateFor(loader, daemon.uapi)
            if (candidate != null) {
                return daemon.toRootLoadPlan(candidate)
            }
        }
        if (!modulePlan.fallbackToLoaderDefault) {
            error(
                "profile requires a matching kernel module candidate for " +
                    scopedDaemons.joinToString { it.describe() },
            )
        }
        return scopedDaemons.first().toRootLoadPlan()
    }

    private fun validateModulePlan(modulePlan: KernelModulePlan?) {
        val candidates = modulePlan?.candidates ?: return
        val selectors = mutableSetOf<String>()
        for (candidate in candidates) {
            require(candidate.loader in KernelModuleLoaders.supported) {
                "unsupported kernel module loader: ${candidate.loader}"
            }
            if (KernelModuleLoaders.requiresUapi(candidate.loader)) {
                val uapi = requireNotNull(candidate.uapi) {
                    "kernel module candidate requires uapi: ${candidate.loader}"
                }
                require(uapi > 0) {
                    "kernel module candidate has invalid uapi: $uapi"
                }
            } else {
                require(candidate.uapi == null) {
                    "kernel module candidate does not support uapi: ${candidate.loader}"
                }
            }
            val selector = "${candidate.loader}:${candidate.uapi ?: ""}"
            require(selectors.add(selector)) {
                "duplicate kernel module selector for ${candidate.loader}"
            }
        }
    }

    private fun ManagerScanner.DaemonCandidate.describe(): String {
        val loader = loader ?: "unsupported"
        val version = if (this.loader == KernelModuleLoaders.KERNELSU) {
            " uapi=${uapi ?: "unknown"}"
        } else {
            ""
        }
        return "$packageName(${daemonKind.displayName},$loader$version)"
    }

    private fun ManagerScanner.DaemonCandidate.toRootLoadPlan(
        candidate: KernelModuleCandidate? = null,
    ) = RootLoadPlan(
        managerPackage = packageName,
        daemon = binary,
        daemonKind = daemonKind,
        loader = candidate?.loader,
        candidate = candidate,
    )
}
