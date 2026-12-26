package com.recallingmemories.service

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** 通讯录查询得到的一行原始数据（一位联系人可能有多个号码，对应多行）。 */
data class ContactRow(
    val contactId: Long,
    val lookupKey: String?,
    val displayName: String?,
    val number: String?,
    val phoneType: Int,
    val photoUri: String? = null
)

/** 供导入界面展示与写入的通讯录联系人。 */
data class ContactCandidate(
    val contactId: Long,
    val lookupKey: String?,
    val name: String,
    val phones: List<String>,
    val photoUri: String?
) {
    val primaryPhone: String get() = phones.firstOrNull().orEmpty()

    /** 写入 person.contactIdentifier 的去重标识：优先 lookupKey，退回 contactId。 */
    val identifier: String get() = lookupKey?.takeIf { it.isNotBlank() } ?: contactId.toString()
}

/** 与 ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE 保持一致，避免纯逻辑函数依赖 Android 框架。 */
const val CONTACT_PHONE_TYPE_MOBILE = 2

private fun normalizePhoneNumber(value: String): String =
    value.filter { it.isDigit() || it == '+' }

/**
 * 把通讯录多行数据合并为联系人列表：
 * - 同一联系人多个号码去重（按数字归一化），手机号（TYPE_MOBILE）排在前面作为主号码；
 * - 没有姓名的联系人退回显示主号码，姓名与号码都为空的脏数据丢弃；
 * - 按姓名中文排序。
 */
fun mergeContactRows(rows: List<ContactRow>): List<ContactCandidate> {
    val collator = Collator.getInstance(Locale.CHINA)
    val byName = Comparator<ContactCandidate> { a, b -> collator.compare(a.name, b.name) }
    return rows
        .groupBy { it.contactId }
        .mapNotNull { (contactId, group) ->
            val numbers = group
                .mapNotNull { row -> row.number?.trim()?.takeIf { it.isNotEmpty() }?.let { row.phoneType to it } }
                .filter { (_, number) -> normalizePhoneNumber(number).isNotEmpty() }
                .distinctBy { (_, number) -> normalizePhoneNumber(number) }
                // sortedBy 是稳定排序，手机号优先，其余保持通讯录原始顺序。
                .sortedBy { (type, _) -> if (type == CONTACT_PHONE_TYPE_MOBILE) 0 else 1 }
                .map { (_, number) -> number }
            val name = group.firstNotNullOfOrNull { row -> row.displayName?.trim()?.takeIf { it.isNotEmpty() } }
                ?: numbers.firstOrNull()
            val photoUri = group.firstNotNullOfOrNull { row -> row.photoUri?.trim()?.takeIf { it.isNotEmpty() } }
            val lookupKey = group.firstNotNullOfOrNull { row -> row.lookupKey?.trim()?.takeIf { it.isNotEmpty() } }
            if (name == null) return@mapNotNull null
            ContactCandidate(
                contactId = contactId,
                lookupKey = lookupKey,
                name = name,
                phones = numbers,
                photoUri = photoUri
            )
        }
        .sortedWith(byName.thenBy { it.contactId })
}

/** 按姓名或手机号过滤通讯录联系人（忽略大小写与号码中的空格/连字符）。 */
fun filterContactCandidates(contacts: List<ContactCandidate>, query: String): List<ContactCandidate> {
    val q = query.trim()
    if (q.isEmpty()) return contacts
    val qDigits = q.filter { it.isDigit() }
    return contacts.filter { candidate ->
        candidate.name.contains(q, ignoreCase = true) ||
            candidate.phones.any { phone ->
                phone.contains(q, ignoreCase = true) ||
                    (qDigits.isNotEmpty() && phone.filter { it.isDigit() }.contains(qDigits))
            }
    }
}

/**
 * 读取本机通讯录（仅包含有手机号的联系人），并把联系人头像复制到应用内部存储。
 * 需要调用方已获得 READ_CONTACTS 运行时权限。
 */
@Singleton
class ContactsService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        /** 联系人头像只取缩略图级别的内容，单张上限 10MB，避免异常数据占满空间。 */
        private const val MAX_AVATAR_BYTES = 10L * 1024 * 1024
    }

    suspend fun loadContacts(): List<ContactCandidate> = withContext(Dispatchers.IO) {
        val rows = ArrayList<ContactRow>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numberIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                while (cursor.moveToNext()) {
                    val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    val thumbUri = if (thumbIdx >= 0) cursor.getString(thumbIdx) else null
                    rows += ContactRow(
                        contactId = cursor.getLong(idIdx),
                        lookupKey = if (lookupIdx >= 0) cursor.getString(lookupIdx) else null,
                        displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else null,
                        number = if (numberIdx >= 0) cursor.getString(numberIdx) else null,
                        phoneType = if (typeIdx >= 0) cursor.getInt(typeIdx) else 0,
                        photoUri = photoUri?.takeIf { it.isNotBlank() } ?: thumbUri
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        mergeContactRows(rows)
    }

    /**
     * 把通讯录联系人头像（content:// Uri）复制到应用内部 Attachments 目录，
     * 返回可写入 person.avatarPath 的路径；失败返回 null（导入时退回姓名首字头像）。
     * 应在 IO 线程调用。
     */
    fun copyAvatar(photoUri: String): String? = runCatching {
        val uri = Uri.parse(photoUri)
        val temp = File(context.cacheDir, "contact_avatar_${UUID.randomUUID()}.jpg")
        try {
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: 0L
            if (copied <= 0L) return@runCatching null
            AttachmentStore.saveFromFile(
                source = temp,
                kindRaw = "photo",
                extension = "jpg",
                maxBytes = MAX_AVATAR_BYTES
            )?.path
        } finally {
            temp.delete()
        }
    }.getOrNull()
}