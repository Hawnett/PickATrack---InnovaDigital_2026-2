package pe.pickadeli.tracking.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pe.pickadeli.tracking.ui.admin.AdminRoute
import pe.pickadeli.tracking.ui.confirmation.CountSavedRoute
import pe.pickadeli.tracking.ui.confirmation.CountSavedViewModel
import pe.pickadeli.tracking.ui.confirmation.LotClosedRoute
import pe.pickadeli.tracking.ui.confirmation.LotClosedViewModel
import pe.pickadeli.tracking.ui.confirmation.ShipmentConfirmedRoute
import pe.pickadeli.tracking.ui.home.HomeRoute
import pe.pickadeli.tracking.ui.home.Role
import pe.pickadeli.tracking.ui.inventory.InventoryRoute
import pe.pickadeli.tracking.ui.inventory.KardexRoute
import pe.pickadeli.tracking.ui.inventory.KardexViewModel
import pe.pickadeli.tracking.ui.logistics.LogisticsRoute
import pe.pickadeli.tracking.domain.Catalog
import pe.pickadeli.tracking.ui.production.ProductionRoute
import pe.pickadeli.tracking.ui.scanner.ScanReturn
import pe.pickadeli.tracking.ui.scanner.ScannerRoute
import pe.pickadeli.tracking.domain.today
import java.time.Clock
import java.time.LocalDate

object Routes {
    const val HOME = "home"
    const val LOT_CLOSED = "production/closed/{${LotClosedViewModel.LOT_ID}}"

    fun lotClosed(lotId: Long) = "production/closed/$lotId"

    const val SHIPMENT_CONFIRMED = "logistics/confirmed/{${LotClosedViewModel.LOT_ID}}"

    fun shipmentConfirmed(lotId: Long) = "logistics/confirmed/$lotId"

    const val KARDEX = "inventory/kardex/{${KardexViewModel.CODE}}/{${KardexViewModel.DATE}}"

    fun kardex(code: String, date: LocalDate) = "inventory/kardex/${Uri.encode(code)}/${date.toEpochDay()}"

    const val COUNT_SAVED = "inventory/counted/{${CountSavedViewModel.COUNT_IDS}}"

    fun countSaved(ids: List<Long>) = "inventory/counted/${CountSavedViewModel.encode(ids)}"

    /** Clave en el SavedStateHandle de Inventario: día (epochDay) cuyo resumen hay que mostrar al llegar. */
    const val SHOW_DATE = "showDate"

    /** Escáner QR a pantalla completa; devuelve el resultado a la pantalla que lo abrió. */
    const val SCANNER = "scanner"

    /** Clave en el SavedStateHandle de un rol: al volver, llevar la vista a «Mis registros de hoy». */
    const val SHOW_RECORDS = "showRecords"

    /** Claves con las que el escáner devuelve su resultado a la pantalla anterior. */
    const val SCAN_CODE = "scanCode"
    const val SCAN_TYPE_CODE = "scanTypeCode"
}

/** Lee lo que devolvió el escáner a [entry] y lo limpia una vez atendido. */
@Composable
private fun rememberScanReturn(entry: NavBackStackEntry): ScanReturn {
    val handle = entry.savedStateHandle
    val code by handle.getStateFlow<String?>(Routes.SCAN_CODE, null).collectAsStateWithLifecycle()
    val typeCode by handle.getStateFlow(Routes.SCAN_TYPE_CODE, false).collectAsStateWithLifecycle()
    return ScanReturn(code, typeCode) {
        handle[Routes.SCAN_CODE] = null
        handle[Routes.SCAN_TYPE_CODE] = false
    }
}

fun NavHostController.goHome() {
    if (!popBackStack(Routes.HOME, inclusive = false)) navigate(Routes.HOME)
}

/** Vuelve a la pantalla de un rol que ya está en la pila (sin duplicarla aunque se pulse dos veces). */
private fun NavHostController.backTo(role: Role) {
    if (!popBackStack(role.route, inclusive = false)) navigate(role.route)
}

/** Vuelve al rol y lleva su vista a «Mis registros de hoy». */
private fun NavHostController.backToRecords(role: Role) {
    runCatching { getBackStackEntry(role.route) }.getOrNull()?.savedStateHandle?.set(Routes.SHOW_RECORDS, true)
    backTo(role)
}

@Composable
private fun rememberShowRecords(entry: NavBackStackEntry): Pair<Boolean, () -> Unit> {
    val showRecords by entry.savedStateHandle.getStateFlow(Routes.SHOW_RECORDS, false).collectAsStateWithLifecycle()
    return showRecords to { entry.savedStateHandle[Routes.SHOW_RECORDS] = false }
}

@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    catalog: Catalog = Catalog.Default,
    clock: Clock = Clock.systemDefaultZone(),
) {
    /** Cierra el escáner dejando el resultado en la pantalla que lo pidió. */
    fun closeScanner(key: String? = null, value: Any? = null) {
        if (key != null) navController.previousBackStackEntry?.savedStateHandle?.set(key, value)
        navController.popBackStack(Routes.SCANNER, inclusive = true)
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeRoute(onOpenRole = { role -> navController.navigate(role.route) { launchSingleTop = true } })
        }

        composable(Role.PRODUCTION.route) { entry ->
            val (showRecords, onRecordsShown) = rememberShowRecords(entry)
            ProductionRoute(
                onHome = { navController.goHome() },
                onSaved = { lotId -> navController.navigate(Routes.lotClosed(lotId)) { launchSingleTop = true } },
                onScan = { navController.navigate(Routes.SCANNER) { launchSingleTop = true } },
                scanReturn = rememberScanReturn(entry),
                showRecords = showRecords,
                onRecordsShown = onRecordsShown,
            )
        }
        composable(
            Routes.LOT_CLOSED,
            arguments = listOf(navArgument(LotClosedViewModel.LOT_ID) { type = NavType.LongType }),
        ) {
            LotClosedRoute(
                onRegisterAnother = { navController.backTo(Role.PRODUCTION) },
                onShowRecords = { navController.backToRecords(Role.PRODUCTION) },
                onHome = { navController.goHome() },
            )
        }

        composable(Role.LOGISTICS.route) { entry ->
            val (showRecords, onRecordsShown) = rememberShowRecords(entry)
            LogisticsRoute(
                onHome = { navController.goHome() },
                onSaved = { lotId -> navController.navigate(Routes.shipmentConfirmed(lotId)) { launchSingleTop = true } },
                onScan = { navController.navigate(Routes.SCANNER) { launchSingleTop = true } },
                scanReturn = rememberScanReturn(entry),
                showRecords = showRecords,
                onRecordsShown = onRecordsShown,
            )
        }
        composable(
            Routes.SHIPMENT_CONFIRMED,
            arguments = listOf(navArgument(LotClosedViewModel.LOT_ID) { type = NavType.LongType }),
        ) {
            ShipmentConfirmedRoute(
                onConfirmAnother = { navController.backTo(Role.LOGISTICS) },
                onShowRecords = { navController.backToRecords(Role.LOGISTICS) },
                onHome = { navController.goHome() },
            )
        }

        composable(Role.INVENTORY.route) { entry ->
            val handle = entry.savedStateHandle
            val showDate by handle.getStateFlow<Long?>(Routes.SHOW_DATE, null).collectAsStateWithLifecycle()
            InventoryRoute(
                onHome = { navController.goHome() },
                onSaved = { ids -> navController.navigate(Routes.countSaved(ids)) { launchSingleTop = true } },
                onOpenKardex = { code, date -> navController.navigate(Routes.kardex(code, date)) { launchSingleTop = true } },
                onScan = { navController.navigate(Routes.SCANNER) { launchSingleTop = true } },
                scanReturn = rememberScanReturn(entry),
                showDate = showDate?.let(LocalDate::ofEpochDay),
                onDateShown = { handle[Routes.SHOW_DATE] = null },
            )
        }
        composable(
            Routes.KARDEX,
            arguments = listOf(
                navArgument(KardexViewModel.CODE) { type = NavType.StringType },
                navArgument(KardexViewModel.DATE) { type = NavType.LongType },
            ),
        ) {
            KardexRoute(onHome = { navController.goHome() })
        }
        composable(
            Routes.COUNT_SAVED,
            arguments = listOf(navArgument(CountSavedViewModel.COUNT_IDS) { type = NavType.StringType }),
        ) {
            CountSavedRoute(
                onShowKardex = {
                    runCatching { navController.getBackStackEntry(Role.INVENTORY.route) }.getOrNull()
                        ?.savedStateHandle?.set(Routes.SHOW_DATE, clock.today().toEpochDay())
                    navController.backTo(Role.INVENTORY)
                },
                onHome = { navController.goHome() },
            )
        }

        composable(Routes.SCANNER) {
            ScannerRoute(
                onResult = { code -> closeScanner(Routes.SCAN_CODE, code) },
                onTypeCode = { closeScanner(Routes.SCAN_TYPE_CODE, true) },
                onClose = { closeScanner() },
                products = catalog.products,
            )
        }

        composable(Role.ADMIN.route) { entry ->
            AdminRoute(
                onHome = { navController.goHome() },
                onOpenKardex = { date ->
                    navController.navigate(Role.INVENTORY.route) { launchSingleTop = true }
                    navController.currentBackStackEntry?.savedStateHandle?.set(Routes.SHOW_DATE, date.toEpochDay())
                },
                onScan = { navController.navigate(Routes.SCANNER) { launchSingleTop = true } },
                scanReturn = rememberScanReturn(entry),
            )
        }
    }
}
