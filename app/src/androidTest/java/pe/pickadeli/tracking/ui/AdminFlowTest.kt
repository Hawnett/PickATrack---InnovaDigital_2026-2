package pe.pickadeli.tracking.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.MainActivity
import pe.pickadeli.tracking.data.local.AppDatabase
import pe.pickadeli.tracking.data.local.RoomDemoDataRepository
import pe.pickadeli.tracking.data.local.RoomLotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.LotCsvExporter
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.ui.admin.AdminRoute
import pe.pickadeli.tracking.ui.admin.AdminViewModel
import pe.pickadeli.tracking.ui.admin.CsvSharing
import pe.pickadeli.tracking.ui.theme.CapturaTheme
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)

/** Flujo 4 de la sección 12 con los datos de ejemplo (sección 10). */
@RunWith(AndroidJUnit4::class)
class AdminFlowTest {

    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val clock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)
    private lateinit var db: AppDatabase
    private lateinit var vm: AdminViewModel
    private var kardexDate: LocalDate? = null

    @Before
    fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        val data = SampleData.build(today)
        runBlocking { RoomDemoDataRepository(db).replaceAll(data.lots, data.counts) }
        vm = AdminViewModel(RoomLotRepository(db), clock, Catalog.Default)
        compose.setContent {
            CapturaTheme { AdminRoute(onHome = {}, onOpenKardex = { kardexDate = it }, viewModel = vm) }
        }
    }

    @After
    fun tearDown() = db.close()

    /** La lista es perezosa: hay que llevarla hasta el resumen antes de leerlo. */
    private fun summary(): SemanticsNodeInteraction {
        compose.onNodeWithTag("adminList").performScrollToNode(hasTestTag("adminSummary"))
        return compose.onNodeWithTag("adminSummary")
    }

    private fun scrollTo(text: String) = compose.onNodeWithTag("adminList").performScrollToNode(hasText(text))

    @Test
    fun filters_matchSampleDataExpectations() {
        compose.waitUntil(5_000) { runCatching { summary().assertTextContains("12 de 12", substring = true) }.isSuccess }
        summary().assertTextContains("12 de 12 registros · 1 pendientes de carga · 5 con diferencias")

        compose.onNodeWithTag("queryField").performTextInput("prd-1003")
        summary().assertTextContains("2 de 12 registros · 0 pendientes de carga · 1 con diferencias")

        compose.onNodeWithTag("adminList").performScrollToNode(hasTestTag("queryField"))
        compose.onNodeWithTag("queryField").performTextReplacement("")
        scrollTo("Hoy")
        compose.onNodeWithText("Hoy").click()
        summary().assertTextContains("2 de 12 registros · 1 pendientes de carga · 1 con diferencias")

        scrollTo("Cargado sin diferencias")
        compose.onNodeWithText("Cargado sin diferencias").click()
        summary().assertTextContains("1 de 12 registros · 0 pendientes de carga · 0 con diferencias")

        // «Ver kárdex» usa la fecha del filtro.
        scrollTo("Ver kárdex")
        compose.onNodeWithText("Ver kárdex").click()
        assertEquals(today, kardexDate)

        scrollTo("Limpiar filtros")
        compose.onNodeWithText("Limpiar filtros").click()
        summary().assertTextContains("12 de 12", substring = true)
    }

    @Test
    fun detail_opensFromList() {
        compose.onNodeWithTag("adminList").performScrollToNode(hasContentDescription("Ver lote L-0212-002"))
        compose.onNodeWithContentDescription("Ver lote L-0212-002").click()
        compose.onNodeWithText("Producción").assertIsDisplayed()
        compose.onNode(hasText("Llegaron 58 kg de choclo")).assertExists()
    }

    @Test
    fun export_withNoResults_showsMessage() {
        compose.onNodeWithTag("queryField").performTextInput("no existe")
        summary().assertTextContains("0 de 12", substring = true)
        scrollTo("Exportar a Excel (CSV)")
        compose.onNodeWithText("Exportar a Excel (CSV)").click()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("No hay registros para exportar con estos filtros.")).fetchSemanticsNodes().isNotEmpty()
        }
    }
}

/** El CSV se escribe con BOM y se puede leer por el FileProvider. */
@RunWith(AndroidJUnit4::class)
class CsvSharingTest {

    @Test
    fun write_keepsBomAndContent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val today = LocalDate.of(2026, 12, 2)
        val content = LotCsvExporter.export(SampleData.build(today).lots, Catalog.Default)
        val uri = CsvSharing.write(context, LotCsvExporter.fileName(today), content)
        assertEquals("${context.packageName}.fileprovider", uri.authority)
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), bytes.copyOfRange(0, 3))
        val text = String(bytes, Charsets.UTF_8)
        assertEquals(content, text)
        assertEquals(13, text.split("\r\n").count { it.isNotEmpty() })
        // Las tildes llegan intactas.
        assertEquals(true, text.contains("Papa cóctel"))

        // El menú de compartir recibe el Uri con permiso de lectura (si no, falla la vista previa).
        val chooser = CsvSharing.shareIntent(uri, "x.csv")
        assertEquals(uri, chooser.clipData?.getItemAt(0)?.uri)
        assertEquals(true, chooser.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }
}

/** Integración: los filtros se conservan al ir al kárdex y volver. */
@RunWith(AndroidJUnit4::class)
class AdminNavigationTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun filtersSurviveKardexAndBack() {
        compose.onNodeWithText("Administrador").click()
        compose.onNodeWithTag("queryField").performTextInput("PRD-1003")
        compose.onNodeWithTag("adminList").performScrollToNode(hasText("Ver kárdex"))
        compose.onNodeWithText("Ver kárdex").click()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Resumen diario del", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Administrador · Registros de lotes")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("adminList").performScrollToNode(hasTestTag("queryField"))
        compose.onNodeWithTag("queryField").assertTextContains("PRD-1003")
    }
}
