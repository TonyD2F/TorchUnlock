package com.example.service

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.R
import com.example.TorchUnlockApp
import com.example.data.TorchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile providing one-tap unrestricted flashlight toggling directly from the shade.
 * Uses the exact same Shizuku-first / standard-fallback TorchController as the main app.
 */
class TorchTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    private val app: TorchUnlockApp
        get() = application as TorchUnlockApp

    override fun onStartListening() {
        super.onStartListening()
        app.shizukuManager.refreshStatus()
        app.torchController.syncEngineBadge()
        updateTile(app.torchController.state.value.isTorchOn, app.torchController.state.value.hardwareAvailable, app.torchController.state.value.engineInUse)

        observerJob?.cancel()
        observerJob = tileScope.launch {
            app.torchController.state.collect { snapshot ->
                updateTile(snapshot.isTorchOn, snapshot.hardwareAvailable, snapshot.engineInUse)
            }
        }
    }

    override fun onStopListening() {
        observerJob?.cancel()
        observerJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        app.shizukuManager.refreshStatus()
        app.torchController.toggleTorch()
        val snapshot = app.torchController.state.value
        updateTile(snapshot.isTorchOn, snapshot.hardwareAvailable, snapshot.engineInUse)
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun updateTile(isOn: Boolean, hardwareAvailable: Boolean, engine: TorchEngine) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.qs_tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_torch)
        tile.state = when {
            !hardwareAvailable -> Tile.STATE_UNAVAILABLE
            isOn -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val isShizukuActive = engine == TorchEngine.SHIZUKU_DIRECT ||
                engine == TorchEngine.SHIZUKU_USER_SERVICE
            tile.subtitle = when {
                !hardwareAvailable -> getString(R.string.engine_unavailable)
                isOn && isShizukuActive -> getString(R.string.status_shizuku_ready)
                isOn -> getString(R.string.power_on_label)
                isShizukuActive -> getString(R.string.status_shizuku_ready)
                else -> getString(R.string.power_off_label)
            }
        }
        tile.updateTile()
    }
}
