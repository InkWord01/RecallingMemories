package com.recallingmemories.domain.usecase

import com.recallingmemories.domain.model.UpdateEvaluation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    private fun releaseJson(
        tag: String,
        body: String,
        draft: Boolean = false,
        assets: String = "[]"
    ): String = """
        {
          "tag_name": "$tag",
          "name": "Release $tag",
          "body": "$body",
          "html_url": "https://github.com/InkWord01/RecallingMemories/releases/tag/$tag",
          "published_at": "2026-12-20T00:00:00Z",
          "draft": $draft,
          "assets": $assets
        }
    """.trimIndent()

    @Test
    fun parseVersionCodeFromBodyReadsBuildMarkerAndVersionCodeAlias() {
        assertEquals(46, UpdatePolicy.parseVersionCodeFromBody("## 拾忆 v0.1.45\nBuild: 46\n- 新功能"))
        assertEquals(47, UpdatePolicy.parseVersionCodeFromBody("版本说明\nversionCode=47"))
        assertNull(UpdatePolicy.parseVersionCodeFromBody("没有版本号标记"))
    }

    @Test
    fun evaluateNewerBuildMarkerReturnsAvailableWithApkAsset() {
        val assets = """[
          {"name":"app-release.apk.sha256","browser_download_url":"https://example.com/app-release.apk.sha256"},
          {"name":"app-release.apk","browser_download_url":"https://example.com/app-release.apk"}
        ]"""
        val json = releaseJson(
            tag = "v0.1.45",
            body = "## 拾忆 v0.1.45\\nBuild: 46\\n- 新增云同步准备",
            assets = assets
        )
        val result = UpdatePolicy.evaluate(json, currentVersionCode = 45, currentVersionName = "0.1.44")
        assertTrue(result is UpdateEvaluation.Available)
        val info = (result as UpdateEvaluation.Available).info
        assertEquals("v0.1.45", info.tagName)
        assertEquals("0.1.45", info.versionName)
        assertEquals(46, info.versionCode)
        assertEquals("https://example.com/app-release.apk", info.downloadUrl)
        assertEquals("https://github.com/InkWord01/RecallingMemories/releases/tag/v0.1.45", info.htmlUrl)
        assertTrue(info.releaseNotes.contains("新增云同步准备"))
    }

    @Test
    fun evaluateSameOrOlderBuildMarkerReturnsUpToDate() {
        val same = releaseJson("v0.1.44", "Build: 45")
        assertEquals(
            UpdateEvaluation.UpToDate,
            UpdatePolicy.evaluate(same, currentVersionCode = 45, currentVersionName = "0.1.44")
        )
        val older = releaseJson("v0.1.43", "Build: 44")
        assertEquals(
            UpdateEvaluation.UpToDate,
            UpdatePolicy.evaluate(older, currentVersionCode = 45, currentVersionName = "0.1.44")
        )
    }

    @Test
    fun semverFallbackComparesTagWhenBuildMarkerMissing() {
        val newer = releaseJson("v0.1.45", "旧版发布说明，没有构建号")
        val result = UpdatePolicy.evaluate(newer, currentVersionCode = 45, currentVersionName = "0.1.44")
        assertTrue(result is UpdateEvaluation.Available)
        assertNull((result as UpdateEvaluation.Available).info.versionCode)

        val same = releaseJson("v0.1.44", "旧版发布说明")
        assertEquals(
            UpdateEvaluation.UpToDate,
            UpdatePolicy.evaluate(same, currentVersionCode = 45, currentVersionName = "0.1.44")
        )
        assertEquals(1, UpdatePolicy.compareVersions("v0.1.45", "0.1.44"))
        assertEquals(0, UpdatePolicy.compareVersions("0.1.44", "0.1.44"))
        assertEquals(-1, UpdatePolicy.compareVersions("0.1.9", "0.1.44"))
    }

    @Test
    fun invalidJsonMissingTagAndDraftReturnInvalid() {
        assertEquals(
            UpdateEvaluation.Invalid,
            UpdatePolicy.evaluate("not json", 45, "0.1.44")
        )
        assertEquals(
            UpdateEvaluation.Invalid,
            UpdatePolicy.evaluate("""{"body":"no tag"}""", 45, "0.1.44")
        )
        assertEquals(
            UpdateEvaluation.Invalid,
            UpdatePolicy.evaluate(releaseJson("v0.1.45", "Build: 46", draft = true), 45, "0.1.44")
        )
    }

    @Test
    fun evaluateHandlesMissingAssetsAndBody() {
        val json = """{"tag_name":"v0.1.45","html_url":"https://example.com/release"}"""
        val result = UpdatePolicy.evaluate(json, currentVersionCode = 45, currentVersionName = "0.1.44")
        assertTrue(result is UpdateEvaluation.Available)
        val info = (result as UpdateEvaluation.Available).info
        assertEquals("v0.1.45", info.tagName)
        assertNull(info.versionCode)
        assertNull(info.downloadUrl)
        assertEquals("", info.releaseNotes)
    }
}
