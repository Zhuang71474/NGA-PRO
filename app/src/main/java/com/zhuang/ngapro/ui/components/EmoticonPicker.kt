package com.zhuang.ngapro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.zhuang.ngapro.core.ubb.EmoticonRegistry
import com.zhuang.ngapro.ui.theme.LocalNgaColors

@Composable
fun EmoticonPicker(
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNgaColors.current
    val packs = remember { EmoticonRegistry.packs }
    var selectedPackIdx by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.cardBg)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedPackIdx,
            containerColor = colors.railBg,
            contentColor = colors.textPrimary,
            edgePadding = 8.dp
        ) {
            packs.forEachIndexed { idx, pack ->
                Tab(
                    selected = selectedPackIdx == idx,
                    onClick = { selectedPackIdx = idx },
                    text = { Text(pack.title, fontSize = 13.sp) }
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            contentPadding = PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            items(packs[selectedPackIdx].items) { emo ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(emo.ubbCode) }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = "file:///android_asset/${emo.assetPath}",
                        contentDescription = emo.name,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}
