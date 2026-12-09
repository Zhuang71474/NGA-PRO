package com.zhuang.ngapro

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.ui.screens.composer.ComposerScreen
import com.zhuang.ngapro.ui.screens.forum.ForumScreen
import com.zhuang.ngapro.ui.screens.login.LoginScreen
import com.zhuang.ngapro.ui.screens.main.MainShellScreen
import com.zhuang.ngapro.ui.screens.settings.SettingsScreen
import com.zhuang.ngapro.ui.screens.thread.ThreadDetailScreen
import com.zhuang.ngapro.ui.theme.NgaProTheme
import java.net.URLDecoder
import java.net.URLEncoder

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        requestHighestRefreshRate()

        val repo = (application as NgaProApp).repository

        setContent {
            val settings by repo.settingsFlow.collectAsState(initial = AppSettings())
            val windowSize = calculateWindowSizeClass(this)
            val isWide = windowSize.widthSizeClass != WindowWidthSizeClass.Compact

            NgaProTheme(themeMode = settings.themeMode) {
                NgaProNavRoot(repo = repo, isWideScreen = isWide)
            }
        }
    }

    /**
     * Requests highest available display refresh rate (120Hz / 144Hz on iQOO 13 LTPO OLED)
     * so OriginOS does not throttle this app down to 60Hz.
     */
    private fun requestHighestRefreshRate() {
        runCatching {
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val currentMode = currentDisplay.mode
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return

            val params = window.attributes
            params.preferredDisplayModeId = bestMode.modeId
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                params.preferredRefreshRate = bestMode.refreshRate
            }
            window.attributes = params
        }
    }
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
private fun dec(value: String?): String =
    if (value.isNullOrEmpty()) "" else runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

@Composable
private fun NgaProNavRoot(
    repo: NgaRepository,
    isWideScreen: Boolean
) {
    val navController = rememberNavController()
    var mainTab by rememberSaveable { mutableIntStateOf(0) }

    fun openForum(fid: Int, stid: Int, name: String, searchKey: String = "") {
        navController.navigate("forum/$fid/$stid?name=${enc(name)}&q=${enc(searchKey)}")
    }

    fun openThread(tid: Int, fid: Int, subject: String, boardName: String) {
        navController.navigate("thread/$tid/$fid?subject=${enc(subject)}&board=${enc(boardName)}")
    }

    fun openComposer(fid: Int, stid: Int, tid: Int, pid: Int, action: String, prefix: String = "") {
        navController.navigate("composer/$fid/$stid/$tid/$pid/$action?prefix=${enc(prefix)}")
    }

    // Native iOS/OriginOS-grade snappy horizontal parallax push/pop transitions
    val animSpec = tween<androidx.compose.ui.unit.IntOffset>(durationMillis = 230, easing = FastOutSlowInEasing)
    val fadeSpec = tween<Float>(durationMillis = 180)

    NavHost(
        navController = navController,
        startDestination = "main",
        enterTransition = {
            slideInHorizontally(animationSpec = animSpec) { fullWidth -> fullWidth }
        },
        exitTransition = {
            slideOutHorizontally(animationSpec = animSpec) { fullWidth -> -fullWidth / 4 } +
                fadeOut(animationSpec = fadeSpec, targetAlpha = 0.85f)
        },
        popEnterTransition = {
            slideInHorizontally(animationSpec = animSpec) { fullWidth -> -fullWidth / 4 } +
                fadeIn(animationSpec = fadeSpec, initialAlpha = 0.85f)
        },
        popExitTransition = {
            slideOutHorizontally(animationSpec = animSpec) { fullWidth -> fullWidth }
        }
    ) {
        composable("main") {
            MainShellScreen(
                repo = repo,
                selectedTab = mainTab,
                isWideScreen = isWideScreen,
                onSelectTab = { mainTab = it },
                onOpenForum = { b -> openForum(b.fid, b.stid, b.name) },
                onOpenThread = { tid, fid, subject, board -> openThread(tid, fid, subject, board) },
                onOpenLogin = { navController.navigate("login") },
                onOpenSettings = { navController.navigate("settings") },
                onQuickCompose = { openComposer(fid = -7, stid = 0, tid = 0, pid = 0, action = "new") },
                onGlobalSearch = { query -> openForum(fid = -7, stid = 0, name = "搜索：$query", searchKey = query) }
            )
        }

        composable(
            route = "forum/{fid}/{stid}?name={name}&q={q}",
            arguments = listOf(
                navArgument("fid") { type = NavType.IntType },
                navArgument("stid") { type = NavType.IntType },
                navArgument("name") { type = NavType.StringType; defaultValue = "" },
                navArgument("q") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStack ->
            val fid = backStack.arguments?.getInt("fid") ?: -7
            val stid = backStack.arguments?.getInt("stid") ?: 0
            val name = dec(backStack.arguments?.getString("name"))
            val query = dec(backStack.arguments?.getString("q"))
            ForumScreen(
                repo = repo,
                fid = fid,
                stid = stid,
                initialName = name,
                initialSearchKey = query,
                onBack = { navController.popBackStack() },
                onOpenThread = { tid, f, subject, board -> openThread(tid, f, subject, board) },
                onOpenSubForum = { sb -> openForum(sb.fid, sb.stid, sb.name) },
                onComposeNewTopic = { f, s -> openComposer(f, s, 0, 0, "new") },
                onOpenNotifications = {
                    mainTab = 2
                    navController.popBackStack("main", inclusive = false)
                }
            )
        }

        composable(
            route = "thread/{tid}/{fid}?subject={subject}&board={board}",
            arguments = listOf(
                navArgument("tid") { type = NavType.IntType },
                navArgument("fid") { type = NavType.IntType },
                navArgument("subject") { type = NavType.StringType; defaultValue = "" },
                navArgument("board") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStack ->
            val tid = backStack.arguments?.getInt("tid") ?: 0
            val fid = backStack.arguments?.getInt("fid") ?: 0
            val subject = dec(backStack.arguments?.getString("subject"))
            val board = dec(backStack.arguments?.getString("board"))
            ThreadDetailScreen(
                repo = repo,
                tid = tid,
                fidHint = fid,
                subjectHint = subject,
                boardNameHint = board,
                onBack = { navController.popBackStack() },
                onOpenThread = { nextTid, nextFid, nextSubject, nextBoard ->
                    openThread(nextTid, nextFid, nextSubject, nextBoard)
                },
                onReply = { f, t, p, act, prefix -> openComposer(f, 0, t, p, act, prefix) },
                onOpenSettings = { navController.navigate("settings") }
            )
        }

        composable(
            route = "composer/{fid}/{stid}/{tid}/{pid}/{action}?prefix={prefix}",
            arguments = listOf(
                navArgument("fid") { type = NavType.IntType },
                navArgument("stid") { type = NavType.IntType },
                navArgument("tid") { type = NavType.IntType },
                navArgument("pid") { type = NavType.IntType },
                navArgument("action") { type = NavType.StringType },
                navArgument("prefix") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStack ->
            ComposerScreen(
                repo = repo,
                fid = backStack.arguments?.getInt("fid") ?: -7,
                stid = backStack.arguments?.getInt("stid") ?: 0,
                tid = backStack.arguments?.getInt("tid") ?: 0,
                pid = backStack.arguments?.getInt("pid") ?: 0,
                action = backStack.arguments?.getString("action") ?: "reply",
                initialPrefix = dec(backStack.arguments?.getString("prefix")),
                onBack = { navController.popBackStack() },
                onSuccess = { navController.popBackStack() }
            )
        }

        composable("login") {
            LoginScreen(
                repo = repo,
                onBack = { navController.popBackStack() },
                onLoginSuccess = { navController.popBackStack() }
            )
        }

        composable("settings") {
            SettingsScreen(
                repo = repo,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
