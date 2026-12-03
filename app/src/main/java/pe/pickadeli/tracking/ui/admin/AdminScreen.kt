package pe.pickadeli.tracking.ui.admin

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.pickadeli.tracking.domain.AdminRecords
import pe.pickadeli.tracking.domain.AdminRow
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.Formats
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotFilter
import pe.pickadeli.tracking.domain.LotQueries
import pe.pickadeli.tracking.domain.StatusFilter
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.AppViewModelProvider
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.DayPickerDialog
import pe.pickadeli.tracking.ui.components.LotDetailSheet
import pe.pickadeli.tracking.ui.components.LotStatusChips
import pe.pickadeli.tracking.ui.components.PrimaryButton
import pe.pickadeli.tracking.ui.components.RoleScaffold
import pe.pickadeli.tracking.ui.components.SecondaryButton
import pe.pickadeli.tracking.ui.components.StatTile
import pe.pickadeli.tracking.ui.scanner.ScanReturn
import pe.pickadeli.tracking.ui.theme.AppColors
import pe.pickadeli.tracking.ui.theme.colors
import java.time.LocalDate

/** Pantalla del Administrador conectada a su ViewModel. */
@Composable
fun AdminRoute(
    onHome: () -> Unit,
    onOpenKardex: (date: LocalDate) -> Unit,
    onScan: (() -> Unit)? = null,
    scanReturn: ScanReturn = ScanReturn(),
    viewModel: AdminViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val context = LocalContext.current
    val lots by viewModel.lots.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AdminEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is AdminEvent.Share -> try {
                    val uri = CsvSharing.write(context, event.file.fileName, event.file.content)
                    context.startActivity(CsvSharing.shareIntent(uri, event.file.fileName))
                } catch (e: ActivityNotFoundException) {
                    snackbarHostState.showSnackbar("No hay ninguna app para compartir el archivo.")
                } catch (e: java.io.IOException) {
                    snackbarHostState.showSnackbar(AdminViewModel.EXPORT_FAILED)
                }
            }
        }
    }
    LaunchedEffect(scanReturn.code) {
        scanReturn.code?.let {
            viewModel.onScanned(it)
            scanReturn.onHandled()
        }
    }

    AdminScreen(
        lots = lots,
        filter = viewModel.filter,
        today = viewModel.today(),
        catalog = viewModel.catalog,
        actions = AdminActions(
            onDate = viewModel::onDate,
            onToday = viewModel::onToday,
            onQuery = viewModel::onQuery,
            onScan = onScan,
            onProduct = viewModel::onProduct,
            onStatus = viewModel::onStatus,
            onClear = viewModel::clearFilters,
            onKardex = { onOpenKardex(viewModel.filter.date ?: viewModel.today()) },
            onExport = viewModel::exportCsv,
            onHome = onHome,
        ),
        snackbarHostState = snackbarHostState,
    )
}

data class AdminActions(
    val onDate: (LocalDate?) -> Unit,
    val onToday: () -> Unit,
    val onQuery: (String) -> Unit,
    val onScan: (() -> Unit)?,
    val onProduct: (String?) -> Unit,
    val onStatus: (StatusFilter) -> Unit,
    val onClear: () -> Unit,
    val onKardex: () -> Unit,
    val onExport: () -> Unit,
    val onHome: () -> Unit,
)

@Composable
fun AdminScreen(
    lots: List<Lot>,
    filter: LotFilter,
    today: LocalDate,
    catalog: Catalog,
    actions: AdminActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val filtered = remember(lots, filter, catalog) { LotQueries.filter(lots, filter, catalog) }
    val summary = LotQueries.summary(filtered, lots.size)
    var detailLotId by rememberSaveable { mutableStateOf<Long?>(null) }
    val listState = rememberLazyListState()

    RoleScaffold(title = AdminRecords.TITLE, onHome = actions.onHome, snackbarHostState = snackbarHostState) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).testTag("adminList"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "indicators") {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(
                            "Registros filtrados (${AdminRecords.totalLabel(summary.total)})",
                            summary.shown.toString(),
                            Modifier.weight(1f),
                        )
                        StatTile("Pendientes de carga", summary.pending.toString(), Modifier.weight(1f))
                    }
                    Spacer(Modifier.size(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Con diferencias", summary.withDifferences.toString(), Modifier.weight(1f))
                        StatTile("Cargados sin diferencias", summary.shippedNoDifferences.toString(), Modifier.weight(1f))
                    }
                }
            }
            item(key = "filters") { FiltersCard(filter, today, catalog, actions) }
            item(key = "summary") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        summary.text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("adminSummary"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(
                            "Limpiar filtros",
                            onClick = actions.onClear,
                            icon = Icons.Filled.FilterAltOff,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            "Ver kárdex",
                            onClick = actions.onKardex,
                            icon = Icons.Filled.Inventory,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    PrimaryButton("Exportar a Excel (CSV)", onClick = actions.onExport, icon = Icons.Filled.FileDownload)
                }
            }
            if (filtered.isEmpty()) {
                item(key = "empty") {
                    Text(AdminRecords.NO_RESULTS, style = MaterialTheme.typography.bodyLarge, color = AppColors.TextSecondary)
                }
            }
            items(filtered, key = { it.id }) { lot ->
                AdminRowCard(AdminRecords.row(lot, catalog), onDetail = { detailLotId = lot.id })
            }
        }
    }

    val detailLot = detailLotId?.let { id -> lots.find { it.id == id } }
    if (detailLot != null) {
        LotDetailSheet(detailLot, catalog.productFor(detailLot.code), onDismiss = { detailLotId = null })
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FiltersCard(filter: LotFilter, today: LocalDate, catalog: Catalog, actions: AdminActions) {
    var picking by rememberSaveable { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Filtros", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(12.dp))

        // Fecha: coincide por cierre o por carga.
        Text("Fecha (cierre o carga)", style = MaterialTheme.typography.labelLarge, color = AppColors.TextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { picking = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(filter.date?.let { Formats.date(it) } ?: "Todas las fechas")
            }
            TextButton(onClick = actions.onToday, modifier = Modifier.heightIn(min = 48.dp)) { Text("Hoy") }
            if (filter.date != null) {
                IconButton(onClick = { actions.onDate(null) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Clear, contentDescription = "Quitar fecha")
                }
            }
        }
        Spacer(Modifier.size(12.dp))

        OutlinedTextField(
            value = filter.query,
            onValueChange = actions.onQuery,
            label = { Text("Código, lote o producto") },
            singleLine = true,
            trailingIcon = {
                Row {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { actions.onQuery("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Borrar búsqueda")
                        }
                    }
                    IconButton(onClick = { actions.onScan?.invoke() }, enabled = actions.onScan != null) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Escanear QR")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth().testTag("queryField"),
        )
        Spacer(Modifier.size(12.dp))

        var expanded by remember { mutableStateOf(false) }
        val selectedName = filter.productCode?.let { catalog.productFor(it).name } ?: "Todos"
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = selectedName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Producto") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .testTag("productFilter"),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("Todos") },
                    onClick = { actions.onProduct(null); expanded = false },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
                catalog.products.forEach { p ->
                    DropdownMenuItem(
                        text = { Text("${p.name} · ${p.code}") },
                        onClick = { actions.onProduct(p.code); expanded = false },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }
        Spacer(Modifier.size(12.dp))

        Text("Estado", style = MaterialTheme.typography.labelLarge, color = AppColors.TextSecondary)
        Spacer(Modifier.size(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusFilter.entries.forEach { status ->
                val selected = filter.status == status
                FilterChip(
                    selected = selected,
                    onClick = { actions.onStatus(status) },
                    label = { Text(status.label) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AppColors.AccentSoft,
                        selectedLabelColor = AppColors.AccentText,
                        selectedLeadingIconColor = AppColors.AccentText,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
    if (picking) {
        DayPickerDialog(initial = filter.date ?: today, onPick = { actions.onDate(it) }, onDismiss = { picking = false })
    }
}

@Composable
private fun AdminRowCard(row: AdminRow, onDetail: () -> Unit) {
    AppCard(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp),
    ) {
        Text(row.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(row.line, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        Spacer(Modifier.size(8.dp))
        Row(Modifier.fillMaxWidth().padding(end = 8.dp)) {
            Quantity("Esperada", row.expected, highlight = false)
            Quantity("Real", row.real, highlight = row.realDiffers)
            Quantity("Cargada", row.shipped, highlight = row.shippedDiffers)
        }
        Spacer(Modifier.size(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LotStatusChips(row.lot, Modifier.weight(1f))
            TextButton(
                onClick = onDetail,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Ver lote ${row.lot.lotNumber}" },
            ) { Text("Ver") }
        }
    }
}

@Composable
private fun RowScope.Quantity(label: String, value: String, highlight: Boolean) {
    val tone = Tone.WARNING.colors()
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.TextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
            color = if (highlight) tone.text else AppColors.Text,
        )
    }
}
