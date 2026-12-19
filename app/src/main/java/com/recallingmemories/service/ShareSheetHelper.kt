package com.recallingmemories.service

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 分享工具：将渲染好的分享卡片字节写入缓存目录并通过 FileProvider 暴露，
 * 再调用系统 ShareSheet 完成分享（可发送到相册、微信、QQ 等任意支持图片的目标 App）。
 */
object ShareSheetHelper {

    /** 缓存子目录，与 file_paths.xml 中 cache-path 声明一致 */
    private const val SHARE_DIR = "share_cards"

    suspend fun shareImage(
        context: Context,
        imageData: ByteArray,
        title: String = "分享到",
        fileName: String = "recalling_memory.jpg"
    ): Boolean = withContext(Dispatchers.IO) {
        if (imageData.isEmpty()) return@withContext false
        try {
            val shareDir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            val file = File(shareDir, fileName)
            file.writeBytes(imageData)

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 真正把卡片保存到系统相册（MediaStore），而不是只弹系统分享面板。
     * API 29+ 用 MediaStore RELATIVE_PATH 写入 Pictures/拾忆分享；低版本需调用方先取得
     * WRITE_EXTERNAL_STORAGE 权限后写入公共 Pictures 目录并触发媒体扫描。
     *
     * @return 是否保存成功。
     */
    suspend fun saveToGallery(
        context: Context,
        imageData: ByteArray,
        fileName: String = "recalling_memory_${System.currentTimeMillis()}.jpg"
    ): Boolean = withContext(Dispatchers.IO) {
        if (imageData.isEmpty()) return@withContext false

        try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/拾忆分享")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val uri = resolver.insert(collection, values) ?: return@withContext false
            // 输出流为 null 时必须删除空条目并返回失败，否则会留下 0 字节的相册条目并误报成功。
            val outputStream = resolver.openOutputStream(uri)
            if (outputStream == null) {
                resolver.delete(uri, null, null)
                return@withContext false
            }
            outputStream.use { it.write(imageData) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                // 低版本：让 MediaScanner 扫描使图库立即可见。
                val scan = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE)
                scan.data = uri
                context.sendBroadcast(scan)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 提示保存结果。 */
    fun toastSaveResult(context: Context, ok: Boolean) {
        Toast.makeText(
            context,
            if (ok) "已保存到相册「Pictures/拾忆分享」" else "保存失败，请重试",
            Toast.LENGTH_SHORT
        ).show()
    }
}