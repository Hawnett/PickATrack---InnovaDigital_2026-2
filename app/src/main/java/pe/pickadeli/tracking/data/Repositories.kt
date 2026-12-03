package pe.pickadeli.tracking.data

import kotlinx.coroutines.flow.Flow
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.Shipment
import pe.pickadeli.tracking.domain.StockCount
import java.time.LocalDate
import java.time.LocalTime

/*
 * Interfaces de la capa de datos (sección 2). En v1 se implementan con Room, en el
 * dispositivo. El backend compartido entre dispositivos es una decisión abierta
 * (sección 14): para enchufarlo basta con otra implementación de estas interfaces,
 * sin tocar la UI ni la lógica de dominio.
 */

/** Datos de un cierre nuevo; el número de lote lo asigna el repositorio. */
data class NewLot(
    val code: String,
    val plannedQty: Int,
    val producedQty: Int,
    val inputUsed: Double?,
    val date: LocalDate,
    val time: LocalTime,
    val reason: String,
    val notes: String,
)

class LotAlreadyShippedException(lotId: Long) :
    IllegalStateException("El lote $lotId ya tiene la carga confirmada.")

class LotNotFoundException(lotId: Long) : NoSuchElementException("No existe el lote $lotId.")

interface LotRepository {
    /** Todos los lotes, en orden de registro. Emite de nuevo con cada cambio. */
    val lots: Flow<List<Lot>>

    suspend fun getLot(id: Long): Lot?

    /**
     * Crea el lote y le asigna el número `L-DDMM-NNN` de forma atómica
     * (con un backend, esto debería resolverlo el servidor).
     */
    suspend fun closeLot(newLot: NewLot): Lot

    /**
     * Confirma la carga de un lote pendiente.
     * @throws LotAlreadyShippedException si el lote ya estaba cargado.
     * @throws LotNotFoundException si el lote no existe.
     */
    suspend fun confirmShipment(lotId: Long, shipment: Shipment): Lot
}

interface CountRepository {
    /** Todos los conteos, en orden de registro. */
    val counts: Flow<List<StockCount>>

    /** Guarda los conteos (ids en 0) y los devuelve con su id asignado. */
    suspend fun saveCounts(counts: List<StockCount>): List<StockCount>
}

/** Herramientas de demo de la pantalla de inicio. */
interface DemoDataRepository {
    /** Reemplaza todo por [lots] y [counts], conservando sus ids. */
    suspend fun replaceAll(lots: List<Lot>, counts: List<StockCount>)

    /** Borra todos los registros. */
    suspend fun clearAll()
}
