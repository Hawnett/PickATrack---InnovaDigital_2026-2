package pe.pickadeli.tracking.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.pickadeli.tracking.ui.AppViewModelProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pe.pickadeli.tracking.domain.DailyIndicators
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.StatTile
import pe.pickadeli.tracking.ui.components.ToneBanner
import pe.pickadeli.tracking.ui.theme.AppColors
import pe.pickadeli.tracking.ui.theme.CapturaTheme

enum class Role(
    val route: String,
    val title: String,
    val screenTitle: String,
    val description: String,
    val icon: ImageVector,
    val color: Color,
) {
    PRODUCTION(
        "production", "Producción", "Producción · Cerrar lote",
        "Cierro el lote: escaneo el QR y registro la cantidad real que entrega cocina.",
        Icons.Filled.Factory, AppColors.Production,
    ),
    LOGISTICS(
        "logistics", "Logística", "Logística · Confirmar carga",
        "Envío a picking: escaneo el QR, verifico la cantidad y confirmo la carga.",
        Icons.Filled.LocalShipping, AppColors.Logistics,
    ),
    INVENTORY(
        "inventory", "Inventario · Kárdex y conteo", "Inventario · Kárdex y conteo",
        "Stock del día (inicial, ingresos, salidas, final), cuánto producir y conteo físico.",
        Icons.Filled.Inventory, AppColors.Inventory,
    ),
    ADMIN(
        "admin", "Administrador", "Administrador · Registros de lotes",
        "Todos los registros con filtros y exportación a Excel.",
        Icons.Filled.AdminPanelSettings, AppColors.Admin,
    ),
}

const val SCOPE_NOTE =
    "Alcance: producto terminado, desde el cierre del lote hasta la carga para picking. No es el sistema de almacén."

/** Inicio conectado a su ViewModel. */
@Composable
fun HomeRoute(onOpenRole: (Role) -> Unit, viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val indicators by viewModel.indicators.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }
    HomeScreen(
        indicators = indicators,
        onOpenRole = onOpenRole,
        onLoadSample = viewModel::loadSampleData,
        onReset = viewModel::resetAll,
        snackbarHostState = snackbarHostState,
    )
}

/**
 * Pantalla de inicio (sección 6.1).
 *
 * @param indicators null si no hay datos (no se muestran).
 * @param onLoadSample / onReset null oculta las herramientas de demo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    indicators: DailyIndicators?,
    onOpenRole: (Role) -> Unit,
    onLoadSample: (() -> Unit)?,
    onReset: (() -> Unit)?,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<DemoAction?>(null) }
    val hasDemoTools = onLoadSample != null && onReset != null

    Scaffold(
        containerColor = AppColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Captura única", fontWeight = FontWeight.SemiBold) },
                actions = {
                    if (hasDemoTools) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Herramientas de demo")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DemoAction.entries.forEach { action ->
                                    DropdownMenuItem(
                                        text = { Text(action.menuText) },
                                        onClick = { menuOpen = false; confirm = action },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.Card),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "¿Quién usa el equipo?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            items(Role.entries) { role -> RoleCard(role) { onOpenRole(role) } }
            if (indicators != null) {
                item { IndicatorsCard(indicators) }
            }
            item { HowItWorksCard() }
        }
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(action.dialogTitle) },
            text = { Text(action.dialogText) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    when (action) {
                        DemoAction.LOAD_SAMPLE -> onLoadSample?.invoke()
                        DemoAction.RESET -> onReset?.invoke()
                    }
                }) { Text(action.confirmText) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } },
        )
    }
}

private enum class DemoAction(val menuText: String, val dialogTitle: String, val dialogText: String, val confirmText: String) {
    LOAD_SAMPLE(
        "Cargar datos de ejemplo", "¿Cargar datos de ejemplo?",
        "Se reemplazarán todos los registros actuales por los datos de ejemplo.", "Cargar",
    ),
    RESET(
        "Reiniciar prueba", "¿Reiniciar prueba?",
        "Se borrarán todos los registros (lotes y conteos). No se puede deshacer.", "Borrar todo",
    ),
}

@Composable
private fun RoleCard(role: Role, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(52.dp).background(role.color.copy(alpha = 0.12f), CircleShape),
            ) {
                Icon(role.icon, contentDescription = null, tint = role.color, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(role.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.padding(top = 2.dp))
                Text(role.description, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AppColors.TextSecondary)
        }
    }
}

@Composable
private fun IndicatorsCard(ind: DailyIndicators) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text("Hoy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Lotes cerrados hoy", ind.closedToday.toString(), Modifier.weight(1f))
            StatTile("Pendientes de carga", ind.pending.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Con diferencias hoy", ind.withDifferencesToday.toString(), Modifier.weight(1f))
            StatTile("A producir (paquetes)", ind.toProduce.toString(), Modifier.weight(1f), highlight = ind.toProduce > 0)
        }
    }
}

private data class FlowStep(
    val number: Int,
    val title: String,
    val action: String,
    val stock: String?,
    val who: String,
    val icon: ImageVector,
    val color: Color,
)

private val flowSteps = listOf(
    FlowStep(1, "Producción", "Cierra el lote y registra la cantidad real.", "Entra al stock", "Registra: Producción", Icons.Filled.Factory, AppColors.Production),
    FlowStep(2, "Logística", "Verifica la cantidad y confirma la carga.", "Sale del stock", "Registra: Logística", Icons.Filled.LocalShipping, AppColors.Logistics),
    FlowStep(3, "Picking", "Recibe lo que confirmó Logística.", null, "Sin registro propio", Icons.Filled.ShoppingBasket, AppColors.TextSecondary),
)

private val flowLinks = listOf("envío", "recepción")

@Composable
private fun HowItWorksCard() {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Cómo funciona",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.padding(top = 8.dp))
        flowSteps.forEachIndexed { index, step ->
            FlowStepRow(step)
            if (index < flowLinks.size) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp)) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = AppColors.TextSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(flowLinks[index], style = MaterialTheme.typography.labelMedium, color = AppColors.TextSecondary)
                }
            }
        }
        Spacer(Modifier.padding(top = 12.dp))
        ToneBanner(SCOPE_NOTE, Tone.INFO, icon = Icons.Filled.Info)
    }
}

@Composable
private fun FlowStepRow(step: FlowStep) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).background(step.color.copy(alpha = 0.12f), CircleShape),
        ) {
            Icon(step.icon, contentDescription = null, tint = step.color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${step.number}. ${step.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(step.action, style = MaterialTheme.typography.bodyMedium)
            val detail = listOfNotNull(step.stock?.let { "→ $it" }, step.who).joinToString(" · ")
            Text(detail, style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
        }
    }
}

@Preview(showBackground = true, heightDp = 1400)
@Composable
private fun HomePreview() {
    CapturaTheme {
        HomeScreen(
            indicators = DailyIndicators(closedToday = 2, pending = 1, withDifferencesToday = 1, toProduce = 565),
            onOpenRole = {},
            onLoadSample = {},
            onReset = {},
        )
    }
}
