package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmationsTest {

    private val pollo = product("PRD-1001")

    @Test
    fun lotClosed_withDifferences() {
        val lot = lot(1, produced = 300, input = 30.5, reason = "Rendimiento", notes = "Rindió más", time = "08:00:08")
        val c = Confirmations.lotClosed(lot, pollo)
        assertEquals("Cierre guardado con diferencias", c.title)
        assertEquals("Queda pendiente de carga por Logística.", c.subtitle)
        assertTrue(c.withDifferences)
        assertEquals(
            listOf(
                SummaryRow("Producto", "Pollo a la plancha (paquete 250 g) · PRD-1001"),
                SummaryRow("Lote", "L-TEST-001"),
                SummaryRow("Cantidad real entregada", "300 paquetes", prominent = true),
                SummaryRow("Cantidad esperada (plan)", "280 paquetes"),
                SummaryRow("Diferencia", "+20 paquetes", Tone.WARNING),
                SummaryRow("Motivo", "Rendimiento"),
                SummaryRow("Rendimiento", "9,84 paquetes por kg (plan: 9,33)"),
                SummaryRow("Observaciones", "Rindió más"),
                SummaryRow("Fecha y hora", "02/12/2026 · 08:00:08"),
            ),
            c.rows,
        )
    }

    @Test
    fun lotClosed_withoutDifferences_skipsEmptyRows() {
        val c = Confirmations.lotClosed(lot(1), pollo)
        assertEquals("Cierre guardado", c.title)
        assertFalse(c.withDifferences)
        assertEquals(
            listOf("Producto", "Lote", "Cantidad real entregada", "Cantidad esperada (plan)", "Fecha y hora"),
            c.rows.map { it.label },
        )
    }

    @Test
    fun lotClosed_shortfallUsesTypographicMinus() {
        val c = Confirmations.lotClosed(lot(1, produced = 275, reason = "Merma"), pollo)
        assertEquals("−5 paquetes", c.rows.single { it.label == "Diferencia" }.value)
    }

    @Test
    fun details_productionAndPendingLogistics() {
        val lot = lot(1, produced = 300, input = 30.0, reason = "Rendimiento")
        assertEquals(
            listOf(
                SummaryRow("Esperada", "280 paquetes"),
                SummaryRow("Real", "300 paquetes (+20)", Tone.WARNING),
                SummaryRow("Insumo", "30 kg"),
                SummaryRow("Rendimiento", "10 paquetes por kg (plan: 9,33)"),
                SummaryRow("Fecha y hora", "02/12/2026 · 08:00:00"),
                SummaryRow("Motivo", "Rendimiento"),
                SummaryRow("Observaciones", "—"),
            ),
            LotDetails.production(lot, pollo),
        )
        assertNull(LotDetails.logistics(lot, pollo))
    }

    @Test
    fun details_shippedWithDifference() {
        val lot = lot(1, shipment = ship(278, reason = "Producto dañado", notes = "2 rotos", time = "09:30:10"))
        assertEquals(
            listOf(
                SummaryRow("Cantidad cargada", "278 paquetes (−2)", Tone.WARNING),
                SummaryRow("Fecha y hora", "02/12/2026 · 09:30:10"),
                SummaryRow("Motivo", "Producto dañado"),
                SummaryRow("Observaciones", "2 rotos"),
            ),
            LotDetails.logistics(lot, pollo),
        )
        assertEquals("280 paquetes", LotDetails.production(lot, pollo)[1].value)
        assertEquals("—", LotDetails.production(lot, pollo)[2].value)
    }

    @Test
    fun productFor_unknownCode_hasPlaceholder() {
        val p = catalog.productFor("PRD-0000")
        assertEquals("PRD-0000", p.name)
        assertEquals("paquetes", p.unit)
        assertEquals(pollo, catalog.productFor("PRD-1001"))
    }

    @Test
    fun shipmentConfirmed_titles() {
        assertEquals(
            "Carga confirmada sin diferencias",
            Confirmations.shipmentConfirmed(lot(1, shipment = ship(280)), pollo).title,
        )
        val shipDiff = Confirmations.shipmentConfirmed(lot(1, shipment = ship(275, reason = "Merma")), pollo)
        assertEquals("Carga confirmada con diferencia", shipDiff.title)
        assertTrue(shipDiff.withDifferences)
        val prodDiff = Confirmations.shipmentConfirmed(
            lot(1, produced = 300, reason = "Rendimiento", shipment = ship(300)), pollo,
        )
        assertEquals("Carga confirmada (el lote tuvo diferencia en Producción)", prodDiff.title)
        assertTrue(prodDiff.withDifferences)
        // Con diferencia en las dos áreas, manda la de la carga.
        assertEquals(
            "Carga confirmada con diferencia",
            Confirmations.shipmentConfirmed(lot(1, produced = 300, reason = "Rendimiento", shipment = ship(290, reason = "Merma")), pollo).title,
        )
    }

    @Test
    fun shipmentConfirmed_rows() {
        val lot = lot(1, produced = 300, reason = "Rendimiento",
            shipment = ship(295, time = "09:10:05", reason = "Producto dañado", notes = "Caja aplastada"))
        val c = Confirmations.shipmentConfirmed(lot, pollo)
        assertEquals("La cantidad cargada sale del stock.", c.subtitle)
        assertEquals(
            listOf(
                SummaryRow("Producto", "Pollo a la plancha (paquete 250 g) · PRD-1001"),
                SummaryRow("Lote", "L-TEST-001"),
                SummaryRow("Cantidad cargada", "295 paquetes", prominent = true),
                SummaryRow("Cantidad registrada por Producción", "300 paquetes"),
                SummaryRow("Diferencia", "−5 paquetes", Tone.WARNING),
                SummaryRow("Motivo", "Producto dañado"),
                SummaryRow("En Producción", "Esperado 280 → Real 300 (+20) · Motivo: Rendimiento", Tone.WARNING),
                SummaryRow("Observaciones", "Caja aplastada"),
                SummaryRow("Fecha y hora", "02/12/2026 · 09:10:05"),
            ),
            c.rows,
        )
        assertEquals(
            listOf("Producto", "Lote", "Cantidad cargada", "Cantidad registrada por Producción", "Fecha y hora"),
            Confirmations.shipmentConfirmed(lot(2, shipment = ship(280)), pollo).rows.map { it.label },
        )
    }
}
