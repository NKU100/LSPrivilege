package org.lsposed.lsprivilege.data

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-wide run ownership for exploit entry points. Callers from direct and
 * Shizuku paths share one gate so temporary staging and native launch reject a
 * second run before touching their per-run resources.
 */
internal class SingleRunGate {
    private val active = AtomicBoolean(false)

    fun tryEnter(): Boolean = active.compareAndSet(false, true)

    fun leave() {
        check(active.compareAndSet(true, false)) { "run gate is not held" }
    }
}
