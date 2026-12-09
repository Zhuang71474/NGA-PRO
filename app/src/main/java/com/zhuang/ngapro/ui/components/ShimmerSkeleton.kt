package com.zhuang.ngapro.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.zhuang.ngapro.ui.theme.LocalNgaColors

@Composable
private fun rememberShimmerBrush(): Brush {
    val colors = LocalNgaColors.current
    val base = if (colors.isDark) colors.divider else colors.railBg
    val highlight = if (colors.isDark) colors.quoteBg else colors.cardBg
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(x - 300f, 0f),
        end = Offset(x, 0f)
    )
}

@Composable
fun TopicListSkeleton(count: Int = 8) {
    val colors = LocalNgaColors.current
    val brush = rememberShimmerBrush()
    Column(modifier = Modifier.fillMaxWidth().background(colors.cardBg)) {
        repeat(count) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(brush)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(Modifier.width(72.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                    Box(Modifier.width(86.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        }
    }
}

@Composable
fun ThreadDetailSkeleton(count: Int = 4) {
    val colors = LocalNgaColors.current
    val brush = rememberShimmerBrush()
    Column(modifier = Modifier.fillMaxWidth().background(colors.canvasBg)) {
        repeat(count) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardBg)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(brush))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Box(Modifier.width(96.dp).height(14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.width(140.dp).height(11.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(15.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.85f).height(15.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.6f).height(15.dp).clip(RoundedCornerShape(4.dp)).background(brush))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
