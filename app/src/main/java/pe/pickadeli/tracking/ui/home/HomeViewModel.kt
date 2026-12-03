package pe.pickadeli.tracking.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.pickadeli.tracking.data.CountRepository
import pe.pickadeli.tracking.data.DemoDataRepository
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.DailyIndicators
import pe.pickadeli.tracking.domain.SampleData
import pe.pickadeli.tracking.domain.today
import java.time.Clock

class HomeViewModel(
    lotRepository: LotRepository,
    countRepository: CountRepository,
    private val demoData: DemoDataRepository,
    private val clock: Clock,
    private val catalog: Catalog,
) : ViewModel() {

    /** Indicadores del día; null si no hay ningún registro. */
    val indicators: StateFlow<DailyIndicators?> =
        combine(lotRepository.lots, countRepository.counts) { lots, counts ->
            if (lots.isEmpty() && counts.isEmpty()) null
            else DailyIndicators.compute(clock.today(), lots, counts, catalog)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)

    /** Mensajes de una sola vez para el snackbar. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun loadSampleData() {
        viewModelScope.launch {
            val data = SampleData.build(clock.today(), catalog)
            demoData.replaceAll(data.lots, data.counts)
            _messages.send("Datos de ejemplo cargados.")
        }
    }

    fun resetAll() {
        viewModelScope.launch {
            demoData.clearAll()
            _messages.send("Se borraron todos los registros.")
        }
    }
}
