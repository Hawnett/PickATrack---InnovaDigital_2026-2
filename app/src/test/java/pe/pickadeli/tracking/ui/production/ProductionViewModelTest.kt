package pe.pickadeli.tracking.ui.production

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import pe.pickadeli.tracking.data.InMemoryStore
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.FieldError
import pe.pickadeli.tracking.domain.FormField
import pe.pickadeli.tracking.domain.ProductionFields
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ProductionViewModelTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-02T08:00:05Z"), ZoneOffset.UTC)
    private val store = InMemoryStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ProductionViewModel(store, clock, Catalog.Default)

    @Test
    fun search_found_selectsProductAndFocusesQuantity() = runTest {
        val vm = viewModel()
        vm.onCodeChange(" prd-1001 ")
        vm.search()
        assertEquals("PRD-1001", vm.fields.product?.code)
        assertEquals("PRD-1001", vm.fields.codeText)
        assertNull(vm.lookupError)
        assertEquals(ProductionEvent.FocusQuantity, vm.events.first())
    }

    @Test
    fun search_errors() {
        val vm = viewModel()
        vm.search()
        assertEquals("Escanee el producto.", vm.lookupError)
        vm.onCodeChange("PRD-9")
        assertNull(vm.lookupError)
        vm.search()
        assertEquals("Código no encontrado. Revise el producto.", vm.lookupError)
        assertNull(vm.fields.product)
    }

    @Test
    fun flow_over_requiresReason_thenSaves() = runTest {
        val vm = viewModel()
        vm.search("PRD-1001")
        vm.events.first() // FocusQuantity
        vm.onQuantityChange("300")

        vm.save()
        assertEquals(
            FieldError(FormField.REASON, "Indique el motivo de la diferencia con lo programado."),
            vm.saveError,
        )
        assertEquals(ProductionEvent.ShowError(FormField.REASON), vm.events.first())
        assertEquals(0, store.lots.first().size)

        vm.onReasonSelect("Rendimiento")
        assertNull(vm.saveError)
        vm.onInputUsedChange("30,5")
        vm.save()

        val saved = vm.events.first() as ProductionEvent.Saved
        val lot = store.lots.first().single()
        assertEquals(lot.id, saved.lotId)
        assertEquals("L-0212-001", lot.lotNumber)
        assertEquals(280, lot.plannedQty)
        assertEquals(300, lot.producedQty)
        assertEquals(30.5, lot.inputUsed!!, 0.0)
        assertEquals("Rendimiento", lot.reason)
        assertEquals(LocalDate.of(2026, 12, 2), lot.date)
        assertEquals(LocalTime.of(8, 0, 5), lot.time)
        assertEquals(ProductionFields(), vm.fields)
        assertFalse(vm.isSaving)
    }

    @Test
    fun save_withTypedCodeNotSearched_resolvesProductAndShowsNextError() = runTest {
        val vm = viewModel()
        vm.onCodeChange("prd-1002")
        vm.save()
        assertEquals("PRD-1002", vm.fields.product?.code)
        assertEquals(FieldError(FormField.QUANTITY, "Ingrese la cantidad real entregada."), vm.saveError)
    }

    @Test
    fun changeProduct_keepsNotesOnly() {
        val vm = viewModel()
        vm.search("PRD-1001")
        vm.onQuantityChange("300")
        vm.onReasonSelect("Merma")
        vm.onNotesChange("nota")
        vm.changeProduct()
        assertEquals(ProductionFields(notes = "nota"), vm.fields)
    }

    @Test
    fun notes_limitedTo300() {
        val vm = viewModel()
        vm.onNotesChange("x".repeat(350))
        assertEquals(300, vm.fields.notes.length)
    }
}
