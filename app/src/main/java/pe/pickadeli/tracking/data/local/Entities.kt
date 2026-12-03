package pe.pickadeli.tracking.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Fila de la tabla `lots`. Las fechas se guardan como epochDay y las horas como
 * segundos del día, para que se ordenen y filtren directo en SQL.
 * Los campos `ship*` son null mientras el lote está pendiente de carga.
 */
@Entity(tableName = "lots", indices = [Index("closeDate"), Index("code")])
data class LotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val lotNumber: String,
    val plannedQty: Int,
    val producedQty: Int,
    val inputUsed: Double?,
    val closeDate: Long,
    val closeTime: Int,
    val reason: String,
    val notes: String,
    val shippedQty: Int? = null,
    val shipDate: Long? = null,
    val shipTime: Int? = null,
    val shipReason: String? = null,
    val shipNotes: String? = null,
)

@Entity(tableName = "stock_counts", indices = [Index("countDate")])
data class StockCountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val countDate: Long,
    val countTime: Int,
    val countedQty: Int,
    val systemQty: Int,
    val notes: String,
)
