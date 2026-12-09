package com.zhuang.ngapro.nativeui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.R
import com.zhuang.ngapro.core.data.model.BoardCategoryJson
import com.zhuang.ngapro.core.data.model.BoardInfo
import kotlinx.coroutines.launch

class CommunityFragment : Fragment() {

    private var palette: NativePalette = NativeThemeHelper.PARCHMENT
    private var categories: List<BoardCategoryJson> = emptyList()
    private var favBoards: List<BoardInfo> = emptyList()
    private var recentBoards: List<BoardInfo> = emptyList()
    private var selectedRailIdx = 0
    private var searchQuery = ""
    private var isEditingFav = false
    private var cloudSyncedUid = ""

    private lateinit var railRecycler: RecyclerView
    private lateinit var gridRecycler: RecyclerView
    private lateinit var rootLayout: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var railAdapter: CategoryRailAdapter
    private lateinit var gridAdapter: BoardGridAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val repo = (requireActivity().application as NgaProApp).repository

        rootLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.cardBg)
        }

        // Official Screenshot 2 Dark Search Header Bar
        topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(palette.topBarBg)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                NativeThemeHelper.dp(ctx, 54f)
            )
            setPadding(NativeThemeHelper.dp(ctx, 8f), 0, NativeThemeHelper.dp(ctx, 10f), 0)
        }

        val settingsBtn = ImageButton(ctx).apply {
            setImageResource(R.drawable.ic_nga_grid_menu)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(ctx, 40f), NativeThemeHelper.dp(ctx, 40f))
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                ComposeFeatureActivity.openSettings(ctx)
            }
        }

        val searchBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = NativeThemeHelper.roundedBg(Color.parseColor("#242424"), 18f, ctx, Color.parseColor("#444444"), 0.8f)
            setPadding(NativeThemeHelper.dp(ctx, 12f), 0, NativeThemeHelper.dp(ctx, 12f), 0)
            layoutParams = LinearLayout.LayoutParams(0, NativeThemeHelper.dp(ctx, 36f), 1f).apply {
                marginStart = NativeThemeHelper.dp(ctx, 6f)
            }
        }
        val searchIcon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_nga_search)
            setColorFilter(Color.parseColor("#8A8A8A"))
            val sz = NativeThemeHelper.dp(ctx, 16f)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginEnd = NativeThemeHelper.dp(ctx, 6f)
            }
        }
        val searchInput = EditText(ctx).apply {
            hint = "搜索版块、帖子、FID"
            setHintTextColor(Color.parseColor("#888888"))
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(0, NativeThemeHelper.dp(ctx, 4f), 0, NativeThemeHelper.dp(ctx, 4f))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        searchBox.addView(searchIcon)
        searchBox.addView(searchInput)

        val searchPostBtn = TextView(ctx).apply {
            text = "搜帖"
            setTextColor(palette.accentGold)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            visibility = View.GONE
            setPadding(NativeThemeHelper.dp(ctx, 10f), NativeThemeHelper.dp(ctx, 6f), NativeThemeHelper.dp(ctx, 4f), NativeThemeHelper.dp(ctx, 6f))
            setOnClickListener {
                val q = searchQuery.trim()
                if (q.isNotBlank()) {
                    ForumActivity.launch(ctx, BoardInfo(fid = -7, name = "搜索：$q"), searchKey = q)
                }
            }
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s?.toString().orEmpty()
                searchPostBtn.visibility = if (searchQuery.isNotBlank()) View.VISIBLE else View.GONE
                rebuildRightGrid()
            }
        })

        topBar.addView(settingsBtn)
        topBar.addView(searchBox)
        topBar.addView(searchPostBtn)

        // Two-Column Body: Left Category Rail + Right 4-Col Board Grid (ZERO AD BANNER!)
        val bodyRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        railRecycler = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(ctx, 84f), ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(palette.railBg)
        }

        val glm = GridLayoutManager(ctx, 4)
        gridRecycler = RecyclerView(ctx).apply {
            layoutManager = glm
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setBackgroundColor(palette.cardBg)
            setPadding(NativeThemeHelper.dp(ctx, 8f), NativeThemeHelper.dp(ctx, 8f), NativeThemeHelper.dp(ctx, 8f), NativeThemeHelper.dp(ctx, 20f))
            clipToPadding = false
        }

        railAdapter = CategoryRailAdapter { idx ->
            selectedRailIdx = idx
            railAdapter.selectedIndex = idx
            railAdapter.notifyDataSetChanged()
            rebuildRightGrid()
        }
        gridAdapter = BoardGridAdapter(
            onBoardClick = { board ->
                viewLifecycleOwner.lifecycleScope.launch { repo.recordRecentBoard(board) }
                ForumActivity.launch(ctx, board)
            },
            onBoardLongClick = { board ->
                NativeThemeHelper.tickHaptic(gridRecycler)
                viewLifecycleOwner.lifecycleScope.launch {
                    val isFav = favBoards.any { it.uniqueKey == board.uniqueKey }
                    repo.toggleFavoriteBoard(board, isFav)
                }
            },
            onDeleteFav = { board ->
                viewLifecycleOwner.lifecycleScope.launch { repo.toggleFavoriteBoard(board, currentlyFav = true) }
            },
            onHeaderAction = { actionId ->
                when (actionId) {
                    "clear_recent" -> viewLifecycleOwner.lifecycleScope.launch { repo.clearRecentBoards() }
                    "toggle_edit" -> {
                        isEditingFav = !isEditingFav
                        rebuildRightGrid()
                    }
                    "add_fid" -> showAddFidDialog()
                    "sync_cloud" -> viewLifecycleOwner.lifecycleScope.launch {
                        val res = repo.syncCloudFavoriteBoards()
                        res.onSuccess { count ->
                            Toast.makeText(
                                ctx,
                                if (count > 0) "已同步 $count 个官方云端收藏版块" else "云端暂无收藏版块",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(ctx, err.message ?: "同步失败，请确认已登录", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
        glm.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int =
                if (gridAdapter.isHeader(position)) 4 else 1
        }
        railRecycler.adapter = railAdapter
        gridRecycler.adapter = gridAdapter

        bodyRow.addView(railRecycler)
        bodyRow.addView(gridRecycler)
        rootLayout.addView(topBar)
        rootLayout.addView(bodyRow)
        NativeThemeHelper.applyStatusBarTopPadding(topBar)

        viewLifecycleOwner.lifecycleScope.launch {
            repo.ensureDefaultFavoriteBoards()
            categories = repo.loadBoardCategories()
            railAdapter.labels = listOf("推荐\n收藏") + categories.map { it.name }
            railAdapter.notifyDataSetChanged()
            rebuildRightGrid()

            // Upgrade to live official NGA categories in background (zero blocking)
            val liveCats = repo.refreshOfficialCategories()
            if (!liveCats.isNullOrEmpty() && isAdded) {
                categories = liveCats
                if (selectedRailIdx > categories.size) selectedRailIdx = 0
                railAdapter.selectedIndex = selectedRailIdx
                railAdapter.labels = listOf("推荐\n收藏") + categories.map { it.name }
                railAdapter.notifyDataSetChanged()
                rebuildRightGrid()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repo.favoriteBoardsFlow.collect {
                favBoards = it
                rebuildRightGrid()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repo.recentBoardsFlow.collect {
                recentBoards = it
                rebuildRightGrid()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repo.settingsFlow.collect { s ->
                palette = NativeThemeHelper.paletteFor(ctx, s.themeMode)
                rootLayout.setBackgroundColor(palette.cardBg)
                topBar.setBackgroundColor(palette.topBarBg)
                railRecycler.setBackgroundColor(palette.railBg)
                gridRecycler.setBackgroundColor(palette.cardBg)
                railAdapter.palette = palette
                gridAdapter.palette = palette
                railAdapter.notifyDataSetChanged()
                gridAdapter.notifyDataSetChanged()
                if (s.isLoggedIn && cloudSyncedUid != s.activeUid) {
                    cloudSyncedUid = s.activeUid
                    repo.syncCloudFavoriteBoards()
                }
            }
        }

        return rootLayout
    }

    private fun rebuildRightGrid() {
        val repo = (requireActivity().application as NgaProApp).repository
        if (searchQuery.isNotBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                val matches = repo.searchLocalBoards(searchQuery)
                val rows = mutableListOf<GridEntry>()
                searchQuery.trim().toIntOrNull()?.let { directFid ->
                    rows.add(GridEntry.Header("直达版面", null, null))
                    rows.add(GridEntry.Board(BoardInfo(fid = directFid, name = "FID:$directFid"), editable = false))
                }
                rows.add(GridEntry.Header("匹配版块（${matches.size}）", null, null))
                matches.forEach { rows.add(GridEntry.Board(it, editable = false)) }
                gridAdapter.submit(rows)
            }
            return
        }

        val rows = mutableListOf<GridEntry>()
        if (selectedRailIdx == 0) {
            if (recentBoards.isNotEmpty()) {
                rows.add(GridEntry.Header("最近访问", "清空", "clear_recent"))
                recentBoards.forEach { rows.add(GridEntry.Board(it, editable = false)) }
            }
            rows.add(
                GridEntry.Header(
                    title = "我的收藏",
                    actionLabel = if (isEditingFav) "完成" else "编辑",
                    actionId = "toggle_edit",
                    secondaryLabel = if (isEditingFav) "+加FID" else "同步云端",
                    secondaryId = if (isEditingFav) "add_fid" else "sync_cloud"
                )
            )
            favBoards.forEach { rows.add(GridEntry.Board(it, editable = isEditingFav)) }
        } else {
            val cat = categories.getOrNull(selectedRailIdx - 1)
            cat?.sub?.forEach { group ->
                rows.add(GridEntry.Header(group.name, null, null))
                group.content.forEach { item ->
                    rows.add(
                        GridEntry.Board(
                            BoardInfo(
                                fid = item.fid,
                                stid = item.stid,
                                name = item.name,
                                description = item.info ?: item.infoS ?: item.infoL ?: "",
                                iconId = item.icon ?: item.fid
                            ),
                            editable = false
                        )
                    )
                }
            }
        }
        gridAdapter.submit(rows)
    }

    private fun showAddFidDialog() {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val pad = NativeThemeHelper.dp(ctx, 18f)
            setPadding(pad, pad, pad, 0)
        }
        val fidEt = EditText(ctx).apply { hint = "版块 FID（如 -7, 516, 321）" }
        val nameEt = EditText(ctx).apply { hint = "版块名称（选填）" }
        box.addView(fidEt)
        box.addView(nameEt)
        AlertDialog.Builder(ctx)
            .setTitle("添加收藏版块")
            .setView(box)
            .setPositiveButton("添加") { _, _ ->
                val fid = fidEt.text.toString().trim().toIntOrNull() ?: return@setPositiveButton
                val name = nameEt.text.toString().trim().ifBlank { "版面 $fid" }
                val repo = (requireActivity().application as NgaProApp).repository
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.toggleFavoriteBoard(BoardInfo(fid = fid, name = name), currentlyFav = false)
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    sealed class GridEntry {
        data class Header(
            val title: String,
            val actionLabel: String?,
            val actionId: String?,
            val secondaryLabel: String? = null,
            val secondaryId: String? = null
        ) : GridEntry()

        data class Board(val info: BoardInfo, val editable: Boolean) : GridEntry()
    }

    private class CategoryRailAdapter(
        private val onSelect: (Int) -> Unit
    ) : RecyclerView.Adapter<CategoryRailAdapter.VH>() {
        var labels: List<String> = emptyList()
        var selectedIndex: Int = 0
        var palette: NativePalette = NativeThemeHelper.PARCHMENT

        class VH(val row: LinearLayout, val bar: View, val pawIv: ImageView, val tv: TextView) : RecyclerView.ViewHolder(row)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setPadding(0, NativeThemeHelper.dp(ctx, 14f), 0, NativeThemeHelper.dp(ctx, 14f))
            }
            val bar = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(ctx, 3.5f), NativeThemeHelper.dp(ctx, 26f))
            }
            val contentCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(NativeThemeHelper.dp(ctx, 4f), 0, NativeThemeHelper.dp(ctx, 4f), 0)
            }
            val pawIv = ImageView(ctx).apply {
                val sz = NativeThemeHelper.dp(ctx, 24f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    bottomMargin = NativeThemeHelper.dp(ctx, 4f)
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                visibility = View.GONE
            }
            val tv = TextView(ctx).apply {
                gravity = Gravity.CENTER
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            contentCol.addView(pawIv)
            contentCol.addView(tv)
            row.addView(bar)
            row.addView(contentCol)
            return VH(row, bar, pawIv, tv)
        }

        override fun getItemCount(): Int = labels.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val active = position == selectedIndex
            holder.row.setBackgroundColor(if (active) palette.cardBg else Color.TRANSPARENT)
            holder.bar.setBackgroundColor(if (active) palette.accentGold else Color.TRANSPARENT)
            if (position == 0) {
                holder.pawIv.visibility = View.VISIBLE
                BoardIconLoader.loadDefaultPaw(holder.pawIv)
            } else {
                holder.pawIv.visibility = View.GONE
            }
            holder.tv.text = labels[position]
            holder.tv.setTextColor(if (active) palette.textPrimary else palette.textSecondary)
            holder.tv.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            holder.row.setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                onSelect(position)
            }
        }
    }

    private class BoardGridAdapter(
        private val onBoardClick: (BoardInfo) -> Unit,
        private val onBoardLongClick: (BoardInfo) -> Unit,
        private val onDeleteFav: (BoardInfo) -> Unit,
        private val onHeaderAction: (String) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var items: List<GridEntry> = emptyList()
        var palette: NativePalette = NativeThemeHelper.PARCHMENT

        fun submit(newItems: List<GridEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        fun isHeader(pos: Int): Boolean = items.getOrNull(pos) is GridEntry.Header

        override fun getItemViewType(position: Int): Int = if (items[position] is GridEntry.Header) 0 else 1
        override fun getItemCount(): Int = items.size

        class HeaderVH(val row: LinearLayout, val titleTv: TextView, val secTv: TextView, val actTv: TextView) : RecyclerView.ViewHolder(row)
        class BoardVH(val col: LinearLayout, val iconBox: FrameLayout, val iconIv: ImageView, val delBtn: TextView, val nameTv: TextView) : RecyclerView.ViewHolder(col)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val ctx = parent.context
            if (viewType == 0) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setPadding(NativeThemeHelper.dp(ctx, 4f), NativeThemeHelper.dp(ctx, 12f), NativeThemeHelper.dp(ctx, 4f), NativeThemeHelper.dp(ctx, 8f))
                }
                val titleTv = TextView(ctx).apply {
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val secTv = TextView(ctx).apply {
                    textSize = 13f
                    setPadding(0, 0, NativeThemeHelper.dp(ctx, 12f), 0)
                }
                val actTv = TextView(ctx).apply { textSize = 13f }
                row.addView(titleTv)
                row.addView(secTv)
                row.addView(actTv)
                return HeaderVH(row, titleTv, secTv, actTv)
            } else {
                val col = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    setPadding(NativeThemeHelper.dp(ctx, 4f), NativeThemeHelper.dp(ctx, 6f), NativeThemeHelper.dp(ctx, 4f), NativeThemeHelper.dp(ctx, 8f))
                    NativeThemeHelper.applyRipple(this)
                }
                val sz = NativeThemeHelper.dp(ctx, 54f)
                val iconBox = FrameLayout(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                }
                val iconIv = ImageView(ctx).apply {
                    val pad = NativeThemeHelper.dp(ctx, 4f)
                    setPadding(pad, pad, pad, pad)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
                val delBtn = TextView(ctx).apply {
                    text = "×"
                    textSize = 11f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    val dSz = NativeThemeHelper.dp(ctx, 18f)
                    layoutParams = FrameLayout.LayoutParams(dSz, dSz, Gravity.TOP or Gravity.END)
                    visibility = View.GONE
                }
                iconBox.addView(iconIv)
                iconBox.addView(delBtn)

                val nameTv = TextView(ctx).apply {
                    textSize = 11.5f
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setPadding(0, NativeThemeHelper.dp(ctx, 5f), 0, 0)
                }
                col.addView(iconBox)
                col.addView(nameTv)
                return BoardVH(col, iconBox, iconIv, delBtn, nameTv)
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val ctx = holder.itemView.context
            when (val entry = items[position]) {
                is GridEntry.Header -> {
                    val h = holder as HeaderVH
                    h.titleTv.text = entry.title
                    h.titleTv.setTextColor(palette.textPrimary)
                    if (entry.secondaryLabel != null && entry.secondaryId != null) {
                        h.secTv.visibility = View.VISIBLE
                        h.secTv.text = entry.secondaryLabel
                        h.secTv.setTextColor(palette.authorGold)
                        h.secTv.setOnClickListener { onHeaderAction(entry.secondaryId) }
                    } else {
                        h.secTv.visibility = View.GONE
                    }
                    if (entry.actionLabel != null && entry.actionId != null) {
                        h.actTv.visibility = View.VISIBLE
                        h.actTv.text = entry.actionLabel
                        h.actTv.setTextColor(palette.textSecondary)
                        h.actTv.setOnClickListener { onHeaderAction(entry.actionId) }
                    } else {
                        h.actTv.visibility = View.GONE
                    }
                }

                is GridEntry.Board -> {
                    val b = holder as BoardVH
                    val tileBg = if (palette.isDark) palette.railBg else Color.parseColor("#F3ECD6")
                    b.iconBox.background = NativeThemeHelper.roundedBg(tileBg, 12f, ctx)
                    b.nameTv.text = entry.info.name
                    b.nameTv.setTextColor(palette.textPrimary)
                    BoardIconLoader.load(b.iconIv, entry.info, cornerRadiusDp = 10f)

                    b.delBtn.visibility = if (entry.editable) View.VISIBLE else View.GONE
                    if (entry.editable) {
                        b.delBtn.background = NativeThemeHelper.roundedBg(palette.stickyRed, 9f, ctx)
                        b.delBtn.setOnClickListener { onDeleteFav(entry.info) }
                    }
                    b.col.setOnClickListener { onBoardClick(entry.info) }
                    b.col.setOnLongClickListener {
                        onBoardLongClick(entry.info)
                        true
                    }
                }
            }
        }
    }
}
