package pe.pickadeli.tracking.ui.admin

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.pickadeli.tracking.data.InMemoryStore
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.LotFilter
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.StatusFilter
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModelTest {

    private val today = LocalDate.of(2026, 12, 2)
    private val clock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)
    private val store = InMemoryStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun viewModel(): AdminViewModel {
        val data = SampleData.build(today)
        store.replaceAll(data.lots, data.counts)
        return AdminViewModel(store, clock, Catalog.Default)
    }

    @Test
    fun filters_combine_andClear() = runTest {
        val vm = viewModel()
        val all = store.lots.first()
        assertEquals(12, vm.results(all).size)

        vm.onToday()
        assertEquals(2, vm.results(all).size)
        vm.onStatus(StatusFilter.PENDING)
        assertEquals(listOf("PRD-1002"), vm.results(all).map { it.code })
        vm.onScanned(" prd-1001 ")
        assertEquals("PRD-1001", vm.filter.query)
        assertTrue(vm.results(all).isEmpty())

        vm.clearFilters()
        assertEquals(LotFilter(), vm.filter)
        vm.onProduct("PRD-1003")
        assertEquals(2, vm.results(all).size)
    }

    @Test
    fun export_filtered_orMessageWhenEmpty() = runTest {
        val vm = viewModel()
        vm.onQuery("PRD-1003")
        vm.exportCsv()
        val share = vm.events.first() as AdminEvent.Share
        assertEquals("registros_lotes_2026-12-02.csv", share.file.fileName)
        assertEquals(2, share.file.rows)

        vm.onQuery("no existe")
        vm.exportCsv()
        assertEquals(AdminEvent.Message("No hay registros para exportar con estos filtros."), vm.events.first())
    }
}
