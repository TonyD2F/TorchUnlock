package com.example.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import com.example.BuildConfig
import com.example.ITorchUserService
import com.example.data.ShizukuStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

/**
 * Manages Shizuku installation detection, binder lifecycle, permission requests,
 * and optional privileged TorchUserService binding (Tier 2 OEM bypass).
 */
class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"
        const val REQUEST_CODE_SHIZUKU = 4107
    }

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _permissionDenied = MutableStateFlow(false)
    val permissionDenied: StateFlow<Boolean> = _permissionDenied.asStateFlow()

    private val _isUserServiceBound = MutableStateFlow(false)
    val isUserServiceBound: StateFlow<Boolean> = _isUserServiceBound.asStateFlow()

    @Volatile
    private var userService: ITorchUserService? = null

    private var listenersRegistered = false
    private var bindAttempted = false

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, TorchUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("torch_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            userService = if (service != null && service.pingBinder()) {
                ITorchUserService.Stub.asInterface(service)
            } else {
                null
            }
            _isUserServiceBound.value = userService != null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            _isUserServiceBound.value = false
            bindAttempted = false
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
        if (isReady()) bindUserServiceIfPossible()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        _isUserServiceBound.value = false
        bindAttempted = false
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU) {
                val granted = grantResult == PackageManager.PERMISSION_GRANTED
                _permissionDenied.value = !granted
                refreshStatus()
                if (granted) bindUserServiceIfPossible()
            }
        }

    fun registerListeners() {
        if (listenersRegistered) return
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            listenersRegistered = true
        }
        refreshStatus()
        if (_status.value == ShizukuStatus.READY) {
            bindUserServiceIfPossible()
        }
    }

    fun unregisterListeners() {
        if (!listenersRegistered) return
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        listenersRegistered = false
    }

    fun bindUserServiceIfPossible() {
        if (!isShizukuBinderAlive() || _status.value != ShizukuStatus.READY) return
        if (userService != null || bindAttempted) return
        bindAttempted = true
        runCatching {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
        }.onFailure {
            bindAttempted = false
            _isUserServiceBound.value = false
        }
    }

    fun getUserService(): ITorchUserService? {
        val current = userService
        return if (current != null && current.asBinder().pingBinder()) {
            current
        } else {
            userService = null
            _isUserServiceBound.value = false
            null
        }
    }

    fun refreshStatus(): ShizukuStatus {
        val current = computeStatus()
        _status.value = current
        if (current == ShizukuStatus.READY) {
            _permissionDenied.value = false
            bindUserServiceIfPossible()
        }
        return current
    }

    fun isReady(): Boolean = computeStatus() == ShizukuStatus.READY

    fun isShizukuInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isShizukuBinderAlive(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    private fun computeStatus(): ShizukuStatus {
        if (!isShizukuBinderAlive()) {
            return if (isShizukuInstalled()) {
                ShizukuStatus.NOT_RUNNING
            } else {
                ShizukuStatus.NOT_INSTALLED
            }
        }
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
    }

    fun requestPermission(): Boolean {
        return try {
            if (!isShizukuBinderAlive()) {
                refreshStatus()
                return false
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                _permissionDenied.value = false
                refreshStatus()
                return true
            }
            _permissionDenied.value = false
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            true
        } catch (_: Throwable) {
            refreshStatus()
            false
        }
    }

    fun openShizukuApp(): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?: return openShizukuDownloadPage()
        return runCatching {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun openShizukuDownloadPage(): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_DOWNLOAD_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
