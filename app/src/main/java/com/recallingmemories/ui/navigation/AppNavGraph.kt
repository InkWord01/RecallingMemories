package com.recallingmemories.ui.navigation

import android.content.Intent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recallingmemories.service.OnboardingService
import com.recallingmemories.ui.component.BottomNavBar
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
import com.recallingmemories.ui.profile.LegalContent
import com.recallingmemories.ui.profile.LegalTextScreen
import com.recallingmemories.ui.profile.UserManualScreen
import com.recallingmemories.ui.settings.ThemeSettingsScreen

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
        OnboardingScreen(onFinish = {
            val service = OnboardingService(context)
            service.markCompleted()
            showOnboarding = false
        })
        return
    }

    val tabs = listOf(Tab.Record, Tab.Timeline, Tab.Map, Tab.Profile)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in tabs.map { it.route }

    // 解析启动 Intent 的 deep link（recallingmemories://record | on-this-day | memory/{id}），
    // 来源：通知点击、桌面 widget（待接入）等。原实现接收 intent 却从不解析，深链被吞。
    var deepLinkHandled by remember { mutableStateOf(false) }
    LaunchedEffect(intent) {
        if (deepLinkHandled) return@LaunchedEffect
        val data = intent?.data ?: return@LaunchedEffect
        deepLinkHandled = true
        when (data.host) {
            "record" -> navController.navigate(Screen.Record.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            "on-this-day" -> navController.navigate(Screen.OnThisDay.route)
            "memory" -> {
                val id = data.lastPathSegment
                if (!id.isNullOrEmpty()) {
                    navController.navigate(Screen.MemoryDetail.createRoute(id))
                }
            }
        }
    }

    Scaffold(
        // 仅以状态栏作为内容区顶部 inset，避免 safeDrawing 把 displayCutout
        // 与 statusBars 取并集后在 OPPO/真我挖孔屏上重复计入、造成顶部异常空白。
        // 底部导航栏的 gesture inset 由 BottomNavBar 自行处理。
        contentWindowInsets = WindowInsets.statusBars,
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(
                    tabs = tabs,
                    currentRoute = currentRoute,
                    onTabSelected = { tab ->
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
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Record.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Screen.Record.route) {
                RecordScreen(
                    onNavigateToTimeline = {
                        navController.navigate(Screen.Timeline.route) {
                            popUpTo(Screen.Record.route) {
                                saveState = false
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    },
                    onNavigateToSearch = {
                        navController.navigate(Screen.Search.route)
                    },
                    onShareMemory = { memoryId ->
                        navController.navigate(Screen.ShareComposer.createRoute(memoryId))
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
                    },
                    onRecordClick = {
                        navController.navigate(Screen.Record.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onMoreNavigate = { key ->
                        val route = when (key) {
                            "on_this_day" -> Screen.OnThisDay.route
                            "export" -> Screen.Export.route
                            "people_management" -> Screen.PeopleManagement.route
                            "cloud_sync" -> Screen.CloudSyncSettings.route
                            else -> return@TimelineScreen
                        }
                        navController.navigate(route)
                    }
                )
            }

            composable(Screen.Map.route) {
                MapScreen(
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    },
                    onRecordClick = {
                        navController.navigate(Screen.Record.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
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
                    onTermsOfServiceClick = { navController.navigate(Screen.TermsOfService.route) },
                    onThemeSettingsClick = { navController.navigate(Screen.ThemeSettings.route) }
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
                LegalTextScreen(
                    title = "帮助中心",
                    paragraphs = LegalContent.helpCenter,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.PrivacyPolicy.route) {
                LegalTextScreen(
                    title = "隐私协议",
                    paragraphs = LegalContent.privacyPolicy,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.TermsOfService.route) {
                LegalTextScreen(
                    title = "用户协议",
                    paragraphs = LegalContent.termsOfService,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.ThemeSettings.route) {
                ThemeSettingsScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }
        }
    }
}
