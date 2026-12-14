package org.lsposed.lsprivilege.data

internal val BuiltinOnlyProfileFields = setOf("kernel_modules", "fallback_to_loader_default")

internal fun ValueMap.stripBuiltinOnlyProfileFields() {
    keys.toList().filter { it in BuiltinOnlyProfileFields }.forEach(::remove)
}

/** Adds editor placeholders for scalar paths without traversing into arrays. */
internal fun materializeInvalidProfilePaths(profile: ValueMap, invalidPaths: Set<String>) {
    invalidPaths.forEach { path ->
        val segments = path.split('.')
        if (segments.any { it.toIntOrNull() != null }) return@forEach
        if (segments.firstOrNull() in BuiltinOnlyProfileFields) return@forEach
        var node: ValueMap = profile
        for (index in 0 until segments.size - 1) {
            node = node.mutableChild(segments[index])
        }
        if (!node.containsKey(segments.last())) node[segments.last()] = null
    }
}
