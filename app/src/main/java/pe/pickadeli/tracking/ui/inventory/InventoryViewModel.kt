package pe.pickadeli.tracking.ui.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.pickadeli.tracking.data.CountRepository
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.CountValidation
import pe.pickadeli.tracking.domain.KardexCalculator
import pe.pickadeli.tracking.domain.KardexDay
import pe.pickadeli.tracking.domain.ProductLookup
import pe.pickadeli.tracking.domain.ProductSearch
import pe.pickadeli.tracking.domain.ProductionForm
import pe.pickadeli.tracking.domain.StockCountForm
import pe.pickadeli.tracking.domain.nowTime
import pe.pickadeli.tracking.domain.today
import java.time.Clock
import java.time.LocalDate

/** Resumen del día elegido y stock de hoy (para el conteo). */
data class InventoryState(
    val date: LocalDate,
    val today: LocalDate,
    val summary: List<KardexDay>,
    /** Stock final de hoy por código: «Según sistema». */
    val todayStock: Map<String, Int>,
)

sealed interface InventoryEvent {
    /** Llevar la vista a la fila de ese producto y enfocar su campo «Contado». */
    data class FocusCount(val code: String) : InventoryEvent
    /** Error al guardar: fila con el error (o null = el formulario). */
    data class ShowError(val code: String?) : InventoryEvent
    data class Saved(val countIds: List<Long>) : InventoryEvent
    data class Message(val text: String) : InventoryEvent
}

class InventoryViewModel(
    private val lotRepository: LotRepository,
    private val countRepository: CountRepository,
    private val clock: Clock,
    val catalog: Catalog,
) : ViewModel() {
    private val kardex = KardexCalculator(catalog)
    private val selectedDate = MutableStateFlow(clock.today())
    val date: StateFlow<LocalDate> = selectedDate.asStateFlow()

    val state: StateFlow<InventoryState?> =
        combine(lotRepository.lots, countRepository.counts, selectedDate) { lots, counts, date ->
            val today = clock.today()
            val todaySummary = kardex.summary(today, lots, counts)
            InventoryState(
                date = date,
                today = today,
                summary = if (date == today) todaySummary else kardex.summary(date, lots, counts),
                todayStock = todaySummary.associate { it.product.code to it.finalStock },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Texto de «Contado» por código de producto. */
    val countTexts = mutableStateMapOf<String, String>()

    var notes by mutableStateOf("")
        private set

    /** Código escrito para ir a una fila del conteo. */
    var codeText by mutableStateOf("")
        private set

    var lookupError by mutableStateOf<String?>(null)
        private set

    /** Fila resaltada tras escanear o escribir su código. */
    var highlighted by mutableStateOf<String?>(null)
        private set

    /** Error al guardar: [CountError.code] null = del formulario completo. */
    var saveError by mutableStateOf<CountError?>(null)
        private set

    var isSaving by mutableStateOf(false)
        private set

    private val _events = Channel<InventoryEvent>(Channel.BUFFERED)
    val events: Flow<InventoryEvent> = _events.receiveAsFlow()

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun goToday() = selectDate(clock.today())

    fun previousDay() = selectDate(selectedDate.value.minusDays(1))

    fun nextDay() = selectDate(selectedDate.value.plusDays(1))

    fun onCountChange(code: String, text: String) {
        countTexts[code] = text
        if (saveError?.code == code || (saveError?.code == null && text.isNotBlank())) saveError = null
    }

    fun onNotesChange(text: String) {
        notes = text.take(ProductionForm.NOTES_MAX_LENGTH)
    }

    fun onCodeChange(text: String) {
        codeText = text
        lookupError = null
    }

    /** Escanear o escribir un código lleva a la fila de ese producto. */
    fun search(raw: String = codeText) {
        when (val result = ProductSearch.lookup(raw, catalog)) {
            is ProductLookup.Found -> {
                codeText = ""
                lookupError = null
                highlighted = result.product.code
                _events.trySend(InventoryEvent.FocusCount(result.product.code))
            }
            is ProductLookup.NotFound -> {
                codeText = raw
                lookupError = result.message
            }
        }
    }

    fun save() {
        if (isSaving) return
        when (val result = StockCountForm.validate(countTexts, catalog.products)) {
            is CountValidation.Invalid -> {
                saveError = CountError(result.code, result.message)
                _events.trySend(InventoryEvent.ShowError(result.code))
            }
            is CountValidation.Valid -> {
                isSaving = true
                saveError = null
                viewModelScope.launch {
                    try {
                        // systemQty = stock final de hoy en el momento de guardar (sección 5.8).
                        val today = clock.today()
                        val lots = lotRepository.lots.first()
                        val counts = countRepository.counts.first()
                        val toSave = StockCountForm.build(
                            result.entries,
                            systemQty = { kardex.day(it, today, lots, counts).finalStock },
                            today = today,
                            time = clock.nowTime(),
                            notes = notes,
                        )
                        val saved = countRepository.saveCounts(toSave)
                        countTexts.clear()
                        notes = ""
                        highlighted = null
                        _events.send(InventoryEvent.Saved(saved.map { it.id }))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _events.send(InventoryEvent.Message("No se pudo guardar el conteo. Intente de nuevo."))
                    } finally {
                        isSaving = false
                    }
                }
            }
        }
    }
}

data class CountError(val code: String?, val message: String)
