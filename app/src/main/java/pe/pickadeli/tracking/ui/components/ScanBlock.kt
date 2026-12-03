package pe.pickadeli.tracking.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pe.pickadeli.tracking.ui.theme.AppColors

/**
 * Bloque de escaneo común a Producción, Logística y otros roles:
 * botón grande «Escanear QR con la cámara» y, como alternativa, el código escrito + «Buscar».
 *
 * @param onScan null si no hay escáner disponible (vistas previas): el botón queda deshabilitado.
 */
@Composable
fun ScanBlock(
    codeText: String,
    onCodeChange: (String) -> Unit,
    onSearch: () -> Unit,
    onScan: (() -> Unit)?,
    error: String?,
    codeFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    Column(modifier) {
        Button(
            onClick = { onScan?.invoke() },
            enabled = onScan != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Escanear QR con la cámara", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.size(12.dp))
        Text("o escriba el código", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextSecondary)
        Spacer(Modifier.size(4.dp))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = codeText,
                onValueChange = onCodeChange,
                label = { Text("Código del producto") },
                placeholder = { Text("PRD-1001") },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(1f).focusRequester(codeFocus).testTag("codeField"),
            )
            Button(
                onClick = {
                    onSearch()
                    focusManager.clearFocus()
                },
                modifier = Modifier.padding(top = 8.dp).heightIn(min = 56.dp),
            ) { Text("Buscar") }
        }
    }
}
