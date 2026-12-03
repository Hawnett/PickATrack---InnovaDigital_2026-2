package pe.pickadeli.tracking.ui

import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityViewCheckResult
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import kotlinx.coroutines.runBlocking
import org.hamcrest.BaseMatcher
import org.hamcrest.Description
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.pickadeli.tracking.CapturaApp
import pe.pickadeli.tracking.MainActivity
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.today
import java.util.Locale

private fun SemanticsNodeInteraction.click() = performSemanticsAction(SemanticsActions.OnClick)

/**
 * Recorre todas las pantallas con los datos de ejemplo y pasa los chequeos de
 * Accessibility Test Framework (tamaño táctil, contraste, etiquetas…) en cada tramo
 * de la pantalla. Junta todos los hallazgos y falla al final con la lista completa.
 */
@RunWith(AndroidJUnit4::class)
class AccessibilityAuditTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val findings = linkedSetOf<String>()
    private var screen = ""
    private var lastText: String? = null

    /** Anota cada error o advertencia y lo suprime, para que la prueba siga y los junte todos. */
    private val recorder = object : BaseMatcher<AccessibilityViewCheckResult>() {
        override fun matches(item: Any?): Boolean {
            val result = item as? AccessibilityViewCheckResult ?: return false
            if (result.type != AccessibilityCheckResultType.ERROR && result.type != AccessibilityCheckResultType.WARNING) return true
            val hierarchy = result.accessibilityHierarchyCheckResult
            val message = hierarchy?.getMessage(Locale.getDefault())?.toString() ?: result.message.toString()
            val element = hierarchy?.element
            val d = compose.activity.resources.displayMetrics.density
            val heightDp = element?.boundsInScreen?.let { it.height / d } ?: 0f
            val check = result.sourceCheckClass.simpleName
            lastText = element?.text?.toString()
            if (accepted(check, message, heightDp)) return true
            val who = listOfNotNull(element?.text, element?.contentDescription).joinToString(" / ").take(60)
            val bounds = element?.boundsInScreen?.let {
                "${(it.width / d).toInt()}x${heightDp.toInt()}dp en (${(it.left / d).toInt()},${(it.top / d).toInt()})"
            }
            findings += "[$screen] ${result.type} $check ${element?.className} «$who» $bounds: $message"
            return true
        }

        override fun describeTo(description: Description) {
            description.appendText("registra los hallazgos")
        }
    }

    /**
     * Hallazgos revisados a mano y aceptados:
     * - «Volver al inicio» aparece en la barra y al pie de las confirmaciones: hacen lo mismo,
     *   así que llevan el mismo nombre (WCAG 3.2.4, identificación coherente).
     * - Los campos de conteo se llaman «Contado» como pide la spec; cada uno va en la tarjeta
     *   de su producto, cuyo nombre el lector lee justo antes.
     * - «Hoy» deshabilitado (ya se está viendo hoy) tiene contraste bajo a propósito; WCAG
     *   no exige contraste en controles inactivos.
     * - Un control cortado por la barra superior o el teclado mientras se desplaza la pantalla
     *   pierde su texto (p. ej. la etiqueta de un campo): con TalkBack, el foco lo trae entero.
     *   Todos los controles de la app miden al menos 48 dp, así que uno de menos de 40 dp está cortado.
     */
    private fun accepted(check: String, message: String, heightDp: Float): Boolean = when {
        check == "DuplicateSpeakableTextCheck" && ("\"Volver al inicio\"" in message || "\"Contado\"" in message) -> true
        check == "TextContrastCheck" && "Hoy" == lastText && "#C1C3C9" in message -> true
        (check == "SpeakableTextPresentCheck" || check == "DuplicateSpeakableTextCheck") && heightDp < 40f -> true
        else -> false
    }

    @Before
    fun setUp() {
        compose.enableAccessibilityChecks(
            AccessibilityValidator().setRunChecksFromRootView(true).setSuppressingResultMatcher(recorder),
        )
        val container = (compose.activity.application as CapturaApp).container
        val data = SampleData.build(container.clock.today())
        runBlocking { container.demoDataRepository.replaceAll(data.lots, data.counts) }
        compose.waitForIdle()
    }

    /** Revisa la pantalla completa: la parte visible y cada tramo al desplazarla. */
    private fun audit(name: String, scrolls: Int = 6) {
        screen = name
        compose.waitForIdle()
        checkRoots()
        val scrollable = compose.onAllNodes(hasScrollAction())
        if (scrollable.fetchSemanticsNodes().isEmpty()) return
        repeat(scrolls) {
            scrollable.onFirst().performTouchInput { swipeUp() }
            compose.waitForIdle()
            checkRoots()
        }
        repeat(scrolls + 2) { scrollable.onFirst().performTouchInput { swipeDown() } }
        compose.waitForIdle()
    }

    private fun checkRoots() {
        val roots = compose.onAllNodes(isRoot())
        roots.fetchSemanticsNodes().indices.forEach { roots[it].tryPerformAccessibilityChecks() }
    }

    private fun home() = compose.onNodeWithContentDescription("Volver al inicio").click()

    private fun waitForText(text: String, substring: Boolean = false) = compose.waitUntil(5_000) {
        compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun allScreens() {
        audit("Inicio")

        // Producción
        compose.onNodeWithText("Producción").click()
        audit("Producción")
        compose.onNodeWithTag("codeField").performTextInput("PRD-1001")
        compose.onNodeWithText("Buscar").click()
        compose.onNodeWithTag("quantityField").performTextInput("300")
        audit("Producción con diferencia")
        compose.onNodeWithText("Rendimiento").performScrollTo().click()
        compose.onNodeWithText("Guardar cierre").performScrollTo().click()
        waitForText("Cierre guardado", substring = true)
        audit("Confirmación de cierre")
        home()

        // Logística
        compose.onNodeWithText("Logística").click()
        audit("Logística")
        compose.onAllNodes(hasContentDescription("Cargar lote", substring = true)).onFirst().performScrollTo().click()
        compose.onNodeWithTag("quantityField").performTextInput("1")
        audit("Logística con diferencia")
        compose.onNodeWithText("Producto dañado").performScrollTo().click()
        compose.onNodeWithText("Confirmar carga").performScrollTo().click()
        waitForText("Carga confirmada", substring = true)
        audit("Confirmación de carga")
        home()

        // Inventario
        compose.onNodeWithText("Inventario", substring = true).click()
        audit("Inventario")
        compose.onAllNodes(hasContentDescription("Elegir día", substring = true)).onFirst().click()
        audit("Calendario", scrolls = 0)
        compose.onNodeWithText("Cancelar").click()
        compose.onNodeWithTag("count_PRD-1001").performScrollTo().performTextInput("1")
        compose.onNodeWithText("Guardar conteo").performScrollTo().click()
        waitForText("Conteo guardado", substring = true)
        audit("Confirmación de conteo")
        compose.onNodeWithText("Ver kárdex del día").performScrollTo().click()
        compose.onAllNodes(hasContentDescription("Ver kárdex de", substring = true)).onFirst().performScrollTo().click()
        waitForText("Stock inicial")
        audit("Kárdex")
        home()

        // Administrador
        compose.onNodeWithText("Administrador").click()
        audit("Administrador")
        compose.onNodeWithTag("adminList").performTouchInput { swipeUp() }
        compose.onAllNodes(hasContentDescription("Ver lote", substring = true)).onFirst().performScrollTo().click()
        waitForText("Producción")
        audit("Detalle de lote", scrolls = 2)

        findings.forEach { Log.w("A11yAudit", it) }
        assertTrue("Hallazgos de accesibilidad:\n" + findings.joinToString("\n"), findings.isEmpty())
    }
}
