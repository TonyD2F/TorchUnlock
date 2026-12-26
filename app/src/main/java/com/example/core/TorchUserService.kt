package com.example.core

import android.annotation.SuppressLint
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.annotation.Keep
import com.example.ITorchUserService
import java.lang.reflect.Method
import kotlin.system.exitProcess

/**
 * Privileged UserService executed directly inside Shizuku's shell/root daemon process.
 * Serves as Tier 2 OEM bypass when ShizukuBinderWrapper from the app UID is rejected
 * by customized skins (e.g., Samsung One UI, Xiaomi HyperOS).
 */
@Keep
class TorchUserService : ITorchUserService.Stub() {

    private val clientToken: IBinder = Binder()

    override fun destroy() {
        exitProcess(0)
    }

    override fun probeCameraService(): String? {
        return try {
            val service = getCameraService()
                ?: return "media.camera binder returned null"
            val hasSetTorch = findMatchingMethod(
                service.javaClass,
                "setTorchMode",
                listOf(String::class.java, Boolean::class.javaPrimitiveType!!, IBinder::class.java)
            ) != null
            if (hasSetTorch) null else "setTorchMode missing on ICameraService"
        } catch (t: Throwable) {
            t.cause?.message ?: t.message ?: t.javaClass.simpleName
        }
    }

    override fun setTorch(
        cameraId: String?,
        enabled: Boolean,
        strengthLevel: Int,
        useStrength: Boolean
    ): String? {
        if (cameraId.isNullOrBlank()) return "Empty cameraId"
        return try {
            val cameraService = getCameraService()
                ?: return "media.camera unavailable in UserService"

            val serviceClass = cameraService.javaClass
            if (enabled && useStrength && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val strengthMethod = findMatchingMethod(
                    serviceClass,
                    "turnOnTorchWithStrengthLevel",
                    listOf(String::class.java, Int::class.javaPrimitiveType!!, IBinder::class.java)
                )
                if (strengthMethod != null) {
                    val args = buildArgsForSignature(
                        strengthMethod,
                        arrayOf(cameraId, strengthLevel.coerceAtLeast(1), clientToken)
                    )
                    strengthMethod.invoke(cameraService, *args)
                    return null
                }
            }

            val torchMethod = findMatchingMethod(
                serviceClass,
                "setTorchMode",
                listOf(String::class.java, Boolean::class.javaPrimitiveType!!, IBinder::class.java)
            ) ?: return "setTorchMode method not found on ICameraService"

            val args = buildArgsForSignature(
                torchMethod,
                arrayOf(cameraId, enabled, clientToken)
            )
            torchMethod.invoke(cameraService, *args)
            null
        } catch (t: Throwable) {
            t.cause?.message ?: t.message ?: t.javaClass.simpleName
        }
    }

    @SuppressLint("PrivateApi")
    private fun getCameraService(): Any? {
        val serviceManagerClass = Class.forName("android.os.ServiceManager")
        val getService = serviceManagerClass.getMethod("getService", String::class.java)
        val rawBinder = getService.invoke(null, "media.camera") as? IBinder ?: return null
        val stubClass = Class.forName("android.hardware.ICameraService\$Stub")
        val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
        return asInterface.invoke(null, rawBinder)
    }

    private fun findMatchingMethod(
        clazz: Class<*>,
        name: String,
        requiredPrefix: List<Class<*>>
    ): Method? {
        val methods = clazz.methods + clazz.declaredMethods
        return methods.firstOrNull { method ->
            if (method.name != name) return@firstOrNull false
            val params = method.parameterTypes
            if (params.size < requiredPrefix.size) return@firstOrNull false
            val prefixMatches = requiredPrefix.indices.all { idx ->
                params[idx].isAssignableFrom(requiredPrefix[idx]) || params[idx] == requiredPrefix[idx]
            }
            if (!prefixMatches) return@firstOrNull false
            (requiredPrefix.size until params.size).all { idx ->
                params[idx] == Int::class.javaPrimitiveType || params[idx] == Boolean::class.javaPrimitiveType
            }
        }?.apply { isAccessible = true }
    }

    private fun buildArgsForSignature(method: Method, prefixArgs: Array<Any>): Array<Any> {
        val params = method.parameterTypes
        return Array(params.size) { idx ->
            when {
                idx < prefixArgs.size -> prefixArgs[idx]
                params[idx] == Int::class.javaPrimitiveType -> 0
                params[idx] == Boolean::class.javaPrimitiveType -> false
                else -> 0
            }
        }
    }
}
