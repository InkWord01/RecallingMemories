package com.recallingmemories.service

import android.util.Log
import com.recallingmemories.domain.usecase.WeatherCodeMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 天气服务：根据经纬度向 Open-Meteo（免密钥）查询当前天气，再映射为应用内天气 code。
 * 请求只携带坐标，不包含任何账号或记忆内容；失败/无网络/超时返回 null，由调用方降级为手动选择。
 * 复用系统 HttpURLConnection，与 UpdateChecker 保持一致，不额外引入网络库。
 */
@Singleton
class WeatherService @Inject constructor() {

    suspend fun fetchCurrentWeather(latitude: Double, longitude: Double): String? = withContext(Dispatchers.IO) {
        if (!latitude.isFinite() || !longitude.isFinite()) return@withContext null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return@withContext null
        val connection = try {
            (URL(buildUrl(latitude, longitude)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "RecallingMemories/Android")
            }
        } catch (e: Exception) {
            Log.w(TAG, "创建天气请求失败", e)
            return@withContext null
        }
        try {
            if (connection.responseCode !in 200..299) {
                Log.w(TAG, "天气接口返回 ${connection.responseCode}")
                return@withContext null
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseWeatherCode(body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "天气接口请求失败", e)
            null
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    internal fun parseWeatherCode(body: String): String? {
        return runCatching {
            val current = JSONObject(body).optJSONObject("current") ?: return@runCatching null
            if (!current.has("weather_code")) return@runCatching null
            val weatherCode = current.optInt("weather_code", Int.MIN_VALUE)
                .takeIf { it != Int.MIN_VALUE }
            val windSpeedKmh = current.optDouble("wind_speed_10m", Double.NaN).takeIf { it.isFinite() }
            WeatherCodeMapper.fromOpenMeteo(weatherCode, windSpeedKmh)
        }.getOrNull()
    }

    companion object {
        private const val TAG = "WeatherService"
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 5_000

        fun buildUrl(latitude: Double, longitude: Double): String = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=weather_code,wind_speed_10m&timezone=auto",
            latitude,
            longitude
        )
    }
}