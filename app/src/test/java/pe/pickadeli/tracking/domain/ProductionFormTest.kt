package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionFormTest {

    private val pollo = product("PRD-1001")

    private fun fields(
        qty: String = "280",
        reason: String = "",
        input: String = "",
        notes: String = "",
        product: Product? = pollo,
        code: String = product?.code ?: "",
    ) = ProductionFields(code, product, qty, reason, input, notes)

    private fun errorOf(f: ProductionFields): FieldError =
        (ProductionForm.validate(f, catalog) as ProductionValidation.Invalid).error

    private fun draftOf(f: ProductionFields): LotDraft =
        (ProductionForm.validate(f, catalog) as ProductionValidation.Valid).draft

    // --- Búsqueda del producto ---

    @Test
    fun lookup_emptyNotFoundAndNormalized() {
        assertEquals(ProductLookup.NotFound("Escanee el producto."), ProductSearch.lookup("  ", catalog))
        assertEquals(
            ProductLookup.NotFound("Código no encontrado. Revise el producto."),
            ProductSearch.lookup("PRD-9999", catalog),
        )
        assertEquals(ProductLookup.Found(pollo), ProductSearch.lookup("  prd-1001 ", catalog))
    }

    // --- Aviso en vivo ---

    @Test
    fun feedback_allCases() {
        assertNull(ProductionForm.quantityFeedback(fields(qty = "")))
        assertEquals(Feedback("Coincide con lo esperado", Tone.OK), ProductionForm.quantityFeedback(fields(qty = "280")))
        assertEquals(
            Feedback("Excede lo programado en 20 paquetes. Se guardará como «con diferencias».", Tone.WARNING),
            ProductionForm.quantityFeedback(fields(qty = "300")),
        )
        assertEquals(
            Feedback("Faltan 5 paquetes frente a lo programado (280). Se guardará como «con diferencias».", Tone.WARNING),
            ProductionForm.quantityFeedback(fields(qty = "275")),
        )
        assertEquals(
            Feedback("Ingrese un número entero (0 o más).", Tone.ERROR),
            ProductionForm.quantityFeedback(fields(qty = "2,5")),
        )
        // Sin producto no hay plan con qué comparar.
        assertNull(ProductionForm.quantityFeedback(fields(qty = "300", product = null)))
    }

    @Test
    fun progressPercent_isRealOverPlan() {
        assertEquals(107, ProductionForm.progressPercent(fields(qty = "300")))
        assertEquals(0, ProductionForm.progressPercent(fields(qty = "0")))
        assertNull(ProductionForm.progressPercent(fields(qty = "x")))
        assertNull(ProductionForm.progressPercent(fields(product = null)))
    }

    @Test
    fun quantityHelp_defaultIsSpecText() {
        assertEquals(
            "Escriba cuántos paquetes terminados entrega cocina. Ejemplo: si se entregaron 30 kg de pollo crudo " +
                "y cocina devolvió 280 paquetes, escriba 280. Puede ser más o menos que lo esperado.",
            ProductionForm.quantityHelp(null),
        )
        assertTrue(ProductionForm.quantityHelp(product("PRD-1002")).contains("60 kg de choclo"))
    }

    @Test
    fun yieldText_liveOrPlanHint() {
        assertEquals("Plan: 30 kg → 280 paquetes.", ProductionForm.yieldText(fields(input = "")))
        assertEquals("Plan: 30 kg → 280 paquetes.", ProductionForm.yieldText(fields(input = "abc")))
        assertEquals("10 paquetes por kg (plan: 9,33)", ProductionForm.yieldText(fields(qty = "300", input = "30")))
        assertEquals("9,84 paquetes por kg (plan: 9,33)", ProductionForm.yieldText(fields(qty = "300", input = "30,5")))
        assertEquals("Insumo utilizado (kg de pollo crudo)", ProductionForm.inputUsedLabel(pollo))
    }

    @Test
    fun closedTodayMessage_singularAndPlural() {
        assertNull(ProductionForm.closedTodayMessage(0))
        assertEquals("Hoy ya se cerró 1 lote de este producto. Este será un lote nuevo.", ProductionForm.closedTodayMessage(1))
        assertEquals("Hoy ya se cerraron 3 lotes de este producto. Este será un lote nuevo.", ProductionForm.closedTodayMessage(3))
        val lots = listOf(lot(1), lot(2, date = YESTERDAY), lot(3, code = "PRD-1002"), lot(4))
        assertEquals(2, ProductionForm.closedToday("PRD-1001", TODAY, lots))
    }

    // --- Validación al guardar, en el orden de la sección 6.2 ---

    @Test
    fun validate_withoutProduct_looksUpTypedCode() {
        assertEquals(FieldError(FormField.PRODUCT, "Escanee el producto."), errorOf(fields(product = null, code = "")))
        assertEquals(
            FieldError(FormField.PRODUCT, "Código no encontrado. Revise el producto."),
            errorOf(fields(product = null, code = "XYZ")),
        )
        // Código escrito sin pulsar «Buscar»: se busca y se sigue validando.
        val result = ProductionForm.validate(fields(qty = "", product = null, code = "prd-1001"), catalog)
        result as ProductionValidation.Invalid
        assertEquals(pollo, result.product)
        assertEquals(FormField.QUANTITY, result.error.field)

        assertEquals(pollo, draftOf(fields(product = null, code = " prd-1001 ")).product)
    }

    @Test
    fun validate_quantityMessages() {
        assertEquals(FieldError(FormField.QUANTITY, "Ingrese la cantidad real entregada."), errorOf(fields(qty = " ")))
        val invalid = FieldError(FormField.QUANTITY, "La cantidad real entregada debe ser un número entero (0 o más).")
        assertEquals(invalid, errorOf(fields(qty = "-3")))
        assertEquals(invalid, errorOf(fields(qty = "2.5")))
        // Sin máximo: más de lo programado no bloquea.
        assertEquals(99_999, draftOf(fields(qty = "99999", reason = "Sobreproducción")).producedQty)
        assertEquals(0, draftOf(fields(qty = "0", reason = "Merma")).producedQty)
    }

    @Test
    fun validate_inputUsed() {
        val error = FieldError(
            FormField.INPUT_USED,
            "El insumo utilizado debe ser un número mayor que 0, o déjelo en blanco.",
        )
        assertEquals(error, errorOf(fields(input = "0")))
        assertEquals(error, errorOf(fields(input = "abc")))
        assertNull(draftOf(fields(input = "  ")).inputUsed)
        assertEquals(30.5, draftOf(fields(input = "30,5")).inputUsed!!, 0.0)
    }

    @Test
    fun validate_quantityCheckedBeforeInputUsed() {
        assertEquals(FormField.QUANTITY, errorOf(fields(qty = "", input = "0")).field)
        assertEquals(FormField.INPUT_USED, errorOf(fields(qty = "300", input = "0")).field)
    }

    @Test
    fun validate_reasonRequiredOnlyWithDifference() {
        assertEquals(
            FieldError(FormField.REASON, "Indique el motivo de la diferencia con lo programado."),
            errorOf(fields(qty = "300")),
        )
        assertEquals("Rendimiento", draftOf(fields(qty = "300", reason = "Rendimiento")).reason)
        // Sin diferencia el motivo no se guarda aunque se haya elegido antes.
        assertEquals("", draftOf(fields(qty = "280", reason = "Merma")).reason)
    }

    @Test
    fun validate_otherNeedsNotes() {
        assertEquals(
            FieldError(FormField.NOTES, "Eligió «Otro»: describa el motivo en Observaciones."),
            errorOf(fields(qty = "270", reason = "Otro", notes = "   ")),
        )
        val draft = draftOf(fields(qty = "270", reason = "Otro", notes = "  Se cayó una bandeja  "))
        assertEquals("Se cayó una bandeja", draft.notes)
        // «Otro» sin diferencia no exige observaciones (no se guarda motivo).
        assertEquals("", draftOf(fields(qty = "280", reason = "Otro")).reason)
    }

    @Test
    fun validate_notesTruncatedTo300() {
        assertEquals(300, draftOf(fields(notes = "a".repeat(400))).notes.length)
    }

    // --- Pasos con ✓ ---

    @Test
    fun steps() {
        assertEquals(ProductionSteps(false, false, false), ProductionForm.steps(ProductionFields()))
        assertEquals(ProductionSteps(true, false, false), ProductionForm.steps(fields(qty = "")))
        assertEquals(ProductionSteps(true, true, false), ProductionForm.steps(fields(qty = "280")))
        assertEquals(ProductionSteps(true, false, false), ProductionForm.steps(fields(qty = "300")))
        assertEquals(ProductionSteps(true, true, false), ProductionForm.steps(fields(qty = "300", reason = "Merma")))
        assertEquals(ProductionSteps(true, true, true), ProductionForm.steps(fields(input = "30")))
        assertFalse(ProductionForm.steps(fields(input = "0")).details)
        assertFalse(ProductionForm.steps(fields(qty = "300", reason = "Otro", input = "30")).details)
        assertTrue(ProductionForm.steps(fields(qty = "300", reason = "Otro", notes = "x")).details)
    }

    // --- Mis registros de hoy ---

    @Test
    fun todayRecords_mostRecentFirst_andRecordLine() {
        val lots = listOf(
            lot(1, time = "07:00:00"),
            lot(2, time = "09:00:00", produced = 300),
            lot(3, date = YESTERDAY, time = "10:00:00"),
            lot(4, time = "09:00:00", code = "PRD-1002"),
        )
        val records = ProductionForm.todayRecords(lots, TODAY)
        assertEquals(listOf(4L, 2L, 1L), records.map { it.id })
        assertEquals(
            "09:00:00 · Lote L-TEST-002 · Real 300 de 280 paquetes",
            ProductionForm.recordLine(lots[1], pollo),
        )
    }
}
