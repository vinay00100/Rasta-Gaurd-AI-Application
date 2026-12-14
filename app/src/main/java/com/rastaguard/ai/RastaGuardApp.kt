package com.rastaguard.ai

import android.app.Application
import com.rastaguard.ai.ai.YoloPotholeDetector
import com.rastaguard.ai.alerts.HazardAlertController
import com.rastaguard.ai.data.local.RastaGuardDatabase
import com.rastaguard.ai.data.local.SettingsDataStore
import com.rastaguard.ai.data.repository.PotholeRepository
import com.rastaguard.ai.data.repository.RewardsRepository
import com.rastaguard.ai.location.DemoNavigationEngine
import com.rastaguard.ai.location.HazardMonitorCoordinator
import com.rastaguard.ai.location.LocationTracker
import com.rastaguard.ai.location.ProximityAlertEngine
import com.rastaguard.ai.map.OfflineMapManager
import com.rastaguard.ai.sensors.UnifiedHazardDetectionManager
import com.rastaguard.ai.sensors.VibrationDetectionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.mapsforge.map.android.graphics.AndroidGraphicFactory

class AppContainer(application: Application) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: RastaGuardDatabase = RastaGuardDatabase.getInstance(application)
    val settingsStore: SettingsDataStore = SettingsDataStore(application)
    val rewardsRepository: RewardsRepository = RewardsRepository(database.rewardsDao())
    val repository: PotholeRepository = PotholeRepository(
        application,
        database.potholeReportDao(),
        database.hazardEventLogDao(),
        database.rewardsDao()
    )
    val detector: YoloPotholeDetector = YoloPotholeDetector(application)
    val locationTracker: LocationTracker = LocationTracker(application)
    val proximityEngine: ProximityAlertEngine = ProximityAlertEngine()
    val demoNavEngine: DemoNavigationEngine = DemoNavigationEngine(appScope)
    val alertController: HazardAlertController = HazardAlertController(application)
    val offlineMapManager: OfflineMapManager = OfflineMapManager(application, appScope)
    val vibrationDetectionManager: VibrationDetectionManager = VibrationDetectionManager(application)
    val unifiedHazardManager: UnifiedHazardDetectionManager = UnifiedHazardDetectionManager(
        scope = appScope,
        repository = repository,
        settingsStore = settingsStore,
        alertController = alertController
    )
    val hazardMonitor: HazardMonitorCoordinator = HazardMonitorCoordinator(
        scope = appScope,
        locationTracker = locationTracker,
        repository = repository,
        settingsStore = settingsStore,
        proximityEngine = proximityEngine,
        demoNavEngine = demoNavEngine,
        alertController = alertController
    )
}

class RastaGuardApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AndroidGraphicFactory.createInstance(this)
        container = AppContainer(this)
    }

    override fun onTerminate() {
        runCatching { container.vibrationDetectionManager.stopMonitoring() }
        runCatching { AndroidGraphicFactory.clearResourceMemoryCache() }
        super.onTerminate()
    }
}
