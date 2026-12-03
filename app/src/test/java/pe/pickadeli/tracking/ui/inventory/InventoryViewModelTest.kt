package pe.pickadeli.tracking.ui.inventory

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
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
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.StockCount
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {

    private val today = LocalDate.of(2026, 12, 2)
    private val clock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)
    private val store = InMemoryStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun viewModel(): InventoryViewModel {
        val data = SampleData.build(today)
        store.replaceAll(data.lots, data.counts)
        return InventoryViewModel(store, store, clock, Catalog.Default)
    }

    @Test
    fun state_todaySummary_andDayNavigation() = runTest {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        val s = vm.state.filterNotNull().first()
        assertEquals(today, s.date)
        assertEquals(135, s.todayStock["PRD-1002"])
        assertEquals(listOf(260, 5, 78, 130, 92), s.summary.map { it.toProduce })

        vm.previousDay()
        val yesterday = vm.state.filterNotNull().first { it.date == today.minusDays(1) }
        // El conteo de ayer dejó Choclo en 23 (sección 10).
        assertEquals(23, yesterday.summary.single { it.product.code == "PRD-1002" }.finalStock)
        // «Según sistema» siempre es el stock de hoy.
        assertEquals(135, yesterday.todayStock["PRD-1002"])
        vm.goToday()
        assertEquals(today, vm.date.value)
    }

    @Test
    fun search_highlightsRow_orShowsError() = runTest {
        val vm = viewModel()
        vm.search(" prd-1002 ")
        assertEquals("PRD-1002", vm.highlighted)
        assertEquals(InventoryEvent.FocusCount("PRD-1002"), vm.events.first())
        vm.search("PRD-9")
        assertEquals("Código no encontrado. Revise el producto.", vm.lookupError)
        vm.onCodeChange("x")
        assertNull(vm.lookupError)
    }

    @Test
    fun save_errors() = runTest {
        val vm = viewModel()
        vm.save()
        assertEquals(CountError(null, "Ingrese al menos una cantidad contada."), vm.saveError)
        assertEquals(InventoryEvent.ShowError(null), vm.events.first())
        vm.onCountChange("PRD-1003", "1.5")
        assertNull(vm.saveError)
        vm.save()
        assertEquals(CountError("PRD-1003", "La cantidad contada debe ser un número entero (0 o más)."), vm.saveError)
        vm.onCountChange("PRD-1003", "12")
        assertNull(vm.saveError)
    }

    @Test
    fun save_choclo130_storesSystemQtyAndCorrectsKardex() = runTest {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        val before = store.counts.first().size
        vm.onCountChange("PRD-1002", "130")
        vm.onNotesChange("  revisado  ")
        vm.save()

        val saved = vm.events.first() as InventoryEvent.Saved
        val count = store.counts.first().single { it.id == saved.countIds.single() }
        assertEquals(StockCount(count.id, "PRD-1002", today, LocalTime.of(10, 0), 130, 135, "revisado"), count)
        assertEquals(before + 1, store.counts.first().size)
        assertEquals(emptyMap<String, String>(), vm.countTexts.toMap())
        assertEquals("", vm.notes)

        val choclo = vm.state.filterNotNull().first { it.todayStock["PRD-1002"] == 130 }
            .summary.single { it.product.code == "PRD-1002" }
        assertEquals(130, choclo.lastCount)
        assertEquals(-5, choclo.adjustment)
        assertEquals(10, choclo.toProduce)
    }
}
