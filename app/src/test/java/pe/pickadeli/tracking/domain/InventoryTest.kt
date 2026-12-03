package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryTest {

    private val sample = SampleData.build(TODAY)
    private val kardex = KardexCalculator(catalog)

    @Test
    fun indicators_sampleDataToday() {
        val ind = InventoryIndicators.of(kardex.summary(TODAY, sample.lots, sample.counts))
        // 260 + 5 + 78 + 130 + 92 (tabla de la sección 5.7).
        assertEquals(565, ind.toProduce)
        assertEquals("5 de 5", ind.belowRequiredText)
        assertEquals(392, ind.totalIn)
        assertEquals(280, ind.totalOut)
    }

    @Test
    fun titles() {
        assertEquals("Resumen diario del 02/12/2026 (hoy)", InventoryTexts.summaryTitle(TODAY, TODAY))
        assertEquals("Resumen diario del 01/12/2026", InventoryTexts.summaryTitle(YESTERDAY, TODAY))
        assertEquals("Conteo de inventario · hoy 02/12/2026", InventoryTexts.countTitle(TODAY))
        assertEquals("—", InventoryTexts.signedOrDash(null))
        assertEquals("−5", InventoryTexts.signedOrDash(-5))
    }

    @Test
    fun movementLabels() {
        fun m(type: MovementType, counted: Int? = null) = KardexMovement(type, t("08:00:00"), null, 0, counted, 0)
        assertEquals("Ingreso · cierre de Producción", InventoryTexts.movementLabel(m(MovementType.IN)))
        assertEquals("Salida · carga de Logística", InventoryTexts.movementLabel(m(MovementType.OUT)))
        assertEquals("Conteo físico: 130", InventoryTexts.movementLabel(m(MovementType.COUNT, 130)))
    }

    @Test
    fun countFeedback() {
        assertNull(StockCountForm.feedback("", 135, "paquetes"))
        assertEquals(Feedback("Coincide con el sistema", Tone.OK), StockCountForm.feedback("135", 135, "paquetes"))
        assertEquals(Feedback("Diferencia: −5 paquetes", Tone.WARNING), StockCountForm.feedback("130", 135, "paquetes"))
        assertEquals(Feedback("Diferencia: +3 paquetes", Tone.WARNING), StockCountForm.feedback("138", 135, "paquetes"))
        assertEquals(Feedback("Ingrese un número entero (0 o más).", Tone.ERROR), StockCountForm.feedback("1,5", 135, "paquetes"))
    }

    @Test
    fun countValidation() {
        val products = catalog.products
        assertEquals(
            CountValidation.Invalid(null, "Ingrese al menos una cantidad contada."),
            StockCountForm.validate(mapOf("PRD-1001" to "  "), products),
        )
        assertEquals(
            CountValidation.Invalid("PRD-1003", "La cantidad contada debe ser un número entero (0 o más)."),
            StockCountForm.validate(mapOf("PRD-1002" to "130", "PRD-1003" to "x"), products),
        )
        assertEquals(
            CountValidation.Valid(listOf(CountEntry(product("PRD-1002"), 130), CountEntry(product("PRD-1005"), 0))),
            StockCountForm.validate(mapOf("PRD-1005" to "0", "PRD-1002" to " 130 ", "PRD-1001" to ""), products),
        )
    }

    @Test
    fun countBuild_usesSystemQtyAndToday() {
        val entries = listOf(CountEntry(product("PRD-1002"), 130))
        val built = StockCountForm.build(entries, { 135 }, TODAY, t("10:00:00"), "  revisado  ")
        assertEquals(listOf(StockCount(0, "PRD-1002", TODAY, t("10:00:00"), 130, 135, "revisado")), built)
        assertEquals("130 contados · sistema 135 · −5", StockCountForm.countLine(built.single()))
    }

    @Test
    fun countSaved_confirmation() {
        val choclo = StockCount(1, "PRD-1002", TODAY, t("10:00:00"), 130, 135, "revisado")
        val pollo = StockCount(2, "PRD-1001", TODAY, t("10:00:00"), 40, 40, "revisado")
        val c = CountConfirmations.countSaved(listOf(choclo, pollo), catalog)
        assertEquals("Conteo guardado con diferencias", c.title)
        assertEquals("El conteo corrige el stock final de hoy en el kárdex.", c.subtitle)
        assertTrue(c.withDifferences)
        assertEquals(
            listOf(
                SummaryRow("Pollo a la plancha (paquete 250 g)", "40 contados · sistema 40 · 0"),
                SummaryRow("Choclo cocido (paquete 500 g)", "130 contados · sistema 135 · −5", Tone.WARNING),
                SummaryRow("Observaciones", "revisado"),
                SummaryRow("Fecha y hora", "02/12/2026 · 10:00:00"),
            ),
            c.rows,
        )
        val same = CountConfirmations.countSaved(listOf(pollo.copy(notes = "")), catalog)
        assertEquals("Conteo guardado", same.title)
        assertFalse(same.withDifferences)
        assertEquals(listOf("Pollo a la plancha (paquete 250 g)", "Fecha y hora"), same.rows.map { it.label })
    }

    @Test
    fun coverage() {
        val day = kardex.day(product("PRD-1002"), TODAY, sample.lots, sample.counts)
        assertEquals(135f / 140f, InventoryTexts.coverage(day), 0.0001f)
    }
}
