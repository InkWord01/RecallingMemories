package com.recallingmemories.domain.model

import java.util.UUID

data class Person(
    val id: UUID = UUID.randomUUID(),
    val name: String = "",
    val contactIdentifier: String? = null,
    val avatarPath: String? = null
)
