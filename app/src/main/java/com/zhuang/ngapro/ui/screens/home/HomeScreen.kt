package com.zhuang.ngapro.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import com.zhuang.ngapro.ui.components.BoardIcon
import com.zhuang.ngapro.ui.components.TopicListSkeleton
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

private val HOME_TABS = listOf("关注", "推荐", "热帖", "精华")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repo: NgaRepository,
    onOpenThread: (tid: Int, fid: Int, subject: String, boardName: String) -> Unit,
    onOpenForum: (fid: Int, stid: Int, name: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickCompose: () -> Unit
) {
    val colors = LocalNgaColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedTab by remember { mutableIntStateOf(1) }
    var topics by remember { mutableStateOf<List<TopicItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val showFab by remember {
        derivedStateOf { listState.firstVisibleItemIndex < 3 || !listState.isScrollInProgress }
    }

    fun cacheKeyFor(tabIndex: Int): String = when (tabIndex) {
        0 -> "414_0_false_false_false_0_false"
        1 -> "-7_0_false_false_false_0_false"
        2 -> "-7_0_false_false_false_0_false"
        else -> "-7_0_true_false_false_0_false"
    }

    fun loadTab(tabIndex: Int, pullRefresh: Boolean = false) {
        scope.launch {
            if (pullRefresh) {
                isRefreshing = true
            } else {
                val cached = repo.getCachedTopicList(cacheKeyFor(tabIndex))
                if (cached != null && cached.topics.isNotEmpty()) {
                    topics = if (tabIndex == 2) cached.topics.sortedByDescending { it.replies } else cached.topics
                    isLoading = false
                } else {
                    isLoading = true
                }
            }
            errorMsg = null
            val result = when (tabIndex) {
                0 -> repo.loadTopicList(fid = 414, page = 1)
                1 -> repo.loadTopicList(fid = -7, page = 1)
                2 -> repo.loadTopicList(fid = -7, page = 1, orderByPostDate = false)
                else -> repo.loadTopicList(fid = -7, page = 1, recommend = true)
            }
            result.onSuccess { res ->
                topics = if (tabIndex == 2) {
                    res.topics.sortedByDescending { it.replies }
                } else {
                    res.topics
                }
            }.onFailure {
                if (topics.isEmpty()) errorMsg = it.message ?: "加载失败"
            }
            isLoading = false
            isRefreshing = false
        }
    }

    LaunchedEffect(selectedTab) {
        loadTab(selectedTab, pullRefresh = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Official Dark Charcoal Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.topBarBg)
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Menu, contentDescription = "菜单设置", tint = colors.topBarContent)
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HOME_TABS.forEachIndexed { idx, title ->
                        val active = idx == selectedTab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    if (active) {
                                        scope.launch { listState.animateScrollToItem(0) }
                                    } else {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedTab = idx
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = title,
                                color = if (active) colors.topBarContent else colors.topBarMuted,
                                fontSize = if (active) 17.sp else 15.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.5.dp)
                                    .background(if (active) colors.topBarContent else Color.Transparent, CircleShape)
                            )
                        }
                    }
                }

                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Default.Search, contentDescription = "搜索", tint = colors.topBarContent)
                }
                IconButton(onClick = onOpenNotifications) {
                    Icon(Icons.Default.NotificationsNone, contentDescription = "消息", tint = colors.topBarContent)
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    loadTab(selectedTab, pullRefresh = true)
                },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    isLoading && topics.isEmpty() -> {
                        TopicListSkeleton(count = 9)
                    }

                    errorMsg != null && topics.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(errorMsg ?: "加载失败", color = colors.textSecondary, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(colors.fabBg)
                                    .clickable { loadTab(selectedTab) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.fabIcon, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("点击重试", color = colors.topBarContent, fontSize = 13.sp)
                            }
                        }
                    }

                    else -> {
                        // High-density real NGA parchment cards (zero fake gradient placeholders, zero ads!)
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = topics,
                                key = { it.tid },
                                contentType = { "home_topic" }
                            ) { item ->
                                HomeFeedCard(
                                    topic = item,
                                    onClick = { onOpenThread(item.tid, item.fid, item.subject, item.boardName) },
                                    onBoardClick = {
                                        onOpenForum(item.fid, 0, item.boardName.ifBlank { "网事杂谈" })
                                    }
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showFab,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            FloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onQuickCompose()
                },
                shape = CircleShape,
                containerColor = colors.fabBg,
                contentColor = colors.fabIcon,
                modifier = Modifier.size(50.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = "发帖", modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun HomeFeedCard(
    topic: TopicItem,
    onClick: () -> Unit,
    onBoardClick: () -> Unit
) {
    val colors = LocalNgaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.cardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onBoardClick)
            ) {
                BoardIcon(
                    iconUrl = "https://img4.nga.178.com/ngabbs/nga_classic/f/app/${topic.fid}.png",
                    boardName = topic.boardName.ifBlank { "综合" },
                    size = 20.dp,
                    cornerRadius = 10.dp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = topic.boardName.ifBlank { "网事杂谈" },
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = NgaJsonCleaner.formatRelativeTime(topic.lastPost.takeIf { it > 0 } ?: topic.postDate),
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = topic.subject,
            color = topic.titleColorHex?.let { Color(it) } ?: colors.textPrimary,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            fontWeight = if (topic.isPinned) FontWeight.Medium else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = topic.author,
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.ChatBubbleOutline,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${topic.replies}回复",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}
