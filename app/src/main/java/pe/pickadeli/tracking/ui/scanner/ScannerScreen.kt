package pe.pickadeli.tracking.ui.scanner

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeometrySize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import pe.pickadeli.tracking.BuildConfig
import pe.pickadeli.tracking.domain.Product
import pe.pickadeli.tracking.scanner.CameraAccess
import pe.pickadeli.tracking.scanner.QrAnalyzer
import pe.pickadeli.tracking.scanner.ScannerTexts
import pe.pickadeli.tracking.ui.components.PrimaryButton
import java.util.concurrent.Executors

/**
 * Escáner QR a pantalla completa (sección 6.8).
 *
 * @param onResult texto leído (sin normalizar; quien lo pidió lo busca en el catálogo).
 * @param onTypeCode el usuario prefiere escribir el código.
 * @param products catálogo para «Simular lectura» (solo en depuración).
 */
@Composable
fun ScannerRoute(
    onResult: (String) -> Unit,
    onTypeCode: () -> Unit,
    onClose: () -> Unit,
    products: List<Product>,
    simulationEnabled: Boolean = BuildConfig.DEBUG,
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasCameraPermission()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var rationale by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        asked = true
        rationale = context.findActivity()?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) ?: false
    }
    // Al volver de Ajustes el permiso puede haber cambiado.
    LifecycleResumeEffect(Unit) {
        granted = context.hasCameraPermission()
        onPauseOrDispose { }
    }
    var delivered by remember { mutableStateOf(false) }
    val deliver: (String) -> Unit = { code ->
        if (!delivered) {
            delivered = true
            context.shortVibration()
            onResult(code)
        }
    }

    ScannerScreen(
        access = CameraAccess.resolve(granted, asked, rationale),
        onPermissionAction = { access ->
            if (access == CameraAccess.BLOCKED) context.openAppSettings()
            else launcher.launch(Manifest.permission.CAMERA)
        },
        onCode = deliver,
        onTypeCode = onTypeCode,
        onClose = onClose,
        simulationProducts = if (simulationEnabled) products else null,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    access: CameraAccess,
    onPermissionAction: (CameraAccess) -> Unit,
    onCode: (String) -> Unit,
    onTypeCode: () -> Unit,
    onClose: () -> Unit,
    simulationProducts: List<Product>?,
    cameraPreview: @Composable (onCode: (String) -> Unit, onError: () -> Unit) -> Unit = { code, error ->
        CameraPreview(onCode = code, onError = error, modifier = Modifier.fillMaxSize())
    },
) {
    var cameraFailed by rememberSaveable { mutableStateOf(false) }
    var simulating by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Black,
        contentColor = Color.White,
        topBar = {
            TopAppBar(
                title = { Text(ScannerTexts.TITLE, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = ScannerTexts.CLOSE) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val message = ScannerTexts.permission(access)
            when {
                message != null -> MessagePanel(
                    title = message.title,
                    body = message.body,
                    icon = Icons.Filled.NoPhotography.takeIf { access != CameraAccess.NOT_ASKED } ?: Icons.Filled.PhotoCamera,
                    primary = message.action to { onPermissionAction(access) },
                )
                cameraFailed -> MessagePanel(
                    title = "Cámara no disponible",
                    body = ScannerTexts.CAMERA_ERROR,
                    icon = Icons.Filled.NoPhotography,
                    primary = null,
                )
                else -> {
                    cameraPreview(onCode) { cameraFailed = true }
                    ViewfinderOverlay()
                }
            }
            BottomActions(
                onTypeCode = onTypeCode,
                onSimulate = if (simulationProducts != null) ({ simulating = true }) else null,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (simulating && simulationProducts != null) {
        SimulateDialog(
            products = simulationProducts,
            onPick = { simulating = false; onCode(it) },
            onDismiss = { simulating = false },
        )
    }
}

/**
 * Marco de enfoque sobre la vista de la cámara: oscurece todo menos el recuadro, para que
 * el marco y los textos se lean sobre cualquier imagen. Va algo por encima del centro
 * para no quedar tapado por los botones de abajo.
 */
@Composable
private fun ViewfinderOverlay() {
    val frame = 260.dp
    val lift = 70.dp
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            val side = frame.toPx()
            val topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f - lift.toPx())
            val corner = CornerRadius(24.dp.toPx())
            drawRect(Color.Black.copy(alpha = 0.55f))
            drawRoundRect(Color.Transparent, topLeft, GeometrySize(side, side), corner, blendMode = BlendMode.Clear)
            drawRoundRect(Color.White, topLeft, GeometrySize(side, side), corner, style = Stroke(4.dp.toPx()))
        }
        Text(
            ScannerTexts.AIM,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = frame / 2 + 28.dp - lift)
                .padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun MessagePanel(
    title: String,
    body: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Pair<String, () -> Unit>?,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).padding(bottom = 160.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(72.dp), tint = Color.White)
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (primary != null) PrimaryButton(primary.first, primary.second)
    }
}

@Composable
private fun BottomActions(onTypeCode: () -> Unit, onSimulate: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onTypeCode,
            border = BorderStroke(1.dp, Color.White),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Icon(Icons.Filled.Keyboard, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(ScannerTexts.TYPE_CODE, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
        if (onSimulate != null) {
            OutlinedButton(
                onClick = onSimulate,
                border = BorderStroke(1.dp, Color(0xFFFFC107)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Science, contentDescription = null, tint = Color(0xFFFFC107))
                Spacer(Modifier.width(8.dp))
                Text(ScannerTexts.SIMULATE, color = Color(0xFFFFC107))
            }
        }
    }
}

/** Selector de producto para probar sin cámara (solo builds de depuración). */
@Composable
private fun SimulateDialog(products: List<Product>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ScannerTexts.SIMULATE_TITLE) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                products.forEach { p -> SimulateOption("${p.code} · ${p.name}") { onPick(p.code) } }
                SimulateOption("${ScannerTexts.UNKNOWN_CODE} · código no registrado") { onPick(ScannerTexts.UNKNOWN_CODE) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun SimulateOption(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

/** Vista de CameraX con el analizador de QR. Usa la cámara trasera, o la frontal si no hay trasera. */
@Composable
fun CameraPreview(onCode: (String) -> Unit, onError: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCode by rememberUpdatedState(onCode)
    val currentOnError by rememberUpdatedState(onError)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val analyzer = QrAnalyzer { code -> mainExecutor.execute { currentOnCode(code) } }
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false

        providerFuture.addListener({
            if (disposed) return@addListener
            try {
                val p = providerFuture.get().also { provider = it }
                val selector = when {
                    p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        currentOnError()
                        return@addListener
                    }
                }
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                            )
                            .build()
                    )
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, analyzer) }
                p.unbindAll()
                p.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            } catch (e: Exception) {
                currentOnError()
            }
        }, mainExecutor)

        onDispose {
            disposed = true
            provider?.unbindAll()
            analysisExecutor.shutdown()
            analyzer.close()
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** Vibración corta al leer un QR. */
private fun Context.shortVibration() {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java)
    }
    if (vibrator?.hasVibrator() == true) {
        vibrator.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
