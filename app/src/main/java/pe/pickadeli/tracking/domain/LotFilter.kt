package pe.pickadeli.tracking.domain

import java.time.LocalDate
import java.util.Locale

enum class StatusFilter(val label: String) {
    ALL("Todos"),
    PENDING("Pendiente de carga"),
    SHIPPED("Cargado"),
    WITH_DIFFERENCES("Con diferencias"),
    SHIPPED_NO_DIFFERENCES("Cargado sin diferencias");

    fun matches(lot: Lot): Boolean = when (this) {
        ALL -> true
        PENDING -> lot.isPending
        SHIPPED -> !lot.isPending
        WITH_DIFFERENCES -> lot.hasAnyDiff
        SHIPPED_NO_DIFFERENCES -> !lot.isPending && !lot.hasAnyDiff
    }
}

/** Filtros del administrador (sección 6.6); se combinan entre sí. */
data class LotFilter(
    val date: LocalDate? = null,
    val query: String = "",
    /** null = todos los productos. */
    val productCode: String? = null,
    val status: StatusFilter = StatusFilter.ALL,
) {
    fun matches(lot: Lot, catalog: Catalog): Boolean {
        if (date != null && lot.date != date && lot.shipment?.date != date) return false
        if (productCode != null && lot.code != productCode) return false
        if (!status.matches(lot)) return false
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isNotEmpty()) {
            val name = catalog.find(lot.code)?.name.orEmpty()
            val haystack = listOf(lot.code, lot.lotNumber, name)
            if (haystack.none { it.lowercase(Locale.ROOT).contains(q) }) return false
        }
        return true
    }
}

data class LotSummary(
    val shown: Int,
    val total: Int,
    val pending: Int,
    val withDifferences: Int,
    val shippedNoDifferences: Int,
) {
    /** «X de Y registros · P pendientes de carga · D con diferencias» */
    val text: String get() = "$shown de $total registros · $pending pendientes de carga · $withDifferences con diferencias"
}

object LotQueries {
    /** Más reciente primero (por fecha y hora de cierre, luego por id). */
    val mostRecentFirst: Comparator<Lot> =
        compareByDescending<Lot> { it.date }.thenByDescending { it.time }.thenByDescending { it.id }

    /** Más antiguo primero (por fecha y hora de cierre, desempatando por id). */
    val oldestFirst: Comparator<Lot> = compareBy<Lot>({ it.date }, { it.time }, { it.id })

    fun filter(lots: List<Lot>, filter: LotFilter, catalog: Catalog): List<Lot> =
        lots.filter { filter.matches(it, catalog) }.sortedWith(mostRecentFirst)

    fun summary(filtered: List<Lot>, total: Int): LotSummary = LotSummary(
        shown = filtered.size,
        total = total,
        pending = filtered.count { it.isPending },
        withDifferences = filtered.count { it.hasAnyDiff },
        shippedNoDifferences = filtered.count { !it.isPending && !it.hasAnyDiff },
    )
}
