package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LotStatusTest {

    @Test
    fun pending_withoutDifference() {
        val l = lot(1, produced = 280)
        assertEquals(listOf(StatusLabel.PENDING), l.statusLabels)
        assertFalse(l.hasAnyDiff)
    }

    @Test
    fun pending_withProductionDifference() {
        val l = lot(1, produced = 300)
        assertEquals(listOf(StatusLabel.PENDING, StatusLabel.WITH_DIFFERENCES), l.statusLabels)
        assertEquals("Pendiente de carga · Con diferencias", l.statusText)
    }

    @Test
    fun shipped_withoutDifferences() {
        val l = lot(1, produced = 280, shipment = ship(280))
        assertEquals(listOf(StatusLabel.NO_DIFFERENCES), l.statusLabels)
    }

    @Test
    fun shipped_withAnyDifference() {
        val onlyShipment = lot(1, produced = 280, shipment = ship(278))
        val onlyProduction = lot(2, produced = 300, shipment = ship(300))
        val both = lot(3, produced = 300, shipment = ship(298))
        listOf(onlyShipment, onlyProduction, both).forEach {
            assertTrue(it.hasAnyDiff)
            assertEquals(listOf(StatusLabel.WITH_DIFFERENCES), it.statusLabels)
        }
        assertTrue(onlyShipment.hasShipmentDiff && !onlyShipment.hasProductionDiff)
        assertTrue(onlyProduction.hasProductionDiff && !onlyProduction.hasShipmentDiff)
    }

    @Test
    fun labelTones() {
        assertEquals(Tone.INFO, StatusLabel.PENDING.tone)
        assertEquals(Tone.WARNING, StatusLabel.WITH_DIFFERENCES.tone)
        assertEquals(Tone.OK, StatusLabel.NO_DIFFERENCES.tone)
    }
}
