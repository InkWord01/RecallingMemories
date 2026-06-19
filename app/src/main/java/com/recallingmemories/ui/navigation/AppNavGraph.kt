package com.recallingmemories.ui.navigation

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recallingmemories.service.OnboardingService
import com.recallingmemories.ui.onboarding.OnboardingScreen
import com.recallingmemories.ui.profile.AboutScreen
import com.recallingmemories.ui.profile.ProfileScreen
import com.recallingmemories.ui.record.RecordScreen
import com.recallingmemories.ui.timeline.TimelineScreen
import com.recallingmemories.ui.timeline.MemoryDetailScreen
import com.recallingmemories.ui.map.MapScreen
import com.recallingmemories.ui.search.SearchScreen
import com.recallingmemories.ui.share.ShareComposerScreen
import com.recallingmemories.ui.onthistday.OnThisDayScreen
import com.recallingmemories.ui.settings.NotificationSettingsScreen
import com.recallingmemories.ui.people.PeopleManagementScreen
import com.recallingmemories.ui.settings.CloudSyncSettingsScreen
import com.recallingmemories.ui.export.ExportScreen
import com.recallingmemories.ui.profile.PlaceholderScreen
import com.recallingmemories.ui.profile.UserManualScreen

@Composable
fun AppNavGraph(intent: Intent? = null) {
    val navController = rememberNavController()
    val context = LocalContext.current
    var showOnboarding by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val service = OnboardingService(context)
        showOnboarding = service.needsToShow
    }

    if (showOnboarding) {
        OnboardingScreen(onFinish = { showOnboarding = false })
        return
    }

    val tabs = listOf(
        Tab.Record to Icons.Default.Edit,
        Tab.Timeline to Icons.Default.List,
        Tab.Map to Icons.Default.LocationOn,
        Tab.Profile to Icons.Default.Person
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in tabs.map { it.first.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { (tab, icon) ->
                        NavigationBarItem(
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Record.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Record.route) {
                RecordScreen(
                    onNavigateToTimeline = {
                        navController.navigate(Screen.Timeline.route)
                    }
                )
            }

            composable(Screen.Timeline.route) {
                TimelineScreen(
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    },
                    onSearchClick = {
                        navController.navigate(Screen.Search.route)
                    },
                    onShareClick = { memoryId ->
                        navController.navigate(Screen.ShareComposer.createRoute(memoryId))
                    }
                )
            }

            composable(Screen.Map.route) {
                MapScreen(
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    }
                )
            }

            composable(Screen.Profile.route) {
                ProfileScreen(
                    onAboutClick = { navController.navigate(Screen.About.route) },
                    onNotificationSettingsClick = { navController.navigate(Screen.NotificationSettings.route) },
                    onPeopleManagementClick = { navController.navigate(Screen.PeopleManagement.route) },
                    onCloudSyncClick = { navController.navigate(Screen.CloudSyncSettings.route) },
                    onExportClick = { navController.navigate(Screen.Export.route) },
                    onOnThisDayClick = { navController.navigate(Screen.OnThisDay.route) },
                    onUserManualClick = { navController.navigate(Screen.UserManual.route) },
                    onHelpCenterClick = { navController.navigate(Screen.HelpCenter.route) },
                    onPrivacyPolicyClick = { navController.navigate(Screen.PrivacyPolicy.route) },
                    onTermsOfServiceClick = { navController.navigate(Screen.TermsOfService.route) }
                )
            }

            composable(Screen.Search.route) {
                SearchScreen(
                    onBackClick = { navController.popBackStack() },
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    }
                )
            }

            composable(
                route = Screen.MemoryDetail.route,
                arguments = listOf(navArgument("memoryId") { type = NavType.StringType })
            ) { backStackEntry ->
                val memoryId = backStackEntry.arguments?.getString("memoryId") ?: return@composable
                MemoryDetailScreen(
                    memoryId = memoryId,
                    onBackClick = { navController.popBackStack() },
                    onShareClick = {
                        navController.navigate(Screen.ShareComposer.createRoute(memoryId))
                    }
                )
            }

            composable(
                route = Screen.ShareComposer.route,
                arguments = listOf(navArgument("memoryId") { type = NavType.StringType })
            ) { backStackEntry ->
                val memoryId = backStackEntry.arguments?.getString("memoryId") ?: return@composable
                ShareComposerScreen(
                    memoryId = memoryId,
                    onDismiss = { navController.popBackStack() }
                )
            }

            composable(Screen.OnThisDay.route) {
                OnThisDayScreen(
                    onBackClick = { navController.popBackStack() },
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    }
                )
            }

            composable(Screen.About.route) {
                AboutScreen(onBackClick = { navController.popBackStack() })
            }

            composable(Screen.NotificationSettings.route) {
                NotificationSettingsScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.PeopleManagement.route) {
                PeopleManagementScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.CloudSyncSettings.route) {
                CloudSyncSettingsScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.Export.route) {
                ExportScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.UserManual.route) {
                UserManualScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.HelpCenter.route) {
                PlaceholderScreen(
                    title = "帮助中心",
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.PrivacyPolicy.route) {
                PlaceholderScreen(
                    title = "隐私协议",
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.TermsOfService.route) {
                PlaceholderScreen(
                    title = "用户协议",
                    onBackClick = { navController.popBackStack() }
                )
            }
        }
    }
}
