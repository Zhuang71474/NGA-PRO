package com.zhuang.ngapro.ui.screens.composer

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.zhuang.ngapro.core.data.model.UploadAttachmentResult
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.ui.components.EmoticonPicker
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ComposerScreen(
    repo: NgaRepository,
    fid: Int,
    stid: Int,
    tid: Int,
    pid: Int,
    action: String, // "new", "reply", "quote", "comment"
    initialPrefix: String = "",
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val colors = LocalNgaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isNewTopic = action == "new"
    val isComment = action == "comment"

    var subject by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(initialPrefix) }
    var anonymous by remember { mutableStateOf(false) }
    var showEmoticons by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    val uploadedAttachments = remember { mutableStateListOf<UploadAttachmentResult>() }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUploading = true
            try {
                val auth = repo.fetchPostAuth(
                    fid = fid,
                    tid = tid,
                    pid = pid,
                    action = if (isNewTopic) "new" else "reply",
                    stid = stid
                ).getOrThrow()
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取所选图片")
                }
                val uploaded = repo.uploadAttachment(
                    fid = fid,
                    auth = auth,
                    fileName = "nga_${System.currentTimeMillis()}.jpg",
                    bytes = bytes
                ).getOrThrow()
                uploadedAttachments.add(uploaded)
                content += "\n[img]./${uploaded.url}[/img]\n"
                Toast.makeText(context, "图片上传成功", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "上传失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
            isUploading = false
        }
    }

    val titleLabel = when (action) {
        "new" -> "发布新主题"
        "quote" -> "引用回复"
        "comment" -> "发表贴条"
        else -> "回复主题"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.cardBg)
            .imePadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.topBarBg)
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Text(titleLabel, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (isSubmitting) {
                CircularProgressIndicator(color = colors.accentGold, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
            } else {
                IconButton(
                    onClick = {
                        if (isNewTopic && subject.isBlank()) {
                            Toast.makeText(context, "请输入帖子标题", Toast.LENGTH_SHORT).show()
                            return@IconButton
                        }
                        if (content.isBlank()) {
                            Toast.makeText(context, "请输入内容", Toast.LENGTH_SHORT).show()
                            return@IconButton
                        }
                        scope.launch {
                            isSubmitting = true
                            val result = if (isComment) {
                                repo.submitComment(fid = fid, tid = tid, pid = pid, content = content, anonymous = anonymous)
                            } else {
                                repo.submitPost(
                                    fid = fid,
                                    tid = tid,
                                    pid = pid,
                                    stid = stid,
                                    action = if (isNewTopic) "new" else "reply",
                                    subject = subject,
                                    content = content,
                                    anonymous = anonymous,
                                    attachments = uploadedAttachments.toList()
                                )
                            }
                            isSubmitting = false
                            result.onSuccess { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                onSuccess()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "提交失败", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送", tint = colors.accentGold)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            if (isNewTopic) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("主题标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
            }
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text(if (isComment) "输入贴条内容…" else "说点什么…（支持 UBB 语法）") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = anonymous, onCheckedChange = { anonymous = it })
                Text("匿名发表（需消耗铜币）", color = colors.textSecondary, fontSize = 13.sp)
                if (isUploading) {
                    Spacer(Modifier.width(12.dp))
                    CircularProgressIndicator(color = colors.accentGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("上传图片中…", color = colors.authorGold, fontSize = 12.sp)
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

        // UBB Shortcut + Image + Emoticon Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.railBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { showEmoticons = !showEmoticons }, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.EmojiEmotions,
                    contentDescription = "表情",
                    tint = if (showEmoticons) colors.accentGold else colors.textPrimary
                )
            }
            if (!isComment) {
                IconButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = "上传图片", tint = colors.textPrimary)
                }
            }
            val snippets = listOf(
                "加粗" to "[b][/b]",
                "删除线" to "[del][/del]",
                "折叠" to "[collapse=点击展开][/collapse]",
                "引用" to "[quote][/quote]",
                "骰子" to "[dice]1d100[/dice]",
                "代码" to "[code][/code]"
            )
            snippets.forEach { (label, tag) ->
                Text(
                    text = label,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.cardBg)
                        .clickable { content += tag }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (showEmoticons) {
            EmoticonPicker(onSelect = { ubb -> content += ubb })
        }
    }
}
