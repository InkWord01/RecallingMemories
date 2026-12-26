package com.recallingmemories.domain.mapper

import com.recallingmemories.data.model.PersonEntity
import com.recallingmemories.domain.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.UUID

class PersonMapperTest {

    @Test
    fun mapsNewProfileFieldsBetweenEntityAndDomain() {
        val id = UUID.randomUUID()
        val entity = PersonEntity(
            id = id.toString(),
            name = "林夏",
            phone = "13800138000",
            contactIdentifier = "wx_linxia",
            avatarPath = "avatar.jpg",
            relationship = "朋友",
            birthday = "1998-06-18",
            note = "大学室友"
        )

        val domain = MemoryMapper.toDomain(entity)

        assertEquals(id, domain.id)
        assertEquals("林夏", domain.name)
        assertEquals("13800138000", domain.phone)
        assertEquals("朋友", domain.relationship)
        assertEquals("1998-06-18", domain.birthday)
        assertEquals("大学室友", domain.note)

        val roundTrip = MemoryMapper.toEntity(domain)
        assertEquals(entity, roundTrip)
    }

    @Test
    fun keepsNewProfileFieldsOptional() {
        val entity = PersonEntity(id = "legacy-id", name = "旧人物")

        val domain = MemoryMapper.toDomain(entity)

        assertEquals("旧人物", domain.name)
        assertEquals("旧人物", domain.name)
        assertNull(domain.phone)
        assertNull(domain.relationship)
        assertNull(domain.birthday)
        assertNull(domain.note)
        assertNull(MemoryMapper.toEntity(domain).relationship)
    }
}