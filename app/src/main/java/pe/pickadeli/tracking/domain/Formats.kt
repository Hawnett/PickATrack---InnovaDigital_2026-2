package pe.pickadeli.tracking.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Formatos de la sección 7 (español de Perú). */
object Formats {
    /** Signo menos tipográfico (U+2212). */
    const val MINUS = '−'

    private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
    private val SHORT_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    fun date(d: LocalDate): String = DATE.format(d)
    fun time(t: LocalTime): String = TIME.format(t)
    fun shortTime(t: LocalTime): String = SHORT_TIME.format(t)

    /** `02/12/2026 · 08:00` */
    fun dateTime(d: LocalDate, t: LocalTime): String = "${date(d)} · ${shortTime(t)}"

    /** Fecha y hora de un registro, con segundos: `02/12/2026 · 08:00:08` */
    fun recordDateTime(d: LocalDate, t: LocalTime): String = "${date(d)} · ${time(t)}"

    /** Decimal con coma, máximo 2 decimales, sin separador de miles: `9,33`, `30`, `31,5`. */
    fun decimal(value: Double): String {
        val rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        val plain = if (rounded.signum() == 0) "0" else rounded.toPlainString()
        return if (plain.startsWith("-")) MINUS + plain.substring(1).replace('.', ',') else plain.replace('.', ',')
    }

    /** `+20`, `−5`, `0`. */
    fun signed(n: Int): String = when {
        n > 0 -> "+$n"
        n < 0 -> "$MINUS${abs(n.toLong())}"
        else -> "0"
    }

    /** «280 paquetes» */
    fun quantity(n: Int, unit: String): String = "$n $unit"

    /** «+20 paquetes», «−5 paquetes» */
    fun signedQuantity(n: Int, unit: String): String = "${signed(n)} $unit"

    /** «107 %» */
    fun percent(n: Int): String = "$n %"
}

/** Rendimiento, sección 5.5. */
object Yield {
    fun of(producedQty: Int, inputUsed: Double): Double = producedQty / inputUsed

    fun plan(plannedQty: Int, inputPlanned: Double): Double = plannedQty / inputPlanned

    /** `9,84 paquetes por kg (plan: 9,33)` */
    fun describe(producedQty: Int, inputUsed: Double, plannedQty: Int, product: Product): String =
        "${Formats.decimal(of(producedQty, inputUsed))} ${product.unit} por ${product.inputUnit} " +
            "(plan: ${Formats.decimal(plan(plannedQty, product.inputPlanned))})"

    /** `Plan: 30 kg → 280 paquetes.` */
    fun planHint(product: Product): String =
        "Plan: ${Formats.decimal(product.inputPlanned)} ${product.inputUnit} → ${product.plannedPerLot} ${product.unit}."
}
