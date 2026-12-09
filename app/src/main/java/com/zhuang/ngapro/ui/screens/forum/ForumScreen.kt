package com.zhuang.ngapro.ui.screens.forum

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.BoardInfo
import com.zhuang.ngapro.core.data.model.SubBoardInfo
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import com.zhuang.ngapro.ui.components.BoardIcon
import com.zhuang.ngapro.ui.components.TopicListSkeleton
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumScreen(
    repo: NgaRepository,
    fid: Int,
    stid: Int,
    initialName: String,
    initialSearchKey: String = "",
    onBack: () -> Unit,
    onOpenThread: (tid: Int, fid: Int, subject: String, boardName: String) -> Unit,
    onOpenSubForum: (BoardInfo) -> Unit,
    onComposeNewTopic: (fid: Int, stid: Int) -> Unit,
    onOpenNotifications: () -> Unit
) {
    val colors = LocalNgaColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val favoriteBoards by repo.favoriteBoardsFlow.collectAsState(initial = emptyList())

    var boardName by remember(initialName) { mutableStateOf(initialName.ifBlank { "版面 $fid" }) }
    var subBoards by remember { mutableStateOf<List<SubBoardInfo>>(emptyList()) }
    var topics by remember { mutableStateOf<List<TopicItem>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var selectedSubTab by remember { mutableIntStateOf(0) }
    var sortByPostDate by remember { mutableStateOf(false) }
    var searchMode by remember { mutableStateOf(initialSearchKey.isNotBlank()) }
    var searchKey by remember { mutableStateOf(initialSearchKey) }
    var showSubBoardSheet by remember { mutableStateOf(false) }
    var showBoardInfoDialog by remember { mutableStateOf(false) }

    val boardKey = "${fid}_${stid}"
    val isFav = favoriteBoards.any { it.uniqueKey == boardKey }
    val listState = rememberLazyListState()

    // True Collapsing Header mechanics (0f = expanded, maxCollapsePx = collapsed)
    val maxCollapsePx = with(density) { 126.dp.toPx() }
    var headerCollapsePx by remember { mutableFloatStateOf(0f) }
    var showFabs by remember { mutableStateOf(true) }

    val nestedScrollConnection = remember(maxCollapsePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                if (delta < -6f) showFabs = false
                if (delta > 6f) showFabs = true

                // Collapse banner smoothly before scrolling list down
                if (delta < 0f && headerCollapsePx < maxCollapsePx) {
                    val prev = headerCollapsePx
                    headerCollapsePx = (headerCollapsePx - delta).coerceIn(0f, maxCollapsePx)
                    return Offset(0f, -(headerCollapsePx - prev))
                }
                // Expand banner smoothly when at top of list
                if (delta > 0f && listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 && headerCollapsePx > 0f) {
                    val prev = headerCollapsePx
                    headerCollapsePx = (headerCollapsePx - delta).coerceIn(0f, maxCollapsePx)
                    return Offset(0f, -(headerCollapsePx - prev))
                }
                return Offset.Zero
            }
        }
    }

    val collapseProgress = (headerCollapsePx / maxCollapsePx).coerceIn(0f, 1f)
    val expandableHeightDp = with(density) { (maxCollapsePx - headerCollapsePx).toDp() }

    fun fetchPage(targetPage: Int, reset: Boolean, pullRefresh: Boolean = false) {
        scope.launch {
            if (pullRefresh) {
                isRefreshing = true
            } else if (reset) {
                val cacheKey = "${fid}_${stid}_${selectedSubTab == 3}_${selectedSubTab == 0 && sortByPostDate}_false_0_false"
                val cached = if (searchKey.isBlank()) repo.getCachedTopicList(cacheKey) else null
                if (cached != null && cached.topics.isNotEmpty()) {
                    if (cached.forumName.isNotBlank()) boardName = cached.forumName
                    if (cached.subBoards.isNotEmpty()) subBoards = cached.subBoards
                    topics = when (selectedSubTab) {
                        1 -> cached.topics.filter { it.isPinned || it.titleColorHex != null }
                        2 -> cached.topics.sortedByDescending { it.replies }
                        else -> cached.topics
                    }
                    isLoading = false
                } else {
                    isLoading = true
                }
                errorMsg = null
            } else {
                isLoadingMore = true
            }

            val result = repo.loadTopicList(
                fid = fid,
                stid = stid,
                page = targetPage,
                recommend = selectedSubTab == 3,
                orderByPostDate = selectedSubTab == 0 && sortByPostDate,
                searchKey = searchKey.trim()
            )
            result.onSuccess { res ->
                if (res.forumName.isNotBlank()) boardName = res.forumName
                if (res.subBoards.isNotEmpty()) subBoards = res.subBoards
                val incoming = when (selectedSubTab) {
                    1 -> res.topics.filter { it.isPinned || it.titleColorHex != null }
                    2 -> res.topics.sortedByDescending { it.replies }
                    else -> res.topics
                }
                topics = if (reset) incoming else (topics + incoming).distinctBy { it.tid }
                page = targetPage
            }.onFailure {
                if (topics.isEmpty()) errorMsg = it.message ?: "加载失败"
            }
            isLoading = false
            isRefreshing = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(fid, stid, selectedSubTab, sortByPostDate) {
        fetchPage(1, reset = true)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            !isLoading && !isLoadingMore && topics.isNotEmpty() && lastVisible >= topics.size - 5 && selectedSubTab != 1
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) fetchPage(page + 1, reset = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .nestedScroll(nestedScrollConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Smooth Collapsing Dark Atmospheric Board Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1F2A2B), Color(0xFF1D1A15), Color(0xFF0E0F10))
                        )
                    )
                    .statusBarsPadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Always-pinned compact action bar (shows collapsed board title as banner folds!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
                        }
                        if (searchMode) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = searchKey,
                                    onValueChange = { searchKey = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                    cursorBrush = SolidColor(colors.accentGold),
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = "搜索",
                                    tint = colors.accentGold,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { fetchPage(1, reset = true) }
                                )
                            }
                            IconButton(onClick = {
                                searchMode = false
                                searchKey = ""
                                fetchPage(1, reset = true)
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "关闭搜索", tint = Color.White)
                            }
                        } else {
                            Text(
                                text = boardName,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(collapseProgress)
                            )
                            IconButton(onClick = { searchMode = true }) {
                                Icon(Icons.Default.Search, contentDescription = "版内搜索", tint = Color.White)
                            }
                            IconButton(onClick = onOpenNotifications) {
                                Icon(Icons.Default.NotificationsNone, contentDescription = "通知", tint = Color.White)
                            }
                            IconButton(onClick = { showBoardInfoDialog = true }) {
                                Icon(Icons.Default.MoreHoriz, contentDescription = "更多", tint = Color.White)
                            }
                        }
                    }

                    // Collapsible banner portion (folds seamlessly to 0dp on scroll up)
                    if (expandableHeightDp > 1.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(expandableHeightDp)
                                .alpha(1f - collapseProgress)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bInfo = BoardInfo(fid = fid, stid = stid, name = boardName)
                                BoardIcon(
                                    iconUrl = bInfo.iconUrl,
                                    boardName = boardName,
                                    size = 54.dp,
                                    cornerRadius = 12.dp,
                                    showLightFrame = true
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = boardName,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(
                                            1.dp,
                                            if (isFav) colors.accentGold else Color.White.copy(alpha = 0.7f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .background(if (isFav) colors.accentGold.copy(alpha = 0.18f) else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            scope.launch { repo.toggleFavoriteBoard(bInfo, isFav) }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = if (isFav) "已收藏" else "收藏",
                                        color = if (isFav) colors.accentGold else Color.White,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeaderPillButton("版块说明") { showBoardInfoDialog = true }
                                HeaderPillButton("版头") { selectedSubTab = 1 }
                                HeaderPillButton("子版面${if (subBoards.isNotEmpty()) "(${subBoards.size})" else ""}") {
                                    showSubBoardSheet = true
                                }
                            }
                        }
                    }
                }
            }

            // Pinned Sub-tab bar on Warm Cream
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardBg)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val tabs = listOf(
                    if (sortByPostDate) "新发布" else "新回复",
                    "置顶",
                    "热帖",
                    "精华"
                )
                tabs.forEachIndexed { idx, label ->
                    val active = idx == selectedSubTab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (idx == 0 && selectedSubTab == 0) {
                                    sortByPostDate = !sortByPostDate
                                } else {
                                    selectedSubTab = idx
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = label,
                                color = if (active) colors.textPrimary else colors.textSecondary,
                                fontSize = 15.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                            if (idx == 0) {
                                Icon(
                                    Icons.Default.UnfoldMore,
                                    contentDescription = "切换排序",
                                    tint = if (active) colors.textPrimary else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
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

            // Pull-to-Refresh Topic List
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    fetchPage(1, reset = true, pullRefresh = true)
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
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = { fetchPage(1, reset = true) }) {
                                Text("重新加载", color = colors.authorGold)
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 88.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.cardBg)
                        ) {
                            items(
                                items = topics,
                                key = { it.tid },
                                contentType = { "forum_topic" }
                            ) { topic ->
                                ForumTopicRow(
                                    topic = topic,
                                    onClick = { onOpenThread(topic.tid, topic.fid, topic.subject, boardName) }
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                            }
                            if (isLoadingMore) {
                                item(contentType = "footer") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = colors.accentGold, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Auto-hiding Dual Dark Floating Buttons (Screenshot 3!)
        AnimatedVisibility(
            visible = showFabs,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 18.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FloatingActionButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch { listState.animateScrollToItem(0) }
                        headerCollapsePx = 0f
                        fetchPage(1, reset = true, pullRefresh = true)
                    },
                    shape = CircleShape,
                    containerColor = colors.fabBg,
                    contentColor = colors.fabIcon,
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新", modifier = Modifier.size(24.dp))
                }
                FloatingActionButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onComposeNewTopic(fid, stid)
                    },
                    shape = CircleShape,
                    containerColor = colors.fabBg,
                    contentColor = colors.fabIcon,
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "发新帖", modifier = Modifier.size(22.dp))
                }
            }
        }
    }

    if (showSubBoardSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSubBoardSheet = false },
            containerColor = colors.cardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text("子版面与合集", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                if (subBoards.isEmpty()) {
                    Text("当前版面没有更多子版面", color = colors.textSecondary, fontSize = 14.sp)
                } else {
                    subBoards.forEach { sb ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSubBoardSheet = false
                                    onOpenSubForum(
                                        BoardInfo(
                                            fid = sb.fid.takeIf { it != 0 } ?: fid,
                                            stid = sb.stid,
                                            name = sb.name,
                                            description = sb.description
                                        )
                                    )
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sb.name, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                if (sb.description.isNotBlank()) {
                                    Text(sb.description, color = colors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    }
                }
            }
        }
    }

    if (showBoardInfoDialog) {
        AlertDialog(
            onDismissRequest = { showBoardInfoDialog = false },
            title = { Text(boardName) },
            text = { Text("版块 FID: $fid${if (stid != 0) "  |  STID: $stid" else ""}\n已启用 NGA玩家社区PRO 零广告满帧模式。") },
            confirmButton = {
                TextButton(onClick = { showBoardInfoDialog = false }) { Text("知道了") }
            }
        )
    }
}

@Composable
private fun HeaderPillButton(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(0.8.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Color.White, fontSize = 12.sp)
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun ForumTopicRow(
    topic: TopicItem,
    onClick: () -> Unit
) {
    val colors = LocalNgaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = topic.subject,
            color = topic.titleColorHex?.let { Color(it) } ?: colors.textPrimary,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            fontWeight = if (topic.isPinned) FontWeight.Medium else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(9.dp))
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
            val timeStr = NgaJsonCleaner.formatRelativeTime(topic.lastPost.takeIf { it > 0 } ?: topic.postDate)
            Text(
                text = "$timeStr · ${topic.replies}回复",
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}
