package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingLotsTest {

    @Test
    fun picksOldestPendingByDateThenTimeThenId() {
        val lots = listOf(
            lot(1, "PRD-1001", date = TODAY, time = "07:00:00"),
            lot(2, "PRD-1001", date = YESTERDAY, time = "10:00:00", shipment = ship(280)), // ya cargado
            lot(4, "PRD-1001", date = YESTERDAY, time = "11:00:00"),
            lot(3, "PRD-1001", date = YESTERDAY, time = "11:00:00"),
            lot(5, "PRD-1002", date = YESTERDAY, time = "06:00:00"),
        )
        val found = PendingLots.lookup("PRD-1001", lots) as PendingLookup.Found
        assertEquals(3L, found.lot.id)
        assertEquals(2, found.othersPending)
        assertEquals("Hay 2 lote(s) más de este producto pendientes; se muestra el más antiguo.", found.othersMessage)
    }

    @Test
    fun singlePending_hasNoWarning() {
        val found = PendingLots.lookup("PRD-1002", SampleData.build(TODAY).lots) as PendingLookup.Found
        assertEquals("L-0212-002", found.lot.lotNumber)
        assertNull(found.othersMessage)
    }

    @Test
    fun productWithoutClosures() {
        assertEquals(PendingLookup.NoLots, PendingLots.lookup("PRD-1003", listOf(lot(1, "PRD-1001"))))
    }

    @Test
    fun allShipped() {
        assertEquals(PendingLookup.AllShipped, PendingLots.lookup("PRD-1003", SampleData.build(TODAY).lots))
    }

    @Test
    fun pendingList_isOldestFirst() {
        val lots = listOf(lot(2, date = TODAY), lot(1, date = YESTERDAY), lot(3, date = TODAY, shipment = ship(280)))
        assertEquals(listOf(1L, 2L), PendingLots.pending(lots).map { it.id })
        assertTrue(PendingLots.pending(emptyList()).isEmpty())
    }
}
