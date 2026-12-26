package com.recallingmemories.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.amap.api.location.AMapLocationListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** 定位结果：保留经纬度与高德返回的 POI/地址，避免上层只拿到经纬度。 */
data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val name: String?
)

/**
 * 定位服务。
 *
 * 使用高德定位 SDK（AMapLocationClient）而非 Google Play Services 的
 * FusedLocationProviderClient：国产真我/OPPO 等设备普遍无 GMS，FusedLocationClient
 * 的 getCurrentLocation 永不回调。高德 SDK 不依赖 GMS，单次定位即可拿到经纬度与 POI。
 */
@Singleton
class LocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "LocationService"
        private const val LOCATION_TIMEOUT_MS = 15_000L
        private const val GEOCODER_TIMEOUT_MS = 5_000L
        private const val SYSTEM_LOCATION_TIMEOUT_MS = 5_000L
    }

    /**
     * 请求一次当前位置，优先使用高德结果自带的 POI/地址；缺失时再用系统 Geocoder 兜底。
     * 未同意隐私说明或未授权定位权限时直接返回 null，不初始化高德 SDK。
     */
    suspend fun requestCurrentLocation(): ResolvedLocation? {
        if (!hasLocationPermission()) return null
        if (!PrivacyConsentManager.ensureSdkPrivacyAgreed(context)) return null

        val amapResult = try {
            withTimeoutOrNull(LOCATION_TIMEOUT_MS) { requestAmapLocation() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "高德单次定位异常", e)
            null
        }
        if (amapResult == null) {
            Log.w(TAG, "高德单次定位超时或失败")
            return null
        }
        if (!amapResult.name.isNullOrBlank()) return amapResult

        // 高德地址为空时才走系统 Geocoder 兜底，并限制等待时间防止无 GMS 设备卡住。
        val fallback = try {
            withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
                reverseGeocode(amapResult.latitude, amapResult.longitude)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "系统 Geocoder 反查失败", e)
            null
        }
        return amapResult.copy(name = fallback)
    }

    private suspend fun requestAmapLocation(): ResolvedLocation? =
        suspendCancellableCoroutine { cont ->
            val client = try {
                AMapLocationClient(context)
            } catch (e: Exception) {
                Log.w(TAG, "创建高德定位客户端失败", e)
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val option = AMapLocationClientOption().apply {
                isOnceLocation = true
                locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
                isNeedAddress = true
                isLocationCacheEnable = false
                httpTimeOut = 10_000L
            }
            client.setLocationOption(option)

            var finished = false
            fun cleanup() {
                runCatching { client.stopLocation() }
                runCatching { client.onDestroy() }
            }
            fun finish(result: ResolvedLocation?) {
                if (finished) return
                finished = true
                cleanup()
                if (cont.isActive) cont.resume(result)
            }

            val listener = AMapLocationListener { aMapLocation ->
                if (aMapLocation != null && aMapLocation.errorCode == 0) {
                    val name = aMapLocation.poiName?.takeIf { it.isNotBlank() }
                        ?: aMapLocation.address?.takeIf { it.isNotBlank() }
                    finish(
                        ResolvedLocation(
                            latitude = aMapLocation.latitude,
                            longitude = aMapLocation.longitude,
                            accuracy = aMapLocation.accuracy,
                            name = name
                        )
                    )
                } else {
                    Log.w(
                        TAG,
                        "高德定位失败: errorCode=${aMapLocation?.errorCode}, info=${aMapLocation?.errorInfo}"
                    )
                    finish(null)
                }
            }
            client.setLocationListener(listener)

            try {
                client.startLocation()
            } catch (e: Exception) {
                Log.w(TAG, "启动高德定位失败", e)
                finish(null)
            }

            cont.invokeOnCancellation {
                if (!finished) {
                    finished = true
                    cleanup()
                }
            }
        }

    /**
     * 系统 LocationManager 兜底取坐标，仅用于自动天气等不依赖高德 POI 的场景：
     * 高德 SDK 未授权、配额受限或失败时，仍能拿到本机经纬度。
     * 优先返回最近一次已知位置，否则最多等待 [timeoutMs] 发起一次单次定位。
     */
    suspend fun requestSystemCoordinate(
        timeoutMs: Long = SYSTEM_LOCATION_TIMEOUT_MS
    ): Pair<Double, Double>? {
        if (!hasLocationPermission()) return null
        if (!PrivacyConsentManager.isAccepted(context)) return null
        lastKnownDeviceCoordinate()?.let { return it }
        return try {
            withTimeoutOrNull(timeoutMs) { requestSingleSystemUpdate() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "系统定位兜底失败", e)
            null
        }
    }

    /** 读取系统 LocationManager 最近一次有效位置；无权限、无缓存或异常时返回 null。 */
    fun lastKnownDeviceCoordinate(): Pair<Double, Double>? {
        if (!hasLocationPermission()) return null
        return try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return null
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            val best: Location? = providers.mapNotNull { provider ->
                if (!runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)) {
                    return@mapNotNull null
                }
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }.filter { it.latitude.isFinite() && it.longitude.isFinite() }
                .maxByOrNull { it.time }
            best?.let { Pair(it.latitude, it.longitude) }
        } catch (e: SecurityException) {
            Log.w(TAG, "读取系统最近位置缺少权限", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "读取系统最近位置失败", e)
            null
        }
    }

    private suspend fun requestSingleSystemUpdate(): Pair<Double, Double>? =
        suspendCancellableCoroutine { cont ->
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (manager == null) {
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
            if (providers.isEmpty()) {
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }
            var finished = false
            lateinit var listener: LocationListener
            listener = LocationListener { location ->
                if (finished) return@LocationListener
                if (location != null && location.latitude.isFinite() && location.longitude.isFinite()) {
                    finished = true
                    runCatching { manager.removeUpdates(listener) }
                    if (cont.isActive) cont.resume(Pair(location.latitude, location.longitude))
                }
            }
            fun cleanup() {
                runCatching { manager.removeUpdates(listener) }
            }
            cont.invokeOnCancellation { cleanup() }
            var requested = false
            providers.forEach { provider ->
                try {
                    @Suppress("DEPRECATION")
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    requested = true
                } catch (e: Exception) {
                    Log.w(TAG, "系统定位请求失败: $provider", e)
                }
            }
            if (!requested && cont.isActive) {
                finished = true
                cont.resume(null)
            }
        }

    suspend fun reverseGeocode(latitude: Double, longitude: Double): String? =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.CHINA)
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                addresses?.firstOrNull()?.let { address ->
                    address.featureName ?: address.subLocality ?: address.locality
                }
            } catch (e: Exception) {
                Log.w(TAG, "Geocoder 反查异常", e)
                null
            }
        }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }
}