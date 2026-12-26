package com.recallingmemories.ui.navigation

import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.recallingmemories.service.OnboardingService
import com.recallingmemories.service.PrivacyConsentManager
import com.recallingmemories.ui.component.BottomNavBar
import com.recallingmemories.ui.onboarding.OnboardingScreen
import com.recallingmemories.ui.onboarding.PrivacyConsentScreen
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
import com.recallingmemories.ui.people.PersonDetailScreen
import com.recallingmemories.ui.settings.AppLockSettingsScreen
import com.recallingmemories.ui.settings.CloudSyncSettingsScreen
import com.recallingmemories.ui.settings.StorageSettingsScreen
import com.recallingmemories.ui.export.ExportScreen
import com.recallingmemories.ui.profile.LegalContent
import com.recallingmemories.ui.profile.LegalTextScreen
import com.recallingmemories.ui.profile.UserManualScreen
import com.recallingmemories.ui.report.ReportScreen
import com.recallingmemories.ui.settings.ThemeSettingsScreen
import com.recallingmemories.ui.tags.TagManagementScreen

@Composable
fun AppNavGraph(intent: Intent? = null, intentEventId: Long = 0L) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val randomMemoryViewModel: RandomMemoryViewModel = hiltViewModel()
    val onboardingService = remember(context) { OnboardingService(context) }
    // 首帧同步读取，避免先渲染主界面再闪回引导页/隐私同意页。
    var privacyDecided by remember { mutableStateOf(PrivacyConsentManager.hasDecided(context)) }
    var showOnboarding by remember { mutableStateOf(onboardingService.needsToShow) }
    // 地图页发起“记录并自动定位”时递增，记录页消费后归零，避免返回记录页重复触发。
    var recordLocateSignal by remember { mutableStateOf(0) }
    // 人物详情页发起“记录与 TA 的此刻”时携带人物 id，记录页预选后清空。
    var recordPersonIdSignal by remember { mutableStateOf<String?>(null) }
    // 每日提醒通知携带的模板 id，记录页带入模板后清空。
    var recordTemplateSignal by remember { mutableStateOf<String?>(null) }

    if (!privacyDecided) {
        PrivacyConsentScreen(
            onAccept = {
                val accepted = PrivacyConsentManager.accept(context)
                if (accepted) {
                    privacyDecided = true
                }
                accepted
            },
            onDeclineLocalOnly = {
                PrivacyConsentManager.declineLocalOnly(context)
                privacyDecided = true
            }
        )
        return
    }

    if (showOnboarding) {
        OnboardingScreen(onFinish = {
            onboardingService.markCompleted()
            showOnboarding = false
        })
        return
    }

    val tabs = listOf(Tab.Record, Tab.Timeline, Tab.Map, Tab.Profile)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in tabs.map { it.route }
    // 键盘弹出时隐藏底部 Tab 栏：既避免被输入法遮挡，也防止页面同时叠加 Tab 占位与输入法 inset 产生双倍底部留白。
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // 底部 Tab 点击节流：快速连点或页面切换动画期间忽略重复请求，避免重复压栈/恢复状态冲突导致闪退。
    var lastTabClickAt by remember { mutableStateOf(0L) }

    // 解析启动/新 Intent 的 deep link（record | on-this-day | memory/{id} | search | random | about），
    // 来源：通知点击、桌面 widget 等；每次新的 Intent 事件只处理一次。
    var deepLinkHandled by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(intent, intentEventId) {
        if (intent == null || intentEventId == deepLinkHandled) return@LaunchedEffect
        deepLinkHandled = intentEventId
        val data = intent.data ?: return@LaunchedEffect
        when (data.host) {
            "record" -> {
                recordTemplateSignal = data.getQueryParameter("template")?.takeIf { it.isNotBlank() }
                navController.navigate(Screen.Record.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            "on-this-day" -> navController.navigate(Screen.OnThisDay.route)
            "people" -> navController.navigate(Screen.PeopleManagement.route)
            "about" -> navController.navigate(Screen.About.route)
            "search" -> navController.navigate(Screen.Search.route)
            "random" -> randomMemoryViewModel.openRandom { memoryId ->
                if (memoryId != null) {
                    navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                } else {
                    // 还没有任何记忆时引导到记录页，避免点击无反馈。
                    navController.navigate(Screen.Record.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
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
            if (showBottomBar && !imeVisible) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    BottomNavBar(
                        modifier = Modifier.widthIn(max = 720.dp),
                        tabs = tabs,
                        currentRoute = currentRoute,
                        onTabSelected = { tab ->
                            val now = SystemClock.uptimeMillis()
                            if (tab.route != currentRoute && now - lastTabClickAt >= 350L) {
                                lastTabClickAt = now
                                try {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                } catch (e: IllegalStateException) {
                                    // 页面切换途中偶发的导航状态竞争不应导致应用崩溃，记录后忽略本次点击。
                                    Log.w("AppNavGraph", "Tab navigation ignored: ${tab.route}", e)
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Record.route,
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            ) {
            composable(Screen.Record.route) {
                RecordScreen(
                    autoLocateSignal = recordLocateSignal,
                    onAutoLocateHandled = { recordLocateSignal = 0 },
                    recordPersonIdSignal = recordPersonIdSignal,
                    onRecordPersonHandled = { recordPersonIdSignal = null },
                    templateSignal = recordTemplateSignal,
                    onTemplateHandled = { recordTemplateSignal = null },
                    onNavigateToSearch = {
                        navController.navigate(Screen.Search.route)
                    },
                    onShareMemory = { memoryId ->
                        navController.navigate(Screen.ShareComposer.createRoute(memoryId))
                    },
                    onContinueEditMemory = { memoryId ->
                        navController.navigate(Screen.MemoryEdit.createRoute(memoryId))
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
                    onReportClick = { year, month ->
                        navController.navigate(Screen.Report.createRoute(year, month))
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
                            "tags" -> Screen.TagManagement.route
                            "cloud_sync" -> Screen.CloudSyncSettings.route
                            else -> return@TimelineScreen
                        }
                        navController.navigate(route)
                    }
                )
            }

            composable(
                route = Screen.Report.route,
                arguments = listOf(
                    navArgument("year") { type = NavType.IntType },
                    navArgument("month") { type = NavType.IntType }
                )
            ) {
                ReportScreen(
                    onBackClick = { navController.popBackStack() },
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

            composable(Screen.Map.route) {
                val openRecord: () -> Unit = {
                    navController.navigate(Screen.Record.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                MapScreen(
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    },
                    onRecordClick = openRecord,
                    onRecordWithLocation = {
                        recordLocateSignal += 1
                        openRecord()
                    },
                    onSearchClick = {
                        navController.navigate(Screen.Search.route)
                    }
                )
            }

            composable(Screen.Profile.route) {
                ProfileScreen(
                    onAboutClick = { navController.navigate(Screen.About.route) },
                    onNotificationSettingsClick = { navController.navigate(Screen.NotificationSettings.route) },
                    onPeopleManagementClick = { navController.navigate(Screen.PeopleManagement.route) },
                    onUpcomingBirthdayClick = { personId ->
                        navController.navigate(Screen.PersonDetail.createRoute(personId))
                    },
                    onTagManagementClick = { navController.navigate(Screen.TagManagement.route) },
                    onCloudSyncClick = { navController.navigate(Screen.CloudSyncSettings.route) },
                    onStorageSettingsClick = { navController.navigate(Screen.StorageSettings.route) },
                    onExportClick = { navController.navigate(Screen.Export.route) },
                    onOnThisDayClick = { navController.navigate(Screen.OnThisDay.route) },
                    onUserManualClick = { navController.navigate(Screen.UserManual.route) },
                    onHelpCenterClick = { navController.navigate(Screen.HelpCenter.route) },
                    onPrivacyPolicyClick = { navController.navigate(Screen.PrivacyPolicy.route) },
                    onTermsOfServiceClick = { navController.navigate(Screen.TermsOfService.route) },
                    onThemeSettingsClick = { navController.navigate(Screen.ThemeSettings.route) },
                    onAppLockClick = { navController.navigate(Screen.AppLockSettings.route) },
                    onFavoritesClick = { navController.navigate(Screen.Favorites.route) },
                    onMonthlyReportClick = { year, month ->
                        navController.navigate(Screen.Report.createRoute(year, month))
                    },
                    onSearchClick = { navController.navigate(Screen.Search.route) }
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

            composable(Screen.Favorites.route) {
                SearchScreen(
                    onBackClick = { navController.popBackStack() },
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    },
                    initialFavoritesOnly = true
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
                    onDismiss = { navController.popBackStack() },
                    onEditClick = {
                        navController.navigate(Screen.MemoryEdit.createRoute(memoryId))
                    }
                )
            }

            composable(
                route = Screen.MemoryEdit.route,
                arguments = listOf(navArgument("memoryId") { type = NavType.StringType })
            ) { backStackEntry ->
                val memoryId = backStackEntry.arguments?.getString("memoryId") ?: return@composable
                MemoryDetailScreen(
                    memoryId = memoryId,
                    onBackClick = { navController.popBackStack() },
                    startInEditMode = true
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
                    onBackClick = { navController.popBackStack() },
                    onPersonClick = { personId ->
                        navController.navigate(Screen.PersonDetail.createRoute(personId))
                    }
                )
            }

            composable(Screen.TagManagement.route) {
                TagManagementScreen(
                    onBackClick = { navController.popBackStack() },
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

            composable(
                route = Screen.PersonDetail.route,
                arguments = listOf(navArgument("personId") { type = NavType.StringType })
            ) { backStackEntry ->
                val personId = backStackEntry.arguments?.getString("personId") ?: return@composable
                PersonDetailScreen(
                    personId = personId,
                    onBackClick = { navController.popBackStack() },
                    onMemoryClick = { memoryId ->
                        navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                    },
                    onRecordWithPerson = { id ->
                        recordPersonIdSignal = id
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

            composable(Screen.CloudSyncSettings.route) {
                CloudSyncSettingsScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.StorageSettings.route) {
                StorageSettingsScreen(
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

            composable(Screen.AppLockSettings.route) {
                AppLockSettingsScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }
            }
        }
    }
}