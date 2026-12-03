package pe.pickadeli.tracking.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pe.pickadeli.tracking.data.local.toDomain
import pe.pickadeli.tracking.data.local.toEntity
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.TODAY

class MappersTest {

    private val sample = SampleData.build(TODAY)

    @Test
    fun lots_roundTrip_withAndWithoutShipment() {
        sample.lots.forEach { assertEquals(it, it.toEntity().toDomain()) }
    }

    @Test
    fun pendingLot_hasNullShipmentColumns() {
        val pending = sample.lots.single { it.isPending }.toEntity()
        assertNull(pending.shippedQty)
        assertNull(pending.shipDate)
        assertNull(pending.shipTime)
        assertNull(pending.shipReason)
        assertNull(pending.shipNotes)
    }

    @Test
    fun timesKeepSeconds() {
        val lot = sample.lots.first()
        assertEquals(7 * 3600 + 40 * 60 + 12, lot.toEntity().closeTime)
    }

    @Test
    fun counts_roundTrip() {
        sample.counts.forEach { assertEquals(it, it.toEntity().toDomain()) }
    }
}
