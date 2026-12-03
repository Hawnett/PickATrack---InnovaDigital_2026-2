package pe.pickadeli.tracking.domain

import java.time.LocalDate

/** Resultado de buscar el lote a cargar por el código escrito o escaneado. */
sealed interface LotLookup {
    /** [othersMessage]: aviso de que hay más lotes pendientes del producto; null si no hay. */
    data class Found(val lot: Lot, val product: Product, val othersMessage: String?) : LotLookup
    data class NotFound(val message: String) : LotLookup
}

/** Lo que el usuario lleva escrito en «Logística · Confirmar carga». */
data class LogisticsFields(
    val codeText: String = "",
    /** Lote elegido (al escanear, el pendiente más antiguo; o el elegido en la lista de pendientes). */
    val lot: Lot? = null,
    val product: Product? = null,
    /** Aviso de otros lotes pendientes del mismo producto; null si no hay o si el lote se eligió de la lista. */
    val othersMessage: String? = null,
    val quantityText: String = "",
    val reason: String = "",
    val notes: String = "",
)

/** Carga lista para guardar; la fecha y la hora las pone quien guarda. */
data class ShipmentDraft(
    val lot: Lot,
    val shippedQty: Int,
    val reason: String,
    val notes: String,
)

sealed interface LogisticsValidation {
    /** [found] es el lote encontrado al buscar el código escrito, si se encontró. */
    data class Invalid(val error: FieldError, val found: LotLookup.Found?) : LogisticsValidation
    data class Valid(val draft: ShipmentDraft) : LogisticsValidation
}

/** Pasos completos del formulario (cada uno muestra ✓). */
data class LogisticsSteps(val lot: Boolean, val verification: Boolean)

/** Reglas y textos de «Logística · Confirmar carga» (sección 6.3). */
object LogisticsForm {
    const val QUANTITY_EMPTY = "Ingrese la cantidad verificada."
    const val QUANTITY_INVALID = "La cantidad verificada debe ser un número entero (0 o más)."
    const val REASON_MISSING = "Indique el motivo de la diferencia."
    const val OTHER_NEEDS_NOTES = ProductionForm.OTHER_NEEDS_NOTES
    const val LIVE_INVALID = ProductionForm.LIVE_INVALID
    const val ALREADY_SHIPPED = "Este lote ya tiene la carga confirmada. Elija otro lote."

    /** Busca el producto y toma su lote pendiente más antiguo (sección 5.6). */
    fun lookup(raw: String, catalog: Catalog, lots: List<Lot>): LotLookup {
        val product = when (val p = ProductSearch.lookup(raw, catalog)) {
            is ProductLookup.Found -> p.product
            is ProductLookup.NotFound -> return LotLookup.NotFound(p.message)
        }
        return when (val l = PendingLots.lookup(product.code, lots)) {
            PendingLookup.NoLots -> LotLookup.NotFound(PendingLookup.NoLots.MESSAGE)
            PendingLookup.AllShipped -> LotLookup.NotFound(PendingLookup.AllShipped.MESSAGE)
            is PendingLookup.Found -> LotLookup.Found(l.lot, product, l.othersMessage)
        }
    }

    /** Cantidad verificada frente a la real de Producción; sin lote la referencia queda en 0. */
    fun check(fields: LogisticsFields): QuantityCheck =
        QuantityCheck.of(fields.quantityText, fields.lot?.producedQty ?: 0)

    fun hasDifference(fields: LogisticsFields): Boolean {
        if (fields.lot == null) return false
        val c = check(fields)
        return c is QuantityCheck.Valid && !c.matches
    }

    /**
     * Cómo quedó el lote en Producción:
     * «Esperado 280 → Real 300 (+20) · Motivo: Rendimiento» (naranja) o «Real igual a lo esperado (280)» (verde).
     */
    fun productionSummary(lot: Lot): Feedback =
        if (!lot.hasProductionDiff) {
            Feedback("Real igual a lo esperado (${lot.plannedQty})", Tone.OK)
        } else {
            val reason = if (lot.reason.isNotEmpty()) " · Motivo: ${lot.reason}" else ""
            Feedback(
                "Esperado ${lot.plannedQty} → Real ${lot.producedQty} " +
                    "(${Formats.signed(lot.producedQty - lot.plannedQty)})$reason",
                Tone.WARNING,
            )
        }

    /** Aviso en vivo bajo la cantidad verificada; null si no hay nada que decir. */
    fun quantityFeedback(fields: LogisticsFields): Feedback? {
        val lot = fields.lot
        val unit = fields.product?.unit ?: "paquetes"
        return when (val c = check(fields)) {
            QuantityCheck.Empty -> null
            QuantityCheck.Invalid -> Feedback(LIVE_INVALID, Tone.ERROR)
            is QuantityCheck.Valid -> when {
                lot == null -> null
                c.matches -> Feedback("Coincide con lo registrado por Producción (${c.reference})", Tone.OK)
                else -> Feedback(
                    "${Formats.signed(c.difference)} $unit frente a lo registrado por Producción (${c.reference}). " +
                        "Se guardará como «con diferencias».",
                    Tone.WARNING,
                )
            }
        }
    }

    fun steps(fields: LogisticsFields): LogisticsSteps {
        val diff = hasDifference(fields)
        val verification = fields.lot != null && check(fields) is QuantityCheck.Valid &&
            (!diff || fields.reason.isNotBlank()) &&
            !(diff && fields.reason == Reasons.OTHER && fields.notes.isBlank())
        return LogisticsSteps(lot = fields.lot != null, verification = verification)
    }

    /** Valida al pulsar «Confirmar carga» y devuelve el primer error. */
    fun validate(fields: LogisticsFields, catalog: Catalog, lots: List<Lot>): LogisticsValidation {
        var found: LotLookup.Found? = null
        val lot = fields.lot ?: when (val l = lookup(fields.codeText, catalog, lots)) {
            is LotLookup.Found -> l.also { found = it }.lot
            is LotLookup.NotFound ->
                return LogisticsValidation.Invalid(FieldError(FormField.PRODUCT, l.message), null)
        }
        fun invalid(field: FormField, message: String) = LogisticsValidation.Invalid(FieldError(field, message), found)

        val shipped = when (val q = Validation.parseQuantity(fields.quantityText)) {
            Parsed.Empty -> return invalid(FormField.QUANTITY, QUANTITY_EMPTY)
            Parsed.Invalid -> return invalid(FormField.QUANTITY, QUANTITY_INVALID)
            is Parsed.Valid -> q.value
        }
        val diff = shipped != lot.producedQty
        val reason = if (diff) fields.reason.trim() else ""
        if (diff && reason.isEmpty()) return invalid(FormField.REASON, REASON_MISSING)
        val notes = fields.notes.trim().take(ProductionForm.NOTES_MAX_LENGTH)
        if (reason == Reasons.OTHER && notes.isEmpty()) return invalid(FormField.NOTES, OTHER_NEEDS_NOTES)

        return LogisticsValidation.Valid(ShipmentDraft(lot, shipped, reason, notes))
    }

    /** «Mis registros de hoy»: cargas confirmadas hoy, de la más reciente a la más antigua. */
    fun todayRecords(lots: List<Lot>, today: LocalDate): List<Lot> =
        lots.filter { it.shipment?.date == today }
            .sortedWith(compareByDescending<Lot> { it.shipment!!.time }.thenByDescending { it.id })

    /** `09:10:05 · Lote L-0212-001 · Cargado 300 de 300 paquetes` */
    fun recordLine(lot: Lot, product: Product): String {
        val s = checkNotNull(lot.shipment) { "El lote ${lot.lotNumber} no tiene carga" }
        return "${Formats.time(s.time)} · Lote ${lot.lotNumber} · Cargado ${s.shippedQty} de ${lot.producedQty} ${product.unit}"
    }

    /** Fila de «Lotes pendientes de carga»: `02/12/2026 · 07:45 · Lote L-0212-001 · Real 300 paquetes` */
    fun pendingLine(lot: Lot, product: Product): String =
        "${Formats.dateTime(lot.date, lot.time)} · Lote ${lot.lotNumber} · Real ${Formats.quantity(lot.producedQty, product.unit)}"
}
