package pe.pickadeli.tracking.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.MainActivity
import pe.pickadeli.tracking.domain.CatalogData
import pe.pickadeli.tracking.scanner.CameraAccess
import pe.pickadeli.tracking.ui.scanner.ScannerScreen
import pe.pickadeli.tracking.ui.theme.CapturaTheme

private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)

/** Pantalla del escáner sin cámara real: permisos, «Escribir el código» y «Simular lectura». */
@RunWith(AndroidJUnit4::class)
class ScannerScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var access = CameraAccess.NOT_ASKED
    private val actions = mutableListOf<String>()

    private fun show(simulation: Boolean = true) = compose.setContent {
        CapturaTheme {
            ScannerScreen(
                access = access,
                onPermissionAction = { actions += "permiso:$it" },
                onCode = { actions += "código:$it" },
                onTypeCode = { actions += "escribir" },
                onClose = { actions += "cerrar" },
                simulationProducts = if (simulation) CatalogData.products else null,
                cameraPreview = { _, _ -> Box { Text("vista de cámara") } },
            )
        }
    }

    @Test
    fun notAsked_explainsBeforeRequesting() {
        show()
        compose.onNodeWithText("Permiso de cámara").assertIsDisplayed()
        compose.onNodeWithText("Permitir cámara").click()
        assertEquals(listOf("permiso:NOT_ASKED"), actions)
    }

    @Test
    fun denied_offersRetryAndTypeCode() {
        access = CameraAccess.DENIED
        show()
        compose.onNodeWithText("Sin permiso de cámara").assertIsDisplayed()
        compose.onNodeWithText("Intentar de nuevo").click()
        compose.onNodeWithText("Escribir el código").click()
        assertEquals(listOf("permiso:DENIED", "escribir"), actions)
    }

    @Test
    fun blocked_opensSettings() {
        access = CameraAccess.BLOCKED
        show()
        compose.onNodeWithText("Abrir Ajustes").click()
        assertEquals(listOf("permiso:BLOCKED"), actions)
    }

    @Test
    fun granted_showsCameraAndClose() {
        access = CameraAccess.GRANTED
        show()
        compose.onNodeWithText("vista de cámara").assertExists()
        compose.onNodeWithText("Apunte la cámara al código QR del producto").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cerrar escáner").click()
        assertEquals(listOf("cerrar"), actions)
    }

    @Test
    fun simulateRead_picksProduct() {
        access = CameraAccess.GRANTED
        show()
        compose.onNodeWithText("Simular lectura").click()
        compose.onNodeWithText("PRD-1002 · Choclo cocido (paquete 500 g)").click()
        assertEquals(listOf("código:PRD-1002"), actions)
    }

    @Test
    fun simulateRead_hiddenWhenDisabled() {
        show(simulation = false)
        compose.onNodeWithText("Simular lectura").assertDoesNotExist()
    }
}

/** Integración: Inicio → Producción → escáner → «Simular lectura» → producto elegido y foco en la cantidad. */
@RunWith(AndroidJUnit4::class)
class ScanIntoProductionTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun simulatedScan_selectsProductAndFocusesQuantity() {
        compose.onNodeWithText("Producción").click()
        compose.onNodeWithText("Escanear QR con la cámara").click()
        compose.onNodeWithText("Simular lectura").click()
        compose.onNodeWithText("PRD-1003 · Camote cocido (paquete 500 g)").click()

        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Camote cocido (paquete 500 g)")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Código PRD-1003 · Línea 1").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNodeWithTag("quantityField").assertIsFocused()
    }

    @Test
    fun unknownCode_showsNotFound() {
        compose.onNodeWithText("Producción").click()
        compose.onNodeWithText("Escanear QR con la cámara").click()
        compose.onNodeWithText("Simular lectura").click()
        compose.onNodeWithText("PRD-9999 · código no registrado").click()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("Código no encontrado. Revise el producto."))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun typeCode_focusesCodeField() {
        compose.onNodeWithText("Producción").click()
        compose.onNodeWithText("Escanear QR con la cámara").click()
        compose.onNodeWithText("Escribir el código").click()
        compose.waitForIdle()
        compose.onNodeWithTag("codeField").assertIsFocused()
    }
}
