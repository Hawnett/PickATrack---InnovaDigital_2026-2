package pe.pickadeli.tracking.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import pe.pickadeli.tracking.domain.Tone

/** Paleta de la sección 9. */
object AppColors {
    val Accent = Color(0xFFE85D1A)
    val AccentDark = Color(0xFFC64C11)
    val AccentSoft = Color(0xFFFFF2EA)

    /**
     * Naranja para texto e íconos sobre [AccentSoft]: el oscuro de la spec (#C64C11)
     * da 4,3:1 sobre #FFF2EA, por debajo de AA (4,5:1); este da 5,1:1.
     */
    val AccentText = Color(0xFFB3440F)
    val Background = Color(0xFFF3F4F6)
    val Card = Color.White
    val Border = Color(0xFFE3E5E9)

    /** Borde de campos y botones delineados: 3,2:1 sobre blanco (AA pide 3:1 para controles). */
    val ControlBorder = Color(0xFF8A909C)
    val Text = Color(0xFF16181D)
    val TextSecondary = Color(0xFF5C6270)

    val Production = Accent
    val Logistics = Color(0xFF1D5A98)
    val Inventory = Color(0xFF1B7A3A)
    val Admin = Color(0xFF6A3FC7)
}

@Immutable
data class ToneColors(val text: Color, val background: Color, val border: Color?)

fun Tone.colors(): ToneColors = when (this) {
    Tone.OK -> ToneColors(Color(0xFF1B7A3A), Color(0xFFE9F7EE), Color(0xFFA9DDB9))
    Tone.WARNING -> ToneColors(Color(0xFF9A5000), Color(0xFFFFF5E6), Color(0xFFF4C98D))
    Tone.INFO -> ToneColors(Color(0xFF1D5A98), Color(0xFFEBF3FD), Color(0xFFB6D0EF))
    Tone.ERROR -> ToneColors(Color(0xFFB42318), Color(0xFFFEF1F0), null)
}

val CardShape = RoundedCornerShape(14.dp)

/*
 * El primario es el naranja oscuro (#C64C11): blanco sobre #E85D1A tiene contraste 3,5:1,
 * por debajo de AA para texto normal; sobre #C64C11 llega a 4,7:1. El naranja de acento
 * se usa en íconos, barras y detalles.
 */
private val LightColors = lightColorScheme(
    primary = AppColors.AccentDark,
    onPrimary = Color.White,
    primaryContainer = AppColors.AccentSoft,
    onPrimaryContainer = AppColors.AccentDark,
    secondary = AppColors.Accent,
    onSecondary = Color.White,
    background = AppColors.Background,
    onBackground = AppColors.Text,
    surface = AppColors.Card,
    onSurface = AppColors.Text,
    surfaceVariant = AppColors.Background,
    onSurfaceVariant = AppColors.TextSecondary,
    surfaceContainerLowest = AppColors.Card,
    surfaceContainerLow = AppColors.Card,
    surfaceContainer = AppColors.Card,
    surfaceContainerHigh = AppColors.Card,
    surfaceContainerHighest = AppColors.Background,
    outline = AppColors.ControlBorder,
    outlineVariant = AppColors.Border,
    error = Color(0xFFB42318),
    onError = Color.White,
    errorContainer = Color(0xFFFEF1F0),
    onErrorContainer = Color(0xFFB42318),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = CardShape,
    large = CardShape,
)

/** Solo tema claro en v1 (sección 9). */
@Composable
fun CapturaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, shapes = AppShapes, content = content)
}
