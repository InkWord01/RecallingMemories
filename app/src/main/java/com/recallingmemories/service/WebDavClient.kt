package com.recallingmemories.service

import com.recallingmemories.domain.model.WebDavConfig
import com.recallingmemories.domain.model.WebDavResult
import com.recallingmemories.domain.usecase.CloudSyncPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 极简 WebDAV 客户端：只用 OPTIONS 测试连接与 PUT/GET 读写固定备份文件，
 * 兼容坚果云、Nextcloud、自建 WebDAV 等；不依赖第三方网络库。
 * 通信走用户自配的服务器；备份文件由 BackupCrypto 在上传前完成端到端加密。
 */
@Singleton
class WebDavClient @Inject constructor() {

    suspend fun testConnection(config: WebDavConfig): WebDavResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = open(CloudSyncPolicy.buildBaseUrl(config.serverUrl), config, "OPTIONS").apply {
                setRequestProperty("Depth", "0")
            }
            val code = connection.responseCode
            if (code in 200..299 || code == 405) {
                WebDavResult.Success()
            } else {
                WebDavResult.Error(CloudSyncPolicy.describeHttpError(code), code)
            }
        } catch (e: Exception) {
            WebDavResult.Error(friendlyNetworkError(e), null)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun upload(config: WebDavConfig, file: File): WebDavResult = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) {
            return@withContext WebDavResult.Error("本地备份文件不存在或为空")
        }
        var connection: HttpURLConnection? = null
        try {
            val url = CloudSyncPolicy.buildFileUrl(config.serverUrl, config.remoteFileName)
            connection = open(url, config, "PUT").apply {
                doOutput = true
                setRequestProperty("Content-Type", "application/octet-stream")
                setFixedLengthStreamingMode(file.length())
            }
            connection.outputStream.buffered().use { out ->
                file.inputStream().buffered().use { input -> input.copyTo(out) }
            }
            val code = connection.responseCode
            if (code in 200..299) {
                WebDavResult.Success(file.length())
            } else {
                WebDavResult.Error(CloudSyncPolicy.describeHttpError(code), code)
            }
        } catch (e: Exception) {
            WebDavResult.Error(friendlyNetworkError(e), null)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun download(config: WebDavConfig, target: File): WebDavResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        val temp = File(target.parentFile ?: target.absoluteFile.parentFile, "${target.name}.part")
        try {
            val url = CloudSyncPolicy.buildFileUrl(config.serverUrl, config.remoteFileName)
            connection = open(url, config, "GET")
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext WebDavResult.Error(CloudSyncPolicy.describeHttpError(code), code)
            }
            target.parentFile?.mkdirs()
            temp.delete()
            var total = 0L
            connection.inputStream.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > BackupValidationPolicy.MAX_TOTAL_BYTES) {
                            throw IOException("云端备份文件超过大小限制")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            WebDavResult.Success(total)
        } catch (e: Exception) {
            temp.delete()
            WebDavResult.Error(friendlyNetworkError(e), null)
        } finally {
            connection?.disconnect()
        }
    }

    private fun open(url: String, config: WebDavConfig, method: String): HttpURLConnection {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "RecallingMemories-Android-WebDAV")
            setRequestProperty("Accept", "*/*")
            val token = Base64.getEncoder().encodeToString(
                "${config.username}:${config.password}".toByteArray(Charsets.UTF_8)
            )
            setRequestProperty("Authorization", "Basic $token")
        }
        return connection
    }

    private fun friendlyNetworkError(e: Exception): String = when (e) {
        is SocketTimeoutException -> "连接 WebDAV 超时，请检查网络或服务器地址"
        is UnknownHostException -> "无法解析 WebDAV 服务器地址，请检查网络"
        is javax.net.ssl.SSLException -> "HTTPS 证书校验失败，请确认服务器地址与证书"
        is IOException -> e.message?.takeIf { it.isNotBlank() }?.let { "网络请求失败：$it" }
            ?: "网络请求失败，请检查网络"
        else -> "WebDAV 请求失败，请检查配置与网络"
    }
}
