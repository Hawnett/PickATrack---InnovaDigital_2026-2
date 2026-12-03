package pe.pickadeli.tracking.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import pe.pickadeli.tracking.AppContainer
import pe.pickadeli.tracking.CapturaApp
import pe.pickadeli.tracking.ui.admin.AdminViewModel
import pe.pickadeli.tracking.ui.confirmation.CountSavedViewModel
import pe.pickadeli.tracking.ui.confirmation.LotClosedViewModel
import pe.pickadeli.tracking.ui.confirmation.ShipmentConfirmedViewModel
import pe.pickadeli.tracking.ui.home.HomeViewModel
import pe.pickadeli.tracking.ui.inventory.InventoryViewModel
import pe.pickadeli.tracking.ui.inventory.KardexViewModel
import pe.pickadeli.tracking.ui.logistics.LogisticsViewModel
import pe.pickadeli.tracking.ui.production.ProductionViewModel

/** Fábrica de ViewModels a partir del [AppContainer]. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            val c = container()
            HomeViewModel(c.lotRepository, c.countRepository, c.demoDataRepository, c.clock, c.catalog)
        }
        initializer {
            val c = container()
            ProductionViewModel(c.lotRepository, c.clock, c.catalog)
        }
        initializer {
            val c = container()
            LotClosedViewModel(createSavedStateHandle(), c.lotRepository, c.catalog)
        }
        initializer {
            val c = container()
            LogisticsViewModel(c.lotRepository, c.clock, c.catalog)
        }
        initializer {
            val c = container()
            ShipmentConfirmedViewModel(createSavedStateHandle(), c.lotRepository, c.catalog)
        }
        initializer {
            val c = container()
            InventoryViewModel(c.lotRepository, c.countRepository, c.clock, c.catalog)
        }
        initializer {
            val c = container()
            KardexViewModel(createSavedStateHandle(), c.lotRepository, c.countRepository, c.clock, c.catalog)
        }
        initializer {
            val c = container()
            CountSavedViewModel(createSavedStateHandle(), c.countRepository, c.catalog)
        }
        initializer {
            val c = container()
            AdminViewModel(c.lotRepository, c.clock, c.catalog)
        }
    }
}

private fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as CapturaApp).container
