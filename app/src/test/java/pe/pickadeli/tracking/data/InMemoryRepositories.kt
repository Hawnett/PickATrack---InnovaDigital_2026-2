package pe.pickadeli.tracking.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotNumbering
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.domain.StockCount

/** Repositorios en memoria para pruebas de ViewModels (mismo contrato que Room). */
class InMemoryStore : LotRepository, CountRepository, DemoDataRepository {
    private val lotState = MutableStateFlow<List<Lot>>(emptyList())
    private val countState = MutableStateFlow<List<StockCount>>(emptyList())

    override val lots: Flow<List<Lot>> = lotState
    override val counts: Flow<List<StockCount>> = countState

    override suspend fun getLot(id: Long): Lot? = lotState.value.find { it.id == id }

    override suspend fun closeLot(newLot: NewLot): Lot {
        val current = lotState.value
        val lot = Lot(
            id = (current.maxOfOrNull { it.id } ?: 0) + 1,
            code = newLot.code,
            lotNumber = LotNumbering.next(newLot.date, current),
            plannedQty = newLot.plannedQty,
            producedQty = newLot.producedQty,
            inputUsed = newLot.inputUsed,
            date = newLot.date,
            time = newLot.time,
            reason = newLot.reason,
            notes = newLot.notes,
        )
        lotState.value = current + lot
        return lot
    }

    override suspend fun confirmShipment(lotId: Long, shipment: Shipment): Lot {
        val lot = getLot(lotId) ?: throw LotNotFoundException(lotId)
        if (!lot.isPending) throw LotAlreadyShippedException(lotId)
        val updated = lot.copy(shipment = shipment)
        lotState.update { list -> list.map { if (it.id == lotId) updated else it } }
        return updated
    }

    override suspend fun saveCounts(counts: List<StockCount>): List<StockCount> {
        var next = (countState.value.maxOfOrNull { it.id } ?: 0) + 1
        val saved = counts.map { it.copy(id = next++) }
        countState.update { it + saved }
        return saved
    }

    override suspend fun replaceAll(lots: List<Lot>, counts: List<StockCount>) {
        lotState.value = lots
        countState.value = counts
    }

    override suspend fun clearAll() {
        lotState.value = emptyList()
        countState.value = emptyList()
    }
}
