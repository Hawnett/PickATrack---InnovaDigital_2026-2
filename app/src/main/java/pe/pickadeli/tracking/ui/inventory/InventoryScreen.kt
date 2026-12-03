package pe.pickadeli.tracking.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.pickadeli.tracking.domain.Formats
import pe.pickadeli.tracking.domain.InventoryIndicators
import pe.pickadeli.tracking.domain.InventoryTexts
import pe.pickadeli.tracking.domain.KardexDay
import pe.pickadeli.tracking.domain.Product
import pe.pickadeli.tracking.domain.ProductionForm
import pe.pickadeli.tracking.domain.StockCountForm
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.AppViewModelProvider
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.DayPickerDialog
import pe.pickadeli.tracking.ui.components.ErrorBanner
import pe.pickadeli.tracking.ui.components.FeedbackBanner
import pe.pickadeli.tracking.ui.components.PrimaryButton
import pe.pickadeli.tracking.ui.components.QuantityField
import pe.pickadeli.tracking.ui.components.RoleScaffold
import pe.pickadeli.tracking.ui.components.ScanBlock
import pe.pickadeli.tracking.ui.components.SectionTitle
import pe.pickadeli.tracking.ui.components.StatTile
import pe.pickadeli.tracking.ui.scanner.ScanReturn
import pe.pickadeli.tracking.ui.theme.AppColors
import pe.pickadeli.tracking.ui.theme.colors
import java.time.LocalDate

const val INVENTORY_TITLE = "Inventario · Kárdex y conteo"

/**
 * Pantalla de Inventario conectada a su ViewModel.
 *
 * @param showDate día cuyo resumen hay que mostrar al llegar («Ver kárdex del día» o «Ver kárdex» del administrador).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InventoryRoute(
    onHome: () -> Unit,
    onSaved: (countIds: List<Long>) -> Unit,
    onOpenKardex: (code: String, date: LocalDate) -> Unit,
    onScan: (() -> Unit)? = null,
    scanReturn: ScanReturn = ScanReturn(),
    showDate: LocalDate? = null,
    onDateShown: () -> Unit = {},
    viewModel: InventoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scroll = rememberScrollState()
    val targets = remember { InventoryTargets(viewModel.catalog.products) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is InventoryEvent.FocusCount -> {
                    targets.row(event.code).bringIntoView()
                    runCatching { targets.focus(event.code).requestFocus() }
                }
                is InventoryEvent.ShowError -> {
                    val code = event.code
                    if (code != null) {
                        targets.row(code).bringIntoView()
                        runCatching { targets.focus(code).requestFocus() }
                    } else {
                        targets.save.bringIntoView()
                    }
                }
                is InventoryEvent.Saved -> onSaved(event.countIds)
                is InventoryEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }
    LaunchedEffect(scanReturn.code) {
        scanReturn.code?.let {
            viewModel.search(it)
            scanReturn.onHandled()
        }
    }
    LaunchedEffect(scanReturn.typeCode) {
        if (scanReturn.typeCode) {
            targets.count.bringIntoView()
            runCatching { targets.codeFocus.requestFocus() }
            scanReturn.onHandled()
        }
    }
    LaunchedEffect(showDate, state != null) {
        if (showDate != null && state != null) {
            viewModel.selectDate(showDate)
            scroll.scrollTo(0)
            targets.summary.bringIntoView()
            onDateShown()
        }
    }

    RoleScaffold(title = INVENTORY_TITLE, onHome = onHome, snackbarHostState = snackbarHostState) { padding ->
        val s = state
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (s == null) return@Column
            DaySelector(
                date = s.date,
                today = s.today,
                onSelect = viewModel::selectDate,
                onPrevious = viewModel::previousDay,
                onNext = viewModel::nextDay,
                onToday = viewModel::goToday,
            )
            SummarySection(
                state = s,
                onOpenKardex = { onOpenKardex(it, s.date) },
                modifier = Modifier.bringIntoViewRequester(targets.summary),
            )
            CountSection(
                viewModel = viewModel,
                today = s.today,
                todayStock = s.todayStock,
                onScan = onScan,
                targets = targets,
            )
        }
    }
}

/** Puntos de la pantalla a los que se lleva la vista y campos que reciben el foco. */
@OptIn(ExperimentalFoundationApi::class)
class InventoryTargets(products: List<Product>) {
    val summary = BringIntoViewRequester()
    val count = BringIntoViewRequester()
    val save = BringIntoViewRequester()
    val codeFocus = FocusRequester()
    private val rows = products.associate { it.code to BringIntoViewRequester() }
    private val focuses = products.associate { it.code to FocusRequester() }

    fun row(code: String) = rows.getValue(code)
    fun focus(code: String) = focuses.getValue(code)
}

@Composable
private fun DaySelector(
    date: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Día", style = MaterialTheme.typography.labelLarge, color = AppColors.TextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Día anterior")
            }
            OutlinedButton(
                onClick = { picking = true },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Elegir día: ${Formats.date(date)}" },
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                // Con letra grande la fecha se achica en vez de partirse en dos renglones.
                Text(
                    Formats.date(date),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Día siguiente")
            }
            TextButton(onClick = onToday, enabled = date != today, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Hoy")
            }
        }
        Spacer(Modifier.size(8.dp))
        Text(InventoryTexts.FORMULAS, style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
    }
    if (picking) {
        DayPickerDialog(initial = date, onPick = onSelect, onDismiss = { picking = false })
    }
}

@Composable
private fun SummarySection(state: InventoryState, onOpenKardex: (String) -> Unit, modifier: Modifier = Modifier) {
    val ind = InventoryIndicators.of(state.summary)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("A producir (paquetes)", ind.toProduce.toString(), Modifier.weight(1f), highlight = ind.toProduce > 0)
                StatTile("Bajo lo requerido", ind.belowRequiredText, Modifier.weight(1f))
            }
            Spacer(Modifier.size(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Ingresos del día", Formats.signed(ind.totalIn), Modifier.weight(1f))
                StatTile("Salidas del día", Formats.signed(-ind.totalOut), Modifier.weight(1f))
            }
        }
        SectionTitle(InventoryTexts.summaryTitle(state.date, state.today), Modifier.padding(top = 4.dp))
        state.summary.forEach { day -> ProductDayCard(day, onOpen = { onOpenKardex(day.product.code) }) }
    }
}

/** Fila del resumen diario como tarjeta (en móvil, en lugar de la tabla). */
@Composable
private fun ProductDayCard(day: KardexDay, onOpen: () -> Unit) {
    val p = day.product
    AppCard(Modifier.fillMaxWidth().testTag("summary_${p.code}")) {
        Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(p.code, style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
        Spacer(Modifier.size(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Cell("Stock inicial", day.initial.toString())
            Cell("Ingresos", Formats.signed(day.totalIn))
            Cell("Salidas", Formats.signed(-day.totalOut))
        }
        Spacer(Modifier.size(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Cell("Conteo físico", day.lastCount?.toString() ?: "—")
            Cell("Ajuste", InventoryTexts.signedOrDash(day.adjustment), warn = (day.adjustment ?: 0) != 0)
            Cell("Stock final", day.finalStock.toString(), bold = true)
        }
        Spacer(Modifier.size(8.dp))
        LinearProgressIndicator(
            progress = { InventoryTexts.coverage(day) },
            color = if (day.isBelowRequired) Tone.WARNING.colors().text else Tone.OK.colors().text,
            trackColor = AppColors.Border,
            modifier = Modifier.fillMaxWidth().heightIn(min = 8.dp).clearAndSetSemantics {},
        )
        Text(
            "Stock final ${day.finalStock} de ${day.required} requeridos",
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextSecondary,
        )
        Spacer(Modifier.size(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cell("Requerido", day.required.toString())
            val toProduce = day.toProduce
            Column(
                Modifier
                    .weight(1f)
                    .background(if (toProduce > 0) AppColors.AccentSoft else AppColors.Background, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text("A producir", style = MaterialTheme.typography.labelMedium, color = AppColors.TextSecondary)
                Text(
                    toProduce.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (toProduce > 0) AppColors.AccentText else AppColors.Text,
                )
            }
            Spacer(Modifier.size(8.dp))
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Ver kárdex de ${p.name}" },
            ) { Text("Ver") }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Cell(
    label: String,
    value: String,
    bold: Boolean = false,
    warn: Boolean = false,
) {
    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.TextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (bold || warn) FontWeight.Bold else FontWeight.Normal,
            color = if (warn) Tone.WARNING.colors().text else AppColors.Text,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CountSection(
    viewModel: InventoryViewModel,
    today: LocalDate,
    todayStock: Map<String, Int>,
    onScan: (() -> Unit)?,
    targets: InventoryTargets,
) {
    val error = viewModel.saveError
    Column(
        Modifier.fillMaxWidth().bringIntoViewRequester(targets.count),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle(InventoryTexts.countTitle(today), Modifier.padding(top = 8.dp))
        Text(InventoryTexts.COUNT_HELP, style = MaterialTheme.typography.bodyMedium)
        AppCard(Modifier.fillMaxWidth()) {
            Text("Ir a un producto (opcional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.size(8.dp))
            ScanBlock(
                codeText = viewModel.codeText,
                onCodeChange = viewModel::onCodeChange,
                onSearch = { viewModel.search() },
                onScan = onScan,
                error = viewModel.lookupError,
                codeFocus = targets.codeFocus,
            )
        }
        viewModel.catalog.products.forEach { p ->
            val system = todayStock[p.code] ?: 0
            val text = viewModel.countTexts[p.code].orEmpty()
            val highlighted = viewModel.highlighted == p.code
            AppCard(
                Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(targets.row(p.code))
                    .then(
                        if (highlighted) Modifier.border(BorderStroke(3.dp, AppColors.Accent), RoundedCornerShape(14.dp))
                        else Modifier
                    ),
            ) {
                Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    StockCountForm.systemLine(system, p.unit),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary,
                )
                Spacer(Modifier.size(8.dp))
                QuantityField(
                    value = text,
                    onValueChange = { viewModel.onCountChange(p.code, it) },
                    label = "Contado",
                    unit = p.unit,
                    error = error?.message?.takeIf { error.code == p.code },
                    modifier = Modifier.focusRequester(targets.focus(p.code)).testTag("count_${p.code}"),
                )
                if (error?.code != p.code) {
                    StockCountForm.feedback(text, system, p.unit)?.let {
                        Spacer(Modifier.size(8.dp))
                        FeedbackBanner(it)
                    }
                }
            }
        }
        OutlinedTextField(
            value = viewModel.notes,
            onValueChange = viewModel::onNotesChange,
            label = { Text("Observaciones (opcional)") },
            minLines = 2,
            supportingText = {
                Text(
                    "${viewModel.notes.length}/${ProductionForm.NOTES_MAX_LENGTH}",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Default),
            modifier = Modifier.fillMaxWidth().testTag("countNotes"),
        )
        Column(Modifier.bringIntoViewRequester(targets.save), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (error != null) ErrorBanner(error.message)
            PrimaryButton(
                text = if (viewModel.isSaving) "Guardando…" else "Guardar conteo",
                onClick = viewModel::save,
                icon = Icons.Filled.Save,
                enabled = !viewModel.isSaving,
            )
        }
    }
}
