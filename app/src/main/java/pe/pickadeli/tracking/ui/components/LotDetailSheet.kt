package pe.pickadeli.tracking.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.pickadeli.tracking.domain.Lot
import pe.pickadeli.tracking.domain.LotDetails
import pe.pickadeli.tracking.domain.Product
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.ui.theme.AppColors

/** Etiquetas de estado de un lote. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LotStatusChips(lot: Lot, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lot.statusLabels.forEach { StatusChip(it) }
    }
}

/** Fila de «Mis registros de hoy»: nombre, línea de detalle, etiquetas y «Ver detalle». */
@Composable
fun LotRecordCard(name: String, line: String, lot: Lot, onDetail: () -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(line, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        Spacer(Modifier.size(8.dp))
        LotStatusChips(lot)
        TextButton(
            onClick = onDetail,
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.End)
                .semantics { contentDescription = "Ver detalle del lote ${lot.lotNumber}" },
        ) {
            Text("Ver detalle")
        }
    }
}

/** Detalle del lote en hoja inferior (sección 6.7). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LotDetailSheet(lot: Lot, product: Product, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Card,
        // La manija mide 32 dp de ancho; el margen lateral lleva su zona táctil a 48 dp.
        dragHandle = { BottomSheetDefaults.DragHandle(Modifier.padding(horizontal = 8.dp)) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                Text(product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    listOf(product.code, product.line, "Lote ${lot.lotNumber}").filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary,
                )
            }
            LotStatusChips(lot)
            HorizontalDivider(color = AppColors.Border)
            SectionTitle("Producción")
            SummaryRows(LotDetails.production(lot, product))
            HorizontalDivider(color = AppColors.Border)
            SectionTitle("Logística")
            val logistics = LotDetails.logistics(lot, product)
            if (logistics == null) {
                ToneBanner(LotDetails.PENDING, Tone.INFO)
            } else {
                SummaryRows(logistics)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(androidx.compose.ui.Alignment.End)) {
                Text("Cerrar")
            }
        }
    }
}
