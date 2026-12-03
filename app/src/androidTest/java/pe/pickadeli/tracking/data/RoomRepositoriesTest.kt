package pe.pickadeli.tracking.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.data.local.AppDatabase
import pe.pickadeli.tracking.data.local.RoomCountRepository
import pe.pickadeli.tracking.data.local.RoomDemoDataRepository
import pe.pickadeli.tracking.data.local.RoomLotRepository
import pe.pickadeli.tracking.domain.KardexCalculator
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.domain.StockCount
import java.time.LocalDate
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class RoomRepositoriesTest {

    private val today = LocalDate.of(2026, 12, 2)
    private lateinit var db: AppDatabase
    private lateinit var lots: RoomLotRepository
    private lateinit var counts: RoomCountRepository
    private lateinit var demo: RoomDemoDataRepository

    @Before
    fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        lots = RoomLotRepository(db)
        counts = RoomCountRepository(db)
        demo = RoomDemoDataRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun newLot(code: String, date: LocalDate = today, produced: Int = 280) = NewLot(
        code = code, plannedQty = 280, producedQty = produced, inputUsed = 30.5,
        date = date, time = LocalTime.of(8, 0, 5), reason = "", notes = "",
    )

    @Test
    fun closeLot_assignsDailyCorrelativeAcrossProducts() = runTest {
        assertEquals("L-0212-001", lots.closeLot(newLot("PRD-1001")).lotNumber)
        assertEquals("L-0212-002", lots.closeLot(newLot("PRD-1002")).lotNumber)
        assertEquals("L-0212-003", lots.closeLot(newLot("PRD-1001")).lotNumber)
        assertEquals("L-0312-001", lots.closeLot(newLot("PRD-1001", today.plusDays(1))).lotNumber)

        val stored = lots.lots.first()
        assertEquals(4, stored.size)
        assertEquals(30.5, stored.first().inputUsed!!, 0.0)
        assertEquals(LocalTime.of(8, 0, 5), stored.first().time)
        assertTrue(stored.all { it.isPending })
    }

    @Test
    fun confirmShipment_onlyOnce() = runTest {
        val lot = lots.closeLot(newLot("PRD-1001"))
        val shipment = Shipment(278, today, LocalTime.of(9, 30, 0), "Producto dañado", "2 rotos")
        val shipped = lots.confirmShipment(lot.id, shipment)
        assertEquals(shipment, shipped.shipment)
        assertFalse(lots.getLot(lot.id)!!.isPending)

        try {
            lots.confirmShipment(lot.id, shipment.copy(shippedQty = 1))
            fail("Debió rechazar la segunda carga")
        } catch (_: LotAlreadyShippedException) {
        }
        assertEquals(278, lots.getLot(lot.id)!!.shipment!!.shippedQty)

        try {
            lots.confirmShipment(999, shipment)
            fail("Debió rechazar un lote inexistente")
        } catch (_: LotNotFoundException) {
        }
    }

    @Test
    fun saveCounts_assignsIds() = runTest {
        val saved = counts.saveCounts(
            listOf(
                StockCount(code = "PRD-1002", date = today, time = LocalTime.NOON, countedQty = 130, systemQty = 135),
                StockCount(code = "PRD-1003", date = today, time = LocalTime.NOON, countedQty = 12, systemQty = 12),
            )
        )
        assertTrue(saved.all { it.id > 0 })
        assertEquals(saved, counts.counts.first())
    }

    @Test
    fun replaceAll_withSampleData_thenClear() = runTest {
        lots.closeLot(newLot("PRD-1005"))
        val sample = SampleData.build(today)
        demo.replaceAll(sample.lots, sample.counts)

        val storedLots = lots.lots.first()
        val storedCounts = counts.counts.first()
        assertEquals(sample.lots, storedLots)
        assertEquals(sample.counts, storedCounts)
        val choclo = KardexCalculator().summary(today, storedLots, storedCounts).first { it.product.code == "PRD-1002" }
        assertEquals(135, choclo.finalStock)

        // Un cierre nuevo después de los datos de ejemplo sigue el correlativo del día.
        assertEquals("L-0212-003", lots.closeLot(newLot("PRD-1003")).lotNumber)

        demo.clearAll()
        assertTrue(lots.lots.first().isEmpty())
        assertTrue(counts.counts.first().isEmpty())
    }
}
