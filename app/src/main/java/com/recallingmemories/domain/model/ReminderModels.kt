package com.recallingmemories.domain.model

/** 系统通知权限在通知设置页展示的三态。 */
enum class NotificationPermissionStatus {
    /** 通知权限与系统总开关均已开启。 */
    GRANTED,

    /** 尚未授权或可继续弹出系统申请框。 */
    CAN_REQUEST,

    /** 已被永久拒绝或系统总开关被关闭，只能去系统设置里打开。 */
    REQUIRES_SETTINGS
}
