package com.recallingmemories.service

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.recallingmemories.data.db.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** 恢复前向用户展示的备份摘要。 */
data class BackupPreview(
    val createdAt: Long,
    val appVersionName: String,
    val appVersionCode: Long,
    val memoryCount: Int?,
    val attachmentCount: Int,
    val attachmentTotalBytes: Long,
    val dbSizeBytes: Long,
    val encrypted: Boolean
)

/** 检查备份文件的结果：可直接预览 / 需要口令 / 文件无法识别。 */
sealed interface BackupInspection {
    data class Ready(val preview: BackupPreview) : BackupInspection
    data object PasswordRequired : BackupInspection
    data class Error(val message: String) : BackupInspection
}

/**
 * 本地完整备份/恢复：把一致的数据库快照 + Attachments 目录打包为 zip（可选 AES-256-GCM 加密），反之恢复。
 *
 * 恢复策略：Room 在 App 进程内常驻连接，无法热替换 .db 文件，故采用「待恢复」标记 +
 * 重启应用：恢复时在临时目录解压校验，校验通过后写入标记；App 启动时在后台线程替换
 * DB 与附件，全部成功后才清除标记与待恢复目录，失败则保留现场以便重试。
 */
@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase
) {
    companion object {
        private const val TAG = "BackupService"
        private const val PREFS = "recalling_memories_prefs"
        private const val KEY_PENDING_RESTORE = "pending_restore_path"
        private const val DB_NAME = "recalling_memories.db"
        private const val BACKUP_DIR = "backups"
        private const val PENDING_DIR = "restore_pending"
        private const val STAGING_DIR = "restore_staging"
        private const val ATTACHMENTS_DIR = "Attachments"
        private const val ATTACHMENTS_ROLLBACK_DIR = "Attachments_rollback"
        private const val ATTACHMENTS_NEW_DIR = "Attachments_restore_new"
        private const val DECRYPT_TEMP_PREFIX = "backup_decrypt_"

        private const val MAX_ENTRIES = 20_000
        private const val MAX_ENTRY_BYTES = 512L * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
        private const val MAX_MANIFEST_BYTES = 512 * 1024
        private const val SQLITE_HEADER = "SQLite format 3\u0000"
    }

    /**
     * 导出完整备份（一致数据库快照 + 附件）为 zip，返回文件路径；失败返回 null。
     * @param password 为空时导出普通 zip；非空时导出 AES-256-GCM 加密备份（文件名带「_加密」）。
     */
    suspend fun exportBackup(password: String? = null): String? = withContext(Dispatchers.IO) {
        var zipFile: File? = null
        var plainZipFile: File? = null
        try {
            val dir = File(context.cacheDir, BACKUP_DIR).apply { mkdirs() }
            // 清理上次异常退出残留的临时明文包
            dir.listFiles()?.filter { it.isFile && it.name.startsWith("plain_") }?.forEach { it.delete() }
            val encrypted = !password.isNullOrBlank()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(Date())
            val fileName = "拾忆备份_${stamp}${if (encrypted) "_加密" else ""}.zip"
            val outFile = File(dir, fileName)
            zipFile = outFile
            val zipTarget = if (encrypted) {
                File(dir, "plain_${stamp}_${System.nanoTime()}.zip").also { plainZipFile = it }
            } else {
                outFile
            }

            val snapshotDir = File(context.cacheDir, "backup_snapshot").apply {
                deleteRecursively()
                mkdirs()
            }
            val snapshotDb = File(snapshotDir, DB_NAME)
            try {
                snapshotDatabase(snapshotDb)
                val attachments = AttachmentStore.getRootDir().listFiles()
                    ?.filter { it.isFile }
                    ?.sortedBy { it.name }
                    ?: emptyList()
                val memoryCount = countMemories(snapshotDb)

                ZipOutputStream(zipTarget.outputStream().buffered()).use { zos ->
                    val manifest = JSONObject().apply {
                        put("formatVersion", 2)
                        put("createdAt", System.currentTimeMillis())
                        put("appVersionName", appVersionName())
                        put("appVersionCode", appVersionCode())
                        put("dbFile", "db/$DB_NAME")
                        put("dbSize", snapshotDb.length())
                        put("dbSha256", sha256(snapshotDb))
                        if (memoryCount != null) put("memoryCount", memoryCount)
                        put("attachmentCount", attachments.size)
                        put("attachmentsTotalBytes", attachments.sumOf { it.length() })
                        put(
                            "attachments",
                            JSONArray().apply {
                                attachments.forEach { file ->
                                    put(
                                        JSONObject().apply {
                                            put("name", file.name)
                                            put("size", file.length())
                                        }
                                    )
                                }
                            }
                        )
                    }
                    addBytesToZip(zos, "manifest.json", manifest.toString(2).toByteArray(Charsets.UTF_8))
                    addFileToZip(zos, snapshotDb, "db/$DB_NAME")
                    attachments.forEach { file ->
                        addFileToZip(zos, file, "attachments/${file.name}")
                    }
                }
            } finally {
                snapshotDir.deleteRecursively()
            }

            if (encrypted) {
                val chars = password!!.toCharArray()
                try {
                    zipTarget.inputStream().buffered().use { input ->
                        outFile.outputStream().buffered().use { output ->
                            BackupCrypto.encrypt(input, output, chars)
                        }
                    }
                } finally {
                    chars.fill('\u0000')
                    zipTarget.delete()
                }
            }
            outFile.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "导出备份失败", e)
            zipFile?.delete()
            plainZipFile?.delete()
            null
        }
    }

    /**
     * 读取备份文件并解析 manifest，用于恢复前预览。
     * 加密备份在未提供口令时返回 [BackupInspection.PasswordRequired]；
     * 提供口令后会完整解密校验文件认证标签，再返回摘要。
     */
    suspend fun inspectBackup(zipUri: Uri, password: String? = null): BackupInspection =
        withContext(Dispatchers.IO) {
            try {
                val encrypted = isEncryptedBackup(zipUri)
                if (encrypted) {
                    if (password.isNullOrEmpty()) {
                        return@withContext BackupInspection.PasswordRequired
                    }
                    val temp = File(context.cacheDir, "$DECRYPT_TEMP_PREFIX${System.nanoTime()}.zip")
                    try {
                        decryptBackupToFile(zipUri, password, temp)
                        val manifest = temp.inputStream().buffered().use { readManifestFromZip(it) }
                        BackupInspection.Ready(buildPreview(manifest, encrypted = true))
                    } finally {
                        temp.delete()
                    }
                } else {
                    val stream = context.contentResolver.openInputStream(zipUri)
                        ?: return@withContext BackupInspection.Error("无法打开备份文件")
                    val manifest = stream.use { readManifestFromZip(it) }
                    BackupInspection.Ready(buildPreview(manifest, encrypted = false))
                }
            } catch (e: BackupCryptoException) {
                Log.w(TAG, "检查加密备份失败: ${e.message}")
                BackupInspection.Error("口令不正确或备份已损坏")
            } catch (e: Exception) {
                Log.e(TAG, "检查备份文件失败", e)
                BackupInspection.Error("无法识别该文件，请选择拾忆导出的备份 zip")
            }
        }

    /**
     * 从 zip Uri 恢复：在 staging 目录解压、限制大小与路径、校验数据库和校验和，
     * 全部通过后写入同步落盘的待恢复标记，由 App 启动阶段替换 DB/附件。
     * @param password 加密备份的口令；普通备份可为空。
     */
    suspend fun restoreBackup(zipUri: Uri, password: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            val stagingDir = File(context.filesDir, STAGING_DIR)
            var decryptedFile: File? = null
            try {
                stagingDir.deleteRecursively()
                stagingDir.mkdirs()

                val encrypted = isEncryptedBackup(zipUri)
                val inputStream: InputStream = if (encrypted) {
                    if (password.isNullOrEmpty()) {
                        stagingDir.deleteRecursively()
                        return@withContext false
                    }
                    val temp = File(context.cacheDir, "$DECRYPT_TEMP_PREFIX${System.nanoTime()}.zip")
                    decryptedFile = temp
                    decryptBackupToFile(zipUri, password, temp)
                    temp.inputStream()
                } else {
                    context.contentResolver.openInputStream(zipUri)
                        ?: return@withContext false
                }

                inputStream.use { rawInput ->
                    ZipInputStream(rawInput.buffered()).use { zis ->
                        var entry: ZipEntry? = zis.nextEntry
                        var entryCount = 0
                        var totalBytes = 0L
                        val rootCanonical = stagingDir.canonicalPath
                        val rootPrefix = rootCanonical + File.separator

                        while (entry != null) {
                            entryCount += 1
                            if (entryCount > MAX_ENTRIES) {
                                throw IOException("备份条目数量超过限制")
                            }
                            val entryName = entry.name
                            val target = File(stagingDir, entryName)
                            val targetCanonical = target.canonicalPath
                            if (targetCanonical != rootCanonical && !targetCanonical.startsWith(rootPrefix)) {
                                throw IOException("备份包含非法路径: $entryName")
                            }
                            if (entry.isDirectory) {
                                target.mkdirs()
                            } else {
                                target.parentFile?.mkdirs()
                                var entryBytes = 0L
                                target.outputStream().buffered().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    while (true) {
                                        val read = zis.read(buffer)
                                        if (read < 0) break
                                        entryBytes += read
                                        totalBytes += read
                                        if (entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                            throw IOException("备份文件超过大小限制")
                                        }
                                        output.write(buffer, 0, read)
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }

                val stagedDb = File(stagingDir, "db/$DB_NAME")
                if (!stagedDb.exists()) {
                    throw IOException("备份缺少数据库文件")
                }
                validateDatabaseFile(stagedDb)

                val manifestFile = File(stagingDir, "manifest.json")
                if (manifestFile.exists()) {
                    val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
                    val expectedSha = manifest.optString("dbSha256", "")
                    if (expectedSha.isNotBlank() && !expectedSha.equals(sha256(stagedDb), ignoreCase = true)) {
                        throw IOException("数据库校验和不匹配")
                    }
                }
                // 校验过程可能生成临时 -wal/-shm，不纳入待恢复目录。
                File(stagingDir, "db/$DB_NAME-wal").delete()
                File(stagingDir, "db/$DB_NAME-shm").delete()

                val pendingDir = File(context.filesDir, PENDING_DIR)
                if (pendingDir.exists()) pendingDir.deleteRecursively()
                if (!stagingDir.renameTo(pendingDir)) {
                    stagingDir.copyRecursively(pendingDir, overwrite = true)
                    stagingDir.deleteRecursively()
                }
                val committed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_PENDING_RESTORE, pendingDir.absolutePath)
                    .commit()
                if (!committed) {
                    pendingDir.deleteRecursively()
                    return@withContext false
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "解析备份文件失败", e)
                stagingDir.deleteRecursively()
                false
            } finally {
                decryptedFile?.delete()
            }
        }

    /**
     * App.onCreate 早期在后台线程调用：若存在待恢复标记，替换 DB 文件与附件。
     * 全部成功后才清除待恢复标记与 pending 目录；失败时回滚并保留标记以便重试。
     * @return true 表示完成了恢复。
     */
    fun applyPendingRestoreIfAny(): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pendingPath = prefs.getString(KEY_PENDING_RESTORE, null) ?: return false
        val pendingDir = File(pendingPath)
        if (!pendingDir.exists()) {
            Log.w(TAG, "待恢复目录不存在，清理标记: $pendingPath")
            prefs.edit().remove(KEY_PENDING_RESTORE).commit()
            return false
        }

        val dbFile = context.getDatabasePath(DB_NAME)
        val dbDir = dbFile.parentFile ?: return false
        val stagedDb = File(pendingDir, "db/$DB_NAME")
        val dbTemp = File(dbDir, "$DB_NAME.restore_new")
        val dbRollback = File(dbDir, "$DB_NAME.rollback")
        val walFile = File(dbDir, "$DB_NAME-wal")
        val shmFile = File(dbDir, "$DB_NAME-shm")
        val walRollback = File(dbDir, "$DB_NAME-wal.rollback")
        val shmRollback = File(dbDir, "$DB_NAME-shm.rollback")
        val attDir = File(context.filesDir, ATTACHMENTS_DIR)
        val attPending = File(pendingDir, "attachments")
        val newAttDir = File(context.filesDir, ATTACHMENTS_NEW_DIR)
        val rollbackAttDir = File(context.filesDir, ATTACHMENTS_ROLLBACK_DIR)

        var dbBackedUp = false
        var dbInstalled = false
        var attBackedUp = false
        var attInstalled = false
        try {
            if (!stagedDb.exists()) throw IOException("待恢复数据库不存在")
            validateDatabaseFile(stagedDb)
            File(pendingDir, "db/$DB_NAME-wal").delete()
            File(pendingDir, "db/$DB_NAME-shm").delete()

            dbDir.mkdirs()
            dbTemp.delete()
            stagedDb.copyTo(dbTemp, overwrite = true)

            newAttDir.deleteRecursively()
            newAttDir.mkdirs()
            if (attPending.exists()) {
                attPending.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        file.copyTo(File(newAttDir, file.name), overwrite = true)
                    }
                }
            }

            // 清理遗留的回滚文件
            dbRollback.delete()
            walRollback.delete()
            shmRollback.delete()
            rollbackAttDir.deleteRecursively()

            // 1) 交换数据库与 WAL/SHM
            if (dbFile.exists()) {
                if (!dbFile.renameTo(dbRollback)) throw IOException("无法备份旧数据库文件")
                dbBackedUp = true
            }
            if (walFile.exists()) walFile.renameTo(walRollback)
            if (shmFile.exists()) shmFile.renameTo(shmRollback)
            if (!dbTemp.renameTo(dbFile)) throw IOException("无法写入恢复数据库")
            dbInstalled = true

            // 2) 交换附件目录
            if (attDir.exists()) {
                if (!attDir.renameTo(rollbackAttDir)) throw IOException("无法备份旧附件目录")
                attBackedUp = true
            }
            if (!newAttDir.renameTo(attDir)) throw IOException("无法写入恢复附件目录")
            attInstalled = true

            // 3) 全部成功，清理回滚文件与待恢复标记
            dbRollback.delete()
            walRollback.delete()
            shmRollback.delete()
            rollbackAttDir.deleteRecursively()
            val removed = prefs.edit().remove(KEY_PENDING_RESTORE).commit()
            pendingDir.deleteRecursively()
            if (!removed) {
                Log.w(TAG, "恢复成功但清除待恢复标记失败，将在下次启动重试")
            }
            Log.i(TAG, "备份恢复完成")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "应用待恢复备份失败，保留标记以便重试", e)
            // 回滚已经发生的目录交换
            runCatching {
                if (attInstalled && attDir.exists()) attDir.deleteRecursively()
                if (attBackedUp && rollbackAttDir.exists()) rollbackAttDir.renameTo(attDir)
            }
            runCatching {
                if (dbInstalled && dbFile.exists()) dbFile.delete()
                if (dbBackedUp && dbRollback.exists()) dbRollback.renameTo(dbFile)
                if (walRollback.exists()) {
                    walFile.delete()
                    walRollback.renameTo(walFile)
                }
                if (shmRollback.exists()) {
                    shmFile.delete()
                    shmRollback.renameTo(shmFile)
                }
            }
            runCatching {
                dbTemp.delete()
                newAttDir.deleteRecursively()
                dbRollback.delete()
                walRollback.delete()
                shmRollback.delete()
                rollbackAttDir.deleteRecursively()
            }
            return false
        }
    }

    private fun isEncryptedBackup(uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            BackupCrypto.looksEncrypted(input)
        } ?: false
    }.getOrDefault(false)

    private fun decryptBackupToFile(uri: Uri, password: String, dest: File) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法打开备份文件")
        stream.use { input ->
            dest.outputStream().buffered().use { output ->
                val chars = password.toCharArray()
                try {
                    BackupCrypto.decrypt(input, output, chars)
                } finally {
                    chars.fill('\u0000')
                }
            }
        }
    }

    private fun readManifestFromZip(input: InputStream): JSONObject {
        ZipInputStream(input.buffered()).use { zis ->
            var count = 0
            while (true) {
                val entry = zis.nextEntry ?: break
                count += 1
                if (count > MAX_ENTRIES) {
                    throw IOException("备份条目数量超过限制")
                }
                if (!entry.isDirectory && entry.name.replace('\\', '/') == "manifest.json") {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val read = zis.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_MANIFEST_BYTES) {
                            throw IOException("备份描述文件过大")
                        }
                        out.write(buffer, 0, read)
                    }
                    return JSONObject(String(out.toByteArray(), Charsets.UTF_8))
                }
            }
        }
        throw IOException("备份缺少 manifest.json")
    }

    private fun buildPreview(manifest: JSONObject, encrypted: Boolean): BackupPreview {
        val formatVersion = manifest.optInt("formatVersion", 0)
        if (formatVersion < 2 || manifest.optString("dbFile").isBlank()) {
            throw IOException("不支持的备份格式")
        }
        val attachments = manifest.optJSONArray("attachments")
        var totalBytes = 0L
        if (attachments != null) {
            for (index in 0 until attachments.length()) {
                val item = attachments.optJSONObject(index) ?: continue
                totalBytes += item.optLong("size", 0L)
            }
        }
        val manifestTotal = manifest.optLong("attachmentsTotalBytes", -1L)
        if (manifestTotal >= 0 && totalBytes == 0L) totalBytes = manifestTotal
        val memoryCount = if (manifest.has("memoryCount")) manifest.optInt("memoryCount", 0) else null
        return BackupPreview(
            createdAt = manifest.optLong("createdAt", 0L),
            appVersionName = manifest.optString("appVersionName", ""),
            appVersionCode = manifest.optLong("appVersionCode", 0L),
            memoryCount = memoryCount,
            attachmentCount = manifest.optInt("attachmentCount", attachments?.length() ?: 0),
            attachmentTotalBytes = totalBytes,
            dbSizeBytes = manifest.optLong("dbSize", 0L),
            encrypted = encrypted
        )
    }

    private fun countMemories(dbFile: File): Int? = runCatching {
        val sqlite = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try {
            sqlite.rawQuery("SELECT COUNT(*) FROM memories", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
        } finally {
            runCatching { sqlite.close() }
        }
    }.getOrNull()

    private suspend fun snapshotDatabase(destFile: File) {
        // 先做 WAL checkpoint，使主数据库包含已提交数据；随后在写事务中复制主库文件，
        // 事务持有写锁期间不会产生新的写入，避免直接热拷贝 db/wal/shm 导致页版本不一致。
        repeat(3) { attempt ->
            var busy = 1
            database.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(TRUNCATE)")
                .use { cursor ->
                    if (cursor.moveToFirst() && cursor.columnCount >= 1) {
                        busy = cursor.getInt(0)
                    }
                }
            if (busy == 0) return@repeat
            if (attempt < 2) Thread.sleep(50)
        }
        database.withTransaction {
            val dbFile = context.getDatabasePath(DB_NAME)
            if (!dbFile.exists() || dbFile.length() == 0L) {
                throw IOException("数据库文件不存在或为空")
            }
            dbFile.inputStream().buffered().use { input ->
                destFile.outputStream().buffered().use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun validateDatabaseFile(file: File) {
        if (!file.exists() || file.length() < 100) {
            throw IOException("数据库文件不存在或过小")
        }
        val header = ByteArray(16)
        file.inputStream().use { input ->
            if (input.read(header) != 16) throw IOException("无法读取数据库文件头")
        }
        if (String(header, Charsets.US_ASCII) != SQLITE_HEADER) {
            throw IOException("数据库文件头无效")
        }
        val sqlite = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            val version = sqlite.version
            if (version < 1 || version > AppDatabase.DB_VERSION) {
                throw IOException("数据库版本不兼容: $version")
            }
            sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0) != "ok") {
                    throw IOException("数据库完整性检查失败")
                }
            }
            sqlite.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='memories' LIMIT 1",
                null
            ).use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw IOException("数据库缺少 memories 表")
                }
            }
        } finally {
            runCatching { sqlite.close() }
        }
    }

    private fun appVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    }.getOrDefault("")

    private fun appVersionCode(): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }.getOrDefault(0L)

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun addBytesToZip(zos: ZipOutputStream, entryName: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        zos.putNextEntry(ZipEntry(entryName))
        file.inputStream().buffered().use { it.copyTo(zos) }
        zos.closeEntry()
    }
}