package org.lsposed.lsprivilege.shizuku

import android.os.IBinder
import android.os.ParcelFileDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuModuleTransferContractTest {
    @Test
    fun `UserService exposes a dedicated kernel module PFD transaction`() {
        val transactions = ILSPrivilegeUserService.Stub::class.java.declaredFields
            .map { it.name }
            .toSet()

        assertTrue(
            "missing TRANSACTION_runExploitWithKernelModuleAsManager",
            "TRANSACTION_runExploitWithKernelModuleAsManager" in transactions,
        )
        assertEquals(
            IBinder.FIRST_CALL_TRANSACTION + 2,
            ILSPrivilegeUserService.Stub.TRANSACTION_runExploit,
        )
        assertEquals(
            IBinder.FIRST_CALL_TRANSACTION + 3,
            ILSPrivilegeUserService.Stub.TRANSACTION_runExploitAsManager,
        )
        assertEquals(
            IBinder.FIRST_CALL_TRANSACTION + 4,
            ILSPrivilegeUserService.Stub.TRANSACTION_runExploitWithKernelModuleAsManager,
        )

        val method = ILSPrivilegeUserService::class.java.declaredMethods
            .single { it.name == "runExploitWithKernelModuleAsManager" }
        assertEquals(String::class.java, method.parameterTypes[7])
        assertEquals(String::class.java, method.parameterTypes[8])
        assertEquals(ParcelFileDescriptor::class.java, method.parameterTypes[9])
        assertEquals(String::class.java, method.parameterTypes[10])
        assertEquals(Long::class.javaPrimitiveType, method.parameterTypes[11])
    }
}
