package com.recallingmemories.service

import com.recallingmemories.BuildConfig
import com.recallingmemories.domain.model.UpdateCheckState
import com.recallingmemories.domain.model.UpdateEvaluation
import com.recallingmemories.domain.usecase.UpdatePolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 仅当用户手动点击「检查更新」或开启「启动时检查」时请求 GitHub Releases API，
 * 不引入额外网络库，也不在应用内静默下载/安装 APK。
 */
@Singleton
class UpdateChecker @Inject constructor() {
    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "RecallingMemories-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
            val code = connection.responseCode
            if (code != 200) {
                return@withContext when (code) {
                    404 -> UpdateCheckState.Failed("暂无可用的 Release 版本")
                    403, 429 -> UpdateCheckState.Failed("请求过于频繁，请稍后再试")
                    else -> UpdateCheckState.Failed("更新服务暂时不可用 (HTTP $code)")
                }
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            when (val result = UpdatePolicy.evaluate(body, currentVersionCode, currentVersionName)) {
                is UpdateEvaluation.Available -> UpdateCheckState.Available(result.info)
                UpdateEvaluation.UpToDate -> UpdateCheckState.UpToDate(currentVersionName)
                UpdateEvaluation.Invalid -> UpdateCheckState.Failed("解析更新信息失败")
            }
        } catch (e: SocketTimeoutException) {
            UpdateCheckState.Failed("请求超时，请检查网络后重试")
        } catch (e: UnknownHostException) {
            UpdateCheckState.Failed("网络连接失败，请检查网络后重试")
        } catch (e: IOException) {
            UpdateCheckState.Failed("网络请求失败，请稍后重试")
        } catch (e: Exception) {
            UpdateCheckState.Failed("检查更新失败，请稍后重试")
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/InkWord01/RecallingMemories/releases/latest"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 10_000
    }
}
