package pe.pickadeli.tracking.ui.confirmation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import pe.pickadeli.tracking.data.CountRepository
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.ConfirmationContent
import pe.pickadeli.tracking.domain.Confirmations
import pe.pickadeli.tracking.domain.CountConfirmations
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.Product

/** Confirmación de un registro sobre un lote; el id llega como argumento de navegación. */
abstract class LotConfirmationViewModel(
    savedStateHandle: SavedStateHandle,
    lotRepository: LotRepository,
    catalog: Catalog,
    build: (Lot, Product) -> ConfirmationContent?,
) : ViewModel() {
    private val lotId: Long = checkNotNull(savedStateHandle[LOT_ID]) { "Falta el id del lote" }

    val content: StateFlow<ConfirmationContent?> = lotRepository.lots
        .map { lots -> lots.find { it.id == lotId }?.let { build(it, catalog.productFor(it.code)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        const val LOT_ID = "lotId"
    }
}

/** Confirmación de un cierre de Producción. */
class LotClosedViewModel(savedStateHandle: SavedStateHandle, lotRepository: LotRepository, catalog: Catalog) :
    LotConfirmationViewModel(savedStateHandle, lotRepository, catalog, Confirmations::lotClosed) {
    companion object {
        const val LOT_ID = LotConfirmationViewModel.LOT_ID
    }
}

/** Confirmación de una carga de Logística. */
class ShipmentConfirmedViewModel(savedStateHandle: SavedStateHandle, lotRepository: LotRepository, catalog: Catalog) :
    LotConfirmationViewModel(
        savedStateHandle, lotRepository, catalog,
        { lot, product -> if (lot.shipment != null) Confirmations.shipmentConfirmed(lot, product) else null },
    )

/** Confirmación de un conteo; los ids de los conteos guardados llegan como «1,2,3». */
class CountSavedViewModel(savedStateHandle: SavedStateHandle, countRepository: CountRepository, catalog: Catalog) : ViewModel() {
    private val ids: Set<Long> = checkNotNull(savedStateHandle.get<String>(COUNT_IDS)) { "Faltan los conteos" }
        .split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()

    val content: StateFlow<ConfirmationContent?> = countRepository.counts
        .map { counts -> counts.filter { it.id in ids }.takeIf { it.isNotEmpty() }?.let { CountConfirmations.countSaved(it, catalog) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        const val COUNT_IDS = "countIds"

        fun encode(ids: List<Long>): String = ids.joinToString(",")
    }
}
