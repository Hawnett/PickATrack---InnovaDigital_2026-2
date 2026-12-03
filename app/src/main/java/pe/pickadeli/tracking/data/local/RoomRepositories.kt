package pe.pickadeli.tracking.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pe.pickadeli.tracking.data.CountRepository
import pe.pickadeli.tracking.data.DemoDataRepository
import pe.pickadeli.tracking.data.LotAlreadyShippedException
import pe.pickadeli.tracking.data.LotNotFoundException
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.data.NewLot
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotNumbering
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.domain.StockCount

class RoomLotRepository(private val db: AppDatabase) : LotRepository {
    private val dao = db.lotDao()

    override val lots: Flow<List<Lot>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getLot(id: Long): Lot? = dao.getById(id)?.toDomain()

    override suspend fun closeLot(newLot: NewLot): Lot = db.withTransaction {
        val sequence = dao.countByCloseDate(newLot.date.toDb()) + 1
        val lot = Lot(
            code = newLot.code,
            lotNumber = LotNumbering.format(newLot.date, sequence),
            plannedQty = newLot.plannedQty,
            producedQty = newLot.producedQty,
            inputUsed = newLot.inputUsed,
            date = newLot.date,
            time = newLot.time,
            reason = newLot.reason,
            notes = newLot.notes,
        )
        lot.copy(id = dao.insert(lot.toEntity()))
    }

    override suspend fun confirmShipment(lotId: Long, shipment: Shipment): Lot = db.withTransaction {
        val updated = dao.confirmShipment(
            id = lotId,
            qty = shipment.shippedQty,
            date = shipment.date.toDb(),
            time = shipment.time.toDb(),
            reason = shipment.reason,
            notes = shipment.notes,
        )
        val lot = dao.getById(lotId)?.toDomain() ?: throw LotNotFoundException(lotId)
        if (updated == 0) throw LotAlreadyShippedException(lotId)
        lot
    }
}

class RoomCountRepository(db: AppDatabase) : CountRepository {
    private val dao = db.stockCountDao()

    override val counts: Flow<List<StockCount>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun saveCounts(counts: List<StockCount>): List<StockCount> {
        val ids = dao.insertAll(counts.map { it.toEntity() })
        return counts.zip(ids) { count, id -> count.copy(id = id) }
    }
}

class RoomDemoDataRepository(private val db: AppDatabase) : DemoDataRepository {
    override suspend fun replaceAll(lots: List<Lot>, counts: List<StockCount>) = db.withTransaction {
        db.lotDao().deleteAll()
        db.stockCountDao().deleteAll()
        db.lotDao().insertAll(lots.map { it.toEntity() })
        db.stockCountDao().insertAll(counts.map { it.toEntity() })
        Unit
    }

    override suspend fun clearAll() = db.withTransaction {
        db.lotDao().deleteAll()
        db.stockCountDao().deleteAll()
    }
}
