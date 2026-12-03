package pe.pickadeli.tracking.domain

/** Resultado de interpretar un campo de texto numérico. */
sealed interface Parsed<out T> {
    data object Empty : Parsed<Nothing>
    data object Invalid : Parsed<Nothing>
    data class Valid<T>(val value: T) : Parsed<T>
}

/** Validaciones de la sección 5.2. */
object Validation {
    private val INTEGER = Regex("""\d+""")
    private val DECIMAL = Regex("""\d+([.,]\d*)?|[.,]\d+""")

    /** Cantidad: entero ≥ 0, sin máximo. */
    fun parseQuantity(text: String): Parsed<Int> {
        val t = text.trim()
        if (t.isEmpty()) return Parsed.Empty
        if (!INTEGER.matches(t)) return Parsed.Invalid
        // Solo falla si el número no cabe en un Int (más de 2 147 483 647).
        return t.toIntOrNull()?.let { Parsed.Valid(it) } ?: Parsed.Invalid
    }

    /** Insumo: decimal > 0, con coma o punto como separador. */
    fun parsePositiveDecimal(text: String): Parsed<Double> {
        val t = text.trim()
        if (t.isEmpty()) return Parsed.Empty
        if (!DECIMAL.matches(t)) return Parsed.Invalid
        val value = t.replace(',', '.').toDoubleOrNull() ?: return Parsed.Invalid
        return if (value > 0 && value.isFinite()) Parsed.Valid(value) else Parsed.Invalid
    }
}
