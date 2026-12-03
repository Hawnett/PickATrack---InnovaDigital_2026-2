package pe.pickadeli.tracking.domain

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Texto con su tono, para los avisos en vivo. */
data class Feedback(val text: String, val tone: Tone)

/** Resultado de buscar un producto por el código escrito o escaneado. */
sealed interface ProductLookup {
    data class Found(val product: Product) : ProductLookup
    data class NotFound(val message: String) : ProductLookup
}

object ProductSearch {
    const val EMPTY = "Escanee el producto."
    const val NOT_FOUND = "Código no encontrado. Revise el producto."

    fun lookup(raw: String, catalog: Catalog): ProductLookup = when {
        raw.isBlank() -> ProductLookup.NotFound(EMPTY)
        else -> catalog.find(raw)?.let { ProductLookup.Found(it) } ?: ProductLookup.NotFound(NOT_FOUND)
    }
}

/** Comparación de una cantidad escrita con una cantidad de referencia. */
sealed interface QuantityCheck {
    data object Empty : QuantityCheck
    data object Invalid : QuantityCheck
    data class Valid(val qty: Int, val reference: Int) : QuantityCheck {
        val difference: Int get() = qty - reference
        val matches: Boolean get() = difference == 0
    }

    companion object {
        fun of(text: String, reference: Int): QuantityCheck = when (val p = Validation.parseQuantity(text)) {
            Parsed.Empty -> Empty
            Parsed.Invalid -> Invalid
            is Parsed.Valid -> Valid(p.value, reference)
        }
    }
}

/** Campo del formulario al que pertenece un error. */
enum class FormField { PRODUCT, QUANTITY, INPUT_USED, REASON, NOTES }

data class FieldError(val field: FormField, val message: String)

/** Lo que el usuario lleva escrito en «Producción · Cerrar lote». */
data class ProductionFields(
    val codeText: String = "",
    val product: Product? = null,
    val quantityText: String = "",
    val reason: String = "",
    val inputUsedText: String = "",
    val notes: String = "",
)

/** Cierre listo para guardar; la fecha, la hora y el número de lote los pone quien guarda. */
data class LotDraft(
    val product: Product,
    val producedQty: Int,
    val inputUsed: Double?,
    val reason: String,
    val notes: String,
)

sealed interface ProductionValidation {
    /** [product] es el producto encontrado al buscar el código escrito, si se encontró. */
    data class Invalid(val error: FieldError, val product: Product?) : ProductionValidation
    data class Valid(val draft: LotDraft) : ProductionValidation
}

/** Pasos completos del formulario (cada uno muestra ✓). */
data class ProductionSteps(val product: Boolean, val quantities: Boolean, val details: Boolean)

/** Reglas y textos de «Producción · Cerrar lote» (sección 6.2). */
object ProductionForm {
    const val NOTES_MAX_LENGTH = 300

    const val QUANTITY_EMPTY = "Ingrese la cantidad real entregada."
    const val QUANTITY_INVALID = "La cantidad real entregada debe ser un número entero (0 o más)."
    const val INPUT_USED_INVALID = "El insumo utilizado debe ser un número mayor que 0, o déjelo en blanco."
    const val REASON_MISSING = "Indique el motivo de la diferencia con lo programado."
    const val OTHER_NEEDS_NOTES = "Eligió «Otro»: describa el motivo en Observaciones."
    const val LIVE_INVALID = "Ingrese un número entero (0 o más)."
    const val MATCHES = "Coincide con lo esperado"

    const val DIFFERENCE_HELP =
        "La cantidad esperada (plan) la pone el sistema: es lo que debería salir de un lote según lo " +
            "programado, y no se cambia. La cantidad real entregada es lo que cocina entrega de verdad, " +
            "contado en unidades terminadas. Si no coinciden, el cierre se guarda «con diferencias» y se " +
            "pide el motivo."

    /**
     * Cantidad real frente al plan. Sin producto no hay plan: la referencia queda en 0
     * y solo sirve para saber si el texto es válido.
     */
    fun check(fields: ProductionFields): QuantityCheck =
        QuantityCheck.of(fields.quantityText, fields.product?.plannedPerLot ?: 0)

    /** Hay diferencia con el plan (solo con producto y cantidad válida). */
    fun hasDifference(fields: ProductionFields): Boolean {
        if (fields.product == null) return false
        val c = check(fields)
        return c is QuantityCheck.Valid && !c.matches
    }

    /** Aviso en vivo bajo la cantidad real; null si no hay nada que decir. */
    fun quantityFeedback(fields: ProductionFields): Feedback? {
        val product = fields.product
        return when (val c = check(fields)) {
            QuantityCheck.Empty -> null
            QuantityCheck.Invalid -> Feedback(LIVE_INVALID, Tone.ERROR)
            is QuantityCheck.Valid -> when {
                product == null -> null
                c.matches -> Feedback(MATCHES, Tone.OK)
                c.difference > 0 -> Feedback(
                    "Excede lo programado en ${c.difference} ${product.unit}. Se guardará como «con diferencias».",
                    Tone.WARNING,
                )
                else -> Feedback(
                    "Faltan ${abs(c.difference)} ${product.unit} frente a lo programado (${c.reference}). " +
                        "Se guardará como «con diferencias».",
                    Tone.WARNING,
                )
            }
        }
    }

    /** Porcentaje real/plan redondeado; null sin producto o sin cantidad válida. */
    fun progressPercent(fields: ProductionFields): Int? {
        val product = fields.product ?: return null
        val c = check(fields) as? QuantityCheck.Valid ?: return null
        if (product.plannedPerLot <= 0) return null
        return (c.qty * 100.0 / product.plannedPerLot).roundToInt()
    }

    /** Texto de ayuda de la cantidad real, con los datos del producto elegido. */
    fun quantityHelp(product: Product?): String {
        val p = product ?: CatalogData.products.first()
        return "Escriba cuántos ${p.unit} terminados entrega cocina. Ejemplo: si se entregaron " +
            "${Formats.decimal(p.inputPlanned)} ${p.inputUnit} de ${p.inputName} y cocina devolvió " +
            "${p.plannedPerLot} ${p.unit}, escriba ${p.plannedPerLot}. Puede ser más o menos que lo esperado."
    }

    /** Etiqueta del campo de insumo: «Insumo utilizado (kg de pollo crudo)». */
    fun inputUsedLabel(product: Product?): String =
        if (product == null) "Insumo utilizado" else "Insumo utilizado (${product.inputUnit} de ${product.inputName})"

    /** Rendimiento en vivo, o el plan del insumo si aún no se puede calcular. */
    fun yieldText(fields: ProductionFields): String? {
        val product = fields.product ?: return null
        val qty = (check(fields) as? QuantityCheck.Valid)?.qty
        val inputUsed = (Validation.parsePositiveDecimal(fields.inputUsedText) as? Parsed.Valid)?.value
        return if (qty != null && inputUsed != null) {
            Yield.describe(qty, inputUsed, product.plannedPerLot, product)
        } else {
            Yield.planHint(product)
        }
    }

    fun inputUsedInvalid(fields: ProductionFields): Boolean =
        Validation.parsePositiveDecimal(fields.inputUsedText) == Parsed.Invalid

    /** Cierres de hoy de un producto. */
    fun closedToday(code: String, today: LocalDate, lots: List<Lot>): Int =
        lots.count { it.code == code && it.date == today }

    /** «Hoy ya se cerró 1 lote…» / «Hoy ya se cerraron N lotes…»; null si no hubo. */
    fun closedTodayMessage(count: Int): String? = when {
        count <= 0 -> null
        count == 1 -> "Hoy ya se cerró 1 lote de este producto. Este será un lote nuevo."
        else -> "Hoy ya se cerraron $count lotes de este producto. Este será un lote nuevo."
    }

    fun steps(fields: ProductionFields): ProductionSteps {
        val diff = hasDifference(fields)
        val quantities = fields.product != null && check(fields) is QuantityCheck.Valid &&
            (!diff || fields.reason.isNotBlank())
        val otherWithoutNotes = diff && fields.reason == Reasons.OTHER && fields.notes.isBlank()
        val details = (fields.inputUsedText.isNotBlank() || fields.notes.isNotBlank()) &&
            !inputUsedInvalid(fields) && !otherWithoutNotes
        return ProductionSteps(product = fields.product != null, quantities = quantities, details = details)
    }

    /** Valida al pulsar «Guardar cierre», en el orden de la sección 6.2, y devuelve el primer error. */
    fun validate(fields: ProductionFields, catalog: Catalog): ProductionValidation {
        val product = fields.product ?: when (val l = ProductSearch.lookup(fields.codeText, catalog)) {
            is ProductLookup.Found -> l.product
            is ProductLookup.NotFound ->
                return ProductionValidation.Invalid(FieldError(FormField.PRODUCT, l.message), null)
        }
        fun invalid(field: FormField, message: String) =
            ProductionValidation.Invalid(FieldError(field, message), product)

        val produced = when (val q = Validation.parseQuantity(fields.quantityText)) {
            Parsed.Empty -> return invalid(FormField.QUANTITY, QUANTITY_EMPTY)
            Parsed.Invalid -> return invalid(FormField.QUANTITY, QUANTITY_INVALID)
            is Parsed.Valid -> q.value
        }
        val inputUsed = when (val i = Validation.parsePositiveDecimal(fields.inputUsedText)) {
            Parsed.Empty -> null
            Parsed.Invalid -> return invalid(FormField.INPUT_USED, INPUT_USED_INVALID)
            is Parsed.Valid -> i.value
        }
        val reason = if (produced != product.plannedPerLot) fields.reason.trim() else ""
        if (produced != product.plannedPerLot && reason.isEmpty()) return invalid(FormField.REASON, REASON_MISSING)
        val notes = fields.notes.trim().take(NOTES_MAX_LENGTH)
        if (reason == Reasons.OTHER && notes.isEmpty()) return invalid(FormField.NOTES, OTHER_NEEDS_NOTES)

        return ProductionValidation.Valid(LotDraft(product, produced, inputUsed, reason, notes))
    }

    /** «Mis registros de hoy»: cierres de hoy, del más reciente al más antiguo. */
    fun todayRecords(lots: List<Lot>, today: LocalDate): List<Lot> =
        lots.filter { it.date == today }.sortedWith(LotQueries.mostRecentFirst)

    /** `07:45:20 · Lote L-0212-001 · Real 300 de 280 paquetes` */
    fun recordLine(lot: Lot, product: Product): String =
        "${Formats.time(lot.time)} · Lote ${lot.lotNumber} · Real ${lot.producedQty} de ${lot.plannedQty} ${product.unit}"
}
