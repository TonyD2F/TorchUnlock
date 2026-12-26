package com.example.core

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import com.example.R
import com.example.service.TorchTileService

/**
 * Requests one-tap Quick Settings tile pinning on Android 13+ (API 33+)
 * via StatusBarManager.requestAddTileService().
 */
object TilePinHelper {

    fun isPinningSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun requestPinTile(context: Context, onResultMessageRes: (Int) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResultMessageRes(R.string.qs_pin_unsupported)
            return
        }
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        if (statusBarManager == null) {
            onResultMessageRes(R.string.qs_pin_error)
            return
        }
        runCatching {
            statusBarManager.requestAddTileService(
                ComponentName(context, TorchTileService::class.java),
                context.getString(R.string.qs_tile_label),
                Icon.createWithResource(context, R.drawable.ic_qs_torch),
                context.mainExecutor
            ) { resultCode ->
                val messageRes = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.qs_pin_added
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.qs_pin_already_added
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> R.string.qs_pin_declined
                    else -> R.string.qs_pin_error
                }
                onResultMessageRes(messageRes)
            }
        }.onFailure {
            onResultMessageRes(R.string.qs_pin_error)
        }
    }
}
