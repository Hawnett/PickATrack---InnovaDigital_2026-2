package pe.pickadeli.tracking.ui.production

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.data.NewLot
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.FieldError
import pe.pickadeli.tracking.domain.FormField
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.Product
import pe.pickadeli.tracking.domain.ProductLookup
import pe.pickadeli.tracking.domain.ProductSearch
import pe.pickadeli.tracking.domain.ProductionFields
import pe.pickadeli.tracking.domain.ProductionForm
import pe.pickadeli.tracking.domain.ProductionValidation
import pe.pickadeli.tracking.domain.nowTime
import pe.pickadeli.tracking.domain.today
import java.time.Clock
import java.time.LocalDate

sealed interface ProductionEvent {
    /** Producto elegido: el foco va directo a la cantidad (sección 9). */
    data object FocusQuantity : ProductionEvent
    /** Error al guardar: llevar la vista al campo. */
    data class ShowError(val field: FormField) : ProductionEvent
    data class Saved(val lotId: Long) : ProductionEvent
    data class Message(val text: String) : ProductionEvent
}

class ProductionViewModel(
    private val lotRepository: LotRepository,
    private val clock: Clock,
    val catalog: Catalog,
) : ViewModel() {

    /** Texto del formulario. Estado de Compose para que los campos de texto respondan sin retraso. */
    var fields by mutableStateOf(ProductionFields())
        private set

    /** Error al buscar el código (bajo el campo de código). */
    var lookupError by mutableStateOf<String?>(null)
        private set

    /** Primer error de la última vez que se pulsó «Guardar cierre». */
    var saveError by mutableStateOf<FieldError?>(null)
        private set

    var isSaving by mutableStateOf(false)
        private set

    val lots: StateFlow<List<Lot>> =
        lotRepository.lots.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = Channel<ProductionEvent>(Channel.BUFFERED)
    val events: Flow<ProductionEvent> = _events.receiveAsFlow()

    fun today(): LocalDate = clock.today()

    private fun edit(field: FormField, change: (ProductionFields) -> ProductionFields) {
        fields = change(fields)
        if (saveError?.field == field) saveError = null
    }

    fun onCodeChange(text: String) {
        edit(FormField.PRODUCT) { it.copy(codeText = text) }
        lookupError = null
    }

    /** «Buscar» o lectura del QR. */
    fun search(raw: String = fields.codeText) {
        when (val result = ProductSearch.lookup(raw, catalog)) {
            is ProductLookup.Found -> selectProduct(result.product)
            is ProductLookup.NotFound -> {
                fields = fields.copy(codeText = raw)
                lookupError = result.message
            }
        }
    }

    private fun selectProduct(product: Product) {
        fields = fields.copy(product = product, codeText = product.code)
        lookupError = null
        if (saveError?.field == FormField.PRODUCT) saveError = null
        _events.trySend(ProductionEvent.FocusQuantity)
    }

    /** «Cambiar producto»: vuelve al paso 1. Las observaciones se conservan; lo demás depende del producto. */
    fun changeProduct() {
        fields = ProductionFields(notes = fields.notes)
        lookupError = null
        saveError = null
    }

    fun onQuantityChange(text: String) = edit(FormField.QUANTITY) { it.copy(quantityText = text) }

    fun onReasonSelect(reason: String) {
        edit(FormField.REASON) { it.copy(reason = reason) }
        // Elegir otro motivo puede resolver el error de «Otro» sin observaciones.
        if (saveError?.field == FormField.NOTES) saveError = null
    }

    fun onInputUsedChange(text: String) = edit(FormField.INPUT_USED) { it.copy(inputUsedText = text) }

    fun onNotesChange(text: String) =
        edit(FormField.NOTES) { it.copy(notes = text.take(ProductionForm.NOTES_MAX_LENGTH)) }

    fun save() {
        if (isSaving) return
        when (val result = ProductionForm.validate(fields, catalog)) {
            is ProductionValidation.Invalid -> {
                val found = result.product
                if (fields.product == null && found != null) {
                    fields = fields.copy(product = found, codeText = found.code)
                    lookupError = null
                }
                if (result.error.field == FormField.PRODUCT) lookupError = result.error.message
                saveError = result.error
                _events.trySend(ProductionEvent.ShowError(result.error.field))
            }
            is ProductionValidation.Valid -> {
                val draft = result.draft
                isSaving = true
                saveError = null
                viewModelScope.launch {
                    try {
                        val lot = lotRepository.closeLot(
                            NewLot(
                                code = draft.product.code,
                                plannedQty = draft.product.plannedPerLot,
                                producedQty = draft.producedQty,
                                inputUsed = draft.inputUsed,
                                date = clock.today(),
                                time = clock.nowTime(),
                                reason = draft.reason,
                                notes = draft.notes,
                            )
                        )
                        fields = ProductionFields()
                        lookupError = null
                        _events.send(ProductionEvent.Saved(lot.id))
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        _events.send(ProductionEvent.Message("No se pudo guardar el cierre. Intente de nuevo."))
                    } finally {
                        isSaving = false
                    }
                }
            }
        }
    }
}
