package pe.pickadeli.tracking.ui.admin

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
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.domain.AdminRecords
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.CsvExport
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotFilter
import pe.pickadeli.tracking.domain.LotQueries
import pe.pickadeli.tracking.domain.StatusFilter
import pe.pickadeli.tracking.domain.today
import java.time.Clock
import java.time.LocalDate

sealed interface AdminEvent {
    /** Archivo CSV listo para compartir con el menú del sistema. */
    data class Share(val file: CsvExport.File) : AdminEvent
    data class Message(val text: String) : AdminEvent
}

class AdminViewModel(
    private val lotRepository: LotRepository,
    private val clock: Clock,
    val catalog: Catalog,
) : ViewModel() {

    val lots: StateFlow<List<Lot>> =
        lotRepository.lots.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Filtros activos. Viven en el ViewModel, así se conservan al abrir un detalle
     * o el kárdex y volver (sección 6.6).
     */
    var filter by mutableStateOf(LotFilter())
        private set

    private val _events = Channel<AdminEvent>(Channel.BUFFERED)
    val events: Flow<AdminEvent> = _events.receiveAsFlow()

    fun today(): LocalDate = clock.today()

    /** Lotes filtrados, del más reciente al más antiguo. */
    fun results(all: List<Lot>): List<Lot> = LotQueries.filter(all, filter, catalog)

    fun onDate(date: LocalDate?) {
        filter = filter.copy(date = date)
    }

    fun onToday() = onDate(clock.today())

    fun onQuery(text: String) {
        filter = filter.copy(query = text)
    }

    /** Lectura del escáner: el código leído pasa al buscador. */
    fun onScanned(code: String) = onQuery(Catalog.normalizeCode(code))

    fun onProduct(code: String?) {
        filter = filter.copy(productCode = code)
    }

    fun onStatus(status: StatusFilter) {
        filter = filter.copy(status = status)
    }

    fun clearFilters() {
        filter = LotFilter()
    }

    /** Exporta lo filtrado; si no hay nada, avisa. */
    fun exportCsv() {
        viewModelScope.launch {
            try {
                val filtered = results(lotRepository.lots.first())
                when (val export = AdminRecords.export(filtered, catalog, clock.today())) {
                    is CsvExport.File -> _events.send(AdminEvent.Share(export))
                    is CsvExport.Nothing -> _events.send(AdminEvent.Message(export.message))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(AdminEvent.Message(EXPORT_FAILED))
            }
        }
    }

    companion object {
        const val EXPORT_FAILED = "No se pudo exportar. Intente de nuevo."
    }
}
