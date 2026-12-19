package com.recallingmemories.domain.model

/** 从 GitHub Releases 解析出的新版本信息。 */
data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int?,
    val releaseNotes: String,
    val downloadUrl: String?,
    val htmlUrl: String?,
    val publishedAt: String?
)

/** 关于页手动检查更新的四种状态。 */
sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersionName: String) : UpdateCheckState
    data class Available(val info: AppUpdateInfo) : UpdateCheckState
    data class Failed(val message: String) : UpdateCheckState
}

/** Release JSON 的纯解析/比较结果，便于单元测试。 */
sealed interface UpdateEvaluation {
    data object UpToDate : UpdateEvaluation
    data class Available(val info: AppUpdateInfo) : UpdateEvaluation
    data object Invalid : UpdateEvaluation
}
