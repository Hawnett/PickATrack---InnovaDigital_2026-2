package pe.pickadeli.tracking.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.MainActivity
import pe.pickadeli.tracking.data.local.AppDatabase
import pe.pickadeli.tracking.data.local.RoomCountRepository
import pe.pickadeli.tracking.data.local.RoomDemoDataRepository
import pe.pickadeli.tracking.data.local.RoomLotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.StockCount
import pe.pickadeli.tracking.ui.confirmation.CountSavedRoute
import pe.pickadeli.tracking.ui.confirmation.CountSavedViewModel
import pe.pickadeli.tracking.ui.inventory.InventoryRoute
import pe.pickadeli.tracking.ui.inventory.InventoryViewModel
import pe.pickadeli.tracking.ui.inventory.KardexRoute
import pe.pickadeli.tracking.ui.inventory.KardexViewModel
import pe.pickadeli.tracking.ui.theme.CapturaTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)

/** Flujo 3 de la sección 12 con los datos de ejemplo: contar Choclo = 130. */
@RunWith(AndroidJUnit4::class)
class InventoryFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val clock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var db: AppDatabase
    private lateinit var lots: RoomLotRepository
    private lateinit var counts: RoomCountRepository

    @Before
    fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        lots = RoomLotRepository(db)
        counts = RoomCountRepository(db)
        val data = SampleData.build(today)
        runBlocking { RoomDemoDataRepository(db).replaceAll(data.lots, data.counts) }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun countChoclo130_savesWithSystemQty_andSummaryReflectsIt() {
        val vm = InventoryViewModel(lots, counts, clock, Catalog.Default)
        var savedIds: List<Long>? = null
        var opened: Pair<String, LocalDate>? = null
        compose.setContent {
            CapturaTheme {
                InventoryRoute(onHome = {}, onSaved = { savedIds = it }, onOpenKardex = { c, d -> opened = c to d }, viewModel = vm)
            }
        }

        compose.onNodeWithText("Resumen diario del 02/12/2026 (hoy)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Conteo de inventario · hoy 02/12/2026").performScrollTo().assertIsDisplayed()

        // Guardar sin cantidades da el error de la sección 5.8.
        compose.onNodeWithText("Guardar conteo").performScrollTo().click()
        compose.onAllNodesWithText("Ingrese al menos una cantidad contada.").onFirst().assertExists()
        assertNull(savedIds)

        compose.onNodeWithTag("count_PRD-1002").performScrollTo().performTextInput("130")
        compose.onNodeWithText("Diferencia: −5 paquetes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Guardar conteo").performScrollTo().click()
        compose.waitUntil(5_000) { savedIds != null }

        val saved = runBlocking { counts.counts.first() }.single { it.id == savedIds!!.single() }
        assertEquals(StockCount(saved.id, "PRD-1002", today, LocalTime.of(10, 0), 130, 135, ""), saved)

        // La tarjeta de Choclo muestra el conteo, el ajuste y a producir 10.
        compose.onNodeWithTag("summary_PRD-1002").performScrollTo()
        compose.onNodeWithText("Stock final 130 de 140 requeridos").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ver kárdex de Choclo cocido (paquete 500 g)").performScrollTo().click()
        assertEquals("PRD-1002" to today, opened)
    }

    @Test
    fun countConfirmation_showsLinePerProduct() {
        val saved = runBlocking {
            counts.saveCounts(listOf(StockCount(0, "PRD-1002", today, LocalTime.of(10, 0), 130, 135, "")))
        }
        val vm = CountSavedViewModel(
            SavedStateHandle(mapOf(CountSavedViewModel.COUNT_IDS to CountSavedViewModel.encode(saved.map { it.id }))),
            counts, Catalog.Default,
        )
        var kardex = false
        compose.setContent { CapturaTheme { CountSavedRoute(onShowKardex = { kardex = true }, onHome = {}, viewModel = vm) } }
        compose.onNodeWithText("Conteo guardado con diferencias").assertIsDisplayed()
        compose.onNodeWithText("El conteo corrige el stock final de hoy en el kárdex.").assertIsDisplayed()
        compose.onNodeWithText("130 contados · sistema 135 · −5").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver kárdex del día").performScrollTo().click()
        assertEquals(true, kardex)
        compose.onNodeWithText("Volver al inicio").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun kardex_showsMovementsWithRunningBalance() {
        runBlocking { counts.saveCounts(listOf(StockCount(0, "PRD-1002", today, LocalTime.of(10, 0), 130, 135, ""))) }
        val vm = KardexViewModel(
            SavedStateHandle(mapOf(KardexViewModel.CODE to "PRD-1002", KardexViewModel.DATE to today.toEpochDay())),
            lots, counts, clock, Catalog.Default,
        )
        compose.setContent { CapturaTheme { KardexRoute(onHome = {}, viewModel = vm) } }
        compose.onNodeWithText("PRD-1002 · Kárdex del 02/12/2026 (hoy)").assertIsDisplayed()
        // Indicador + primera fila de movimientos.
        compose.onAllNodesWithText("Stock inicial").assertCountEquals(2)
        compose.onNode(hasText("Stock inicial") and hasText("Saldo")).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Conteo físico: 130", substring = true)).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("−5").onFirst().assertExists()
    }
}

/** Integración: Inicio → Inventario → escáner → la fila del producto queda enfocada. */
@RunWith(AndroidJUnit4::class)
class ScanIntoInventoryTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun simulatedScan_focusesProductRow() {
        compose.onNodeWithText("Inventario · Kárdex y conteo").click()
        compose.onNodeWithText("Escanear QR con la cámara").performScrollTo().click()
        compose.onNodeWithText("Simular lectura").click()
        compose.onNodeWithText("PRD-1003 · Camote cocido (paquete 500 g)").click()
        compose.waitUntil(5_000) {
            runCatching { compose.onNodeWithTag("count_PRD-1003").assertIsFocused() }.isSuccess
        }
    }
}
