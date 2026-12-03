package pe.pickadeli.tracking.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.MainActivity
import pe.pickadeli.tracking.data.NewLot
import pe.pickadeli.tracking.data.local.AppDatabase
import pe.pickadeli.tracking.data.local.RoomLotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.ui.confirmation.LotClosedViewModel
import pe.pickadeli.tracking.ui.confirmation.ShipmentConfirmedRoute
import pe.pickadeli.tracking.ui.confirmation.ShipmentConfirmedViewModel
import pe.pickadeli.tracking.ui.logistics.LogisticsRoute
import pe.pickadeli.tracking.ui.logistics.LogisticsViewModel
import pe.pickadeli.tracking.ui.scanner.ScanReturn
import pe.pickadeli.tracking.ui.theme.CapturaTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)

/** Flujo 2 de la sección 12: Logística confirma la carga de un lote pendiente. */
@RunWith(AndroidJUnit4::class)
class LogisticsFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-12-02T09:10:05Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 2)
    private lateinit var db: AppDatabase
    private lateinit var lots: RoomLotRepository

    @Before
    fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        lots = RoomLotRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun close(code: String, produced: Int, time: String, reason: String = ""): Lot = runBlocking {
        lots.closeLot(
            NewLot(code, Catalog.Default.find(code)!!.plannedPerLot, produced, null, today, LocalTime.parse(time), reason, "")
        )
    }

    private fun show(vm: LogisticsViewModel, scanReturn: ScanReturn = ScanReturn(), onSaved: (Long) -> Unit = {}) =
        compose.setContent {
            CapturaTheme { LogisticsRoute(onHome = {}, onSaved = onSaved, scanReturn = scanReturn, viewModel = vm) }
        }

    @Test
    fun pendingLot_load298_requiresReason_thenShips() {
        val lot = close("PRD-1001", 300, "07:45:20", reason = "Rendimiento")
        val vm = LogisticsViewModel(lots, clock, Catalog.Default)
        var savedId: Long? = null
        show(vm, onSaved = { savedId = it })

        // El lote aparece en «Lotes pendientes de carga» y se elige con «Cargar».
        compose.onNodeWithText("02/12/2026 · 07:45 · Lote L-0212-001 · Real 300 paquetes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Cargar lote L-0212-001").performScrollTo().click()

        compose.onNodeWithText("Lote L-0212-001").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Esperado 280 → Real 300 (+20) · Motivo: Rendimiento").assertExists()
        compose.waitForIdle()
        compose.onNodeWithTag("quantityField").assertIsFocused()

        compose.onNodeWithTag("quantityField").performTextInput("298")
        compose.onNodeWithText(
            "−2 paquetes frente a lo registrado por Producción (300). Se guardará como «con diferencias».",
        ).assertExists() // Sin assertIsDisplayed: el teclado aún puede estar moviendo la vista.

        compose.onNodeWithText("Confirmar carga").performScrollTo().click()
        compose.onAllNodesWithText("Indique el motivo de la diferencia.").onFirst().assertExists()
        assertNull(savedId)

        compose.onNodeWithText("Error de conteo").performScrollTo().click()
        compose.onNodeWithText("Confirmar carga").performScrollTo().click()
        compose.waitUntil(5_000) { savedId != null }

        val shipped = runBlocking { lots.getLot(lot.id) }!!
        assertEquals(Shipment(298, today, LocalTime.of(9, 10, 5), "Error de conteo", ""), shipped.shipment)

        // Sale de pendientes y aparece en «Mis registros de hoy».
        compose.onNodeWithText("No hay lotes pendientes de carga.").performScrollTo().assertIsDisplayed()
        val line = "09:10:05 · Lote L-0212-001 · Cargado 298 de 300 paquetes"
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(line))
        compose.onNodeWithText(line).assertIsDisplayed()
    }

    @Test
    fun scannedCode_takesOldestPending_andWarnsAboutOthers() {
        close("PRD-1001", 280, "07:00:00")
        close("PRD-1001", 280, "08:00:00")
        val vm = LogisticsViewModel(lots, clock, Catalog.Default)
        var handled = false
        show(vm, scanReturn = ScanReturn(code = "PRD-1001", onHandled = { handled = true }))

        compose.waitUntil(5_000) { vm.fields.lot != null }
        assertEquals(true, handled)
        compose.onNodeWithText("Lote L-0212-001").assertIsDisplayed()
        compose.onNodeWithText("Hay 1 lote(s) más de este producto pendientes; se muestra el más antiguo.").assertExists()
        compose.onNodeWithText("Real igual a lo esperado (280)").assertExists()
        compose.onNodeWithText("Cambiar lote").performScrollTo().click()
        compose.onNodeWithText("Escanear QR con la cámara").assertIsDisplayed()
    }

    @Test
    fun lookupErrors() {
        val shipped = close("PRD-1002", 120, "07:00:00")
        runBlocking { lots.confirmShipment(shipped.id, Shipment(120, today, LocalTime.of(8, 0))) }
        val vm = LogisticsViewModel(lots, clock, Catalog.Default)
        show(vm)

        compose.onNodeWithTag("codeField").performTextInput("PRD-1003")
        compose.onNodeWithText("Buscar").click()
        compose.onNodeWithText("Este producto aún no tiene cierre registrado en Producción.").assertIsDisplayed()

        compose.onNodeWithTag("codeField").performTextReplacement("PRD-1002")
        compose.onNodeWithText("Buscar").click()
        compose.onNodeWithText("Todos los lotes de este producto ya tienen la carga confirmada.").assertIsDisplayed()
    }

    @Test
    fun confirmation_saysShippedWithDifference() {
        val lot = close("PRD-1001", 300, "07:45:20", reason = "Rendimiento")
        runBlocking { lots.confirmShipment(lot.id, Shipment(298, today, LocalTime.of(9, 10, 5), "Error de conteo", "")) }
        val vm = ShipmentConfirmedViewModel(SavedStateHandle(mapOf(LotClosedViewModel.LOT_ID to lot.id)), lots, Catalog.Default)
        compose.setContent {
            CapturaTheme { ShipmentConfirmedRoute(onConfirmAnother = {}, onShowRecords = {}, onHome = {}, viewModel = vm) }
        }
        compose.onNodeWithText("Carga confirmada con diferencia").assertIsDisplayed()
        compose.onNodeWithText("La cantidad cargada sale del stock.").assertIsDisplayed()
        compose.onNodeWithText("298 paquetes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("−2 paquetes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Confirmar otra carga").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ver mis registros de hoy").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Volver al inicio").performScrollTo().assertIsDisplayed()
    }
}

/** Integración: Inicio → Logística → escáner, con la app real (sin escribir datos). */
@RunWith(AndroidJUnit4::class)
class ScanIntoLogisticsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun unknownCode_showsNotFound() {
        compose.onNodeWithText("Logística").click()
        compose.onNodeWithText("Escanear QR con la cámara").click()
        compose.onNodeWithText("Simular lectura").click()
        compose.onNodeWithText("PRD-9999 · código no registrado").click()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Código no encontrado. Revise el producto.")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Logística · Confirmar carga").assertIsDisplayed()
    }

    @Test
    fun typeCode_focusesCodeField() {
        compose.onNodeWithText("Logística").click()
        compose.onNodeWithText("Escanear QR con la cámara").click()
        compose.onNodeWithText("Escribir el código").click()
        compose.waitForIdle()
        compose.onNodeWithTag("codeField").assertIsFocused()
    }
}
