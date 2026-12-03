package pe.pickadeli.tracking.ui.confirmation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.pickadeli.tracking.domain.ConfirmationContent
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.AppViewModelProvider
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.PrimaryButton
import pe.pickadeli.tracking.ui.components.RoleScaffold
import pe.pickadeli.tracking.ui.components.SecondaryButton
import pe.pickadeli.tracking.ui.components.SummaryRows
import pe.pickadeli.tracking.ui.inventory.INVENTORY_TITLE
import pe.pickadeli.tracking.ui.logistics.LOGISTICS_TITLE
import pe.pickadeli.tracking.ui.production.PRODUCTION_TITLE
import pe.pickadeli.tracking.ui.theme.AppColors
import pe.pickadeli.tracking.ui.theme.colors

/** Botón propio de cada rol en la confirmación; el primero se muestra como principal. */
data class ConfirmationAction(val label: String, val onClick: () -> Unit)

/** Confirmación de un cierre de Producción. */
@Composable
fun LotClosedRoute(
    onRegisterAnother: () -> Unit,
    onShowRecords: () -> Unit,
    onHome: () -> Unit,
    viewModel: LotClosedViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val content by viewModel.content.collectAsStateWithLifecycle()
    ConfirmationScreen(
        screenTitle = PRODUCTION_TITLE,
        content = content,
        actions = listOf(
            ConfirmationAction("Registrar otro lote", onRegisterAnother),
            ConfirmationAction("Ver mis registros de hoy", onShowRecords),
        ),
        onHome = onHome,
    )
}

/** Confirmación de una carga de Logística. */
@Composable
fun ShipmentConfirmedRoute(
    onConfirmAnother: () -> Unit,
    onShowRecords: () -> Unit,
    onHome: () -> Unit,
    viewModel: ShipmentConfirmedViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val content by viewModel.content.collectAsStateWithLifecycle()
    ConfirmationScreen(
        screenTitle = LOGISTICS_TITLE,
        content = content,
        actions = listOf(
            ConfirmationAction("Confirmar otra carga", onConfirmAnother),
            ConfirmationAction("Ver mis registros de hoy", onShowRecords),
        ),
        onHome = onHome,
    )
}

/** Confirmación de un conteo de inventario. */
@Composable
fun CountSavedRoute(
    onShowKardex: () -> Unit,
    onHome: () -> Unit,
    viewModel: CountSavedViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val content by viewModel.content.collectAsStateWithLifecycle()
    ConfirmationScreen(
        screenTitle = INVENTORY_TITLE,
        content = content,
        actions = listOf(ConfirmationAction("Ver kárdex del día", onShowKardex)),
        onHome = onHome,
    )
}

/** Pantalla de Confirmación común a todos los registros (sección 6.5). */
@Composable
fun ConfirmationScreen(
    screenTitle: String,
    content: ConfirmationContent?,
    actions: List<ConfirmationAction>,
    onHome: () -> Unit,
) {
    RoleScaffold(title = screenTitle, onHome = onHome) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (content == null) {
                CircularProgressIndicator(Modifier.padding(32.dp))
                return@Column
            }
            val tone = if (content.withDifferences) Tone.WARNING else Tone.OK
            Icon(
                imageVector = if (content.withDifferences) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = tone.colors().text,
                modifier = Modifier.size(88.dp),
            )
            Text(
                content.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                content.subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            AppCard(Modifier.fillMaxWidth()) {
                SummaryRows(content.rows)
            }
            actions.forEachIndexed { index, action ->
                if (index == 0) {
                    PrimaryButton(action.label, action.onClick)
                } else {
                    SecondaryButton(action.label, action.onClick, Modifier.fillMaxWidth())
                }
            }
            SecondaryButton("Volver al inicio", onHome, Modifier.fillMaxWidth(), icon = Icons.Filled.Home)
        }
    }
}
