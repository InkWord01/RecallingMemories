package com.recallingmemories.domain.model

import java.util.UUID

data class Person(
    val id: UUID = UUID.randomUUID(),
    val name: String = "",
    val phone: String? = null,
    val contactIdentifier: String? = null,
    val avatarPath: String? = null,
    val relationship: String? = null,
    val birthday: String? = null,
    val note: String? = null
)