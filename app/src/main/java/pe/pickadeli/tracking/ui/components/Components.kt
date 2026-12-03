package pe.pickadeli.tracking.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.pickadeli.tracking.domain.StatusLabel
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.theme.AppColors
import pe.pickadeli.tracking.ui.theme.CardShape
import pe.pickadeli.tracking.ui.theme.colors

/** Tarjeta blanca con borde #E3E5E9 y esquinas de 14 dp. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CardDefaults.cardColors(containerColor = AppColors.Card)
    val border = BorderStroke(1.dp, AppColors.Border)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = CardShape, colors = colors, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(modifier = modifier, shape = CardShape, colors = colors, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/** Etiqueta de estado de color (sección 5.3). */
@Composable
fun StatusChip(label: StatusLabel, modifier: Modifier = Modifier) {
    ToneChip(label.text, label.tone, modifier)
}

@Composable
fun ToneChip(text: String, tone: Tone, modifier: Modifier = Modifier) {
    val c = tone.colors()
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        color = c.text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(c.background, shape)
            .then(if (c.border != null) Modifier.border(1.dp, c.border, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Aviso en línea con el color de su tono. */
@Composable
fun ToneBanner(text: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = tone.colors()
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(c.background, shape)
            .then(if (c.border != null) Modifier.border(1.dp, c.border, shape) else Modifier)
            .padding(12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.text, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = c.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

/**
 * Estructura de las pantallas que no son Inicio: barra superior con título
 * y botón para volver al inicio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleScaffold(
    title: String,
    onHome: () -> Unit,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = AppColors.Background,
        snackbarHost = { if (snackbarHostState != null) SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { ScreenTitle(title) },
                navigationIcon = {
                    IconButton(onClick = onHome) {
                        Icon(Icons.Filled.Home, contentDescription = "Volver al inicio")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.Card),
            )
        },
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

/**
 * Título de la barra: «Rol · Pantalla» va en dos renglones (rol arriba, pantalla debajo)
 * para que no se corte en teléfonos angostos. El lector de pantalla lo lee como un solo título.
 */
@Composable
private fun ScreenTitle(title: String) {
    val parts = title.split(" · ", limit = 2)
    Column(Modifier.clearAndSetSemantics { heading(); text = AnnotatedString(title) }) {
        Text(
            parts[0],
            style = if (parts.size == 1) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (parts.size == 2) {
            Text(
                parts[1],
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Indicador: valor grande y etiqueta; resaltado en naranja si [highlight]. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Column(
        modifier
            .background(if (highlight) AppColors.AccentSoft else AppColors.Background, MaterialTheme.shapes.small)
            .padding(12.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) AppColors.AccentText else AppColors.Text,
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
    }
}
