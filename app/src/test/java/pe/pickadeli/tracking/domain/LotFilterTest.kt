package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LotFilterTest {

    private val lots = SampleData.build(TODAY).lots

    private fun filter(f: LotFilter) = LotQueries.filter(lots, f, catalog)

    @Test
    fun sampleData_expectedTotals() {
        val all = filter(LotFilter())
        val s = LotQueries.summary(all, lots.size)
        assertEquals(12, s.shown)
        assertEquals(12, s.total)
        assertEquals(1, s.pending)
        assertEquals(5, s.withDifferences)
        assertEquals(7, s.shippedNoDifferences)
        assertEquals("12 de 12 registros · 1 pendientes de carga · 5 con diferencias", s.text)
    }

    @Test
    fun query_byCode_isCaseInsensitive() {
        assertEquals(2, filter(LotFilter(query = "PRD-1003")).size)
        assertEquals(2, filter(LotFilter(query = "  prd-1003 ")).size)
    }

    @Test
    fun query_byLotNumberOrProductName() {
        assertEquals(listOf("L-0212-002"), filter(LotFilter(query = "l-0212-002")).map { it.lotNumber })
        assertEquals(3, filter(LotFilter(query = "pollo")).size)
    }

    @Test
    fun date_today() {
        assertEquals(2, filter(LotFilter(date = TODAY)).size)
    }

    @Test
    fun date_matchesByShipmentDateOnly() {
        val closedYesterdayShippedToday = lot(50, "PRD-1003", date = YESTERDAY, shipment = ship(80, TODAY))
        val result = LotQueries.filter(listOf(closedYesterdayShippedToday), LotFilter(date = TODAY), catalog)
        assertEquals(1, result.size)
    }

    @Test
    fun product_and_status() {
        assertEquals(3, filter(LotFilter(productCode = "PRD-1001")).size)
        assertEquals(1, filter(LotFilter(status = StatusFilter.PENDING)).size)
        assertEquals(11, filter(LotFilter(status = StatusFilter.SHIPPED)).size)
        assertEquals(5, filter(LotFilter(status = StatusFilter.WITH_DIFFERENCES)).size)
        assertEquals(7, filter(LotFilter(status = StatusFilter.SHIPPED_NO_DIFFERENCES)).size)
    }

    @Test
    fun filters_combine() {
        val f = LotFilter(date = TODAY, productCode = "PRD-1002", status = StatusFilter.WITH_DIFFERENCES)
        assertEquals(listOf("L-0212-002"), filter(f).map { it.lotNumber })
        assertEquals(0, filter(f.copy(status = StatusFilter.SHIPPED)).size)
    }

    @Test
    fun result_isMostRecentFirst() {
        val numbers = filter(LotFilter()).map { it.lotNumber }
        assertEquals("L-0212-002", numbers.first())
        assertEquals("L-3011-001", numbers.last())
    }
}
