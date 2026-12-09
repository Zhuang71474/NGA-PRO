package com.zhuang.ngapro.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.ThemeMode
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.data.model.UserProfile
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import com.zhuang.ngapro.ui.components.BoardIcon
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

private val PROFILE_TABS = listOf("主题", "回复", "收藏", "历史")

@Composable
fun ProfileScreen(
    repo: NgaRepository,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenThread: (tid: Int, fid: Int, subject: String, boardName: String) -> Unit
) {
    val colors = LocalNgaColors.current
    val scope = rememberCoroutineScope()
    val settings by repo.settingsFlow.collectAsState(initial = AppSettings())
    val history by repo.readHistoryFlow.collectAsState(initial = emptyList())
    val blockedUsers by repo.blockedUsersFlow.collectAsState(initial = emptyList())

    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var tabTopics by remember { mutableStateOf<List<TopicItem>>(emptyList()) }
    var isLoadingTab by remember { mutableStateOf(false) }

    LaunchedEffect(settings.activeUid) {
        if (settings.isLoggedIn) {
            profile = repo.fetchUserProfile(settings.activeUid).getOrNull()
        } else {
            profile = null
        }
    }

    LaunchedEffect(selectedTab, settings.activeUid) {
        if (selectedTab == 3 || !settings.isLoggedIn) {
            tabTopics = emptyList()
            return@LaunchedEffect
        }
        val uid = settings.activeUid.toIntOrNull() ?: return@LaunchedEffect
        isLoadingTab = true
        val res = when (selectedTab) {
            0 -> repo.loadTopicList(authorId = uid, page = 1)
            1 -> repo.loadTopicList(authorId = uid, searchPost = true, page = 1)
            2 -> repo.loadTopicList(favor = true, page = 1)
            else -> Result.success(com.zhuang.ngapro.core.data.model.TopicListResult())
        }
        tabTopics = res.getOrNull()?.topics.orEmpty()
        isLoadingTab = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
    ) {
        // Official Screenshot 1 Dark Header Block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.topBarBg)
                .statusBarsPadding()
                .padding(horizontal = 14.dp)
                .padding(bottom = 16.dp)
        ) {
            // Top Icon Bar (Grid Settings | Edit/Login + Shirt Theme Toggle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.GridView, contentDescription = "设置", tint = colors.topBarContent)
                }
                Row {
                    IconButton(onClick = onOpenLogin) {
                        Icon(Icons.Default.EditNote, contentDescription = "账号登录管理", tint = colors.topBarContent)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            val next = if (colors.isDark) ThemeMode.PARCHMENT else ThemeMode.AMOLED_DARK
                            repo.settingsRepo.setThemeMode(next)
                        }
                    }) {
                        Icon(Icons.Default.Checkroom, contentDescription = "切换主题皮肤", tint = colors.topBarContent)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Profile Identity Row (Avatar with Gold Ring + Name + UID / Group / Reputation)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenLogin() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2D2A24))
                        .border(2.5.dp, colors.accentGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val avatar = profile?.avatarUrl.orEmpty()
                    if (avatar.isNotBlank()) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = "头像",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.Person, contentDescription = null, tint = colors.accentGold, modifier = Modifier.size(34.dp))
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.isLoggedIn) {
                            profile?.username?.ifBlank { settings.activeUsername } ?: settings.activeUsername
                        } else {
                            "点击登录 NGA 账号"
                        },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    if (settings.isLoggedIn) {
                        Text(
                            text = "UID:${settings.activeUid}",
                            color = Color(0xFF9E9E9E),
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "级别: ${profile?.group?.ifBlank { "会员" } ?: "会员"}   威望: ${profile?.fame ?: "0"}",
                                color = Color(0xFF9E9E9E),
                                fontSize = 13.sp
                            )
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFF9E9E9E), modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Text(
                            text = "支持内置网页登录 / Cookie 一键导入 / 多账号切换",
                            color = Color(0xFF9E9E9E),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Dark 4-Column Stats Card (Screenshot 1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.statsCardBg)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatCell(profile?.postCount ?: "0", "发帖")
                StatCell(profile?.fame ?: "0", "威望")
                StatCell(history.size.toString(), "足迹")
                StatCell(blockedUsers.size.toString(), "已屏蔽", onClick = onOpenSettings)
            }
        }

        // Official 4-Tab Bar on Warm Cream (主题 / 回复 / 收藏 / 历史)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.cardBg)
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            PROFILE_TABS.forEachIndexed { idx, label ->
                val active = idx == selectedTab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { selectedTab = idx }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.textPrimary else colors.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(2.5.dp)
                            .background(if (active) colors.textPrimary else Color.Transparent, CircleShape)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

        // Content List
        if (selectedTab == 3) {
            // Read history (works offline & even without login!)
            if (history.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有浏览记录", color = colors.textSecondary, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(history, key = { it.tid }) { h ->
                        ProfileTopicCard(
                            fid = h.fid,
                            boardName = h.boardName,
                            subject = h.subject,
                            author = h.author,
                            metaRight = "${NgaJsonCleaner.formatRelativeTime(h.visitedAt / 1000L)} · ${h.replies}回复",
                            onClick = { onOpenThread(h.tid, h.fid, h.subject, h.boardName) }
                        )
                    }
                }
            }
        } else if (!settings.isLoggedIn) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "登录后查看你的${PROFILE_TABS[selectedTab]}",
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { onOpenLogin() }
                )
            }
        } else if (isLoadingTab) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accentGold)
            }
        } else if (tabTopics.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无${PROFILE_TABS[selectedTab]}记录", color = colors.textSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(tabTopics, key = { "${it.tid}_${it.pid}" }) { item ->
                    ProfileTopicCard(
                        fid = item.fid,
                        boardName = item.boardName.ifBlank { "版面 ${item.fid}" },
                        subject = item.subject,
                        author = item.author,
                        metaRight = "${NgaJsonCleaner.formatRelativeTime(item.postDate)} · ${item.replies}回复",
                        onClick = { onOpenThread(item.tid, item.fid, item.subject, item.boardName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, onClick: (() -> Unit)? = null) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp) else Modifier.padding(horizontal = 8.dp)
    ) {
        Text(value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        Text(label, color = Color(0xFF9E9E9E), fontSize = 12.sp)
    }
}

@Composable
private fun ProfileTopicCard(
    fid: Int,
    boardName: String,
    subject: String,
    author: String,
    metaRight: String,
    onClick: () -> Unit
) {
    val colors = LocalNgaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.cardBg)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BoardIcon(
                iconUrl = "https://img4.nga.178.com/ngabbs/nga_classic/f/app/$fid.png",
                boardName = boardName,
                size = 24.dp,
                cornerRadius = 12.dp
            )
            Spacer(Modifier.width(8.dp))
            Text(boardName, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = subject,
            color = colors.textPrimary,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(author, color = colors.textSecondary, fontSize = 12.sp)
            Text(metaRight, color = colors.textSecondary, fontSize = 12.sp)
        }
    }
}
