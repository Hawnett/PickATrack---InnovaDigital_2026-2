package pe.pickadeli.tracking.domain

import java.time.LocalDate

/** Indicadores del día que muestra la pantalla de inicio (sección 6.1). */
data class DailyIndicators(
    val closedToday: Int,
    val pending: Int,
    /** Lotes cerrados o cargados hoy que tienen alguna diferencia. */
    val withDifferencesToday: Int,
    /** Total a producir hoy, en paquetes. */
    val toProduce: Int,
) {
    companion object {
        fun compute(
            today: LocalDate,
            lots: List<Lot>,
            counts: List<StockCount>,
            catalog: Catalog = Catalog.Default,
        ): DailyIndicators {
            val touchedToday = LotFilter(date = today)
            return DailyIndicators(
                closedToday = lots.count { it.date == today },
                pending = lots.count { it.isPending },
                withDifferencesToday = lots.count { touchedToday.matches(it, catalog) && it.hasAnyDiff },
                toProduce = KardexCalculator(catalog).summary(today, lots, counts).sumOf { it.toProduce },
            )
        }
    }
}
