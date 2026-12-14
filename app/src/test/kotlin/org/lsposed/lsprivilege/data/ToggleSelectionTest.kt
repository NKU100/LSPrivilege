package org.lsposed.lsprivilege.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToggleSelectionTest {
    @Test
    fun `recommendation seeds an unset toggle`() {
        assertTrue(
            resolveToggleSelection(
                preferenceSet = false,
                explicitValue = false,
                recommendation = true,
            ),
        )
    }

    @Test
    fun `explicit off overrides a recommendation`() {
        assertFalse(
            resolveToggleSelection(
                preferenceSet = true,
                explicitValue = false,
                recommendation = true,
            ),
        )
    }

    @Test
    fun `unset toggle without recommendation stays off`() {
        assertFalse(
            resolveToggleSelection(
                preferenceSet = false,
                explicitValue = true,
                recommendation = false,
            ),
        )
    }
}
