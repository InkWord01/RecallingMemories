package com.recallingmemories.service

import com.recallingmemories.domain.model.WebDavConfig
import com.recallingmemories.domain.model.WebDavResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Base64
import kotlin.concurrent.thread

class WebDavClientTest {

    private data class CapturedRequest(
        val method: String,
        val path: String,
        val authorization: String?,
        val contentType: String?,
        val body: ByteArray
    )

    private suspend fun withServer(
        status: Int,
        responseBody: ByteArray = ByteArray(0),
        captured: (CapturedRequest) -> Unit = {},
        block: suspend (port: Int) -> Unit
    ) {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val worker = thread(name = "webdav-test-server") {
            try {
                server.accept().use { socket ->
                    socket.soTimeout = 5_000
                    val input = socket.getInputStream().buffered()
                    fun readLine(): String {
                        val out = ByteArrayOutputStream()
                        while (true) {
                            val b = input.read()
                            if (b < 0 || b == '\n'.code) break
                            if (b != '\r'.code) out.write(b)
                        }
                        return out.toString("UTF-8")
                    }
                    val requestLine = readLine()
                    val headers = linkedMapOf<String, String>()
                    while (true) {
                        val line = readLine()
                        if (line.isEmpty()) break
                        val idx = line.indexOf(':')
                        if (idx > 0) headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                    val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                    val body = ByteArray(contentLength)
                    var offset = 0
                    while (offset < contentLength) {
                        val read = input.read(body, offset, contentLength - offset)
                        if (read < 0) break
                        offset += read
                    }
                    val parts = requestLine.split(' ')
                    captured(
                        CapturedRequest(
                            method = parts.getOrElse(0) { "" },
                            path = parts.getOrElse(1) { "" },
                            authorization = headers["authorization"],
                            contentType = headers["content-type"],
                            body = body
                        )
                    )
                    val reason = if (status in 200..299) "OK" else "Error"
                    val head = "HTTP/1.1 $status $reason\r\nContent-Length: ${responseBody.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().write(head.toByteArray(Charsets.US_ASCII))
                    socket.getOutputStream().write(responseBody)
                    socket.getOutputStream().flush()
                }
            } catch (_: Exception) {
            }
        }
        try {
            block(server.localPort)
        } finally {
            server.close()
            worker.join(2_000)
        }
    }

    private fun config(port: Int) = WebDavConfig(
        serverUrl = "http://127.0.0.1:$port/dav/My%20Diary/",
        username = "alice",
        password = "app-password"
    )

    @Test
    fun testConnection_sendsOptionsWithBasicAuth() = runBlocking {
        var captured: CapturedRequest? = null
        withServer(status = 200, captured = { captured = it }) { port ->
            val result = WebDavClient().testConnection(config(port))
            assertTrue(result is WebDavResult.Success)
        }
        val req = captured!!
        assertEquals("OPTIONS", req.method)
        assertEquals("/dav/My%20Diary/", req.path)
        val expected = "Basic " + Base64.getEncoder().encodeToString("alice:app-password".toByteArray())
        assertEquals(expected, req.authorization)
    }

    @Test
    fun upload_putsFileWithBodyAndContentType() = runBlocking {
        val source = File.createTempFile("webdav-upload-", ".zip")
        val payload = ByteArray(200_000) { (it % 199).toByte() }
        source.writeBytes(payload)
        var captured: CapturedRequest? = null
        try {
            withServer(status = 201, captured = { captured = it }) { port ->
                val result = WebDavClient().upload(config(port), source)
                assertTrue(result is WebDavResult.Success)
                assertEquals(payload.size.toLong(), (result as WebDavResult.Success).bytes)
            }
            val req = captured!!
            assertEquals("PUT", req.method)
            assertEquals("/dav/My%20Diary/recallingmemories-backup.zip", req.path)
            assertEquals("application/octet-stream", req.contentType)
            assertTrue(payload.contentEquals(req.body))
        } finally {
            source.delete()
        }
    }

    @Test
    fun upload_unauthorizedReturnsFriendlyError() = runBlocking {
        val source = File.createTempFile("webdav-upload-", ".zip").apply { writeText("data") }
        try {
            withServer(status = 401) { port ->
                val result = WebDavClient().upload(config(port), source)
                assertTrue(result is WebDavResult.Error)
                result as WebDavResult.Error
                assertEquals(401, result.httpCode)
                assertTrue(result.message.contains("账号或应用密码不正确"))
            }
        } finally {
            source.delete()
        }
    }

    @Test
    fun download_missingReturns404MessageAndNoFile() = runBlocking {
        val target = File.createTempFile("webdav-dl-", ".zip").apply { delete() }
        withServer(status = 404) { port ->
            val result = WebDavClient().download(config(port), target)
            assertTrue(result is WebDavResult.Error)
            result as WebDavResult.Error
            assertEquals(404, result.httpCode)
            assertTrue(result.message.contains("云端还没有备份文件"))
            assertFalse(target.exists())
        }
    }

    @Test
    fun download_successWritesEncryptedBytesToTarget() = runBlocking {
        val payload = "RMENC001-fake-encrypted".toByteArray()
        val dir = File(System.getProperty("java.io.tmpdir"), "webdav-test-${System.nanoTime()}").apply { mkdirs() }
        val target = File(dir, "cloud.zip")
        var captured: CapturedRequest? = null
        try {
            withServer(status = 200, responseBody = payload, captured = { captured = it }) { port ->
                val result = WebDavClient().download(config(port), target)
                assertTrue(result is WebDavResult.Success)
                assertEquals(payload.size.toLong(), (result as WebDavResult.Success).bytes)
            }
            assertEquals("GET", captured!!.method)
            assertTrue(target.exists())
            assertTrue(payload.contentEquals(target.readBytes()))
        } finally {
            dir.deleteRecursively()
        }
    }
}
