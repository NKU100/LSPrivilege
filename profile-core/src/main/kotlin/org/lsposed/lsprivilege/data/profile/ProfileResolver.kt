package org.lsposed.lsprivilege.data.profile

import org.lsposed.lsprivilege.data.getLongAt
import org.lsposed.lsprivilege.data.route.RouteKind

/**
 * Single authority for mapping a merged profile value map onto typed core and
 * execution layers. It owns the route-aware field lookup shared by the app and
 * the Gradle exporter, and the fail-closed structural validation.
 */
object ProfileResolver {
    private val KnownTopLevel = setOf(
        "release", "schema_version", "kernel_major", "recommend_shizuku", "recommend_zygote",
        "route", "fallback", "kernelsnitch", "task_struct", "cred", "offset",
        "kernel_phys_load", "kernel_phys_offset", "waiter_prio_off", "execution",
        "kernel_modules", "fallback_to_loader_default",
    )
    private val RequiredTopLevel = setOf(
        "release", "schema_version", "kernel_major", "route", "task_struct", "cred", "offset",
    )
    private val RequiredTaskStruct = listOf(
        "prio", "normal_prio", "sched_task_group", "pi_lock", "pi_waiters", "pi_top_task",
        "pi_blocked_on", "pid", "tgid", "atomic_flags", "real_cred", "cred", "comm", "tasks",
        "seccomp",
    )
    private val RequiredCred = listOf("copy_size", "caps_count")
    private val RequiredOffset = listOf(
        "init_task", "init_cred", "root_task_group", "selinux_enforcing",
    )
    private val KernelModuleFields = setOf("loader", "uapi", "asset", "sha256", "size")
    private val AssetPath = Regex("""kernel_modules/([a-z0-9][a-z0-9_-]*)/[A-Za-z0-9._-]+\.ko""")
    private val Sha256 = Regex("[0-9a-f]{64}")
    const val MAX_KERNEL_MODULE_SIZE = 8L * 1024 * 1024

    /**
     * Canonical native field lookup over the declared route branches. The v2
     * transport carries `recommended_cpus`, so the effective `selected_cpus`
     * is folded into those slots; `compact_waiter`/`pselect_waiter_shift`/
     * `mcast.*` map onto `route.<name>.*` then `fallback.route.<name>.*`.
     */
    fun nativeValue(
        profile: Map<String, Any?>,
        route: String?,
        fallbackTo: String?,
        path: String,
    ): Long? {
        if (path == "execution.recommended_cpus.main" ||
            path == "execution.recommended_cpus.consumer"
        ) {
            val slot = path.removePrefix("execution.recommended_cpus.")
            profile.getLongAt("execution.selected_cpus.$slot")?.let { return it }
        }
        val branchField = when (path) {
            "compact_waiter" -> "compact_waiter"
            "pselect_waiter_shift" -> "waiter_shift"
            else -> null
        }
        if (branchField != null) {
            route?.let { name ->
                profile.getLongAt("route.$name.$branchField")?.let { return it }
            }
            if (fallbackTo != null && fallbackTo != "none") {
                profile.getLongAt("fallback.route.$fallbackTo.$branchField")?.let { return it }
            }
        }
        if (path.startsWith("mcast.")) {
            val field = path.removePrefix("mcast.")
            route?.let { name ->
                profile.getLongAt("route.$name.$field")?.let { return it }
            }
            if (fallbackTo != null && fallbackTo != "none") {
                profile.getLongAt("fallback.route.$fallbackTo.$field")?.let { return it }
            }
            profile.getLongAt("mcast.$field")?.let { return it }
        }
        return profile.getLongAt(path)
    }

    /** Fail-closed structural validation of a merged profile. */
    fun validateMerged(
        profile: Map<String, Any?>,
        route: String?,
        fallbackTo: String?,
    ): List<ConfigError> {
        val errors = mutableListOf<ConfigError>()
        for (key in profile.keys) {
            if (key !in KnownTopLevel) {
                errors += ConfigError(key, "unknown top-level key")
            }
        }
        for (key in RequiredTopLevel) {
            if (!profile.containsKey(key)) {
                errors += ConfigError(key, "missing required key")
            }
        }
        if (route == null || route !in RouteNames) {
            errors += ConfigError("route", "missing or unknown route")
        }
        if (fallbackTo != null && fallbackTo != "none" && fallbackTo !in RouteNames) {
            errors += ConfigError("fallback.to", "unknown fallback route")
        }
        val task = profile["task_struct"] as? Map<*, *>
        if (task == null) {
            errors += ConfigError("task_struct", "not an object")
        } else {
            for (field in RequiredTaskStruct) {
                if (task[field] !is Number) errors += ConfigError("task_struct.$field", "missing")
            }
        }
        val cred = profile["cred"] as? Map<*, *>
        if (cred == null) {
            errors += ConfigError("cred", "not an object")
        } else {
            for (field in RequiredCred) {
                when (val value = cred[field]) {
                    null -> errors += ConfigError("cred.$field", "missing")
                    !is Number -> errors += ConfigError("cred.$field", "not a number")
                    else -> if (value.toLong() == 0L) {
                        errors += ConfigError("cred.$field", "zero")
                    }
                }
            }
        }
        val offset = profile["offset"] as? Map<*, *>
        if (offset == null) {
            errors += ConfigError("offset", "not an object")
        } else {
            for (field in RequiredOffset) {
                when (val value = offset[field]) {
                    null -> errors += ConfigError("offset.$field", "missing")
                    !is Number -> errors += ConfigError("offset.$field", "not a number")
                    else -> if (value.toLong() == 0L) {
                        errors += ConfigError("offset.$field", "zero")
                    }
                }
            }
        }
        errors += validateKernelModules(profile)
        return errors
    }

    fun validateKernelModules(profile: Map<String, Any?>): List<ConfigError> {
        val errors = mutableListOf<ConfigError>()
        profile["fallback_to_loader_default"]?.let { value ->
            if (value !is Boolean) {
                errors += ConfigError("fallback_to_loader_default", "not a boolean")
            }
        }
        val rawModules = profile["kernel_modules"] ?: return errors
        val modules = rawModules as? List<*>
        if (modules == null) {
            errors += ConfigError("kernel_modules", "not an array")
            return errors
        }
        val selectors = mutableSetOf<String>()
        for ((index, raw) in modules.withIndex()) {
            val prefix = "kernel_modules.$index"
            val module = raw as? Map<*, *>
            if (module == null) {
                errors += ConfigError(prefix, "not an object")
                continue
            }
            for (key in module.keys) {
                if (key.toString() !in KernelModuleFields) {
                    errors += ConfigError("$prefix.$key", "unknown field")
                }
            }
            val loader = module["loader"] as? String
            var loaderValid = false
            if (loader.isNullOrEmpty()) {
                errors += ConfigError("$prefix.loader", "missing or empty")
            } else if (loader !in KernelModuleLoaders.supported) {
                errors += ConfigError("$prefix.loader", "unsupported loader")
            } else {
                loaderValid = true
            }

            val rawUapi = module["uapi"]
            var uapi: Int? = null
            var uapiValid = true
            if (rawUapi != null) {
                val value = integerValue(rawUapi)
                if (value == null) {
                    errors += ConfigError("$prefix.uapi", "not an integer")
                    uapiValid = false
                } else if (value !in 1L..Int.MAX_VALUE.toLong()) {
                    errors += ConfigError("$prefix.uapi", "out of range")
                    uapiValid = false
                } else {
                    uapi = value.toInt()
                }
            }
            if (loader == KernelModuleLoaders.KERNELSU && rawUapi == null) {
                errors += ConfigError("$prefix.uapi", "missing")
                uapiValid = false
            } else if (loader == KernelModuleLoaders.APATCH && rawUapi != null) {
                errors += ConfigError("$prefix.uapi", "not supported for apatch")
                uapiValid = false
            }

            val validLoader = loader.takeIf { loaderValid }
            if (validLoader != null && uapiValid) {
                val selector = when {
                    KernelModuleLoaders.requiresUapi(validLoader) && uapi != null -> "$validLoader:$uapi"
                    validLoader == KernelModuleLoaders.APATCH && rawUapi == null -> validLoader
                    else -> null
                }
                if (selector != null && !selectors.add(selector)) {
                    errors += if (KernelModuleLoaders.requiresUapi(validLoader)) {
                        ConfigError("$prefix.uapi", "duplicate loader uapi")
                    } else {
                        ConfigError("$prefix.loader", "duplicate loader")
                    }
                }
            }
            val asset = module["asset"] as? String
            val match = asset?.let(AssetPath::matchEntire)
            if (asset.isNullOrEmpty() || asset.contains("..") || match == null) {
                errors += ConfigError("$prefix.asset", "invalid asset path")
            } else if (loader != null && match.groupValues[1] != loader) {
                errors += ConfigError("$prefix.asset", "asset directory does not match loader")
            }
            val sha256 = module["sha256"] as? String
            if (sha256 == null || !Sha256.matches(sha256)) {
                errors += ConfigError("$prefix.sha256", "invalid SHA-256")
            }
            when (val size = module["size"]) {
                null -> errors += ConfigError("$prefix.size", "missing")
                else -> {
                    val value = integerValue(size)
                    if (value == null) {
                        errors += ConfigError("$prefix.size", "not an integer")
                    } else if (value < 1 || value > MAX_KERNEL_MODULE_SIZE) {
                        errors += ConfigError("$prefix.size", "out of range")
                    }
                }
            }
        }
        return errors
    }

    private fun integerValue(value: Any?): Long? = when (value) {
        is Byte -> value.toLong()
        is Short -> value.toLong()
        is Int -> value.toLong()
        is Long -> value
        else -> null
    }

    /** Flattens the `execution` object into path -> value. */
    fun executionFromMerged(profile: Map<String, Any?>): Map<String, ULong> {
        val execution = profile["execution"] as? Map<*, *> ?: return emptyMap()
        val out = LinkedHashMap<String, ULong>()
        fun walk(prefix: String, node: Map<*, *>) {
            for ((rawKey, value) in node) {
                val key = rawKey.toString()
                val path = if (prefix.isEmpty()) key else "$prefix.$key"
                when (value) {
                    is Map<*, *> -> walk(path, value)
                    is Number -> out[path] = value.toLong().toULong()
                }
            }
        }
        walk("", execution)
        return out
    }

    private val RouteNames = RouteKind.entries.map { it.token }
}
