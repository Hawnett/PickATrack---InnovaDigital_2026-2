package pe.pickadeli.tracking.ui.logistics

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.pickadeli.tracking.data.LotAlreadyShippedException
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.FieldError
import pe.pickadeli.tracking.domain.FormField
import pe.pickadeli.tracking.domain.LogisticsFields
import pe.pickadeli.tracking.domain.LogisticsForm
import pe.pickadeli.tracking.domain.LogisticsValidation
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotLookup
import pe.pickadeli.tracking.domain.ProductionForm
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.domain.nowTime
import pe.pickadeli.tracking.domain.today
import java.time.Clock
import java.time.LocalDate

sealed interface LogisticsEvent {
    /** Lote elegido: el foco va directo a la cantidad verificada. */
    data object FocusQuantity : LogisticsEvent
    /** Error al confirmar: llevar la vista al campo. */
    data class ShowError(val field: FormField) : LogisticsEvent
    data class Saved(val lotId: Long) : LogisticsEvent
    data class Message(val text: String) : LogisticsEvent
}

class LogisticsViewModel(
    private val lotRepository: LotRepository,
    private val clock: Clock,
    val catalog: Catalog,
) : ViewModel() {

    var fields by mutableStateOf(LogisticsFields())
        private set

    /** Error al buscar el código (bajo el campo de código). */
    var lookupError by mutableStateOf<String?>(null)
        private set

    /** Primer error de la última vez que se pulsó «Confirmar carga». */
    var saveError by mutableStateOf<FieldError?>(null)
        private set

    var isSaving by mutableStateOf(false)
        private set

    val lots: StateFlow<List<Lot>> =
        lotRepository.lots.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = Channel<LogisticsEvent>(Channel.BUFFERED)
    val events: Flow<LogisticsEvent> = _events.receiveAsFlow()

    fun today(): LocalDate = clock.today()

    /** Lotes actuales, leídos del repositorio (no depende de que la pantalla esté suscrita). */
    private suspend fun currentLots(): List<Lot> = lotRepository.lots.first()

    private fun edit(field: FormField, change: (LogisticsFields) -> LogisticsFields) {
        fields = change(fields)
        if (saveError?.field == field) saveError = null
    }

    fun onCodeChange(text: String) {
        edit(FormField.PRODUCT) { it.copy(codeText = text) }
        lookupError = null
    }

    /** «Buscar» o lectura del QR: toma el lote pendiente más antiguo del producto. */
    fun search(raw: String = fields.codeText) {
        viewModelScope.launch {
            when (val result = LogisticsForm.lookup(raw, catalog, currentLots())) {
                is LotLookup.Found -> select(result)
                is LotLookup.NotFound -> {
                    fields = fields.copy(codeText = raw)
                    lookupError = result.message
                }
            }
        }
    }

    /** «Cargar» en la lista de pendientes: ese lote, sin el aviso de «se muestra el más antiguo». */
    fun pickLot(lot: Lot) {
        select(LotLookup.Found(lot, catalog.productFor(lot.code), othersMessage = null))
    }

    private fun select(found: LotLookup.Found) {
        val changed = fields.lot?.id != found.lot.id
        fields = fields.copy(
            codeText = found.product.code,
            lot = found.lot,
            product = found.product,
            othersMessage = found.othersMessage,
            // La cantidad y el motivo se comparan con el lote: si cambia de lote, se vuelven a escribir.
            quantityText = if (changed) "" else fields.quantityText,
            reason = if (changed) "" else fields.reason,
        )
        lookupError = null
        saveError = null
        _events.trySend(LogisticsEvent.FocusQuantity)
    }

    /** «Cambiar lote»: vuelve al paso 1. Las observaciones se conservan. */
    fun changeLot() {
        fields = LogisticsFields(notes = fields.notes)
        lookupError = null
        saveError = null
    }

    fun onQuantityChange(text: String) = edit(FormField.QUANTITY) { it.copy(quantityText = text) }

    fun onReasonSelect(reason: String) {
        edit(FormField.REASON) { it.copy(reason = reason) }
        if (saveError?.field == FormField.NOTES) saveError = null
    }

    fun onNotesChange(text: String) =
        edit(FormField.NOTES) { it.copy(notes = text.take(ProductionForm.NOTES_MAX_LENGTH)) }

    fun save() {
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            try {
                when (val result = LogisticsForm.validate(fields, catalog, currentLots())) {
                    is LogisticsValidation.Invalid -> {
                        result.found?.let { found ->
                            fields = fields.copy(
                                codeText = found.product.code,
                                lot = found.lot,
                                product = found.product,
                                othersMessage = found.othersMessage,
                            )
                            lookupError = null
                        }
                        if (result.error.field == FormField.PRODUCT) lookupError = result.error.message
                        saveError = result.error
                        _events.send(LogisticsEvent.ShowError(result.error.field))
                    }
                    is LogisticsValidation.Valid -> confirm(result)
                }
            } finally {
                isSaving = false
            }
        }
    }

    private suspend fun confirm(result: LogisticsValidation.Valid) {
        val draft = result.draft
        saveError = null
        try {
            val lot = lotRepository.confirmShipment(
                draft.lot.id,
                Shipment(draft.shippedQty, clock.today(), clock.nowTime(), draft.reason, draft.notes),
            )
            fields = LogisticsFields()
            lookupError = null
            _events.send(LogisticsEvent.Saved(lot.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: LotAlreadyShippedException) {
            // Otro registro ya confirmó este lote (p. ej. se pulsó dos veces o con un backend compartido).
            fields = LogisticsFields(notes = fields.notes)
            lookupError = null
            saveError = FieldError(FormField.PRODUCT, LogisticsForm.ALREADY_SHIPPED)
            _events.send(LogisticsEvent.ShowError(FormField.PRODUCT))
        } catch (e: Exception) {
            _events.send(LogisticsEvent.Message("No se pudo confirmar la carga. Intente de nuevo."))
        }
    }
}
