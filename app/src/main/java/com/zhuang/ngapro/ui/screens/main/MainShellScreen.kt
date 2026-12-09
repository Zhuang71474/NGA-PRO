package com.zhuang.ngapro.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    val content: @Composable () -> Unit = {
        when (selectedTab) {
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
                        onClick = { onSelectTab(idx) },
                        icon = { Icon(icons[idx], contentDescription = label) },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                content()
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                content()
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            // Official Screenshot 1/2/5 Clean Text Bottom Navigation Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bottomBarBg)
                    .navigationBarsPadding()
                    .height(50.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MAIN_TABS.forEachIndexed { idx, label ->
                    val active = idx == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectTab(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.textPrimary else colors.textSecondary,
                            fontSize = 16.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
