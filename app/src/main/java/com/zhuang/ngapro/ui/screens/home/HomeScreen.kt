package com.zhuang.ngapro.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

private val HOME_TABS = listOf("关注", "推荐", "热帖", "精华")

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
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(1) } // 默认「推荐」，与官方正式版截图一致
    var topics by remember { mutableStateOf<List<TopicItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun loadTab(tabIndex: Int) {
        scope.launch {
            isLoading = true
            errorMsg = null
            val result = when (tabIndex) {
                0 -> repo.loadTopicList(fid = 414, page = 1) // 关注/综合游戏
                1 -> repo.loadTopicList(fid = -7, page = 1) // 推荐/大漩涡热门
                2 -> repo.loadTopicList(fid = -7, page = 1, orderByPostDate = false) // 热帖
                else -> repo.loadTopicList(fid = -7, page = 1, recommend = true) // 精华
            }
            result.onSuccess { res ->
                topics = if (tabIndex == 2) {
                    res.topics.sortedByDescending { it.replies }
                } else {
                    res.topics
                }
            }.onFailure {
                errorMsg = it.message ?: "加载失败"
            }
            isLoading = false
        }
    }

    LaunchedEffect(selectedTab) {
        loadTab(selectedTab)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Official Dark Charcoal Top Bar (Screenshot 5)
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
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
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

            when {
                isLoading && topics.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.accentGold)
                    }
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
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.fabIcon, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("点击重试", color = colors.topBarContent, fontSize = 13.sp)
                        }
                    }
                }

                selectedTab == 1 || selectedTab == 3 -> {
                    // Official 2-column visual card grid (Screenshot 5, ZERO ads)
                    val hero = topics.firstOrNull()
                    val gridItems = if (topics.size > 1) topics.drop(1) else emptyList()

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 84.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (hero != null) {
                            item(span = { GridItemSpan(2) }) {
                                HeroFeaturedCard(
                                    topic = hero,
                                    onClick = { onOpenThread(hero.tid, hero.fid, hero.subject, hero.boardName) }
                                )
                            }
                        }
                        items(gridItems, key = { it.tid }) { item ->
                            OfficialHomeGridCard(
                                topic = item,
                                onClick = { onOpenThread(item.tid, item.fid, item.subject, item.boardName) },
                                onBoardClick = { onOpenForum(item.fid, 0, item.boardName.ifBlank { "版面" }) }
                            )
                        }
                    }
                }

                else -> {
                    // Official clean list feed for 关注 & 热帖
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 84.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(topics, key = { it.tid }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardBg)
                                    .clickable { onOpenThread(item.tid, item.fid, item.subject, item.boardName) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = item.subject,
                                    color = item.titleColorHex?.let { Color(it) } ?: colors.textPrimary,
                                    fontSize = 16.sp,
                                    lineHeight = 23.sp,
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
                                        text = "${item.boardName.ifBlank { "综合" }} · ${item.author}",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "${NgaJsonCleaner.formatRelativeTime(item.lastPost.takeIf { it > 0 } ?: item.postDate)} · ${item.replies}回复",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                        }
                    }
                }
            }
        }

        // Official dark circular compose FAB at bottom-right (Screenshot 5)
        FloatingActionButton(
            onClick = onQuickCompose,
            shape = CircleShape,
            containerColor = colors.fabBg,
            contentColor = colors.topBarContent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(50.dp)
        ) {
            Icon(Icons.Default.Edit, contentDescription = "发帖", modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun HeroFeaturedCard(topic: TopicItem, onClick: () -> Unit) {
    val gradient = remember(topic.tid) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF1F2B4D), Color(0xFF2B2016), Color(0xFF4A3219))
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = topic.boardName.ifBlank { "NGA精选" },
                color = Color(0xFFE5A93C),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = topic.subject,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 24.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${topic.author}  ·  ${topic.replies} 回复",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun OfficialHomeGridCard(
    topic: TopicItem,
    onClick: () -> Unit,
    onBoardClick: () -> Unit
) {
    val colors = LocalNgaColors.current
    val bannerPalette = remember(topic.tid) {
        val palettes = listOf(
            listOf(Color(0xFF3E2A1E), Color(0xFF7B4E24)),
            listOf(Color(0xFF1D2F43), Color(0xFF31527A)),
            listOf(Color(0xFF2B243A), Color(0xFF563F7A)),
            listOf(Color(0xFF24372E), Color(0xFF3C6352)),
            listOf(Color(0xFF422727), Color(0xFF7A3B3B))
        )
        palettes[kotlin.math.abs(topic.tid) % palettes.size]
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.cardBg)
            .clickable(onClick = onClick)
    ) {
        // Stylized atmospheric header banner matching Screenshot 5 card aspect ratio
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.65f)
                .background(Brush.linearGradient(bannerPalette))
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onBoardClick)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = topic.boardName.ifBlank { "网事杂谈" },
                    color = Color.White,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            Text(
                text = topic.author,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
            )
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.ChatBubbleOutline,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = topic.replies.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Text(
            text = topic.subject,
            color = colors.textPrimary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp)
        )
    }
}
