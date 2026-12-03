package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyIndicatorsTest {

    @Test
    fun sampleData_today() {
        val s = SampleData.build(TODAY)
        val ind = DailyIndicators.compute(TODAY, s.lots, s.counts)
        assertEquals(2, ind.closedToday)
        assertEquals(1, ind.pending)
        assertEquals(1, ind.withDifferencesToday)
        assertEquals(260 + 5 + 78 + 130 + 92, ind.toProduce)
    }

    @Test
    fun noData_toProduceIsRequiredMinusBase() {
        val ind = DailyIndicators.compute(TODAY, emptyList(), emptyList())
        assertEquals(0, ind.closedToday)
        assertEquals(260 + 115 + 78 + 130 + 92, ind.toProduce)
    }
}
