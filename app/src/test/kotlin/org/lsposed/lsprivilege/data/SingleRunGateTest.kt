package org.lsposed.lsprivilege.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SingleRunGateTest {
    @Test
    fun `only one concurrent caller enters the gate`() {
        val gate = SingleRunGate()
        val start = CountDownLatch(1)
        val entered = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val first = executor.submit<Boolean> {
                start.await()
                gate.tryEnter().also { if (it) entered.countDown() }
            }
            val second = executor.submit<Boolean> {
                start.await()
                entered.await()
                gate.tryEnter()
            }

            start.countDown()
            assertTrue(first.get(2, TimeUnit.SECONDS))
            assertFalse(second.get(2, TimeUnit.SECONDS))
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `releasing the gate permits the next run`() {
        val gate = SingleRunGate()
        assertTrue(gate.tryEnter())
        assertFalse(gate.tryEnter())
        gate.leave()
        assertTrue(gate.tryEnter())
        gate.leave()
    }
}
