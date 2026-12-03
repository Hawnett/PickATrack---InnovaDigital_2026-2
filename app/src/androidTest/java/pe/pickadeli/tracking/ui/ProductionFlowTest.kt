package pe.pickadeli.tracking.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasScrollAction
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.data.local.AppDatabase
import pe.pickadeli.tracking.data.local.RoomLotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.ui.confirmation.LotClosedRoute
import pe.pickadeli.tracking.ui.confirmation.LotClosedViewModel
import pe.pickadeli.tracking.ui.production.ProductionRoute
import pe.pickadeli.tracking.ui.production.ProductionViewModel
import pe.pickadeli.tracking.ui.theme.CapturaTheme
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Pulsa con la acción semántica y no con un toque en coordenadas: al abrirse el teclado
 * el contenido se desplaza y un toque podría caer fuera del botón.
 */
private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)

/** Flujo 1 de la sección 12 (con el código escrito; el escáner llega en la Fase 4). */
@RunWith(AndroidJUnit4::class)
class ProductionFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-12-02T08:00:05Z"), ZoneOffset.UTC)
    private lateinit var db: AppDatabase
    private lateinit var lots: RoomLotRepository

    @Before
    fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        lots = RoomLotRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun closeLotOverPlan_requiresReason_thenShowsInTodayRecords() {
        val vm = ProductionViewModel(lots, clock, Catalog.Default)
        var savedId: Long? = null
        compose.setContent {
            CapturaTheme { ProductionRoute(onHome = {}, onSaved = { savedId = it }, viewModel = vm) }
        }

        compose.onNodeWithTag("codeField").performTextInput("prd-1001")
        compose.onNodeWithText("Buscar").click()
        compose.onNodeWithText("Pollo a la plancha (paquete 250 g)").assertIsDisplayed()
        compose.onNodeWithText("L-0212-001").assertExists()

        compose.onNodeWithTag("quantityField").performTextInput("300")
        compose.onNodeWithText("Excede lo programado en 20 paquetes. Se guardará como «con diferencias».")
            .performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Guardar cierre").performScrollTo().click()
        compose.onAllNodesWithText("Indique el motivo de la diferencia con lo programado.").onFirst().assertExists()
        assertEquals(null, savedId)

        compose.onNodeWithText("Rendimiento").performScrollTo().click()
        compose.onNodeWithText("Guardar cierre").performScrollTo().click()
        compose.waitUntil(5_000) { savedId != null }

        val lot = runBlocking { lots.lots.first().single() }
        assertEquals(savedId, lot.id)
        assertEquals(300, lot.producedQty)
        assertEquals("Rendimiento", lot.reason)

        // El formulario quedó limpio y el cierre aparece en «Mis registros de hoy».
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("08:00:05 · Lote L-0212-001 · Real 300 de 280 paquetes"))
        compose.onNodeWithText("08:00:05 · Lote L-0212-001 · Real 300 de 280 paquetes").assertIsDisplayed()
        compose.onNodeWithText("Pendiente de carga").assertExists()
        compose.onNodeWithText("Con diferencias").assertExists()
    }

    @Test
    fun confirmation_saysSavedWithDifferences() {
        val lot = runBlocking {
            lots.closeLot(
                pe.pickadeli.tracking.data.NewLot(
                    code = "PRD-1001", plannedQty = 280, producedQty = 300, inputUsed = null,
                    date = java.time.LocalDate.of(2026, 12, 2), time = java.time.LocalTime.of(8, 0, 5),
                    reason = "Rendimiento", notes = "",
                )
            )
        }
        val vm = LotClosedViewModel(SavedStateHandle(mapOf(LotClosedViewModel.LOT_ID to lot.id)), lots, Catalog.Default)
        compose.setContent {
            CapturaTheme { LotClosedRoute(onRegisterAnother = {}, onShowRecords = {}, onHome = {}, viewModel = vm) }
        }
        compose.onNodeWithText("Cierre guardado con diferencias").assertIsDisplayed()
        compose.onNodeWithText("Queda pendiente de carga por Logística.").assertIsDisplayed()
        compose.onNodeWithText("+20 paquetes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Registrar otro lote").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver mis registros de hoy").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Volver al inicio").performScrollTo().assertIsDisplayed()
    }
}
