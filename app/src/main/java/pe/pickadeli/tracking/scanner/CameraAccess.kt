package pe.pickadeli.tracking.scanner

/** Estado del permiso de cámara tal como lo ve el usuario. */
enum class CameraAccess {
    /** Permiso concedido: se muestra la cámara. */
    GRANTED,
    /** Aún no se pidió en esta sesión: se explica para qué sirve antes de pedirlo. */
    NOT_ASKED,
    /** Se negó, pero se puede volver a pedir. */
    DENIED,
    /** Se negó con «No volver a preguntar» (o por política): solo se activa en Ajustes. */
    BLOCKED;

    companion object {
        /**
         * @param askedBefore si ya se mostró el diálogo del sistema en esta sesión.
         * @param showRationale `shouldShowRequestPermissionRationale` después de pedirlo.
         */
        fun resolve(granted: Boolean, askedBefore: Boolean, showRationale: Boolean): CameraAccess = when {
            granted -> GRANTED
            !askedBefore -> NOT_ASKED
            showRationale -> DENIED
            else -> BLOCKED
        }
    }
}

/** Textos del escáner (sección 6.8). */
object ScannerTexts {
    const val TITLE = "Escanear QR"
    const val AIM = "Apunte la cámara al código QR del producto"
    const val TYPE_CODE = "Escribir el código"
    const val CLOSE = "Cerrar escáner"
    const val SIMULATE = "Simular lectura"
    const val SIMULATE_TITLE = "Simular lectura (solo depuración)"
    const val UNKNOWN_CODE = "PRD-9999"
    const val CAMERA_ERROR = "No se pudo abrir la cámara. Puede escribir el código del producto."

    data class PermissionMessage(val title: String, val body: String, val action: String)

    fun permission(access: CameraAccess): PermissionMessage? = when (access) {
        CameraAccess.GRANTED -> null
        CameraAccess.NOT_ASKED -> PermissionMessage(
            "Permiso de cámara",
            "Para escanear el QR del producto, la app necesita usar la cámara. " +
                "Solo se usa para leer el código: no se toman ni se guardan fotos.",
            "Permitir cámara",
        )
        CameraAccess.DENIED -> PermissionMessage(
            "Sin permiso de cámara",
            "Sin permiso de cámara no se puede escanear. Puede escribir el código del producto o volver a intentarlo.",
            "Intentar de nuevo",
        )
        CameraAccess.BLOCKED -> PermissionMessage(
            "Permiso de cámara desactivado",
            "El permiso de cámara está desactivado para esta app. Para escanear, actívelo en " +
                "Ajustes › Permisos › Cámara. Mientras tanto, puede escribir el código del producto.",
            "Abrir Ajustes",
        )
    }
}
