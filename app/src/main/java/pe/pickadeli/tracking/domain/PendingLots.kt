package pe.pickadeli.tracking.domain

/** Resultado de buscar el lote a cargar de un producto (sección 5.6). */
sealed interface PendingLookup {
    data class Found(val lot: Lot, val othersPending: Int) : PendingLookup {
        /** Aviso cuando hay más lotes pendientes del mismo producto; null si no hay. */
        val othersMessage: String?
            get() = if (othersPending > 0) {
                "Hay $othersPending lote(s) más de este producto pendientes; se muestra el más antiguo."
            } else null
    }

    data object NoLots : PendingLookup {
        const val MESSAGE = "Este producto aún no tiene cierre registrado en Producción."
    }

    data object AllShipped : PendingLookup {
        const val MESSAGE = "Todos los lotes de este producto ya tienen la carga confirmada."
    }
}

object PendingLots {
    /** Lotes pendientes de carga, del más antiguo al más reciente. */
    fun pending(lots: List<Lot>): List<Lot> = lots.filter { it.isPending }.sortedWith(LotQueries.oldestFirst)

    /** Toma el lote pendiente más antiguo del producto [code]. */
    fun lookup(code: String, lots: List<Lot>): PendingLookup {
        val ofProduct = lots.filter { it.code == code }
        if (ofProduct.isEmpty()) return PendingLookup.NoLots
        val pending = pending(ofProduct)
        if (pending.isEmpty()) return PendingLookup.AllShipped
        return PendingLookup.Found(pending.first(), pending.size - 1)
    }
}
