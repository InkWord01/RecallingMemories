package com.recallingmemories.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    /** 手机号，可从本机通讯录导入或手动填写，可选。 */
    val phone: String? = null,
    val contactIdentifier: String? = null,
    val avatarPath: String? = null,
    /** 关系标签，如：家人、朋友、同事，也允许自定义文本。 */
    val relationship: String? = null,
    /** 生日，ISO 格式 yyyy-MM-dd，可选。 */
    val birthday: String? = null,
    /** 备注，可选。 */
    val note: String? = null
)