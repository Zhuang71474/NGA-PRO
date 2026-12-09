package com.zhuang.ngapro.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.BoardInfo
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.ui.screens.community.CommunityScreen
import com.zhuang.ngapro.ui.screens.home.HomeScreen
import com.zhuang.ngapro.ui.screens.messages.MessagesScreen
import com.zhuang.ngapro.ui.screens.profile.ProfileScreen
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

private val MAIN_TABS = listOf("首页", "社区", "消息", "我的")

@Composable
fun MainShellScreen(
    repo: NgaRepository,
    selectedTab: Int,
    isWideScreen: Boolean,
    onSelectTab: (Int) -> Unit,
    onOpenForum: (BoardInfo) -> Unit,
    onOpenThread: (tid: Int, fid: Int, subject: String, boardName: String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickCompose: () -> Unit,
    onGlobalSearch: (String) -> Unit
) {
    val colors = LocalNgaColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Keep all 4 main tabs alive in memory so switching tabs is 0ms instant with preserved scroll positions!
    val pagerState = rememberPagerState(initialPage = selectedTab, pageCount = { 4 })

    LaunchedEffect(selectedTab) {
        if (pagerState.currentPage != selectedTab) {
            pagerState.scrollToPage(selectedTab)
        }
    }

    val pagerContent: @Composable () -> Unit = {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 3,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                0 -> HomeScreen(
                    repo = repo,
                    onOpenThread = onOpenThread,
                    onOpenForum = { fid, stid, name -> onOpenForum(BoardInfo(fid = fid, stid = stid, name = name)) },
                    onOpenSearch = { onSelectTab(1) },
                    onOpenNotifications = { onSelectTab(2) },
                    onOpenSettings = onOpenSettings,
                    onQuickCompose = onQuickCompose
                )

                1 -> CommunityScreen(
                    repo = repo,
                    onOpenForum = onOpenForum,
                    onOpenSettings = onOpenSettings,
                    onGlobalSearch = onGlobalSearch
                )

                2 -> MessagesScreen(
                    repo = repo,
                    onOpenThread = onOpenThread,
                    onOpenLogin = onOpenLogin
                )

                else -> ProfileScreen(
                    repo = repo,
                    onOpenLogin = onOpenLogin,
                    onOpenSettings = onOpenSettings,
                    onOpenThread = onOpenThread
                )
            }
        }
    }

    if (isWideScreen) {
        Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
                containerColor = colors.bottomBarBg,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(76.dp)
                    .statusBarsPadding()
            ) {
                val icons = listOf(Icons.Default.Explore, Icons.Default.Forum, Icons.Default.Notifications, Icons.Default.Person)
                MAIN_TABS.forEachIndexed { idx, label ->
                    NavigationRailItem(
                        selected = idx == selectedTab,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(idx)
                            scope.launch { pagerState.scrollToPage(idx) }
                        },
                        icon = { Icon(icons[idx], contentDescription = label) },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                pagerContent()
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                pagerContent()
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bottomBarBg)
                    .navigationBarsPadding()
                    .height(52.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MAIN_TABS.forEachIndexed { idx, label ->
                    val active = idx == selectedTab
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(bounded = false, radius = 38.dp, color = colors.accentGold)
                            ) {
                                if (!active) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(idx)
                                    scope.launch { pagerState.scrollToPage(idx) }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.textPrimary else colors.textSecondary,
                            fontSize = if (active) 16.sp else 15.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
