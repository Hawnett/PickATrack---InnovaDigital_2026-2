package pe.pickadeli.tracking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LotDao {
    @Query("SELECT * FROM lots ORDER BY id")
    fun observeAll(): Flow<List<LotEntity>>

    @Query("SELECT * FROM lots WHERE id = :id")
    suspend fun getById(id: Long): LotEntity?

    @Query("SELECT COUNT(*) FROM lots WHERE closeDate = :epochDay")
    suspend fun countByCloseDate(epochDay: Long): Int

    @Insert
    suspend fun insert(lot: LotEntity): Long

    @Insert
    suspend fun insertAll(lots: List<LotEntity>)

    /** Solo actualiza si el lote sigue pendiente; devuelve las filas afectadas (0 o 1). */
    @Query(
        """
        UPDATE lots SET shippedQty = :qty, shipDate = :date, shipTime = :time,
            shipReason = :reason, shipNotes = :notes
        WHERE id = :id AND shippedQty IS NULL
        """
    )
    suspend fun confirmShipment(id: Long, qty: Int, date: Long, time: Int, reason: String, notes: String): Int

    @Query("DELETE FROM lots")
    suspend fun deleteAll()
}

@Dao
interface StockCountDao {
    @Query("SELECT * FROM stock_counts ORDER BY id")
    fun observeAll(): Flow<List<StockCountEntity>>

    @Insert
    suspend fun insertAll(counts: List<StockCountEntity>): List<Long>

    @Query("DELETE FROM stock_counts")
    suspend fun deleteAll()
}
