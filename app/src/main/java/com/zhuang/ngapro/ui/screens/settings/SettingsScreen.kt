package com.zhuang.ngapro.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.ThemeMode
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    repo: NgaRepository,
    onBack: () -> Unit
) {
    val colors = LocalNgaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by repo.settingsFlow.collectAsState(initial = AppSettings())
    val blockedKeywords by repo.blockedKeywordsFlow.collectAsState(initial = emptyList())
    val blockedUsers by repo.blockedUsersFlow.collectAsState(initial = emptyList())

    var newKeyword by remember { mutableStateOf("") }
    var aiBaseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var aiApiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var aiModel by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .navigationBarsPadding()
    ) {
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
            Text("PRO 设置与过滤中心", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. 外观与 iQOO 13 屏幕适配
            SettingsSectionCard(title = "外观与阅读体验（iQOO 13 护眼）") {
                Text("主题模式", color = colors.textSecondary, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { scope.launch { repo.settingsRepo.setThemeMode(mode) } },
                            label = { Text(mode.label, fontSize = 13.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("正文字号：${settings.fontSizeSp}sp", color = colors.textPrimary, fontSize = 14.sp)
                Slider(
                    value = settings.fontSizeSp.toFloat(),
                    onValueChange = { scope.launch { repo.settingsRepo.setFontSize(it.toInt()) } },
                    valueRange = 13f..22f,
                    colors = SliderDefaults.colors(thumbColor = colors.accentGold, activeTrackColor = colors.accentGold)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("自动加载帖子图片（关闭即省流模式）", color = colors.textPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.showImages,
                        onCheckedChange = { scope.launch { repo.settingsRepo.setShowImages(it) } }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("启动直接进入「社区」（最近/收藏版块）", color = colors.textPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.defaultStartCommunity,
                        onCheckedChange = { scope.launch { repo.settingsRepo.setDefaultStartCommunity(it) } }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("楼层底部展示用户签名档", color = colors.textPrimary, fontSize = 14.sp)
                    Switch(
                        checked = settings.showSignature,
                        onCheckedChange = { scope.launch { repo.settingsRepo.setShowSignature(it) } }
                    )
                }
            }

            // 2. NGA 域名节点
            SettingsSectionCard(title = "NGA 域名节点") {
                val domains = listOf("https://bbs.nga.cn", "https://nga.178.com", "https://ngabbs.com")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    domains.forEach { d ->
                        FilterChip(
                            selected = settings.domain == d,
                            onClick = { scope.launch { repo.settingsRepo.setDomain(d) } },
                            label = { Text(d.removePrefix("https://"), fontSize = 13.sp) }
                        )
                    }
                }
            }

            // 3. 关键词屏蔽与黑名单
            SettingsSectionCard(title = "屏蔽词过滤（列表与楼层双屏蔽）") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        label = { Text("添加屏蔽关键词") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newKeyword.isNotBlank()) {
                                scope.launch {
                                    repo.addBlockedKeyword(newKeyword)
                                    newKeyword = ""
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentGold)
                    ) {
                        Text("添加", color = colors.topBarBg)
                    }
                }
                if (blockedKeywords.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        blockedKeywords.forEach { kw ->
                            FilterChip(
                                selected = kw.enabled,
                                onClick = { scope.launch { repo.toggleBlockedKeyword(kw.id, !kw.enabled) } },
                                label = { Text(kw.keyword, fontSize = 12.sp) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "删除",
                                        modifier = Modifier
                                            .clickable { scope.launch { repo.deleteBlockedKeyword(kw.id) } }
                                            .padding(2.dp)
                                    )
                                }
                            )
                        }
                    }
                }
                if (blockedUsers.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = colors.divider)
                    Spacer(Modifier.height(8.dp))
                    Text("已屏蔽用户（${blockedUsers.size}）", color = colors.textSecondary, fontSize = 13.sp)
                    blockedUsers.forEach { u ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${u.username} (UID:${u.uid})", color = colors.textPrimary, fontSize = 13.sp)
                            Text(
                                text = "解除",
                                color = colors.authorGold,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { scope.launch { repo.unblockUser(u.uid) } }
                            )
                        }
                    }
                }
            }

            // 4. AI 长帖总结接口配置
            SettingsSectionCard(title = "AI 长帖总结接口（OpenAI 兼容）") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = aiBaseUrl.contains("deepseek"),
                        onClick = {
                            aiBaseUrl = "https://api.deepseek.com/v1"
                            aiModel = "deepseek-chat"
                        },
                        label = { Text("DeepSeek", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = aiBaseUrl.contains("dashscope"),
                        onClick = {
                            aiBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1"
                            aiModel = "qwen-plus"
                        },
                        label = { Text("通义千问", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = aiBaseUrl.contains("192.168") || aiBaseUrl.contains("10."),
                        onClick = {
                            aiBaseUrl = "http://192.168.1.77:8000/v1"
                            aiModel = "Qwen3.6-35B-A3B-FP8"
                        },
                        label = { Text("内网模型", fontSize = 12.sp) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = aiBaseUrl,
                    onValueChange = { aiBaseUrl = it },
                    label = { Text("API Base URL（到 /v1）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aiApiKey,
                    onValueChange = { aiApiKey = it },
                    label = { Text("API Key（内网免密可留空）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aiModel,
                    onValueChange = { aiModel = it },
                    label = { Text("模型名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            repo.settingsRepo.setAiConfig(aiBaseUrl, aiApiKey, aiModel)
                            Toast.makeText(context, "AI 总结配置已保存", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存 AI 配置", color = colors.topBarBg, fontWeight = FontWeight.Bold)
                }
            }

            // 5. 关于与协议
            SettingsSectionCard(title = "关于 NGA玩家社区PRO") {
                Text(
                    text = "版本 2.0.2 · 官方同款原生引擎（RecyclerView + ViewPager2 + FastJson + 144Hz）\n" +
                        "零开屏广告 · 零信息流广告 · 零楼层间广告\n" +
                        "网络协议与表情资源参考开源项目 ymback/NGA-CLIENT-VER-OPEN-SOURCE（GPL-2.0）。",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalNgaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardBg)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = colors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        content()
    }
}
