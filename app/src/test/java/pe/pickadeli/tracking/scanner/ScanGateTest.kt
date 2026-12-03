package pe.pickadeli.tracking.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ScanGateTest {

    @Test
    fun ignoresEmptyReads_untilFirstValue() {
        val gate = ScanGate()
        assertNull(gate.offer(emptyList()))
        assertNull(gate.offer(listOf(null, "  ")))
        assertFalse(gate.isDone)
        assertEquals("prd-1001", gate.offer(listOf(null, " prd-1001 ", "PRD-1002")))
        assertTrue(gate.isDone)
    }

    @Test
    fun onlyFirstValuePasses() {
        val gate = ScanGate()
        assertEquals("PRD-1001", gate.offer(listOf("PRD-1001")))
        assertNull(gate.offer(listOf("PRD-1001")))
        assertNull(gate.offer(listOf("PRD-1002")))
    }

    @Test
    fun concurrentFrames_deliverOnce() {
        val gate = ScanGate()
        val delivered = AtomicInteger()
        val pool = Executors.newFixedThreadPool(8)
        repeat(200) { pool.execute { if (gate.offer(listOf("PRD-1003")) != null) delivered.incrementAndGet() } }
        pool.shutdown()
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        assertEquals(1, delivered.get())
    }
}
