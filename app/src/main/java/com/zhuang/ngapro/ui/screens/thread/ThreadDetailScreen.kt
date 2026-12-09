package com.zhuang.ngapro.ui.screens.thread

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.FloorItem
import com.zhuang.ngapro.core.data.model.ThreadDetailResult
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.ubb.UbbParser
import com.zhuang.ngapro.ui.components.AiSummarySheet
import com.zhuang.ngapro.ui.components.ImageGalleryOverlay
import com.zhuang.ngapro.ui.components.ThreadDetailSkeleton
import com.zhuang.ngapro.ui.components.UbbContentView
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    repo: NgaRepository,
    tid: Int,
    fidHint: Int,
    subjectHint: String,
    boardNameHint: String,
    onBack: () -> Unit,
    onOpenThread: (tid: Int, fid: Int, subject: String, boardName: String) -> Unit,
    onReply: (fid: Int, tid: Int, pid: Int, action: String, quotePrefix: String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LocalNgaColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val settings by repo.settingsFlow.collectAsState(initial = AppSettings())

    var detail by remember { mutableStateOf<ThreadDetailResult?>(null) }
    var loadedFloors by remember { mutableStateOf<List<FloorItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var highestLoadedPage by remember { mutableIntStateOf(1) }
    var onlyOp by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isAppendingNext by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showPageJumpDialog by remember { mutableStateOf(false) }
    var showBottomControls by remember { mutableStateOf(true) }

    var galleryImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var galleryStartIdx by remember { mutableIntStateOf(0) }

    var showAiSheet by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiText by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    val controlsScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -10f) showBottomControls = false
                if (available.y > 10f) showBottomControls = true
                return Offset.Zero
            }
        }
    }

    fun loadPage(
        page: Int,
        filterAuthorId: Int = if (onlyOp) detail?.authorId ?: 0 else 0,
        append: Boolean = false,
        pullRefresh: Boolean = false
    ) {
        scope.launch {
            if (pullRefresh) {
                isRefreshing = true
            } else if (append) {
                isAppendingNext = true
            } else {
                val cached = repo.getCachedThreadDetail(tid, page, filterAuthorId)
                if (cached != null && cached.floors.isNotEmpty()) {
                    detail = cached
                    loadedFloors = cached.floors
                    currentPage = page
                    highestLoadedPage = page
                    isLoading = false
                } else {
                    isLoading = true
                }
                errorMsg = null
            }

            repo.loadThreadDetail(
                tid = tid,
                page = page,
                authorId = filterAuthorId,
                boardNameHint = boardNameHint
            ).onSuccess { res ->
                detail = res
                if (append) {
                    loadedFloors = (loadedFloors + res.floors).distinctBy { "${it.pid}_${it.lou}" }
                    highestLoadedPage = page
                    currentPage = page
                } else {
                    loadedFloors = res.floors
                    currentPage = page
                    highestLoadedPage = page
                    if (!pullRefresh) listState.scrollToItem(0)
                }
            }.onFailure {
                if (loadedFloors.isEmpty()) errorMsg = it.message ?: "帖子加载失败"
            }
            isLoading = false
            isRefreshing = false
            isAppendingNext = false
        }
    }

    fun triggerAiSummary() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        showAiSheet = true
        aiLoading = true
        aiError = null
        scope.launch {
            val snapshot = detail?.copy(floors = loadedFloors)
            repo.summarizeThread(tid, detail?.subject ?: subjectHint, snapshot)
                .onSuccess { aiText = it }
                .onFailure { aiError = it.message ?: "AI 总结失败" }
            aiLoading = false
        }
    }

    LaunchedEffect(tid) {
        loadPage(1, 0, append = false)
    }

    val totalPages = detail?.totalPages?.coerceAtLeast(1) ?: 1
    val effectiveFid = detail?.fid?.takeIf { it != 0 } ?: fidHint

    // Seamless continuous scroll pagination: automatically loads next page when approaching bottom!
    val shouldAutoAppend by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            !isLoading && !isAppendingNext && loadedFloors.isNotEmpty() &&
                highestLoadedPage < totalPages && lastVisible >= loadedFloors.size - 3
        }
    }
    LaunchedEffect(shouldAutoAppend) {
        if (shouldAutoAppend) {
            loadPage(highestLoadedPage + 1, append = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .nestedScroll(controlsScrollConnection)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Official Dark Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.topBarBg)
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Text(
                    text = "主题",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (onlyOp) colors.accentGold else Color(0xFF423A32))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val next = !onlyOp
                            onlyOp = next
                            loadPage(1, if (next) detail?.authorId ?: 0 else 0, append = false)
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "楼主",
                        color = if (onlyOp) Color(0xFF1A1A1A) else Color(0xFFE0D5C5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF2D2518))
                        .border(0.8.dp, colors.accentGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .clickable { triggerAiSummary() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "AI总结", tint = colors.accentGold, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI总结", color = colors.accentGold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreHoriz, contentDescription = "更多", tint = Color.White)
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("收藏该主题") },
                            onClick = {
                                showMenu = false
                                scope.launch {
                                    val msg = repo.addFavorite(tid).fold({ it }, { it.message ?: "收藏失败" })
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("刷新当前页") },
                            onClick = {
                                showMenu = false
                                loadPage(currentPage, pullRefresh = true)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("在浏览器打开") },
                            onClick = {
                                showMenu = false
                                val url = "${settings.domain.trimEnd('/')}/read.php?tid=$tid"
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        )
                        if (detail != null && detail!!.authorId != 0) {
                            DropdownMenuItem(
                                text = { Text("屏蔽楼主 (${detail!!.author})") },
                                onClick = {
                                    showMenu = false
                                    scope.launch {
                                        repo.blockUser(detail!!.authorId.toString(), detail!!.author)
                                        Toast.makeText(context, "已屏蔽 ${detail!!.author}", Toast.LENGTH_SHORT).show()
                                        loadPage(currentPage)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    loadPage(1, pullRefresh = true)
                },
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    isLoading && loadedFloors.isEmpty() -> {
                        ThreadDetailSkeleton(count = 4)
                    }

                    errorMsg != null && loadedFloors.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(errorMsg ?: "加载失败", color = colors.textSecondary, fontSize = 14.sp)
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = { loadPage(currentPage) }) {
                                Text("重试", color = colors.authorGold)
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "header_title", contentType = "title") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.cardBg)
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = detail?.subject?.ifBlank { subjectHint } ?: subjectHint,
                                        color = colors.textPrimary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 27.sp
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                            }

                            items(
                                items = loadedFloors,
                                key = { "${it.pid}_${it.lou}" },
                                contentType = { "floor" }
                            ) { floor ->
                                FloorCard(
                                    floor = floor,
                                    opAuthorId = detail?.authorId ?: 0,
                                    fontSizeSp = settings.fontSizeSp,
                                    showImages = settings.showImages,
                                    ngaDomain = settings.domain,
                                    onImageClick = { clickedUrl, allUrls ->
                                        galleryImages = allUrls
                                        galleryStartIdx = allUrls.indexOf(clickedUrl).coerceAtLeast(0)
                                    },
                                    onLinkClick = { url ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    },
                                    onTopicClick = { nextTid ->
                                        onOpenThread(nextTid, 0, "主题 $nextTid", "")
                                    },
                                    onVote = { like ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            val msg = repo.voteFloor(tid, floor.pid, like)
                                                .fold({ it.message }, { it.message ?: "操作失败" })
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onQuoteReply = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val prefix = "[quote][pid=${floor.pid},${floor.tid},$currentPage]Reply[/pid] [b]Post by [uid=${floor.authorId}]${floor.author}[/uid] (${floor.postDate}):[/b]\n\n${floor.content.take(120)}[/quote]\n"
                                        onReply(effectiveFid, tid, floor.pid, "quote", prefix)
                                    },
                                    onComment = {
                                        onReply(effectiveFid, tid, floor.pid, "comment", "")
                                    },
                                    onBlockAuthor = {
                                        scope.launch {
                                            repo.blockUser(floor.authorId.toString(), floor.author)
                                            Toast.makeText(context, "已屏蔽 ${floor.author}", Toast.LENGTH_SHORT).show()
                                            loadPage(currentPage)
                                        }
                                    }
                                )
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .background(colors.canvasBg)
                                )
                            }

                            if (isAppendingNext) {
                                item(contentType = "loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = colors.accentGold, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                    }
                                }
                            } else if (highestLoadedPage >= totalPages && loadedFloors.isNotEmpty()) {
                                item(contentType = "end_cap") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("— 已加载全部 $totalPages 页 —", color = colors.textSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Auto-hiding Signature Bottom Floating Dark Capsule `< 1/N >` + Reply FAB
        AnimatedVisibility(
            visible = showBottomControls,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.fabBg)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (currentPage > 1) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                loadPage(currentPage - 1, append = false)
                            }
                        },
                        enabled = currentPage > 1,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = "上一页",
                            tint = if (currentPage > 1) colors.topBarContent else colors.topBarMuted
                        )
                    }
                    Text(
                        text = "$currentPage/$totalPages",
                        color = colors.fabIcon,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showPageJumpDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    IconButton(
                        onClick = {
                            if (currentPage < totalPages) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                loadPage(currentPage + 1, append = false)
                            }
                        },
                        enabled = currentPage < totalPages,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "下一页",
                            tint = if (currentPage < totalPages) colors.topBarContent else colors.topBarMuted
                        )
                    }
                }

                FloatingActionButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReply(effectiveFid, tid, 0, "reply", "")
                    },
                    shape = CircleShape,
                    containerColor = colors.fabBg,
                    contentColor = colors.fabIcon,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "回复主题", modifier = Modifier.size(22.dp))
                }
            }
        }
    }

    if (showPageJumpDialog) {
        var sliderVal by remember { mutableIntStateOf(currentPage) }
        AlertDialog(
            onDismissRequest = { showPageJumpDialog = false },
            title = { Text("快速跳页（共 $totalPages 页）") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("第 $sliderVal 页", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.authorGold)
                    if (totalPages > 1) {
                        Slider(
                            value = sliderVal.toFloat(),
                            onValueChange = { sliderVal = it.toInt() },
                            valueRange = 1f..totalPages.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = colors.accentGold, activeTrackColor = colors.accentGold)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = { sliderVal = 1 }) { Text("首页") }
                        TextButton(onClick = { sliderVal = totalPages }) { Text("末页") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showPageJumpDialog = false
                    loadPage(sliderVal, append = false)
                }) { Text("跳转") }
            },
            dismissButton = {
                TextButton(onClick = { showPageJumpDialog = false }) { Text("取消") }
            }
        )
    }

    if (galleryImages.isNotEmpty()) {
        ImageGalleryOverlay(
            images = galleryImages,
            initialIndex = galleryStartIdx,
            onDismiss = { galleryImages = emptyList() }
        )
    }

    if (showAiSheet) {
        AiSummarySheet(
            isLoading = aiLoading,
            summaryText = aiText,
            errorMessage = aiError,
            onRetry = { triggerAiSummary() },
            onOpenSettings = {
                showAiSheet = false
                onOpenSettings()
            },
            onDismiss = { showAiSheet = false }
        )
    }
}

@Composable
private fun FloorCard(
    floor: FloorItem,
    opAuthorId: Int,
    fontSizeSp: Int,
    showImages: Boolean,
    ngaDomain: String,
    onImageClick: (String, List<String>) -> Unit,
    onLinkClick: (String) -> Unit,
    onTopicClick: (Int) -> Unit,
    onVote: (Boolean) -> Unit,
    onQuoteReply: () -> Unit,
    onComment: () -> Unit,
    onBlockAuthor: () -> Unit
) {
    val colors = LocalNgaColors.current
    var tempRevealBlocked by remember(floor.pid) { mutableStateOf(false) }
    var showFloorMenu by remember { mutableStateOf(false) }

    if (floor.isBlocked && !tempRevealBlocked) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.cardBg)
                .clickable { tempRevealBlocked = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "已屏蔽 ${floor.lou}楼（${floor.author}）的内容",
                color = colors.textSecondary,
                fontSize = 13.sp
            )
            Text("点击临时查看", color = colors.authorGold, fontSize = 12.sp)
        }
        return
    }

    // Use pre-parsed UBB blocks computed on background thread (ZERO regex work during 144Hz scroll!)
    val blocks = floor.parsedBlocks.ifEmpty {
        remember(floor.pid, ngaDomain) { UbbParser.parse(floor.content, ngaDomain) }
    }
    val allFloorImages = floor.allImages.ifEmpty {
        remember(floor.pid) { (UbbParser.extractImageUrls(blocks) + floor.attachments.map { it.url }).distinct() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.cardBg)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.railBg),
                contentAlignment = Alignment.Center
            ) {
                if (floor.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = floor.avatarUrl,
                        contentDescription = floor.author,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, tint = colors.authorGold, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = floor.author,
                        color = colors.authorGold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (floor.authorId == opAuthorId && floor.lou > 0) {
                        Text(
                            text = "楼主",
                            color = colors.accentGold,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .border(0.7.dp, colors.accentGold, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                    if (floor.isMuted) {
                        Text("禁言中", color = colors.stickyRed, fontSize = 10.sp)
                    }
                }
                val metaText = buildString {
                    if (floor.memberGroup.isNotBlank()) append("级别:${floor.memberGroup} ")
                    append("威望:${floor.reputation} ")
                    if (floor.postCount.isNotBlank()) append("发帖:${floor.postCount}")
                }
                Text(metaText.trim(), color = colors.textSecondary, fontSize = 12.sp)
            }

            if (floor.lou == 0) {
                Text(
                    text = "主楼",
                    color = colors.authorGold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .border(0.8.dp, colors.authorGold.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            } else {
                Text(
                    text = "${floor.lou}楼",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        UbbContentView(
            blocks = blocks,
            fontSizeSp = fontSizeSp,
            showImages = showImages,
            onImageClick = { url -> onImageClick(url, allFloorImages) },
            onLinkClick = onLinkClick,
            onTopicClick = onTopicClick
        )

        val inlineSet = remember(blocks) { UbbParser.extractImageUrls(blocks).toSet() }
        val extraAttachments = floor.attachments.filter { it.url !in inlineSet }
        if (extraAttachments.isNotEmpty() && showImages) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                extraAttachments.forEach { att ->
                    AsyncImage(
                        model = att.thumbUrl,
                        contentDescription = att.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.railBg)
                            .clickable { onImageClick(att.url, allFloorImages) }
                    )
                }
            }
        }

        if (floor.comments.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.quoteBg)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("贴条（${floor.comments.size}）", color = colors.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                floor.comments.forEach { c ->
                    Text(
                        text = "${c.author}: ${c.content}  (${c.postDate})",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(floor.postDate, color = colors.textSecondary, fontSize = 12.sp)
            if (floor.fromClientModel == "android" || floor.fromClientModel == "ios") {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (floor.fromClientModel == "ios") Icons.Default.PhoneIphone else Icons.Default.Android,
                    contentDescription = floor.fromClientModel,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Spacer(Modifier.height(4.dp))

        // Enlarged comfortable tap targets for floor actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onVote(true) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ThumbUpOffAlt, contentDescription = "赞", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                    if (floor.score > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(floor.score.toString(), color = colors.textSecondary, fontSize = 12.sp)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onVote(false) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ThumbDownOffAlt, contentDescription = "踩", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                    if (floor.score2 > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(floor.score2.toString(), color = colors.textSecondary, fontSize = 12.sp)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onQuoteReply() }
                        .padding(8.dp)
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = "引用回复", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                }
                Box {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showFloorMenu = true }
                            .padding(8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "更多操作", tint = colors.textSecondary, modifier = Modifier.size(21.dp))
                    }
                    DropdownMenu(expanded = showFloorMenu, onDismissRequest = { showFloorMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("发表贴条") },
                            onClick = { showFloorMenu = false; onComment() }
                        )
                        DropdownMenuItem(
                            text = { Text("屏蔽该用户 (${floor.author})") },
                            onClick = { showFloorMenu = false; onBlockAuthor() }
                        )
                    }
                }
            }
        }
    }
}
