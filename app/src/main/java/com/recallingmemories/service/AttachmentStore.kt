package com.recallingmemories.service

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private var appContext: Context? = null

        fun init(context: Context) {
            appContext = context.applicationContext
        }

        fun getRootDir(): File {
            val ctx = appContext ?: throw IllegalStateException("AttachmentStore not initialized")
            val dir = File(ctx.filesDir, "Attachments")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        fun getFilePath(filename: String): String {
            return File(getRootDir(), filename).absolutePath
        }

        fun loadData(path: String): ByteArray? {
            return try {
                val file = if (File(path).isAbsolute) {
                    File(path)
                } else {
                    File(getRootDir(), path)
                }
                if (file.exists()) file.readBytes() else null
            } catch (e: Exception) {
                null
            }
        }

        fun deleteFile(path: String) {
            try {
                val file = if (File(path).isAbsolute) {
                    File(path)
                } else {
                    File(getRootDir(), path)
                }
                if (file.exists()) file.delete()
            } catch (_: Exception) {}
        }

        fun saveData(filename: String, data: ByteArray): String? {
            return try {
                val file = File(getRootDir(), filename)
                file.writeBytes(data)
                filename
            } catch (e: Exception) {
                null
            }
        }

        fun saveFromUri(context: Context, uri: Uri): com.recallingmemories.data.model.AttachmentEntity? {
            return try {
                // 用 .use 保证输入流在 copyTo 抛异常时也会关闭，避免 fd 泄漏。
                val inputStream = context.contentResolver.openInputStream(uri) ?: return null
                inputStream.use { stream ->
                    val mimeType = context.contentResolver.getType(uri)
                    val extension = when {
                        mimeType?.startsWith("image/") == true -> "jpg"
                        mimeType?.startsWith("video/") == true -> "mp4"
                        mimeType?.startsWith("audio/") == true -> "mp3"
                        else -> "bin"
                    }
                    val filename = "${UUID.randomUUID()}.$extension"
                    val file = File(getRootDir(), filename)
                    file.outputStream().use { output ->
                        stream.copyTo(output)
                    }

                    val kindRaw = when {
                        mimeType?.startsWith("image/") == true -> "photo"
                        mimeType?.startsWith("video/") == true -> "video"
                        mimeType?.startsWith("audio/") == true -> "audio"
                        else -> "file"
                    }

                    com.recallingmemories.data.model.AttachmentEntity(
                        id = UUID.randomUUID().toString(),
                        kindRaw = kindRaw,
                        path = filename,
                        createdAt = System.currentTimeMillis()
                    )
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
