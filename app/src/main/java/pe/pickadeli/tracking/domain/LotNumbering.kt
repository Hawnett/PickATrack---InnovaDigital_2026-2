package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.util.Locale

/**
 * Número de lote `L-DDMM-NNN` (sección 5.1): `NNN` es el correlativo de cierres
 * de ese día sumando todos los productos.
 */
object LotNumbering {
    fun format(date: LocalDate, sequence: Int): String =
        String.format(Locale.ROOT, "L-%02d%02d-%03d", date.dayOfMonth, date.monthValue, sequence)

    /** Siguiente número para un cierre en [date], dados los lotes ya existentes. */
    fun next(date: LocalDate, existingLots: Collection<Lot>): String =
        format(date, existingLots.count { it.date == date } + 1)
}
