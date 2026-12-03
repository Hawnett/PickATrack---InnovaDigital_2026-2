package pe.pickadeli.tracking.ui.production

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.FieldError
import pe.pickadeli.tracking.domain.Formats
import pe.pickadeli.tracking.domain.FormField
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotNumbering
import pe.pickadeli.tracking.domain.ProductionFields
import pe.pickadeli.tracking.domain.ProductionForm
import pe.pickadeli.tracking.domain.Reasons
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.AppViewModelProvider
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.ErrorBanner
import pe.pickadeli.tracking.ui.components.ExpandableHelp
import pe.pickadeli.tracking.ui.components.FeedbackBanner
import pe.pickadeli.tracking.ui.components.LotDetailSheet
import pe.pickadeli.tracking.ui.components.LotRecordCard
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
import pe.pickadeli.tracking.ui.theme.colors
import java.time.LocalDate

const val PRODUCTION_TITLE = "Producción · Cerrar lote"

/**
 * Pantalla de Producción conectada a su ViewModel.
 *
 * @param showRecords true cuando se vuelve desde la confirmación con «Ver mis registros de hoy».
 */
@Composable
fun ProductionRoute(
    onHome: () -> Unit,
    onSaved: (lotId: Long) -> Unit,
    onScan: (() -> Unit)? = null,
    scanReturn: ScanReturn = ScanReturn(),
    showRecords: Boolean = false,
    onRecordsShown: () -> Unit = {},
    viewModel: ProductionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val lots by viewModel.lots.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val quantityFocus = remember { FocusRequester() }
    val codeFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val targets = remember { ProductionScrollTargets() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ProductionEvent.FocusQuantity -> runCatching { quantityFocus.requestFocus() }
                is ProductionEvent.ShowError -> {
                    targets.requesterFor(event.field).bringIntoView()
                    if (event.field == FormField.QUANTITY) runCatching { quantityFocus.requestFocus() }
                }
                is ProductionEvent.Saved -> {
                    scroll.scrollTo(0)
                    onSaved(event.lotId)
                }
                is ProductionEvent.Message -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }
    // Vuelta del escáner: con un código se busca el producto; con «Escribir el código», foco al campo.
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

    ProductionScreen(
        fields = viewModel.fields,
        lots = lots,
        today = viewModel.today(),
        catalog = viewModel.catalog,
        lookupError = viewModel.lookupError,
        saveError = viewModel.saveError,
        isSaving = viewModel.isSaving,
        actions = ProductionActions(
            onCodeChange = viewModel::onCodeChange,
            onSearch = { viewModel.search() },
            onScan = onScan,
            onChangeProduct = viewModel::changeProduct,
            onQuantityChange = viewModel::onQuantityChange,
            onReasonSelect = viewModel::onReasonSelect,
            onInputUsedChange = viewModel::onInputUsedChange,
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

data class ProductionActions(
    val onCodeChange: (String) -> Unit,
    val onSearch: () -> Unit,
    /** null si no hay escáner disponible (vistas previas): el botón queda deshabilitado. */
    val onScan: (() -> Unit)?,
    val onChangeProduct: () -> Unit,
    val onQuantityChange: (String) -> Unit,
    val onReasonSelect: (String) -> Unit,
    val onInputUsedChange: (String) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onSave: () -> Unit,
    val onHome: () -> Unit,
)

/** Puntos de la pantalla a los que se lleva la vista (errores y «Mis registros de hoy»). */
@OptIn(ExperimentalFoundationApi::class)
class ProductionScrollTargets {
    val product = BringIntoViewRequester()
    val quantity = BringIntoViewRequester()
    val reason = BringIntoViewRequester()
    val details = BringIntoViewRequester()
    val notes = BringIntoViewRequester()
    val records = BringIntoViewRequester()

    fun requesterFor(field: FormField) = when (field) {
        FormField.PRODUCT -> product
        FormField.QUANTITY -> quantity
        FormField.REASON -> reason
        FormField.INPUT_USED -> details
        FormField.NOTES -> notes
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProductionScreen(
    fields: ProductionFields,
    lots: List<Lot>,
    today: LocalDate,
    catalog: Catalog,
    lookupError: String?,
    saveError: FieldError?,
    isSaving: Boolean,
    actions: ProductionActions,
    quantityFocus: FocusRequester = remember { FocusRequester() },
    codeFocus: FocusRequester = remember { FocusRequester() },
    scroll: androidx.compose.foundation.ScrollState = rememberScrollState(),
    targets: ProductionScrollTargets = remember { ProductionScrollTargets() },
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var detailLotId by rememberSaveable { mutableStateOf<Long?>(null) }
    val steps = ProductionForm.steps(fields)
    val errorFor = { field: FormField -> saveError?.message?.takeIf { saveError.field == field } }

    RoleScaffold(title = PRODUCTION_TITLE, onHome = actions.onHome, snackbarHostState = snackbarHostState) { padding ->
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
            AppCard(Modifier.fillMaxWidth().bringIntoViewRequester(targets.product)) {
                StepHeader(1, "Producto", steps.product)
                Spacer(Modifier.size(12.dp))
                ProductStep(fields, lots, today, lookupError, actions, codeFocus)
            }
            AppCard(Modifier.fillMaxWidth().bringIntoViewRequester(targets.quantity)) {
                StepHeader(2, "Cantidades", steps.quantities)
                Spacer(Modifier.size(12.dp))
                QuantitiesStep(fields, errorFor(FormField.QUANTITY), errorFor(FormField.REASON), actions, quantityFocus, targets)
            }
            AppCard(Modifier.fillMaxWidth().bringIntoViewRequester(targets.details)) {
                StepHeader(3, "Detalles", steps.details, optional = true)
                Spacer(Modifier.size(12.dp))
                DetailsStep(fields, errorFor(FormField.INPUT_USED), errorFor(FormField.NOTES), actions, targets)
            }

            if (saveError != null) ErrorBanner(saveError.message)
            PrimaryButton(
                text = if (isSaving) "Guardando…" else "Guardar cierre",
                onClick = actions.onSave,
                icon = Icons.Filled.Save,
                enabled = !isSaving,
            )

            TodayRecords(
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
private fun ProductStep(
    fields: ProductionFields,
    lots: List<Lot>,
    today: LocalDate,
    lookupError: String?,
    actions: ProductionActions,
    codeFocus: FocusRequester,
) {
    val product = fields.product
    if (product == null) {
        ScanBlock(
            codeText = fields.codeText,
            onCodeChange = actions.onCodeChange,
            onSearch = actions.onSearch,
            onScan = actions.onScan,
            error = lookupError,
            codeFocus = codeFocus,
        )
    } else {
        val closedToday = ProductionForm.closedToday(product.code, today, lots)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "Código ${product.code} · ${product.line}",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
            )
            Spacer(Modifier.size(4.dp))
            ReadOnlyQuantity(
                label = "Lote asignado",
                value = LotNumbering.next(today, lots),
                note = null,
            )
        }
        ProductionForm.closedTodayMessage(closedToday)?.let {
            Spacer(Modifier.size(8.dp))
            ToneBanner(it, Tone.INFO)
        }
        Spacer(Modifier.size(8.dp))
        SecondaryButton("Cambiar producto", onClick = actions.onChangeProduct, icon = Icons.Filled.SwapHoriz)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuantitiesStep(
    fields: ProductionFields,
    quantityError: String?,
    reasonError: String?,
    actions: ProductionActions,
    quantityFocus: FocusRequester,
    targets: ProductionScrollTargets,
) {
    val product = fields.product
    val unit = product?.unit ?: "paquetes"
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReadOnlyQuantity(
            label = "Cantidad esperada (plan)",
            value = product?.let { Formats.quantity(it.plannedPerLot, it.unit) } ?: "—",
            note = "La pone el sistema",
        )
        QuantityField(
            value = fields.quantityText,
            onValueChange = actions.onQuantityChange,
            label = "Cantidad real entregada",
            unit = unit,
            error = quantityError,
            modifier = Modifier.focusRequester(quantityFocus).testTag("quantityField"),
        )
        ProductionForm.progressPercent(fields)?.let { percent ->
            val over = percent != 100
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { (percent / 100f).coerceIn(0f, 1f) },
                    color = if (over) Tone.WARNING.colors().text else Tone.OK.colors().text,
                    trackColor = AppColors.Border,
                    modifier = Modifier.weight(1f).heightIn(min = 8.dp).clearAndSetSemantics {},
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    "${Formats.percent(percent)} del plan",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(ProductionForm.quantityHelp(product), style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        ExpandableHelp("¿Qué diferencia hay entre esperada y real?", ProductionForm.DIFFERENCE_HELP)
        // El aviso «inválido» en vivo ya lo cubre el error de guardar cuando lo hay.
        if (quantityError == null) FeedbackBanner(ProductionForm.quantityFeedback(fields))
        if (ProductionForm.hasDifference(fields)) {
            ReasonSelector(
                options = Reasons.production,
                selected = fields.reason,
                onSelect = actions.onReasonSelect,
                error = reasonError,
                modifier = Modifier.bringIntoViewRequester(targets.reason),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailsStep(
    fields: ProductionFields,
    inputError: String?,
    notesError: String?,
    actions: ProductionActions,
    targets: ProductionScrollTargets,
) {
    val liveInputInvalid = ProductionForm.inputUsedInvalid(fields)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = fields.inputUsedText,
            onValueChange = actions.onInputUsedChange,
            label = { Text(ProductionForm.inputUsedLabel(fields.product)) },
            suffix = fields.product?.let { { Text(it.inputUnit) } },
            singleLine = true,
            isError = inputError != null || liveInputInvalid,
            supportingText = {
                val text = inputError
                    ?: if (liveInputInvalid) ProductionForm.INPUT_USED_INVALID else ProductionForm.yieldText(fields)
                if (text != null) Text(text)
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            textStyle = MaterialTheme.typography.titleLarge,
            modifier = Modifier.fillMaxWidth().testTag("inputUsedField"),
        )
        OutlinedTextField(
            value = fields.notes,
            onValueChange = actions.onNotesChange,
            label = { Text("Observaciones") },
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

@Composable
private fun TodayRecords(
    lots: List<Lot>,
    today: LocalDate,
    catalog: Catalog,
    onDetail: (Lot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayLots = ProductionForm.todayRecords(lots, today)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Mis registros de hoy", Modifier.padding(top = 8.dp))
        if (todayLots.isEmpty()) {
            Text("Todavía no hay cierres hoy.", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        }
        todayLots.forEach { lot ->
            val product = catalog.productFor(lot.code)
            LotRecordCard(
                name = product.name,
                line = ProductionForm.recordLine(lot, product),
                lot = lot,
                onDetail = { onDetail(lot) },
            )
        }
    }
}
