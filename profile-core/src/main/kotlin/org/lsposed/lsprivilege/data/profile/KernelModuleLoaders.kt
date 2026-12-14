package org.lsposed.lsprivilege.data.profile

/** Loader identifiers with an implemented LSPrivilege loading path. */
object KernelModuleLoaders {
    const val KERNELSU = "kernelsu"
    const val APATCH = "apatch"

    val supported = setOf(KERNELSU, APATCH)
}
