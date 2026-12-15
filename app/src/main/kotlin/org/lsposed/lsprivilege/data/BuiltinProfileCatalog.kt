package org.lsposed.lsprivilege.data

import android.content.Context
import org.lsposed.lsprivilege.domain.model.CpuPair
import org.lsposed.lsprivilege.data.profile.ProfileResolver
import org.lsposed.lsprivilege.domain.model.KernelModuleCandidate
import org.lsposed.lsprivilege.domain.model.KernelModulePlan

/**
 * Runtime catalogue of the bundled profiles, loaded from kernel_profiles/
 * index.conf on first use. Keeps the assets as the single source of truth
 * (replaces the former build-time SupportedKernels code generation).
 */
internal class BuiltinProfileCatalog(context: Context) {
    private val assetLoader = AssetConfigLoader(context)

    private data class Entry(
        val release: String,
        val recommendShizuku: Boolean,
        val recommendZygote: Boolean,
        val kernelModulePlan: KernelModulePlan?,
        val fields: Map<String, Long>,
    )

    private val entries: List<Entry> by lazy { loadEntries() }

    /* Templates are authoring scaffolds, never a device match: a device whose
     * release is only covered by a template must stay "unsupported". */
    private fun isTemplate(release: String): Boolean = release.endsWith("-template")

    val unames: Set<String> by lazy {
        entries.mapTo(linkedSetOf()) { it.release }.filterTo(linkedSetOf()) { !isTemplate(it) }
    }

    val recommendShizuku: Set<String> by lazy {
        entries.filter { it.recommendShizuku }.mapTo(linkedSetOf()) { it.release }
    }

    val recommendZygote: Set<String> by lazy {
        entries.filter { it.recommendZygote }.mapTo(linkedSetOf()) { it.release }
    }

    val builtin: Map<String, Map<String, Long>> by lazy {
        entries.associate { it.release to it.fields }
    }

    fun recommendedCpuPair(release: String): CpuPair? {
        val fields = builtin[release] ?: return null
        val primary = fields["execution.recommended_cpus.main"]?.toInt() ?: return null
        val consumer = fields["execution.recommended_cpus.consumer"]?.toInt() ?: return null
        return CpuPair(primary = primary, consumer = consumer)
    }

    fun kernelModulePlan(release: String): KernelModulePlan? =
        entries.firstOrNull { it.release == release }?.kernelModulePlan

    private fun loadEntries(): List<Entry> = runCatching {
        val index = readAsset("$BuiltinDirectory/index.conf")
            ?.let { HoconSupport.parseValue(it).asValueMap() } ?: return emptyList()
        val profiles = index["profiles"].asValueList() ?: return emptyList()
        profiles.mapNotNull { raw ->
            val entry = raw.asValueMap() ?: return@mapNotNull null
            val release = entry["release"] as? String ?: ""
            val file = entry["file"] as? String ?: ""
            if (release.isEmpty() || file.isEmpty()) return@mapNotNull null
            val profile = readAsset("$BuiltinDirectory/$file")
                ?.let { HoconSupport.parseValue(it).asValueMap() } ?: return@mapNotNull null
            runCatching {
                val fields = flatten(profile)
                Entry(
                    release = release,
                    recommendShizuku = fields["recommend_shizuku"] == 1L,
                    recommendZygote = fields["recommend_zygote"] == 1L,
                    kernelModulePlan = parseKernelModulePlan(profile),
                    fields = fields,
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    private fun readAsset(path: String): String? =
        assetLoader.load(path).takeIf { it.isNotBlank() }

    /** Flat field map mirroring the former build-time generator. */
    private fun flatten(profile: ValueMap): Map<String, Long> {
        val fields = linkedMapOf<String, Long>()
        for ((key, raw) in profile) {
            when (key) {
                "schema_version", "release" -> Unit

                "execution" -> raw.asValueMap()
                    ?.get("recommended_cpus")
                    .asValueMap()
                    ?.forEach { (field, value) ->
                        (value as? Number)?.toLong()
                            ?.let { fields["execution.recommended_cpus.$field"] = it }
                    }

                "route" -> raw.asValueMap()?.forEach { (name, branchRaw) ->
                    branchRaw.asValueMap()?.forEach { (field, value) ->
                        (value as? Number)?.toLong()?.let { fields[routeFieldKey(name, field)] = it }
                    }
                }

                "fallback" -> raw.asValueMap()?.let { fallback ->
                    val to = fallback["to"] as? String ?: ""
                    val branch = fallback["route"].asValueMap()?.get(to).asValueMap() ?: return@let
                    branch.forEach { (field, value) ->
                        (value as? Number)?.toLong()
                            ?.let { fields.putIfAbsent(routeFieldKey(to, field), it) }
                    }
                }

                "kernelsnitch", "task_struct", "cred", "offset" ->
                    raw.asValueMap()?.forEach { (field, value) ->
                        (value as? Number)?.toLong()?.let { fields["$key.$field"] = it }
                    }

                "symbols", "struct_fields" ->
                    raw.asValueMap()?.forEach { (field, value) ->
                        (value as? Number)?.toLong()?.let { fields[field] = it }
                    }

                else -> (raw as? Number)?.toLong()?.let { fields[key] = it }
            }
        }
        return fields
    }

    private fun routeFieldKey(route: String, field: String): String = when (route) {
        "tcp_zerocopy" if field == "compact_waiter" -> "compact_waiter"
        "select_stack" if field == "waiter_shift" -> "pselect_waiter_shift"
        "multicast_waiter" -> "mcast.$field"
        else -> "$route.$field"
    }

    private companion object {
        const val BuiltinDirectory = "kernel_profiles"
    }
}

internal fun parseKernelModulePlan(profile: ValueMap): KernelModulePlan? {
    val errors = ProfileResolver.validateKernelModules(profile)
    require(errors.isEmpty()) {
        "invalid kernel_modules: ${errors.joinToString()}"
    }
    val modules = profile["kernel_modules"].asValueList() ?: return null
    val candidates = modules.map { raw ->
        val module = requireNotNull(raw.asValueMap()) { "kernel module is not an object" }
        val loader = requireNotNull(module["loader"] as? String) { "kernel module loader missing" }
        val asset = requireNotNull(module["asset"] as? String) { "kernel module asset missing" }
        val sha256 = requireNotNull(module["sha256"] as? String) { "kernel module SHA-256 missing" }
        val size = when (val rawSize = module["size"]) {
            is Byte -> rawSize.toLong()
            is Short -> rawSize.toLong()
            is Int -> rawSize.toLong()
            is Long -> rawSize
            else -> error("kernel module size is not an integer")
        }
        val uapi = module["uapi"]?.let { rawUapi ->
            when (rawUapi) {
                is Byte -> rawUapi.toInt()
                is Short -> rawUapi.toInt()
                is Int -> rawUapi
                is Long -> rawUapi.toInt()
                else -> error("kernel module uapi is not an integer")
            }
        }
        KernelModuleCandidate(loader, asset, sha256, size, uapi)
    }
    return KernelModulePlan(
        candidates = candidates,
        fallbackToLoaderDefault = profile["fallback_to_loader_default"] as? Boolean ?: true,
    )
}
