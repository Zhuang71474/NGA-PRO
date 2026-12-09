package com.zhuang.ngapro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zhuang.ngapro.core.ubb.UbbBlock
import com.zhuang.ngapro.core.ubb.UbbInline
import com.zhuang.ngapro.ui.theme.LocalNgaColors

@Composable
fun UbbContentView(
    blocks: List<UbbBlock>,
    fontSizeSp: Int = 16,
    showImages: Boolean = true,
    onImageClick: (String) -> Unit = {},
    onLinkClick: (String) -> Unit = {},
    onTopicClick: (Int) -> Unit = {},
    onReplyRefClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            UbbBlockRenderer(
                block = block,
                fontSizeSp = fontSizeSp,
                showImages = showImages,
                onImageClick = onImageClick,
                onLinkClick = onLinkClick,
                onTopicClick = onTopicClick,
                onReplyRefClick = onReplyRefClick
            )
        }
    }
}

@Composable
private fun UbbBlockRenderer(
    block: UbbBlock,
    fontSizeSp: Int,
    showImages: Boolean,
    onImageClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    onTopicClick: (Int) -> Unit,
    onReplyRefClick: (Int) -> Unit
) {
    val colors = LocalNgaColors.current
    when (block) {
        is UbbBlock.RichParagraph -> {
            RichParagraphView(
                inlines = block.inlines,
                fontSizeSp = fontSizeSp,
                onLinkClick = onLinkClick,
                onTopicClick = onTopicClick,
                onReplyRefClick = onReplyRefClick
            )
        }

        is UbbBlock.Quote -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.quoteBg)
                    .border(0.5.dp, colors.divider, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                UbbContentView(
                    blocks = block.children,
                    fontSizeSp = (fontSizeSp - 2).coerceAtLeast(13),
                    showImages = showImages,
                    onImageClick = onImageClick,
                    onLinkClick = onLinkClick,
                    onTopicClick = onTopicClick,
                    onReplyRefClick = onReplyRefClick
                )
            }
        }

        is UbbBlock.Collapse -> {
            var expanded by remember { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.quoteBg)
                    .border(0.5.dp, colors.divider, RoundedCornerShape(8.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (expanded) "收起：${block.title}" else "折叠：${block.title}",
                        color = colors.authorGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = colors.authorGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Box(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                        UbbContentView(
                            blocks = block.children,
                            fontSizeSp = fontSizeSp,
                            showImages = showImages,
                            onImageClick = onImageClick,
                            onLinkClick = onLinkClick,
                            onTopicClick = onTopicClick,
                            onReplyRefClick = onReplyRefClick
                        )
                    }
                }
            }
        }

        is UbbBlock.Code -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (colors.isDark) Color(0xFF1E1E1E) else Color(0xFF2B2720))
                    .padding(10.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = block.code,
                    color = Color(0xFFE6DEC3),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 18.sp
                )
            }
        }

        is UbbBlock.Image -> {
            var revealed by remember(block.url, showImages) { mutableStateOf(showImages) }
            if (revealed) {
                AsyncImage(
                    model = block.thumbUrl,
                    contentDescription = "帖子图片",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 420.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.railBg)
                        .clickable { onImageClick(block.url) }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.quoteBg)
                        .border(0.5.dp, colors.divider, RoundedCornerShape(8.dp))
                        .clickable { revealed = true }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = colors.authorGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("省流模式：点击加载图片", color = colors.textSecondary, fontSize = 13.sp)
                }
            }
        }

        is UbbBlock.DiceResult -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.quoteBg)
                    .border(0.5.dp, colors.accentGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Casino, contentDescription = null, tint = colors.accentGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = block.text,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        is UbbBlock.LesserNuke -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.stickyRed.copy(alpha = 0.08f))
                    .border(1.dp, colors.stickyRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text("用户因此贴被暂时禁言", color = colors.stickyRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (block.text.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(block.text, color = colors.textPrimary, fontSize = 13.sp)
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RichParagraphView(
    inlines: List<UbbInline>,
    fontSizeSp: Int,
    onLinkClick: (String) -> Unit,
    onTopicClick: (Int) -> Unit,
    onReplyRefClick: (Int) -> Unit
) {
    val colors = LocalNgaColors.current
    val inlineContentMap = remember(inlines, colors.isDark) {
        val map = mutableMapOf<String, InlineTextContent>()
        inlines.forEachIndexed { idx, inline ->
            if (inline is UbbInline.Emoticon) {
                val id = "emo_$idx"
                val isLineArt = inline.category == "ac" || inline.category == "a2"
                val sizeSp = if (isLineArt) 38.sp else 32.sp
                map[id] = InlineTextContent(
                    Placeholder(
                        width = sizeSp,
                        height = sizeSp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom
                    )
                ) {
                    val invertFilter = if (colors.isDark && isLineArt) {
                        ColorFilter.colorMatrix(
                            ColorMatrix(
                                floatArrayOf(
                                    -1f, 0f, 0f, 0f, 255f,
                                    0f, -1f, 0f, 0f, 255f,
                                    0f, 0f, -1f, 0f, 255f,
                                    0f, 0f, 0f, 1f, 0f
                                )
                            )
                        )
                    } else null
                    AsyncImage(
                        model = "file:///android_asset/${inline.assetPath}",
                        contentDescription = inline.name,
                        colorFilter = invertFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        map
    }

    val annotated = remember(inlines, colors) {
        buildAnnotatedString {
            inlines.forEachIndexed { idx, inline ->
                when (inline) {
                    is UbbInline.Text -> {
                        val decoration = when {
                            inline.underline && inline.strike -> TextDecoration.combine(
                                listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                            )
                            inline.underline -> TextDecoration.Underline
                            inline.strike -> TextDecoration.LineThrough
                            else -> TextDecoration.None
                        }
                        val resolvedColor = parseUbbColor(inline.color, colors.isDark)
                        val scaledSize = inline.sizePercent?.let { pct ->
                            (fontSizeSp * (pct.coerceIn(70, 150) / 100f)).sp
                        } ?: androidx.compose.ui.unit.TextUnit.Unspecified
                        withStyle(
                            SpanStyle(
                                fontWeight = if (inline.bold) FontWeight.Bold else null,
                                fontStyle = if (inline.italic) FontStyle.Italic else null,
                                textDecoration = decoration,
                                color = resolvedColor ?: Color.Unspecified,
                                fontSize = scaledSize
                            )
                        ) {
                            append(inline.text)
                        }
                    }

                    is UbbInline.Emoticon -> {
                        appendInlineContent("emo_$idx", "[${inline.name}]")
                    }

                    is UbbInline.Link -> {
                        pushStringAnnotation("URL", inline.url)
                        withStyle(
                            SpanStyle(
                                color = Color(0xFF3181F4),
                                textDecoration = TextDecoration.Underline
                            )
                        ) {
                            append(inline.label)
                        }
                        pop()
                    }

                    is UbbInline.ReplyRef -> {
                        pushStringAnnotation("PID", inline.pid.toString())
                        withStyle(SpanStyle(color = colors.authorGold, fontWeight = FontWeight.Medium)) {
                            append(inline.label)
                        }
                        pop()
                    }

                    is UbbInline.TopicRef -> {
                        pushStringAnnotation("TID", inline.tid.toString())
                        withStyle(SpanStyle(color = Color(0xFF3181F4), fontWeight = FontWeight.Medium)) {
                            append(inline.label)
                        }
                        pop()
                    }
                }
            }
        }
    }

    if (inlineContentMap.isNotEmpty()) {
        Text(
            text = annotated,
            inlineContent = inlineContentMap,
            style = TextStyle(
                color = colors.textPrimary,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.55f).sp
            )
        )
    } else {
        ClickableText(
            text = annotated,
            style = TextStyle(
                color = colors.textPrimary,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.55f).sp
            ),
            onClick = { offset ->
                annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                    onLinkClick(it.item)
                    return@ClickableText
                }
                annotated.getStringAnnotations("TID", offset, offset).firstOrNull()?.let {
                    it.item.toIntOrNull()?.let(onTopicClick)
                    return@ClickableText
                }
                annotated.getStringAnnotations("PID", offset, offset).firstOrNull()?.let {
                    it.item.toIntOrNull()?.let(onReplyRefClick)
                }
            }
        )
    }
}

private fun parseUbbColor(raw: String?, isDark: Boolean): Color? {
    if (raw.isNullOrBlank()) return null
    return when (raw.lowercase().trim()) {
        "red", "crimson", "firebrick" -> if (isDark) Color(0xFFFF6B6B) else Color(0xFFC84333)
        "blue", "royalblue", "darkblue" -> if (isDark) Color(0xFF64B5F6) else Color(0xFF2563EB)
        "green", "seagreen", "limegreen" -> if (isDark) Color(0xFF81C784) else Color(0xFF15803D)
        "orange", "coral", "orangered" -> Color(0xFFEA580C)
        "purple", "indigo" -> if (isDark) Color(0xFFCE93D8) else Color(0xFF7E22CE)
        "silver", "gray", "grey" -> Color(0xFF8C826E)
        "chocolate", "sienna", "burlywood" -> Color(0xFFC7933E)
        else -> runCatching {
            val hex = raw.removePrefix("#")
            if (hex.length == 6) Color(android.graphics.Color.parseColor("#$hex")) else null
        }.getOrNull()
    }
}
