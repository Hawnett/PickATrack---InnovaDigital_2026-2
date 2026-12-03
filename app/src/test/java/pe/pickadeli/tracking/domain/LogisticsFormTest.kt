package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogisticsFormTest {

    private val pollo = product("PRD-1001")

    private fun selected(lot: Lot, quantity: String = "", reason: String = "", notes: String = "") =
        LogisticsFields(lot = lot, product = product(lot.code), quantityText = quantity, reason = reason, notes = notes)

    @Test
    fun lookup_errorsInOrder() {
        val lots = listOf(lot(1, shipment = ship(280)))
        assertEquals(LotLookup.NotFound("Escanee el producto."), LogisticsForm.lookup("  ", catalog, lots))
        assertEquals(
            LotLookup.NotFound("Código no encontrado. Revise el producto."),
            LogisticsForm.lookup("PRD-9", catalog, lots),
        )
        assertEquals(
            LotLookup.NotFound("Este producto aún no tiene cierre registrado en Producción."),
            LogisticsForm.lookup("PRD-1002", catalog, lots),
        )
        assertEquals(
            LotLookup.NotFound("Todos los lotes de este producto ya tienen la carga confirmada."),
            LogisticsForm.lookup("prd-1001", catalog, lots),
        )
    }

    @Test
    fun lookup_takesOldestPending_andWarnsAboutOthers() {
        val lots = listOf(
            lot(1, time = "10:00:00"),
            lot(2, date = YESTERDAY, time = "16:00:00"),
            lot(3, time = "07:00:00", shipment = ship(280)),
            lot(4, time = "10:00:00"),
        )
        val found = LogisticsForm.lookup(" prd-1001 ", catalog, lots) as LotLookup.Found
        assertEquals(2L, found.lot.id)
        assertEquals(pollo, found.product)
        assertEquals("Hay 2 lote(s) más de este producto pendientes; se muestra el más antiguo.", found.othersMessage)

        val only = LogisticsForm.lookup("PRD-1001", catalog, listOf(lot(1))) as LotLookup.Found
        assertNull(only.othersMessage)
    }

    @Test
    fun productionSummary() {
        assertEquals(
            Feedback("Real igual a lo esperado (280)", Tone.OK),
            LogisticsForm.productionSummary(lot(1)),
        )
        assertEquals(
            Feedback("Esperado 280 → Real 300 (+20) · Motivo: Rendimiento", Tone.WARNING),
            LogisticsForm.productionSummary(lot(1, produced = 300, reason = "Rendimiento")),
        )
        assertEquals(
            Feedback("Esperado 280 → Real 270 (−10)", Tone.WARNING),
            LogisticsForm.productionSummary(lot(1, produced = 270)),
        )
    }

    @Test
    fun quantityFeedback() {
        val l = lot(1, produced = 300, reason = "Rendimiento")
        assertNull(LogisticsForm.quantityFeedback(selected(l)))
        assertEquals(Feedback("Ingrese un número entero (0 o más).", Tone.ERROR), LogisticsForm.quantityFeedback(selected(l, "3,5")))
        assertEquals(
            Feedback("Coincide con lo registrado por Producción (300)", Tone.OK),
            LogisticsForm.quantityFeedback(selected(l, "300")),
        )
        assertEquals(
            Feedback("−5 paquetes frente a lo registrado por Producción (300). Se guardará como «con diferencias».", Tone.WARNING),
            LogisticsForm.quantityFeedback(selected(l, "295")),
        )
        assertEquals(
            Feedback("+4 paquetes frente a lo registrado por Producción (300). Se guardará como «con diferencias».", Tone.WARNING),
            LogisticsForm.quantityFeedback(selected(l, "304")),
        )
        // Sin lote no hay referencia: solo se avisa si el texto no es válido.
        assertNull(LogisticsForm.quantityFeedback(LogisticsFields(quantityText = "10")))
    }

    @Test
    fun steps() {
        val l = lot(1)
        assertEquals(LogisticsSteps(false, false), LogisticsForm.steps(LogisticsFields()))
        assertEquals(LogisticsSteps(true, false), LogisticsForm.steps(selected(l)))
        assertEquals(LogisticsSteps(true, true), LogisticsForm.steps(selected(l, "280")))
        assertEquals(LogisticsSteps(true, false), LogisticsForm.steps(selected(l, "270")))
        assertEquals(LogisticsSteps(true, true), LogisticsForm.steps(selected(l, "270", "Merma")))
        assertEquals(LogisticsSteps(true, false), LogisticsForm.steps(selected(l, "270", "Otro")))
        assertEquals(LogisticsSteps(true, true), LogisticsForm.steps(selected(l, "270", "Otro", "Caja rota")))
    }

    @Test
    fun validate_messagesInOrder() {
        val lots = listOf(lot(1))
        fun error(fields: LogisticsFields) =
            (LogisticsForm.validate(fields, catalog, lots) as LogisticsValidation.Invalid).error

        assertEquals(FieldError(FormField.PRODUCT, "Escanee el producto."), error(LogisticsFields()))
        assertEquals(
            FieldError(FormField.PRODUCT, "Este producto aún no tiene cierre registrado en Producción."),
            error(LogisticsFields(codeText = "PRD-1003", quantityText = "80")),
        )
        assertEquals(FieldError(FormField.QUANTITY, "Ingrese la cantidad verificada."), error(selected(lots[0])))
        assertEquals(
            FieldError(FormField.QUANTITY, "La cantidad verificada debe ser un número entero (0 o más)."),
            error(selected(lots[0], "-1")),
        )
        assertEquals(FieldError(FormField.REASON, "Indique el motivo de la diferencia."), error(selected(lots[0], "279")))
        assertEquals(
            FieldError(FormField.NOTES, "Eligió «Otro»: describa el motivo en Observaciones."),
            error(selected(lots[0], "279", "Otro", "   ")),
        )
    }

    @Test
    fun validate_typedCodeWithoutScan_findsLotAndReportsIt() {
        val lots = listOf(lot(1), lot(2, time = "09:00:00"))
        val result = LogisticsForm.validate(LogisticsFields(codeText = "prd-1001"), catalog, lots)
        result as LogisticsValidation.Invalid
        assertEquals(FormField.QUANTITY, result.error.field)
        assertEquals(1L, result.found?.lot?.id)
        assertEquals("Hay 1 lote(s) más de este producto pendientes; se muestra el más antiguo.", result.found?.othersMessage)
    }

    @Test
    fun validate_valid_reasonOnlyWithDifference() {
        val l = lot(1)
        val same = LogisticsForm.validate(selected(l, " 280 ", "Merma", "  ok  "), catalog, listOf(l))
        assertEquals(LogisticsValidation.Valid(ShipmentDraft(l, 280, "", "ok")), same)

        val diff = LogisticsForm.validate(selected(l, "275", "Faltante en la entrega"), catalog, listOf(l))
        assertEquals(LogisticsValidation.Valid(ShipmentDraft(l, 275, "Faltante en la entrega", "")), diff)

        // Cantidad 0 es válida (con motivo, porque difiere).
        val zero = LogisticsForm.validate(selected(l, "0", "Producto dañado"), catalog, listOf(l))
        assertTrue(zero is LogisticsValidation.Valid)
    }

    @Test
    fun hasDifference() {
        val l = lot(1)
        assertFalse(LogisticsForm.hasDifference(selected(l, "280")))
        assertTrue(LogisticsForm.hasDifference(selected(l, "281")))
        assertFalse(LogisticsForm.hasDifference(selected(l, "x")))
        assertFalse(LogisticsForm.hasDifference(LogisticsFields(quantityText = "5")))
    }

    @Test
    fun todayRecords_onlyShippedToday_mostRecentFirst() {
        val lots = listOf(
            lot(1, date = YESTERDAY, shipment = ship(280, date = TODAY, time = "08:30:00")),
            lot(2, shipment = ship(280, time = "10:00:00")),
            lot(3, shipment = ship(280, date = YESTERDAY)),
            lot(4),
            lot(5, shipment = ship(280, time = "10:00:00")),
        )
        assertEquals(listOf(5L, 2L, 1L), LogisticsForm.todayRecords(lots, TODAY).map { it.id })
    }

    @Test
    fun lines() {
        val shipped = lot(1, produced = 300, shipment = ship(295, time = "09:10:05")).copy(lotNumber = "L-0212-001")
        assertEquals("09:10:05 · Lote L-0212-001 · Cargado 295 de 300 paquetes", LogisticsForm.recordLine(shipped, pollo))
        val pending = lot(2, time = "07:45:20").copy(lotNumber = "L-0212-002")
        assertEquals("02/12/2026 · 07:45 · Lote L-0212-002 · Real 280 paquetes", LogisticsForm.pendingLine(pending, pollo))
    }
}
