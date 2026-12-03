package pe.pickadeli.tracking.ui.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import pe.pickadeli.tracking.data.CountRepository
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.domain.Formats
import pe.pickadeli.tracking.domain.InventoryTexts
import pe.pickadeli.tracking.domain.KardexCalculator
import pe.pickadeli.tracking.domain.KardexDay
import pe.pickadeli.tracking.domain.KardexMovement
import pe.pickadeli.tracking.domain.MovementType
import pe.pickadeli.tracking.domain.Tone
import pe.pickadeli.tracking.domain.today
import pe.pickadeli.tracking.ui.AppViewModelProvider
import pe.pickadeli.tracking.ui.components.AppCard
import pe.pickadeli.tracking.ui.components.RoleScaffold
import pe.pickadeli.tracking.ui.components.SectionTitle
import pe.pickadeli.tracking.ui.components.StatTile
import pe.pickadeli.tracking.ui.theme.AppColors
import pe.pickadeli.tracking.ui.theme.colors
import java.time.Clock
import java.time.LocalDate

/** Kárdex de un producto en un día; código y día llegan como argumentos de navegación. */
class KardexViewModel(
    savedStateHandle: SavedStateHandle,
    lotRepository: LotRepository,
    countRepository: CountRepository,
    private val clock: Clock,
    catalog: Catalog,
) : ViewModel() {
    private val code: String = checkNotNull(savedStateHandle[CODE]) { "Falta el código del producto" }
    val date: LocalDate = LocalDate.ofEpochDay(checkNotNull(savedStateHandle.get<Long>(DATE)) { "Falta el día" })
    private val product = catalog.productFor(code)
    private val kardex = KardexCalculator(catalog)

    fun today(): LocalDate = clock.today()

    val day: StateFlow<KardexDay?> = combine(lotRepository.lots, countRepository.counts) { lots, counts ->
        kardex.day(product, date, lots, counts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        const val CODE = "code"
        const val DATE = "date"
    }
}

@Composable
fun KardexRoute(onHome: () -> Unit, viewModel: KardexViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val day by viewModel.day.collectAsStateWithLifecycle()
    KardexScreen(day, viewModel.today(), onHome)
}

@Composable
fun KardexScreen(day: KardexDay?, today: LocalDate, onHome: () -> Unit) {
    RoleScaffold(title = INVENTORY_TITLE, onHome = onHome) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (day == null) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(32.dp))
                return@Column
            }
            Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
                Text(day.product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "${day.product.code} · ${InventoryTexts.kardexSubtitle(day.date, today)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.TextSecondary,
                )
            }
            AppCard(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Stock inicial", day.initial.toString(), Modifier.weight(1f))
                    StatTile("Ingresos", Formats.signed(day.totalIn), Modifier.weight(1f))
                    StatTile("Salidas", Formats.signed(-day.totalOut), Modifier.weight(1f))
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Ajuste", InventoryTexts.signedOrDash(day.adjustment), Modifier.weight(1f))
                    StatTile("Stock final", day.finalStock.toString(), Modifier.weight(1f))
                    StatTile("A producir", day.toProduce.toString(), Modifier.weight(1f), highlight = day.toProduce > 0)
                }
            }
            SectionTitle("Movimientos")
            AppCard(Modifier.fillMaxWidth()) {
                MovementRow(time = null, label = InventoryTexts.INITIAL, lot = null, qty = null, balance = day.initial, tone = null)
                day.movements.forEach { m ->
                    HorizontalDivider(color = AppColors.Border, modifier = Modifier.padding(vertical = 8.dp))
                    MovementRow(
                        time = Formats.shortTime(m.time),
                        label = InventoryTexts.movementLabel(m),
                        lot = m.lotNumber,
                        qty = Formats.signed(m.signedQty),
                        balance = m.balance,
                        tone = toneOf(m),
                    )
                }
                if (day.movements.isEmpty()) {
                    HorizontalDivider(color = AppColors.Border, modifier = Modifier.padding(vertical = 8.dp))
                    Text(InventoryTexts.NO_MOVEMENTS, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
                }
            }
        }
    }
}

private fun toneOf(m: KardexMovement): Tone? = when {
    m.type == MovementType.COUNT && m.signedQty != 0 -> Tone.WARNING
    m.type == MovementType.IN -> Tone.OK
    else -> null
}

@Composable
private fun MovementRow(time: String?, label: String, lot: String?, qty: String?, balance: Int, tone: Tone?) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                listOfNotNull(time, label).joinToString(" · "),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (lot != null) {
                Text("Lote $lot", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
            }
        }
        Text(
            qty.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = tone?.colors()?.text ?: AppColors.Text,
            textAlign = TextAlign.End,
            modifier = Modifier.width(64.dp).then(if (qty == null) Modifier.clearAndSetSemantics {} else Modifier),
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.width(72.dp), horizontalAlignment = Alignment.End) {
            Text("Saldo", style = MaterialTheme.typography.labelSmall, color = AppColors.TextSecondary)
            Text(balance.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
