package org.lsposed.lsprivilege.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileProjectionSupportTest {
    @Test
    fun `built-in module fields are stripped from projected documents`() {
        val profile = valueMapOf(
            "release" to "test",
            "kernel_modules" to valueListOf(valueMapOf("loader" to "kernelsu", "uapi" to 6)),
            "fallback_to_loader_default" to false,
        )

        profile.stripBuiltinOnlyProfileFields()

        assertEquals(setOf("release"), profile.keys)
    }

    @Test
    fun `invalid module paths do not replace the candidate array`() {
        val modules = valueListOf(
            valueMapOf("loader" to "kernelsu", "size" to 1L),
        )
        val profile = valueMapOf("kernel_modules" to modules)

        materializeInvalidProfilePaths(
            profile,
            setOf(
                "kernel_modules",
                "kernel_modules.0.sha256",
                "fallback_to_loader_default",
            ),
        )

        assertEquals(modules, profile["kernel_modules"])
        assertFalse(profile.containsKey("fallback_to_loader_default"))
    }

    @Test
    fun `invalid scalar paths still receive null placeholders`() {
        val profile = valueMapOf("offset" to valueMapOf())

        materializeInvalidProfilePaths(profile, setOf("offset.init_task"))

        val offset = profile["offset"].asValueMap()
        assertTrue(offset?.containsKey("init_task") == true)
        assertNull(offset?.get("init_task"))
    }
}
