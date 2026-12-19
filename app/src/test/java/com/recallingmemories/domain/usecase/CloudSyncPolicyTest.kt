package com.recallingmemories.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncPolicyTest {

    @Test
    fun validateServerUrl_acceptsHttpsAndRejectsUnsafeOrMalformed() {
        assertNull(CloudSyncPolicy.validateServerUrl("https://dav.jianguoyun.com/dav/拾忆/"))
        assertNull(CloudSyncPolicy.validateServerUrl(" http://192.168.1.10:8080/webdav "))
        assertEquals("请填写 WebDAV 服务器地址", CloudSyncPolicy.validateServerUrl("  "))
        assertNotNull(CloudSyncPolicy.validateServerUrl("ftp://example.com/dav"))
        assertNotNull(CloudSyncPolicy.validateServerUrl("https://"))
        assertNotNull(CloudSyncPolicy.validateServerUrl("https://user:pass@example.com/dav"))
        assertNotNull(CloudSyncPolicy.validateServerUrl("https://example.com/dav?x=1"))
    }

    @Test
    fun validateCredentials_requiresAccountAndAppPassword() {
        assertNull(CloudSyncPolicy.validateCredentials("https://example.com/dav", "alice", "app-pass"))
        assertEquals("请填写 WebDAV 账号", CloudSyncPolicy.validateCredentials("https://example.com/dav", " ", "app-pass"))
        assertEquals("请填写 WebDAV 应用密码", CloudSyncPolicy.validateCredentials("https://example.com/dav", "alice", ""))
        assertNotNull(CloudSyncPolicy.validateCredentials("bad-url", "alice", "app-pass"))
    }

    @Test
    fun validateSyncPassphrase_enforcesMinimumLength() {
        assertEquals("请填写同步加密口令", CloudSyncPolicy.validateSyncPassphrase(""))
        assertNotNull(CloudSyncPolicy.validateSyncPassphrase("12345"))
        assertNull(CloudSyncPolicy.validateSyncPassphrase("123456"))
    }

    @Test
    fun buildFileUrl_appendsEncodedNameToNormalizedDirectory() {
        val url = CloudSyncPolicy.buildFileUrl("https://dav.example.com/dav/拾忆///", "recallingmemories-backup.zip")
        assertEquals(
            "https://dav.example.com/dav/%E6%8B%BE%E5%BF%86/recallingmemories-backup.zip",
            CloudSyncPolicy.buildBaseUrl("https://dav.example.com/dav/拾忆/") + "recallingmemories-backup.zip"
        )
        assertTrue(url.endsWith("/recallingmemories-backup.zip"))
        assertEquals(
            "https://dav.example.com/dav/My%20Memories/a%20b.zip",
            CloudSyncPolicy.buildFileUrl("https://dav.example.com/dav/My%20Memories", "a b.zip")
        )
    }

    @Test
    fun describeHttpError_coversAuthMissingAndQuota() {
        assertTrue(CloudSyncPolicy.describeHttpError(401).contains("账号或应用密码不正确"))
        assertTrue(CloudSyncPolicy.describeHttpError(403).contains("HTTP 403"))
        assertTrue(CloudSyncPolicy.describeHttpError(404).contains("云端还没有备份文件"))
        assertTrue(CloudSyncPolicy.describeHttpError(409).contains("远端目录不存在"))
        assertTrue(CloudSyncPolicy.describeHttpError(507).contains("云空间不足"))
        assertTrue(CloudSyncPolicy.describeHttpError(503).contains("服务器异常"))
    }
}
