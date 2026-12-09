package com.zhuang.ngapro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zhuang.ngapro.ui.theme.LocalNgaColors

@Composable
fun BoardIcon(
    iconUrl: String,
    boardName: String,
    size: Dp = 52.dp,
    cornerRadius: Dp = 12.dp,
    showLightFrame: Boolean = false
) {
    val colors = LocalNgaColors.current
    var loadFailed by remember(iconUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(if (showLightFrame) Color(0xFFFFF8E7) else colors.railBg)
            .then(
                if (showLightFrame) {
                    Modifier.border(1.5.dp, Color(0xFFFFF8E7), RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!loadFailed && iconUrl.isNotBlank()) {
            AsyncImage(
                model = iconUrl,
                contentDescription = boardName,
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (showLightFrame) 2.dp else 4.dp)
                    .clip(RoundedCornerShape(cornerRadius - 2.dp))
            )
        } else {
            Text(
                text = boardName.take(2),
                color = colors.authorGold,
                fontSize = (size.value * 0.28f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
