package pe.pickadeli.tracking.domain

import java.util.Locale

/** Ítem del catálogo, identificado por el código de su QR. */
data class Product(
    val code: String,
    val name: String,
    val line: String,
    val unit: String,
    /** Cantidad esperada (plan) por lote. */
    val plannedPerLot: Int,
    val inputName: String,
    val inputUnit: String,
    /** Insumo planificado por lote. */
    val inputPlanned: Double,
    /** Stock al inicio del primer día con movimientos. */
    val baseStock: Int,
    val requiredStock: Int,
)

/**
 * Catálogo fijo de la v1.
 *
 * TODOS estos números son ficticios y están pendientes de validar con la planta
 * (decisión abierta, sección 14). Este es el único lugar donde se definen.
 */
object CatalogData {
    val products: List<Product> = listOf(
        Product("PRD-1001", "Pollo a la plancha (paquete 250 g)", "Línea 2", "paquetes", 280, "pollo crudo", "kg", 30.0, 40, 300),
        Product("PRD-1002", "Choclo cocido (paquete 500 g)", "Línea 1", "paquetes", 120, "choclo", "kg", 60.0, 25, 140),
        Product("PRD-1003", "Camote cocido (paquete 500 g)", "Línea 1", "paquetes", 80, "camote", "kg", 45.0, 12, 90),
        Product("PRD-1004", "Papa cóctel (paquete 400 g)", "Línea 3", "paquetes", 150, "papa cóctel", "kg", 65.0, 30, 160),
        Product("PRD-1005", "Arroz integral (paquete 300 g)", "Línea 3", "paquetes", 100, "arroz integral", "kg", 15.0, 18, 110),
    )
}

class Catalog(val products: List<Product>) {
    private val byCode = products.associateBy { it.code }

    /** Busca un producto por código, normalizando el texto (trim + mayúsculas). */
    fun find(rawCode: String): Product? = byCode[normalizeCode(rawCode)]

    /**
     * Producto de un registro guardado. Si el código ya no está en el catálogo
     * (el catálogo cambió), devuelve una ficha mínima con el código como nombre.
     */
    fun productFor(code: String): Product = find(code) ?: Product(
        code = code, name = code, line = "", unit = "paquetes", plannedPerLot = 0,
        inputName = "insumo", inputUnit = "kg", inputPlanned = 0.0, baseStock = 0, requiredStock = 0,
    )

    companion object {
        val Default = Catalog(CatalogData.products)

        fun normalizeCode(raw: String): String = raw.trim().uppercase(Locale.ROOT)
    }
}
