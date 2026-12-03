package pe.pickadeli.tracking.domain

/**
 * Motivos de diferencia. Listas pendientes de validar con los usuarios
 * (decisión abierta, sección 14): este es el único lugar donde se definen.
 */
object Reasons {
    const val OTHER = "Otro"

    val production: List<String> = listOf(
        "Rendimiento",
        "Merma",
        "Insumo insuficiente",
        "Sobreproducción",
        "Error de conteo",
        "Producto dañado",
        OTHER,
    )

    val logistics: List<String> = listOf(
        "Producto dañado",
        "Error de conteo",
        "Merma",
        "Faltante en la entrega",
        "Sobrante en la entrega",
        OTHER,
    )
}
