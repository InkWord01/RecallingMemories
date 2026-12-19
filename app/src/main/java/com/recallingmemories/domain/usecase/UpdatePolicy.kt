package com.recallingmemories.domain.usecase

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.recallingmemories.domain.model.AppUpdateInfo
import com.recallingmemories.domain.model.UpdateEvaluation

/**
 * 检查更新的纯计算策略：
 * - 优先比较 Release 说明里的 `Build: <versionCode>`（发布工作流会自动写入）；
 * - 旧 Release 没有 Build 标记时，退化为语义版本号比较（tag 名 vs versionName）。
 */
object UpdatePolicy {

    private val BUILD_MARKER = Regex("(?i)\\b(?:build|versioncode)\\s*[:：=]?\\s*(\\d+)\\b")

    fun parseVersionCodeFromBody(body: String): Int? =
        BUILD_MARKER.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()

    fun compareVersions(a: String, b: String): Int {
        val pa = parseParts(a)
        val pb = parseParts(b)
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun parseParts(version: String): List<Int> =
        version.trim().trimStart('v', 'V')
            .substringBefore('-')
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    fun evaluate(
        releaseJson: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): UpdateEvaluation {
        val root = try {
            JsonParser.parseString(releaseJson)
        } catch (e: Exception) {
            return UpdateEvaluation.Invalid
        }
        if (!root.isJsonObject) return UpdateEvaluation.Invalid
        return evaluateObject(root.asJsonObject, currentVersionCode, currentVersionName)
    }

    private fun evaluateObject(
        obj: JsonObject,
        currentVersionCode: Int,
        currentVersionName: String
    ): UpdateEvaluation {
        if (obj.get("draft")?.takeIf { !it.isJsonNull }?.asBoolean == true) {
            return UpdateEvaluation.Invalid
        }
        val tagName = obj.get("tag_name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
        if (tagName.isEmpty()) return UpdateEvaluation.Invalid

        val releaseNotes = obj.get("body")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        val htmlUrl = obj.get("html_url")?.takeIf { !it.isJsonNull }?.asString
        val publishedAt = obj.get("published_at")?.takeIf { !it.isJsonNull }?.asString
        var apkUrl: String? = null
        val assets = obj.get("assets")
        if (assets != null && assets.isJsonArray) {
            for (asset in assets.asJsonArray) {
                if (!asset.isJsonObject) continue
                val assetObj = asset.asJsonObject
                val name = assetObj.get("name")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                val url = assetObj.get("browser_download_url")
                    ?.takeIf { !it.isJsonNull }?.asString
                if (name.endsWith(".apk", ignoreCase = true) && !url.isNullOrBlank()) {
                    apkUrl = url
                    break
                }
            }
        }

        val versionName = tagName.trimStart('v', 'V').ifBlank { tagName }
        val versionCode = parseVersionCodeFromBody(releaseNotes)
        val info = AppUpdateInfo(
            tagName = tagName,
            versionName = versionName,
            versionCode = versionCode,
            releaseNotes = releaseNotes.trim(),
            downloadUrl = apkUrl,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt
        )

        val newer = if (versionCode != null) {
            versionCode > currentVersionCode
        } else {
            compareVersions(versionName, currentVersionName) > 0
        }
        return if (newer) UpdateEvaluation.Available(info) else UpdateEvaluation.UpToDate
    }
}
