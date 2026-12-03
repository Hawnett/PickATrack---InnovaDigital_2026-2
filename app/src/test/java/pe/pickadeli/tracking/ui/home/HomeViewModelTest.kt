package pe.pickadeli.tracking.ui.home

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import pe.pickadeli.tracking.domain.DailyIndicators
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-02T15:00:00Z"), ZoneOffset.UTC)
    private val store = InMemoryStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HomeViewModel(store, store, store, clock, Catalog.Default)

    @Test
    fun noData_hidesIndicators() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.indicators.collect {} }
        assertNull(vm.indicators.value)
    }

    @Test
    fun loadSample_showsTodayIndicators_thenResetHidesThem() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.indicators.collect {} }

        vm.loadSampleData()
        assertEquals(DailyIndicators(closedToday = 2, pending = 1, withDifferencesToday = 1, toProduce = 565), vm.indicators.value)
        assertEquals("Datos de ejemplo cargados.", vm.messages.first())

        vm.resetAll()
        assertNull(vm.indicators.value)
        assertEquals("Se borraron todos los registros.", vm.messages.first())
    }

    @Test
    fun loadSample_replacesExistingData() = runTest {
        val vm = viewModel()
        vm.loadSampleData()
        vm.loadSampleData()
        assertEquals(12, store.lots.first().size)
        assertEquals(2, store.counts.first().size)
    }
}
