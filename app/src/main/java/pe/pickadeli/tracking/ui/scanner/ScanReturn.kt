package pe.pickadeli.tracking.ui.scanner

/**
 * Lo que devuelve el escáner a la pantalla que lo abrió.
 * @param code texto leído (o simulado); null si no hay lectura pendiente.
 * @param typeCode el usuario eligió «Escribir el código».
 */
data class ScanReturn(
    val code: String? = null,
    val typeCode: Boolean = false,
    val onHandled: () -> Unit = {},
)
