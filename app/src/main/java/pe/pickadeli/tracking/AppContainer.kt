package pe.pickadeli.tracking

import android.app.Application
import android.content.Context
import pe.pickadeli.tracking.data.CountRepository
import pe.pickadeli.tracking.data.DemoDataRepository
import pe.pickadeli.tracking.data.LotRepository
import pe.pickadeli.tracking.data.local.AppDatabase
import pe.pickadeli.tracking.data.local.RoomCountRepository
import pe.pickadeli.tracking.data.local.RoomDemoDataRepository
import pe.pickadeli.tracking.data.local.RoomLotRepository
import pe.pickadeli.tracking.domain.Catalog
import java.time.Clock

/**
 * Inyección de dependencias manual. Para cambiar Room por un backend compartido,
 * basta con crear aquí otras implementaciones de los repositorios.
 */
class AppContainer(context: Context) {
    private val database: AppDatabase by lazy { AppDatabase.build(context) }

    val catalog: Catalog = Catalog.Default
    val clock: Clock = Clock.systemDefaultZone()

    val lotRepository: LotRepository by lazy { RoomLotRepository(database) }
    val countRepository: CountRepository by lazy { RoomCountRepository(database) }
    val demoDataRepository: DemoDataRepository by lazy { RoomDemoDataRepository(database) }
}

class CapturaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
