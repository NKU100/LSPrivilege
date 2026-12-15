package org.lsposed.lsprivilege.data.profile

import org.lsposed.lsprivilege.data.asValueMap
import org.lsposed.lsprivilege.data.valueListOf
import org.lsposed.lsprivilege.data.valueMapOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileResolverTest {
    @Test
    fun `nativeValue folds selected cpus into the recommended slots`() {
        val profile = valueMapOf(
            "execution" to valueMapOf("selected_cpus" to valueMapOf("main" to 3)),
        )
        assertEquals(
            3L,
            ProfileResolver.nativeValue(profile, "tcp_zerocopy", "none", "execution.recommended_cpus.main"),
        )
    }

    @Test
    fun `nativeValue maps the branch fields onto route then fallback`() {
        val profile = valueMapOf(
            "route" to valueMapOf("tcp_zerocopy" to valueMapOf("compact_waiter" to 1)),
        )
        assertEquals(1L, ProfileResolver.nativeValue(profile, "tcp_zerocopy", "none", "compact_waiter"))

        val fallbackOnly = valueMapOf(
            "fallback" to valueMapOf(
                "route" to valueMapOf("select_stack" to valueMapOf("waiter_shift" to -2)),
            ),
        )
        assertEquals(
            -2L,
            ProfileResolver.nativeValue(fallbackOnly, "tcp_zerocopy", "select_stack", "pselect_waiter_shift"),
        )
    }

    @Test
    fun `nativeValue maps mcast fields onto the route branch`() {
        val profile = valueMapOf(
            "route" to valueMapOf("multicast_waiter" to valueMapOf("waiter_off" to 96)),
        )
        assertEquals(96L, ProfileResolver.nativeValue(profile, "multicast_waiter", "none", "mcast.waiter_off"))
    }

    @Test
    fun `validateMerged rejects an unknown top level key`() {
        val errors = ProfileResolver.validateMerged(validProfile() + ("bogus" to 1L), "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "bogus" })
    }

    @Test
    fun `validateMerged rejects a missing required task field`() {
        val profile = validProfile()
        profile["task_struct"].asValueMap()!!.remove("prio")
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "task_struct.prio" })
    }

    @Test
    fun `validateMerged reports a missing required cred field`() {
        val profile = validProfile()
        profile["cred"].asValueMap()!!.remove("copy_size")
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "cred.copy_size" && it.message == "missing" })
    }

    @Test
    fun `validateMerged accepts a minimal valid profile`() {
        assertEquals(emptyList<ConfigError>(), ProfileResolver.validateMerged(validProfile(), "select_stack", "none"))
    }

    @Test
    fun `validateMerged accepts both recommendation flags`() {
        val profile = validProfile()
        profile["recommend_shizuku"] = 1L
        profile["recommend_zygote"] = 1L
        assertEquals(emptyList<ConfigError>(), ProfileResolver.validateMerged(profile, "select_stack", "none"))
    }

    @Test
    fun `validateMerged accepts a loader candidate and boolean fallback`() {
        val profile = validProfile()
        profile["fallback_to_loader_default"] = false
        profile["kernel_modules"] = valueListOf(moduleCandidate())
        assertEquals(emptyList<ConfigError>(), ProfileResolver.validateMerged(profile, "select_stack", "none"))
    }

    @Test
    fun `validateMerged accepts one candidate for each implemented loader`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(),
            moduleCandidate(
                loader = "apatch",
                asset = "kernel_modules/apatch/android12-5.10-pico-ab176.ko",
            ),
        )
        assertEquals(emptyList<ConfigError>(), ProfileResolver.validateMerged(profile, "select_stack", "none"))
    }

    @Test
    fun `validateMerged accepts multiple kernelSU candidates with distinct uapi`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(uapi = 6L),
            moduleCandidate(
                uapi = 7L,
                asset = "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko",
                sha256 = "60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227",
                size = 447584L,
            ),
        )
        assertEquals(emptyList<ConfigError>(), ProfileResolver.validateMerged(profile, "select_stack", "none"))
    }

    @Test
    fun `validateMerged rejects duplicate kernelSU uapi`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(moduleCandidate(uapi = 6L), moduleCandidate(uapi = 6L))
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(
            errors.any {
                it.fieldPath == "kernel_modules.1.uapi" &&
                    it.message == "duplicate loader uapi"
            },
        )
    }

    @Test
    fun `validateMerged requires uapi for kernelSU candidates`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(moduleCandidate(uapi = null))
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "kernel_modules.0.uapi" && it.message == "missing" })
    }

    @Test
    fun `validateMerged rejects uapi for apatch candidates`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(
                loader = "apatch",
                uapi = 6L,
                asset = "kernel_modules/apatch/android12-5.10-pico-ab176.ko",
            ),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(
            errors.any {
                it.fieldPath == "kernel_modules.0.uapi" &&
                    it.message == "not supported for apatch"
            },
        )
    }

    @Test
    fun `validateMerged rejects invalid kernelSU uapi values`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(uapi = 0L),
            moduleCandidate(uapi = "6", asset = "kernel_modules/kernelsu/other.ko"),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(
            errors.any {
                it.fieldPath == "kernel_modules.0.uapi" &&
                    it.message == "out of range"
            },
        )
        assertTrue(
            errors.any {
                it.fieldPath == "kernel_modules.1.uapi" &&
                    it.message == "not an integer"
            },
        )
    }

    @Test
    fun `validateMerged rejects duplicate apatch loaders`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(
                loader = "apatch",
                asset = "kernel_modules/apatch/android12-5.10-pico-ab176.ko",
            ),
            moduleCandidate(
                loader = "apatch",
                asset = "kernel_modules/apatch/android12-5.10-pico-ab176.ko",
            ),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "kernel_modules.1.loader" && it.message == "duplicate loader" })
    }

    @Test
    fun `validateMerged rejects an unsupported loader`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(
                loader = "unknown_loader",
                asset = "kernel_modules/unknown_loader/android12-5.10-pico-ab176.ko",
            ),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "kernel_modules.0.loader" && it.message == "unsupported loader" })
    }

    @Test
    fun `validateMerged rejects an asset outside the loader directory`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(asset = "kernel_modules/apatch/android12-5.10-pico-ab176.ko"),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "kernel_modules.0.asset" })
    }

    @Test
    fun `validateMerged rejects dot dot asset names`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(asset = "kernel_modules/kernelsu/..ko"),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(
            errors.any {
                it.fieldPath == "kernel_modules.0.asset" &&
                    it.message == "invalid asset path"
            },
        )
    }

    @Test
    fun `validateMerged rejects invalid digest size and fallback type`() {
        val profile = validProfile()
        profile["fallback_to_loader_default"] = "yes"
        profile["kernel_modules"] = valueListOf(
            moduleCandidate(sha256 = "A".repeat(64), size = 0L),
        )
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "fallback_to_loader_default" })
        assertTrue(errors.any { it.fieldPath == "kernel_modules.0.sha256" })
        assertTrue(errors.any { it.fieldPath == "kernel_modules.0.size" })
    }

    @Test
    fun `validateMerged rejects a floating point candidate size`() {
        val profile = validProfile()
        val candidate = moduleCandidate()
        candidate["size"] = 422208.0
        profile["kernel_modules"] = valueListOf(candidate)

        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")

        assertTrue(
            errors.any {
                it.fieldPath == "kernel_modules.0.size" &&
                    it.message == "not an integer"
            },
        )
    }

    @Test
    fun `validateMerged rejects unknown candidate fields`() {
        val profile = validProfile()
        profile["kernel_modules"] = valueListOf(moduleCandidate() + ("manager" to "kernelsu"))
        val errors = ProfileResolver.validateMerged(profile, "select_stack", "none")
        assertTrue(errors.any { it.fieldPath == "kernel_modules.0.manager" })
    }

    @Test
    fun `executionFromMerged flattens nested values`() {
        val profile = valueMapOf(
            "execution" to valueMapOf(
                "stages" to valueMapOf("w1_attempts" to 15),
                "recommended_cpus" to valueMapOf("main" to 0),
            ),
        )
        val flat = ProfileResolver.executionFromMerged(profile)
        assertEquals(15uL, flat["stages.w1_attempts"])
        assertEquals(0uL, flat["recommended_cpus.main"])
    }

    private fun validProfile(): MutableMap<String, Any?> = valueMapOf(
        "release" to "test",
        "schema_version" to 1,
        "kernel_major" to 6,
        "route" to valueMapOf("select_stack" to valueMapOf("waiter_shift" to 0)),
        "task_struct" to valueMapOf(
            "prio" to 1, "normal_prio" to 1, "sched_task_group" to 1, "pi_lock" to 1,
            "pi_waiters" to 1, "pi_top_task" to 1, "pi_blocked_on" to 1, "pid" to 1,
            "tgid" to 1, "atomic_flags" to 1, "real_cred" to 1, "cred" to 1,
            "comm" to 1, "tasks" to 1, "seccomp" to 1,
        ),
        "cred" to valueMapOf("copy_size" to 136, "caps_count" to 5),
        "offset" to valueMapOf(
            "init_task" to 1, "init_cred" to 1, "root_task_group" to 1, "selinux_enforcing" to 1,
        ),
    )

    private fun moduleCandidate(
        loader: String = "kernelsu",
        asset: String = "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko",
        sha256: String = "1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d",
        size: Long = 422208L,
        uapi: Any? = if (loader == "kernelsu") 6L else null,
    ): MutableMap<String, Any?> = valueMapOf(
        "loader" to loader,
        "asset" to asset,
        "sha256" to sha256,
        "size" to size,
    ).apply {
        if (uapi != null) put("uapi", uapi)
    }
}
