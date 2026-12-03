package pe.pickadeli.tracking.ui.logistics

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.FieldError
import pe.pickadeli.tracking.domain.Formats
import pe.pickadeli.tracking.domain.FormField
import pe.pickadeli.tracking.domain.LogisticsFields
import pe.pickadeli.tracking.domain.LogisticsForm
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.PendingLots
import pe.pickadeli.tracking.domain.ProductionForm
import pe.pickadeli.tracking.domain.Reasons
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.AppViewModelProvider
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.ErrorBanner
import pe.pickadeli.tracking.ui.components.FeedbackBanner
import pe.pickadeli.tracking.ui.components.LotDetailSheet
import pe.pickadeli.tracking.ui.components.LotRecordCard
import pe.pickadeli.tracking.ui.components.LotStatusChips
import pe.pickadeli.tracking.ui.components.PrimaryButton
import pe.pickadeli.tracking.ui.components.QuantityField
import pe.pickadeli.tracking.ui.components.ReadOnlyQuantity
import pe.pickadeli.tracking.ui.components.ReasonSelector
import pe.pickadeli.tracking.ui.components.RoleScaffold
import pe.pickadeli.tracking.ui.components.ScanBlock
import pe.pickadeli.tracking.ui.components.SecondaryButton
import pe.pickadeli.tracking.ui.components.SectionTitle
import pe.pickadeli.tracking.ui.components.StepHeader
import pe.pickadeli.tracking.ui.components.ToneBanner
import pe.pickadeli.tracking.ui.scanner.ScanReturn
import pe.pickadeli.tracking.ui.theme.AppColors
import java.time.LocalDate

const val LOGISTICS_TITLE = "Logística · Confirmar carga"

/**
 * Pantalla de Logística conectada a su ViewModel.
 *
 * @param showRecords true cuando se vuelve desde la confirmación con «Ver mis registros de hoy».
 */
@Composable
fun LogisticsRoute(
    onHome: () -> Unit,
    onSaved: (lotId: Long) -> Unit,
    onScan: (() -> Unit)? = null,
    scanReturn: ScanReturn = ScanReturn(),
    showRecords: Boolean = false,
    onRecordsShown: () -> Unit = {},
    viewModel: LogisticsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val lots by viewModel.lots.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val quantityFocus = remember { FocusRequester() }
    val codeFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val targets = remember { LogisticsScrollTargets() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                LogisticsEvent.FocusQuantity -> {
                    targets.lot.bringIntoView()
                    runCatching { quantityFocus.requestFocus() }
                }
                is LogisticsEvent.ShowError -> {
                    targets.requesterFor(event.field).bringIntoView()
                    if (event.field == FormField.QUANTITY) runCatching { quantityFocus.requestFocus() }
                }
                is LogisticsEvent.Saved -> {
                    scroll.scrollTo(0)
                    onSaved(event.lotId)
                }
                is LogisticsEvent.Message -> snackbarHostState.showSnackbar(event.text)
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
            scroll.scrollTo(0)
            runCatching { codeFocus.requestFocus() }
            scanReturn.onHandled()
        }
    }
    LaunchedEffect(showRecords) {
        if (showRecords) {
            targets.records.bringIntoView()
            onRecordsShown()
        }
    }

    LogisticsScreen(
        fields = viewModel.fields,
        lots = lots,
        today = viewModel.today(),
        catalog = viewModel.catalog,
        lookupError = viewModel.lookupError,
        saveError = viewModel.saveError,
        isSaving = viewModel.isSaving,
        actions = LogisticsActions(
            onCodeChange = viewModel::onCodeChange,
            onSearch = { viewModel.search() },
            onScan = onScan,
            onPickLot = viewModel::pickLot,
            onChangeLot = viewModel::changeLot,
            onQuantityChange = viewModel::onQuantityChange,
            onReasonSelect = viewModel::onReasonSelect,
            onNotesChange = viewModel::onNotesChange,
            onSave = viewModel::save,
            onHome = onHome,
        ),
        quantityFocus = quantityFocus,
        codeFocus = codeFocus,
        scroll = scroll,
        targets = targets,
        snackbarHostState = snackbarHostState,
    )
}

data class LogisticsActions(
    val onCodeChange: (String) -> Unit,
    val onSearch: () -> Unit,
    val onScan: (() -> Unit)?,
    val onPickLot: (Lot) -> Unit,
    val onChangeLot: () -> Unit,
    val onQuantityChange: (String) -> Unit,
    val onReasonSelect: (String) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onSave: () -> Unit,
    val onHome: () -> Unit,
)

/** Puntos de la pantalla a los que se lleva la vista. */
@OptIn(ExperimentalFoundationApi::class)
class LogisticsScrollTargets {
    val lot = BringIntoViewRequester()
    val quantity = BringIntoViewRequester()
    val reason = BringIntoViewRequester()
    val notes = BringIntoViewRequester()
    val records = BringIntoViewRequester()

    fun requesterFor(field: FormField) = when (field) {
        FormField.PRODUCT -> lot
        FormField.QUANTITY, FormField.INPUT_USED -> quantity
        FormField.REASON -> reason
        FormField.NOTES -> notes
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogisticsScreen(
    fields: LogisticsFields,
    lots: List<Lot>,
    today: LocalDate,
    catalog: Catalog,
    lookupError: String?,
    saveError: FieldError?,
    isSaving: Boolean,
    actions: LogisticsActions,
    quantityFocus: FocusRequester = remember { FocusRequester() },
    codeFocus: FocusRequester = remember { FocusRequester() },
    scroll: ScrollState = rememberScrollState(),
    targets: LogisticsScrollTargets = remember { LogisticsScrollTargets() },
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var detailLotId by rememberSaveable { mutableStateOf<Long?>(null) }
    val steps = LogisticsForm.steps(fields)
    val errorFor = { field: FormField -> saveError?.message?.takeIf { saveError.field == field } }

    RoleScaffold(title = LOGISTICS_TITLE, onHome = actions.onHome, snackbarHostState = snackbarHostState) { padding ->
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
            AppCard(Modifier.fillMaxWidth().bringIntoViewRequester(targets.lot)) {
                StepHeader(1, "Lote a cargar", steps.lot)
                Spacer(Modifier.size(12.dp))
                LotStep(fields, lookupError, actions, codeFocus)
            }
            AppCard(Modifier.fillMaxWidth().bringIntoViewRequester(targets.quantity)) {
                StepHeader(2, "Verificación", steps.verification)
                Spacer(Modifier.size(12.dp))
                VerificationStep(
                    fields = fields,
                    quantityError = errorFor(FormField.QUANTITY),
                    reasonError = errorFor(FormField.REASON),
                    notesError = errorFor(FormField.NOTES),
                    actions = actions,
                    quantityFocus = quantityFocus,
                    targets = targets,
                )
            }

            // El error de producto ya se ve bajo el código; aquí se repite solo si el lote ya estaba cargado.
            if (saveError != null && (saveError.field != FormField.PRODUCT || (fields.lot == null && lookupError == null))) {
                ErrorBanner(saveError.message)
            }
            PrimaryButton(
                text = if (isSaving) "Confirmando…" else "Confirmar carga",
                onClick = actions.onSave,
                icon = Icons.Filled.LocalShipping,
                enabled = !isSaving,
            )

            PendingSection(lots, catalog, selectedId = fields.lot?.id, onPick = actions.onPickLot)
            TodayShipments(
                lots = lots,
                today = today,
                catalog = catalog,
                onDetail = { detailLotId = it.id },
                modifier = Modifier.bringIntoViewRequester(targets.records),
            )
        }
    }

    val detailLot = detailLotId?.let { id -> lots.find { it.id == id } }
    if (detailLot != null) {
        LotDetailSheet(detailLot, catalog.productFor(detailLot.code), onDismiss = { detailLotId = null })
    }
}

@Composable
private fun LotStep(
    fields: LogisticsFields,
    lookupError: String?,
    actions: LogisticsActions,
    codeFocus: FocusRequester,
) {
    val lot = fields.lot
    val product = fields.product
    if (lot == null || product == null) {
        ScanBlock(
            codeText = fields.codeText,
            onCodeChange = actions.onCodeChange,
            onSearch = actions.onSearch,
            onScan = actions.onScan,
            error = lookupError,
            codeFocus = codeFocus,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                listOf("Código ${product.code}", product.line).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
            )
            Text(
                "Lote ${lot.lotNumber}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        ReadOnlyQuantity(
            label = "Cantidad real registrada por Producción",
            value = Formats.quantity(lot.producedQty, product.unit),
            note = "Cierre: ${Formats.recordDateTime(lot.date, lot.time)}",
        )
        FeedbackBanner(LogisticsForm.productionSummary(lot))
        fields.othersMessage?.let { ToneBanner(it, Tone.INFO) }
        SecondaryButton("Cambiar lote", onClick = actions.onChangeLot, icon = Icons.Filled.SwapHoriz)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerificationStep(
    fields: LogisticsFields,
    quantityError: String?,
    reasonError: String?,
    notesError: String?,
    actions: LogisticsActions,
    quantityFocus: FocusRequester,
    targets: LogisticsScrollTargets,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        QuantityField(
            value = fields.quantityText,
            onValueChange = actions.onQuantityChange,
            label = "Cantidad verificada que se carga",
            unit = fields.product?.unit ?: "paquetes",
            error = quantityError,
            modifier = Modifier.focusRequester(quantityFocus).testTag("quantityField"),
        )
        if (quantityError == null) FeedbackBanner(LogisticsForm.quantityFeedback(fields))
        if (LogisticsForm.hasDifference(fields)) {
            ReasonSelector(
                options = Reasons.logistics,
                selected = fields.reason,
                onSelect = actions.onReasonSelect,
                error = reasonError,
                modifier = Modifier.bringIntoViewRequester(targets.reason),
            )
        }
        OutlinedTextField(
            value = fields.notes,
            onValueChange = actions.onNotesChange,
            label = { Text("Observaciones (opcional)") },
            minLines = 3,
            isError = notesError != null,
            supportingText = {
                Row(Modifier.fillMaxWidth()) {
                    Text(notesError.orEmpty(), modifier = Modifier.weight(1f))
                    Text("${fields.notes.length}/${ProductionForm.NOTES_MAX_LENGTH}")
                }
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().bringIntoViewRequester(targets.notes).testTag("notesField"),
        )
    }
}

/** «Lotes pendientes de carga», del más antiguo al más reciente, con «Cargar» en cada uno. */
@Composable
private fun PendingSection(lots: List<Lot>, catalog: Catalog, selectedId: Long?, onPick: (Lot) -> Unit) {
    val pending = PendingLots.pending(lots)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Lotes pendientes de carga", Modifier.padding(top = 8.dp))
        if (pending.isEmpty()) {
            Text("No hay lotes pendientes de carga.", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        }
        pending.forEach { lot ->
            val product = catalog.productFor(lot.code)
            val selected = lot.id == selectedId
            AppCard(
                Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    LogisticsForm.pendingLine(lot, product),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary,
                )
                Spacer(Modifier.size(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LotStatusChips(lot, Modifier.weight(1f))
                    if (selected) {
                        Text(
                            "Seleccionado",
                            style = MaterialTheme.typography.labelLarge,
                            color = AppColors.AccentText,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    } else {
                        FilledTonalButton(
                            onClick = { onPick(lot) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = AppColors.AccentSoft,
                                contentColor = AppColors.AccentText,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = "Cargar lote ${lot.lotNumber}" },
                        ) { Text("Cargar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayShipments(
    lots: List<Lot>,
    today: LocalDate,
    catalog: Catalog,
    onDetail: (Lot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shipped = LogisticsForm.todayRecords(lots, today)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Mis registros de hoy", Modifier.padding(top = 8.dp))
        if (shipped.isEmpty()) {
            Text("Todavía no hay cargas hoy.", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        }
        shipped.forEach { lot ->
            val product = catalog.productFor(lot.code)
            LotRecordCard(
                name = product.name,
                line = LogisticsForm.recordLine(lot, product),
                lot = lot,
                onDetail = { onDetail(lot) },
            )
        }
    }
}

