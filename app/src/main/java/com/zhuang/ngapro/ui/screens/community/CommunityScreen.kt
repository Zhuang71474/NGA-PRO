package com.zhuang.ngapro.ui.screens.community

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.BoardCategoryJson
import com.zhuang.ngapro.core.data.model.BoardInfo
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.ui.components.BoardIcon
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CommunityScreen(
    repo: NgaRepository,
    onOpenForum: (BoardInfo) -> Unit,
    onOpenSettings: () -> Unit,
    onGlobalSearch: (String) -> Unit
) {
    val colors = LocalNgaColors.current
    val scope = rememberCoroutineScope()

    val favoriteBoards by repo.favoriteBoardsFlow.collectAsState(initial = emptyList())
    val recentBoards by repo.recentBoardsFlow.collectAsState(initial = emptyList())
    var categories by remember { mutableStateOf<List<BoardCategoryJson>>(emptyList()) }
    var selectedRailIndex by remember { mutableIntStateOf(0) } // 0 = 推荐收藏
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<BoardInfo>>(emptyList()) }
    var isEditingFav by remember { mutableStateOf(false) }
    var showAddFidDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        repo.ensureDefaultFavoriteBoards()
        categories = repo.loadBoardCategories()
    }

    LaunchedEffect(searchQuery) {
        searchResults = if (searchQuery.isNotBlank()) repo.searchLocalBoards(searchQuery) else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.cardBg)
    ) {
        // Official Screenshot 2 Dark Search Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.topBarBg)
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.GridView, contentDescription = "设置", tint = colors.topBarContent)
            }
            Spacer(Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF2A2A2A))
                    .border(0.8.dp, Color(0xFF444444), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF999999), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text("搜索版块、帖子、FID", color = Color(0xFF888888), fontSize = 14.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        cursorBrush = SolidColor(colors.accentGold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotBlank()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "清空",
                        tint = Color(0xFFAAAAAA),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }
            if (searchQuery.isNotBlank()) {
                TextButton(onClick = { onGlobalSearch(searchQuery) }) {
                    Text("搜帖", color = colors.accentGold, fontSize = 13.sp)
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            // Live board search results + direct FID jump
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                searchQuery.trim().toIntOrNull()?.let { directFid ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.railBg)
                            .clickable {
                                onOpenForum(BoardInfo(fid = directFid, name = "版面 $directFid"))
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("直达版面 FID: $directFid", color = colors.authorGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Text("匹配版块（${searchResults.size}）", color = colors.textSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                BoardFourColGrid(
                    boards = searchResults,
                    isEditing = false,
                    onClick = { b ->
                        scope.launch { repo.recordRecentBoard(b) }
                        onOpenForum(b)
                    },
                    onLongClick = { b ->
                        scope.launch {
                            val isFav = favoriteBoards.any { it.uniqueKey == b.uniqueKey }
                            repo.toggleFavoriteBoard(b, isFav)
                        }
                    },
                    onDelete = {}
                )
            }
        } else {
            // Official Screenshot 2 Two-Column Layout: Left Category Rail + Right Ad-Free Board Grid
            Row(modifier = Modifier.fillMaxSize()) {
                val railLabels = remember(categories) {
                    listOf("推荐\n收藏") + categories.map { it.name }
                }
                LazyColumn(
                    modifier = Modifier
                        .width(82.dp)
                        .fillMaxHeight()
                        .background(colors.railBg)
                ) {
                    itemsIndexed(railLabels) { idx, label ->
                        val active = idx == selectedRailIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) colors.cardBg else Color.Transparent)
                                .clickable { selectedRailIndex = idx }
                                .padding(vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(26.dp)
                                    .background(if (active) colors.accentGold else Color.Transparent, RoundedCornerShape(2.dp))
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (idx == 0) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = colors.accentGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.height(3.dp))
                                }
                                Text(
                                    text = label,
                                    color = if (active) colors.textPrimary else colors.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }
                }

                // Right Content Area (ZERO AD BANNER!)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(colors.cardBg)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    if (selectedRailIndex == 0) {
                        // 最近访问
                        if (recentBoards.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("最近访问", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "清空",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.clickable { scope.launch { repo.clearRecentBoards() } }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            BoardFourColGrid(
                                boards = recentBoards,
                                isEditing = false,
                                onClick = { b ->
                                    scope.launch { repo.recordRecentBoard(b) }
                                    onOpenForum(b)
                                },
                                onLongClick = { b ->
                                    scope.launch {
                                        val isFav = favoriteBoards.any { it.uniqueKey == b.uniqueKey }
                                        repo.toggleFavoriteBoard(b, isFav)
                                    }
                                },
                                onDelete = {}
                            )
                            Spacer(Modifier.height(18.dp))
                        }

                        // 我的收藏
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("我的收藏", color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (isEditingFav) {
                                    Row(
                                        modifier = Modifier.clickable { showAddFidDialog = true },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = colors.authorGold, modifier = Modifier.size(16.dp))
                                        Text("加版块", color = colors.authorGold, fontSize = 13.sp)
                                    }
                                }
                                Text(
                                    text = if (isEditingFav) "完成" else "编辑",
                                    color = if (isEditingFav) colors.authorGold else colors.textSecondary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.clickable { isEditingFav = !isEditingFav }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        BoardFourColGrid(
                            boards = favoriteBoards,
                            isEditing = isEditingFav,
                            onClick = { b ->
                                scope.launch { repo.recordRecentBoard(b) }
                                onOpenForum(b)
                            },
                            onLongClick = { isEditingFav = true },
                            onDelete = { b -> scope.launch { repo.toggleFavoriteBoard(b, currentlyFav = true) } }
                        )
                        Spacer(Modifier.height(24.dp))
                    } else {
                        val cat = categories.getOrNull(selectedRailIndex - 1)
                        cat?.sub?.forEach { group ->
                            Text(
                                text = group.name,
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                            )
                            val groupBoards = group.content.map { item ->
                                BoardInfo(
                                    fid = item.fid,
                                    stid = item.stid,
                                    name = item.name,
                                    description = item.info ?: item.infoS ?: item.infoL ?: "",
                                    iconId = item.icon ?: item.fid
                                )
                            }
                            BoardFourColGrid(
                                boards = groupBoards,
                                isEditing = false,
                                onClick = { b ->
                                    scope.launch { repo.recordRecentBoard(b) }
                                    onOpenForum(b)
                                },
                                onLongClick = { b ->
                                    scope.launch {
                                        val isFav = favoriteBoards.any { it.uniqueKey == b.uniqueKey }
                                        repo.toggleFavoriteBoard(b, isFav)
                                    }
                                },
                                onDelete = {}
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddFidDialog) {
        var fidInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFidDialog = false },
            title = { Text("手动添加收藏版块") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fidInput,
                        onValueChange = { fidInput = it },
                        label = { Text("版块 FID（如 -7, 516, 321）") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("版块名称（选填）") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val fid = fidInput.trim().toIntOrNull()
                        if (fid != null) {
                            scope.launch {
                                repo.toggleFavoriteBoard(
                                    BoardInfo(fid = fid, name = nameInput.trim().ifBlank { "版面 $fid" }),
                                    currentlyFav = false
                                )
                            }
                            showAddFidDialog = false
                        }
                    }
                ) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFidDialog = false }) { Text("取消") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoardFourColGrid(
    boards: List<BoardInfo>,
    isEditing: Boolean,
    onClick: (BoardInfo) -> Unit,
    onLongClick: (BoardInfo) -> Unit,
    onDelete: (BoardInfo) -> Unit
) {
    val colors = LocalNgaColors.current
    val rows = boards.chunked(4)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { board ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                onClick = { onClick(board) },
                                onLongClick = { onLongClick(board) }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box {
                            BoardIcon(iconUrl = board.iconUrl, boardName = board.name, size = 54.dp, cornerRadius = 12.dp)
                            if (isEditing) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(colors.stickyRed)
                                        .clickable { onDelete(board) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "移除", tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = board.name,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp
                        )
                    }
                }
                repeat(4 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
