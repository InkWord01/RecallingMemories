package com.recallingmemories.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMergeTest {

    @Test
    fun mergesDuplicateNumbersAndPrefersMobileAsPrimaryPhone() {
        val rows = listOf(
            ContactRow(
                contactId = 7L,
                lookupKey = "lookup-7",
                displayName = "林夏",
                number = "025-8888 6666",
                phoneType = 3 // WORK
            ),
            ContactRow(
                contactId = 7L,
                lookupKey = "lookup-7",
                displayName = "林夏",
                number = "138 0013 8000",
                phoneType = CONTACT_PHONE_TYPE_MOBILE,
                photoUri = "content://contacts/contacts/7/photo"
            ),
            // 同一个号码的不同写法只保留一条
            ContactRow(
                contactId = 7L,
                lookupKey = "lookup-7",
                displayName = "林夏",
                number = "13800138000",
                phoneType = CONTACT_PHONE_TYPE_MOBILE
            )
        )

        val contacts = mergeContactRows(rows)

        assertEquals(1, contacts.size)
        val contact = contacts.single()
        assertEquals("林夏", contact.name)
        assertEquals("lookup-7", contact.identifier)
        assertEquals("138 0013 8000", contact.primaryPhone)
        assertEquals(2, contact.phones.size)
        assertEquals("content://contacts/contacts/7/photo", contact.photoUri)
    }

    @Test
    fun fallsBackToPhoneNumberWhenNameMissingAndKeepsNamedRowsWithoutNumber() {
        val rows = listOf(
            ContactRow(contactId = 1L, lookupKey = null, displayName = "  ", number = "13900001111", phoneType = 2),
            ContactRow(contactId = 2L, lookupKey = "k2", displayName = "无号码", number = "  ", phoneType = 2),
            ContactRow(contactId = 3L, lookupKey = "k3", displayName = "Bob", number = "13700002222", phoneType = 2),
            // 姓名与号码都为空的脏数据应丢弃
            ContactRow(contactId = 4L, lookupKey = "k4", displayName = null, number = null, phoneType = 0)
        )

        val contacts = mergeContactRows(rows)

        assertEquals(setOf("Bob", "13900001111", "无号码"), contacts.map { it.name }.toSet())
        assertEquals(3, contacts.size)
        val unnamed = contacts.first { it.name == "13900001111" }
        assertEquals("1", unnamed.identifier)
        assertTrue(contacts.first { it.name == "无号码" }.phones.isEmpty())
    }

    @Test
    fun filtersContactsByNameOrPhoneDigits() {
        val contacts = listOf(
            ContactCandidate(1L, "k1", "林夏", listOf("138-0013-8000"), null),
            ContactCandidate(2L, "k2", "王小明", listOf("139 0000 1111"), null)
        )

        assertEquals(contacts, filterContactCandidates(contacts, "  "))
        assertEquals(listOf("林夏"), filterContactCandidates(contacts, "林").map { it.name })
        assertEquals(listOf("林夏"), filterContactCandidates(contacts, "1380013").map { it.name })
        assertEquals(listOf("王小明"), filterContactCandidates(contacts, "1111").map { it.name })
        assertTrue(filterContactCandidates(contacts, "不存在").isEmpty())
    }
}