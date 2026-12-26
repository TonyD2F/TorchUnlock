package com.example

import android.app.Application
import com.example.core.BatteryMonitor
import com.example.core.ShizukuManager
import com.example.core.TorchController
import com.example.data.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application container providing shared hardware/preference instances across
 * MainActivity and TorchTileService without heavyweight DI frameworks.
 */
class TorchUnlockApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var shizukuManager: ShizukuManager
        private set

    lateinit var batteryMonitor: BatteryMonitor
        private set

    lateinit var torchController: TorchController
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        shizukuManager = ShizukuManager(this)
        batteryMonitor = BatteryMonitor(this)
        torchController = TorchController(this, shizukuManager)

        shizukuManager.registerListeners()
        batteryMonitor.start()

        appScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            torchController.applyInitialPreferences(
                mode = prefs.lastMode,
                brightness = prefs.lastBrightnessLevel,
                strobeHz = prefs.lastStrobeHz
            )
        }
    }
}
