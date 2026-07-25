package com.recallingmemories.service

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class ContactItem(
    val identifier: String,
    val displayName: String,
    val thumbnailData: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ContactItem) return false
        return identifier == other.identifier
    }

    override fun hashCode(): Int = identifier.hashCode()
}

@Singleton
class ContactsService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun fetchAll(): Result<List<ContactItem>> = withContext(Dispatchers.IO) {
        try {
            val contacts = mutableListOf<ContactItem>()

            val cursor = context.contentResolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                    ContactsContract.Contacts.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " ASC"
            )

            cursor?.use {
                val idIndex = it.getColumnIndex(ContactsContract.Contacts._ID)
                val nameIndex = it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)

                while (it.moveToNext()) {
                    val id = it.getString(idIndex) ?: continue
                    val name = it.getString(nameIndex) ?: "未命名"
                    contacts.add(ContactItem(identifier = id, displayName = name))
                }
            }

            Result.success(contacts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
