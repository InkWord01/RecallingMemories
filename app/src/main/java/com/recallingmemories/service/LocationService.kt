package com.recallingmemories.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import androidx.core.content.ContextCompat
import com.amap.api.location.AMapLocation
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.amap.api.location.AMapLocationListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * 定位服务。
 *
 * 之所以使用高德定位 SDK（AMapLocationClient）而非 Google Play Services 的
 * FusedLocationProviderClient：国产真我/OPPO 等设备普遍无 GMS，FusedLocationClient
 * 的 getCurrentLocation 永不回调，会导致地图页/记录页一直停留在「正在获取位置...」。
 * 高德 SDK 不依赖 GMS，单次定位即可拿到经纬度与 POI。
 */
@Singleton
class LocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * 请求一次当前位置。
     *
     * 单次定位模式：内部创建 AMapLocationClient、设置 setOnceLocation(true)、
     * 在回调里 resume 协程并 stopLocation/destroy，避免泄漏。
     */
    suspend fun requestCurrentLocation(): Location? {
        if (!hasLocationPermission()) return null

        return try {
            // 高德定位 SDK 要求先同意隐私合规，App.onCreate 已调用 updatePrivacyShow/Agree。
            AMapLocationClient.updatePrivacyShow(context, true, true)
            AMapLocationClient.updatePrivacyAgree(context, true)

            val client = AMapLocationClient(context)
            val option = AMapLocationClientOption().apply {
                // 单次定位
                isOnceLocation = true
                // 高精度
                locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
                // 返回地址描述
                isNeedAddress = true
                // 关闭缓存，避免拿到上次旧位置
                isLocationCacheEnable = false
                // 超时 10s，超时后回调错误码
                httpTimeOut = 10_000L
            }
            client.setLocationOption(option)

            suspendCancellableCoroutine<AMapLocation?> { cont ->
                val listener = AMapLocationListener { aMapLocation ->
                    val result = if (aMapLocation != null && aMapLocation.errorCode == 0) {
                        aMapLocation
                    } else {
                        null
                    }
                    runCatching { client.stopLocation() }
                    runCatching { client.onDestroy() }
                    if (cont.isActive) cont.resume(result)
                }
                client.setLocationListener(listener)

                // startLocation 若抛异常，invokeOnCancellation 不会触发，需在此 catch 里
                // 主动 stop+destroy 并 resume(null)，否则 client 泄漏。
                try {
                    client.startLocation()
                } catch (e: Exception) {
                    runCatching { client.stopLocation() }
                    runCatching { client.onDestroy() }
                    if (cont.isActive) cont.resume(null)
                }

                cont.invokeOnCancellation {
                    runCatching { client.stopLocation() }
                    runCatching { client.onDestroy() }
                }
            }?.toAndroidLocation()
        } catch (e: Exception) {
            null
        }
    }

    suspend fun reverseGeocode(location: Location): String? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.CHINA)
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(
                location.latitude, location.longitude, 1
            )
            addresses?.firstOrNull()?.let { address ->
                address.featureName ?: address.subLocality ?: address.locality
            }
        } catch (e: Exception) {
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

    /** 把高德 AMapLocation 转成 android.location.Location，保持上层调用方契约不变。 */
    private fun AMapLocation.toAndroidLocation(): Location {
        return Location("amap").apply {
            latitude = this@toAndroidLocation.latitude
            longitude = this@toAndroidLocation.longitude
            accuracy = this@toAndroidLocation.accuracy
            time = this@toAndroidLocation.time
        }
    }

    /** 高德单次定位结果自带的 POI/地址，优先于 Geocoder 网络反查，离线也可用。 */
    fun poiNameFromLastResult(aMapLocation: AMapLocation): String? {
        return aMapLocation.poiName?.takeIf { it.isNotBlank() }
            ?: aMapLocation.address?.takeIf { it.isNotBlank() }
    }
}
