package com.recallingmemories.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    data object Record : Screen("record")
    data object Timeline : Screen("timeline")
    data object Map : Screen("map")
    data object Profile : Screen("profile")
    data object Search : Screen("search")
    data object Favorites : Screen("favorites")
    data object MemoryDetail : Screen("memory/{memoryId}") {
        fun createRoute(memoryId: String) = "memory/$memoryId"
    }
    data object MemoryEdit : Screen("memory/{memoryId}/edit") {
        fun createRoute(memoryId: String) = "memory/$memoryId/edit"
    }
    data object ShareComposer : Screen("share/{memoryId}") {
        fun createRoute(memoryId: String) = "share/$memoryId"
    }
    data object OnThisDay : Screen("on_this_day")
    data object Report : Screen("report/{year}/{month}") {
        fun createRoute(year: Int, month: Int) = "report/$year/$month"
    }
    data object About : Screen("about")
    data object HelpCenter : Screen("help_center")
    data object NotificationSettings : Screen("notification_settings")
    data object PeopleManagement : Screen("people_management")
    data object TagManagement : Screen("tag_management")
    data object PersonDetail : Screen("person/{personId}") {
        fun createRoute(personId: String) = "person/$personId"
    }
    data object CloudSyncSettings : Screen("cloud_sync_settings")
    data object Export : Screen("export")
    data object UserManual : Screen("user_manual")
    data object PrivacyPolicy : Screen("privacy_policy")
    data object TermsOfService : Screen("terms_of_service")
    data object Onboarding : Screen("onboarding")
    data object ThemeSettings : Screen("theme_settings")
    data object AppLockSettings : Screen("app_lock_settings")
    data object StorageSettings : Screen("storage_settings")
}

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    // 统一使用 Material 官方图标，四个图标的可视边界与视觉重心一致，避免底部导航看起来错位。
    Record("record", "记录", Icons.Default.Edit),
    Timeline("timeline", "时光", Icons.Default.DateRange),
    Map("map", "足迹", Icons.Default.LocationOn),
    Profile("profile", "我的", Icons.Default.Person)
}
