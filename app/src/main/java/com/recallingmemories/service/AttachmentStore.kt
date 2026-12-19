package com.recallingmemories.service

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private var appContext: Context? = null

        /** 单个附件上限，避免异常大文件耗尽内部存储或内存。 */
        const val MAX_ATTACHMENT_BYTES = 200L * 1024 * 1024

        /** loadData 兼容路径的单次读取上限；界面展示已改为 Coil 按文件加载。 */
        const val MAX_LOAD_BYTES = 20L * 1024 * 1024

        fun init(context: Context) {
            appContext = context.applicationContext
        }

        fun getRootDir(): File {
            val ctx = appContext ?: throw IllegalStateException("AttachmentStore not initialized")
            val dir = File(ctx.filesDir, "Attachments")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        /** 兼容相对文件名与历史绝对路径，统一解析为 File 对象。 */
        fun resolveFile(path: String): File {
            return if (File(path).isAbsolute) File(path) else File(getRootDir(), path)
        }

        fun getFilePath(filename: String): String {
            return resolveFile(filename).absolutePath
        }

        fun loadData(path: String): ByteArray? {
            return try {
                val file = resolveFile(path)
                if (file.exists() && file.length() <= MAX_LOAD_BYTES) file.readBytes() else null
            } catch (e: Exception) {
                null
            }
        }

        fun deleteFile(path: String) {
            try {
                val file = resolveFile(path)
                appContext?.let { ThumbnailGenerator.deleteThumbnail(it, file) }
                if (file.exists()) file.delete()
            } catch (_: Exception) {
            }
        }

        fun saveData(filename: String, data: ByteArray): String? {
            if (data.size > MAX_ATTACHMENT_BYTES) return null
            return try {
                val file = File(getRootDir(), filename)
                file.writeBytes(data)
                filename
            } catch (e: Exception) {
                null
            }
        }

        /**
         * 把 Uri 内容流式复制到内部 Attachments 目录，限制大小并先写临时文件再原子重命名；
         * 失败时清理临时文件，避免留下半截文件。应在 IO 线程调用。
         */
        fun saveFromUri(
            context: Context,
            uri: Uri,
            maxBytes: Long = MAX_ATTACHMENT_BYTES
        ): com.recallingmemories.data.model.AttachmentEntity? {
            val mimeType = context.contentResolver.getType(uri)
            val extension = resolveExtension(mimeType, uri)
            val kindRaw = when {
                mimeType?.startsWith("image/") == true -> "photo"
                mimeType?.startsWith("video/") == true -> "video"
                mimeType?.startsWith("audio/") == true -> "audio"
                else -> "file"
            }
            val filename = "${UUID.randomUUID()}.$extension"
            val finalFile = File(getRootDir(), filename)
            val tempFile = File(getRootDir(), "$filename.tmp")
            return try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return null
                inputStream.use { stream ->
                    tempFile.outputStream().buffered().use { output ->
                        copyWithLimit(stream, output, maxBytes)
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                val thumbnailPath = if (kindRaw == "photo") {
                    ThumbnailGenerator.ensurePhotoThumbnail(context, finalFile)?.absolutePath
                } else {
                    null
                }
                com.recallingmemories.data.model.AttachmentEntity(
                    id = UUID.randomUUID().toString(),
                    kindRaw = kindRaw,
                    path = filename,
                    thumbnailPath = thumbnailPath,
                    createdAt = System.currentTimeMillis()
                )
            } catch (e: Exception) {
                tempFile.delete()
                finalFile.delete()
                null
            }
        }

        /**
         * 把本地临时文件（例如相机拍摄的缓存照片）复制到内部 Attachments 目录；
         * 大小限制与原子写入策略与 [saveFromUri] 一致。应在 IO 线程调用。
         */
        fun saveFromFile(
            source: File,
            kindRaw: String = "photo",
            extension: String = "jpg",
            maxBytes: Long = MAX_ATTACHMENT_BYTES
        ): com.recallingmemories.data.model.AttachmentEntity? {
            if (!source.exists() || source.length() <= 0L || source.length() > maxBytes) return null
            val safeExtension = extension.takeIf { it.matches(Regex("[a-zA-Z0-9]{1,8}")) } ?: "jpg"
            val filename = "${UUID.randomUUID()}.${safeExtension.lowercase()}"
            val finalFile = File(getRootDir(), filename)
            val tempFile = File(getRootDir(), "$filename.tmp")
            return try {
                source.inputStream().use { input ->
                    tempFile.outputStream().buffered().use { output ->
                        copyWithLimit(input, output, maxBytes)
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                val thumbnailPath = if (kindRaw == "photo") {
                    appContext?.let { ThumbnailGenerator.ensurePhotoThumbnail(it, finalFile)?.absolutePath }
                } else {
                    null
                }
                com.recallingmemories.data.model.AttachmentEntity(
                    id = UUID.randomUUID().toString(),
                    kindRaw = kindRaw,
                    path = filename,
                    thumbnailPath = thumbnailPath,
                    createdAt = System.currentTimeMillis()
                )
            } catch (e: Exception) {
                tempFile.delete()
                finalFile.delete()
                null
            }
        }

        private fun resolveExtension(mimeType: String?, uri: Uri): String {
            val fromMime = mimeType?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?.takeIf { it.matches(Regex("[a-zA-Z0-9]{1,8}")) }
            if (fromMime != null) return fromMime.lowercase()
            return when {
                mimeType?.startsWith("image/") == true -> "jpg"
                mimeType?.startsWith("video/") == true -> "mp4"
                mimeType?.startsWith("audio/") == true -> "mp3"
                else -> {
                    val fromName = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
                    if (!fromName.isNullOrBlank() && fromName.matches(Regex("[a-z0-9]{1,8}"))) fromName else "bin"
                }
            }
        }

        @Throws(IOException::class)
        private fun copyWithLimit(input: InputStream, output: java.io.OutputStream, maxBytes: Long) {
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    throw IOException("附件超过大小限制")
                }
                output.write(buffer, 0, read)
            }
        }
    }
}