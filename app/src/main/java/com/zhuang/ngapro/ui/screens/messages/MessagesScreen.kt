package com.zhuang.ngapro.ui.screens.messages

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.NotificationItem
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

@Composable
fun MessagesScreen(
    repo: NgaRepository,
    onOpenThread: (tid: Int, fid: Int, subject: String, boardName: String) -> Unit,
    onOpenLogin: () -> Unit
) {
    val colors = LocalNgaColors.current
    val scope = rememberCoroutineScope()
    val settings by repo.settingsFlow.collectAsState(initial = AppSettings())

    var items by remember { mutableStateOf<List<NotificationItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (!settings.isLoggedIn) return
        scope.launch {
            isLoading = true
            errorMsg = null
            repo.fetchNotifications()
                .onSuccess { items = it }
                .onFailure { errorMsg = it.message }
            isLoading = false
        }
    }

    LaunchedEffect(settings.activeUid) {
        if (settings.isLoggedIn) refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.topBarBg)
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("消息提醒", color = colors.topBarContent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (settings.isLoggedIn) {
                Row {
                    IconButton(onClick = { refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = colors.topBarContent)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            repo.clearNotifications()
                            items = items.map { it.copy(unread = false) }
                        }
                    }) {
                        Icon(Icons.Default.DoneAll, contentDescription = "全部已读", tint = colors.accentGold)
                    }
                }
            }
        }

        if (!settings.isLoggedIn) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("登录 NGA 账号后可查看回复、@提及与站内私信", color = colors.textSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentGold)
                ) {
                    Text("立即登录", color = colors.topBarBg, fontWeight = FontWeight.Bold)
                }
            }
        } else if (isLoading && items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.accentGold)
            }
        } else if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMsg ?: "暂时没有新的回复或提醒", color = colors.textSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items) { noti ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardBg)
                            .clickable(enabled = noti.tid != 0) {
                                onOpenThread(noti.tid, 0, noti.subject, "")
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (noti.unread) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(colors.stickyRed)
                                    )
                                }
                                Text(noti.fromUser, color = colors.authorGold, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                Text(noti.typeLabel, color = colors.textSecondary, fontSize = 12.sp)
                            }
                            Text(
                                text = NgaJsonCleaner.formatRelativeTime(noti.timestamp),
                                color = colors.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = noti.subject,
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                }
            }
        }
    }
}
