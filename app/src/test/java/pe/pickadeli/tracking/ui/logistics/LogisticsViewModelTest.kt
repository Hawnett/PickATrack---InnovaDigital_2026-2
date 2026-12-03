package pe.pickadeli.tracking.ui.logistics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import pe.pickadeli.tracking.data.InMemoryStore
import pe.pickadeli.tracking.data.NewLot
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.FieldError
import pe.pickadeli.tracking.domain.FormField
import pe.pickadeli.tracking.domain.LogisticsFields
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.Shipment
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class LogisticsViewModelTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-02T09:10:05Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 2)
    private val store = InMemoryStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LogisticsViewModel(store, clock, Catalog.Default)

    private suspend fun close(code: String = "PRD-1001", produced: Int = 280, time: String = "08:00:00", date: LocalDate = today): Lot =
        store.closeLot(NewLot(code, Catalog.Default.find(code)!!.plannedPerLot, produced, null, date, LocalTime.parse(time), "", ""))

    @Test
    fun search_takesOldestPending_andFocusesQuantity() = runTest {
        close(time = "10:00:00")
        val oldest = close(time = "07:00:00")
        val vm = viewModel()
        vm.onCodeChange(" prd-1001 ")
        vm.search()
        assertEquals(oldest.id, vm.fields.lot?.id)
        assertEquals("PRD-1001", vm.fields.codeText)
        assertEquals("Hay 1 lote(s) más de este producto pendientes; se muestra el más antiguo.", vm.fields.othersMessage)
        assertEquals(LogisticsEvent.FocusQuantity, vm.events.first())
    }

    @Test
    fun search_errors() = runTest {
        val shipped = close()
        store.confirmShipment(shipped.id, Shipment(280, today, LocalTime.NOON))
        val vm = viewModel()
        vm.search()
        assertEquals("Escanee el producto.", vm.lookupError)
        vm.search("PRD-1002")
        assertEquals("Este producto aún no tiene cierre registrado en Producción.", vm.lookupError)
        vm.search("PRD-1001")
        assertEquals("Todos los lotes de este producto ya tienen la carga confirmada.", vm.lookupError)
        vm.onCodeChange("PRD-1")
        assertNull(vm.lookupError)
        assertNull(vm.fields.lot)
    }

    @Test
    fun pickLot_fromList_hasNoOthersMessage_andResetsQuantity() = runTest {
        val first = close(time = "07:00:00")
        val second = close(time = "10:00:00")
        val vm = viewModel()
        vm.search("PRD-1001")
        vm.onQuantityChange("270")
        vm.onReasonSelect("Merma")
        vm.onNotesChange("nota")
        vm.pickLot(second)
        assertEquals(second.id, vm.fields.lot?.id)
        assertNull(vm.fields.othersMessage)
        assertEquals("", vm.fields.quantityText)
        assertEquals("", vm.fields.reason)
        assertEquals("nota", vm.fields.notes)
        // Elegir el mismo lote no borra lo escrito.
        vm.onQuantityChange("280")
        vm.pickLot(second)
        assertEquals("280", vm.fields.quantityText)
        assertEquals(first.id, store.lots.first().first().id)
    }

    @Test
    fun confirm_withDifference_requiresReason_thenShips() = runTest {
        val lot = close(produced = 300)
        val vm = viewModel()
        vm.search("PRD-1001")
        vm.events.first() // FocusQuantity
        vm.onQuantityChange("295")

        vm.save()
        assertEquals(FieldError(FormField.REASON, "Indique el motivo de la diferencia."), vm.saveError)
        assertEquals(LogisticsEvent.ShowError(FormField.REASON), vm.events.first())

        vm.onReasonSelect("Producto dañado")
        assertNull(vm.saveError)
        vm.onNotesChange("  Caja aplastada  ")
        vm.save()
        assertEquals(LogisticsEvent.Saved(lot.id), vm.events.first())
        assertEquals(
            Shipment(295, today, LocalTime.of(9, 10, 5), "Producto dañado", "Caja aplastada"),
            store.getLot(lot.id)?.shipment,
        )
        assertEquals(LogisticsFields(), vm.fields)
    }

    @Test
    fun confirm_typedCodeWithoutSearch_findsLotFirst() = runTest {
        close()
        val vm = viewModel()
        vm.onCodeChange("prd-1001")
        vm.save()
        assertEquals(FieldError(FormField.QUANTITY, "Ingrese la cantidad verificada."), vm.saveError)
        assertEquals("PRD-1001", vm.fields.product?.code)
    }

    @Test
    fun confirm_lotAlreadyShipped_returnsToStepOne() = runTest {
        val lot = close()
        val vm = viewModel()
        vm.search("PRD-1001")
        vm.onQuantityChange("280")
        store.confirmShipment(lot.id, Shipment(280, today, LocalTime.NOON))
        vm.save()
        assertNull(vm.fields.lot)
        assertEquals(FieldError(FormField.PRODUCT, "Este lote ya tiene la carga confirmada. Elija otro lote."), vm.saveError)
    }

    @Test
    fun changeLot_keepsNotesOnly() = runTest {
        close()
        val vm = viewModel()
        vm.search("PRD-1001")
        vm.onQuantityChange("280")
        vm.onNotesChange("ok")
        vm.changeLot()
        assertEquals(LogisticsFields(notes = "ok"), vm.fields)
    }
}
