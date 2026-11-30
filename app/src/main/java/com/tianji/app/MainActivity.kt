package com.tianji.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tianji.app.data.AppSettingsStore
import com.tianji.app.data.LlmConfigStore
import com.tianji.app.data.ResultSnapshotStore
import com.tianji.app.ui.screens.AppTabs
import com.tianji.app.ui.screens.ChartHub
import com.tianji.app.ui.screens.BaziScreen
import com.tianji.app.ui.screens.FengshuiScreen
import com.tianji.app.ui.screens.HistoryScreen
import com.tianji.app.ui.screens.MarriageScreen
import com.tianji.app.ui.screens.MoreScreen
import com.tianji.app.ui.screens.SettingsScreen
import com.tianji.app.ui.screens.TarotScreen
import com.tianji.app.ui.screens.TodayScreen
import com.tianji.app.ui.screens.ZiweiScreen
import com.tianji.app.ui.theme.TianjiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val appearance by AppSettingsStore.appearanceFlow(this).collectAsState(initial = null)
            if (appearance == null) {
                Box(Modifier.fillMaxSize())
            } else {
                TianjiTheme(appearance!!.themeMode, appearance!!.dynamicColor) {
                    TianjiApp()
                }
            }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", "今日", Icons.Filled.Home),
    Tab("bazi", "八字", Icons.Filled.GridView),
    Tab("ziwei", "紫微", Icons.Filled.Star),
    Tab("marriage", "姻缘", Icons.Filled.FavoriteBorder),
    Tab("more", "更多", Icons.Filled.MoreHoriz),
)

private val tabRoutes = tabs.map { it.route }.toSet()
private val moreRoutes = setOf("more", "tarot", "fengshui", "history", "settings")

@Composable
fun TianjiApp() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val disclaimerAck by AppSettingsStore.disclaimerAckFlow(context).collectAsState(initial = null)
    if (disclaimerAck == null) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }
    val acknowledged = disclaimerAck == true

    LaunchedEffect(Unit) {
        LlmConfigStore.migrateLegacyKey(context)
        ResultSnapshotStore.flow(context).collect { loaded ->
            loaded.onSuccess { ChartHub.restore(it) }
                .onFailure { ChartHub.storageError = "上次结果读取失败，可重新测算或在设置中清理损坏快照" }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route ||
                            (tab.route == "more" && currentRoute in moreRoutes),
                        onClick = {
                            when {
                                currentRoute == tab.route -> {
                                    // 再点当前 tab：滚回顶部，给一个明确响应
                                    AppTabs.retap(tab.route)
                                }
                                currentRoute in tabRoutes -> {
                                    // inclusive=true 全清存档再恢复：若不含起始页，回起始页会被
                                    // launchSingleTop 短路成 no-op（pop 后栈顶即目标）
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            inclusive = true
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                else -> {
                                    // 二级页（设置/历史）：直接弹回目标 tab，绕开 save/restoreState 与二级页的纠缠
                                    if (!navController.popBackStack(tab.route, false)) {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                inclusive = true
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(padding),
        ) {
            composable("today") {
                TodayScreen(
                    onSettings = { navController.navigate("settings") },
                    onBazi = { navController.navigate("bazi") },
                    onZiwei = { navController.navigate("ziwei") },
                    onMarriage = { navController.navigate("marriage") },
                    onTarot = { navController.navigate("tarot") },
                    onFengshui = { navController.navigate("fengshui") },
                    onHistory = { navController.navigate("history") },
                )
            }
            composable("bazi") { BaziScreen(onGoSettings = { navController.navigate("settings") }) }
            composable("ziwei") { ZiweiScreen(onGoSettings = { navController.navigate("settings") }) }
            composable("marriage") { MarriageScreen(onGoSettings = { navController.navigate("settings") }) }
            composable("more") {
                MoreScreen(
                    onTarot = { navController.navigate("tarot") },
                    onFengshui = { navController.navigate("fengshui") },
                    onHistory = { navController.navigate("history") },
                    onSettings = { navController.navigate("settings") },
                )
            }
            composable("tarot") { TarotScreen(onGoSettings = { navController.navigate("settings") }) }
            composable("fengshui") { FengshuiScreen(onGoSettings = { navController.navigate("settings") }) }
            composable("settings") {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onHistory = { navController.navigate("history") },
                )
            }
            composable("history") {
                HistoryScreen(
                    onBack = { navController.popBackStack() },
                    onExplore = {
                        navController.navigate("today") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        }
    }

    // PRD 非功能要求：免责声明首次启动展示一次。只有显式确认才放行，无「跳过」路径。
    if (!acknowledged) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("使用须知") },
            text = {
                Text(
                    "天机的排盘由本地引擎计算，解读由 AI 生成，所有内容仅供娱乐参考，" +
                        "不构成医疗、法律、财务等任何专业建议，也不用于重大决策。" +
                        "\n\n如有困扰，找身边信任的人、专业医生或拨打全国心理援助热线 12356，" +
                        "比任何解读都可靠。" +
                        "\n\n出生信息与解读记录只保存在你的手机上。",
                )
            },
            confirmButton = {
                TextButton(onClick = { scope.launch { AppSettingsStore.saveDisclaimerAck(context) } }) {
                    Text("已了解，继续")
                }
            },
        )
    }
}
