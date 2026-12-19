package com.recallingmemories.domain.usecase

import java.net.URI
import java.net.URLEncoder
import java.util.Locale

/** 云同步配置校验、远端地址拼接与 HTTP 错误文案（纯逻辑，可在 JVM 单测）。 */
object CloudSyncPolicy {
    const val MIN_PASSPHRASE_LENGTH = 6

    fun validateServerUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return "请填写 WebDAV 服务器地址"
        val uri = try {
            URI(value)
        } catch (_: Exception) {
            return "WebDAV 地址格式不正确"
        }
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "https" && scheme != "http") return "WebDAV 地址需以 https:// 或 http:// 开头"
        if (uri.host.isNullOrBlank()) return "WebDAV 地址缺少主机名"
        if (!uri.userInfo.isNullOrBlank()) return "请不要把账号密码写在地址中，请填写到下方输入框"
        if (uri.query != null || uri.fragment != null) return "WebDAV 地址不能包含 ? 参数或 # 片段"
        return null
    }

    fun validateCredentials(url: String, username: String, password: String): String? {
        validateServerUrl(url)?.let { return it }
        if (username.isBlank()) return "请填写 WebDAV 账号"
        if (password.isBlank()) return "请填写 WebDAV 应用密码"
        return null
    }

    fun validateSyncPassphrase(passphrase: String): String? {
        if (passphrase.isBlank()) return "请填写同步加密口令"
        if (passphrase.length < MIN_PASSPHRASE_LENGTH) return "同步口令至少 $MIN_PASSPHRASE_LENGTH 位"
        return null
    }

    /** 规范化为以 / 结尾的目录地址，避免 WebDAV 集合地址缺少尾斜杠触发重定向。 */
    fun buildBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        val ascii = runCatching { URI(trimmed).toASCIIString().trimEnd('/') }.getOrDefault(trimmed)
        return "$ascii/"
    }

    fun buildFileUrl(baseUrl: String, fileName: String): String {
        val base = buildBaseUrl(baseUrl).trimEnd('/')
        val encodedName = URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")
        return "$base/$encodedName"
    }

    fun describeHttpError(code: Int): String = when (code) {
        401, 403 -> "WebDAV 账号或应用密码不正确（HTTP $code）"
        404 -> "云端还没有备份文件，请先上传（HTTP 404）"
        405 -> "WebDAV 服务器不允许该操作（HTTP 405）"
        409 -> "远端目录不存在，请先在 WebDAV 中创建该目录（HTTP 409）"
        413 -> "备份文件超过 WebDAV 服务器大小限制（HTTP 413）"
        423 -> "远端文件被锁定，请稍后重试（HTTP 423）"
        429 -> "WebDAV 请求过于频繁，请稍后重试（HTTP 429）"
        507 -> "WebDAV 云空间不足（HTTP 507）"
        in 500..599 -> "WebDAV 服务器异常（HTTP $code），请稍后重试"
        else -> "WebDAV 请求失败（HTTP $code）"
    }
}
