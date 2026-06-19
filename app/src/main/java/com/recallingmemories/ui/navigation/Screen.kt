package com.recallingmemories.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    data object Record : Screen("record")
    data object Timeline : Screen("timeline")
    data object Map : Screen("map")
    data object Profile : Screen("profile")
    data object Search : Screen("search")
    data object MemoryDetail : Screen("memory/{memoryId}") {
        fun createRoute(memoryId: String) = "memory/$memoryId"
    }
    data object ShareComposer : Screen("share/{memoryId}") {
        fun createRoute(memoryId: String) = "share/$memoryId"
    }
    data object OnThisDay : Screen("on_this_day")
    data object About : Screen("about")
    data object HelpCenter : Screen("help_center")
    data object NotificationSettings : Screen("notification_settings")
    data object PeopleManagement : Screen("people_management")
    data object CloudSyncSettings : Screen("cloud_sync_settings")
    data object Export : Screen("export")
    data object UserManual : Screen("user_manual")
    data object PrivacyPolicy : Screen("privacy_policy")
    data object TermsOfService : Screen("terms_of_service")
    data object Onboarding : Screen("onboarding")
}

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Record("record", "记录", Icons.Default.Edit),
    Timeline("timeline", "时光", Icons.Default.List),
    Map("map", "足迹", Icons.Default.LocationOn),
    Profile("profile", "我的", Icons.Default.Person)
}
