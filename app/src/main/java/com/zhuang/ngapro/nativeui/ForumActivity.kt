package com.zhuang.ngapro.nativeui

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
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
import androidx.appcompat.app.AppCompatActivity
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.R
import com.zhuang.ngapro.core.data.model.BoardInfo
import com.zhuang.ngapro.core.data.model.SubBoardInfo
import kotlinx.coroutines.launch

class ForumActivity : AppCompatActivity() {

    companion object {
        fun launch(context: Context, board: BoardInfo, searchKey: String = "") {
            val intent = Intent(context, ForumActivity::class.java).apply {
                putExtra("fid", board.fid)
                putExtra("stid", board.stid)
                putExtra("iconId", board.iconId)
                putExtra("name", board.name)
                putExtra("searchKey", searchKey)
            }
            context.startActivity(intent)
        }
    }

    var fid: Int = -7
    var stid: Int = 0
    var boardName: String = "网事杂谈"
    var searchKey: String = ""
    var sortByPostDate: Boolean = false
    var subBoards: List<SubBoardInfo> = emptyList()

    private lateinit var viewPager: ViewPager2
    private lateinit var tabLayout: TabLayout
    private lateinit var boardTitleTv: TextView
    private lateinit var collapsedTitleTv: TextView
    private lateinit var favBtn: TextView
    private lateinit var subBoardPill: TextView
    private var isFav = false
    private var palette = NativeThemeHelper.PARCHMENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NativeThemeHelper.applySnappySlideTransition(this)
        NativeThemeHelper.applyHighestRefreshRate(this)

        fid = intent.getIntExtra("fid", -7)
        stid = intent.getIntExtra("stid", 0)
        val iconId = intent.getIntExtra("iconId", fid)
        boardName = intent.getStringExtra("name").orEmpty().ifBlank { "版面 $fid" }
        searchKey = intent.getStringExtra("searchKey").orEmpty()

        val repo = (application as NgaProApp).repository

        val coordinator = CoordinatorLayout(this).apply {
            setBackgroundColor(palette.canvasBg)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Native AppBarLayout + CollapsingToolbarLayout (exact Screenshot 3 smooth collapsing physics!)
        val appBar = AppBarLayout(this).apply {
            layoutParams = CoordinatorLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#1F2A2B"), Color.parseColor("#1D1A15"), Color.parseColor("#0E0F10"))
            )
            elevation = 0f
        }

        val collapsing = CollapsingToolbarLayout(this).apply {
            layoutParams = AppBarLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                scrollFlags = AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL or AppBarLayout.LayoutParams.SCROLL_FLAG_EXIT_UNTIL_COLLAPSED
            }
            isTitleEnabled = false
        }

        // Expanded dark atmospheric board banner content
        val bannerBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val topPad = NativeThemeHelper.dp(this@ForumActivity, 54f)
            setPadding(
                NativeThemeHelper.dp(this@ForumActivity, 16f),
                topPad,
                NativeThemeHelper.dp(this@ForumActivity, 16f),
                NativeThemeHelper.dp(this@ForumActivity, 14f)
            )
            layoutParams = CollapsingToolbarLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                collapseMode = CollapsingToolbarLayout.LayoutParams.COLLAPSE_MODE_PARALLAX
            }
        }

        val infoRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val iconSz = NativeThemeHelper.dp(this, 54f)
        val iconIv = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(iconSz, iconSz)
            background = NativeThemeHelper.roundedBg(Color.parseColor("#FFF8E7"), 12f, this@ForumActivity)
            val pad = NativeThemeHelper.dp(this@ForumActivity, 2f)
            setPadding(pad, pad, pad, pad)
        }
        val bInfo = BoardInfo(fid = fid, stid = stid, name = boardName, iconId = iconId)
        BoardIconLoader.load(iconIv, bInfo, cornerRadiusDp = 10f)

        boardTitleTv = TextView(this).apply {
            text = boardName
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = NativeThemeHelper.dp(this@ForumActivity, 14f)
            }
        }

        favBtn = TextView(this).apply {
            text = "收藏"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(NativeThemeHelper.dp(this@ForumActivity, 16f), NativeThemeHelper.dp(this@ForumActivity, 5f), NativeThemeHelper.dp(this@ForumActivity, 16f), NativeThemeHelper.dp(this@ForumActivity, 5f))
            background = NativeThemeHelper.roundedBg(Color.TRANSPARENT, 16f, this@ForumActivity, Color.WHITE, 1f)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                lifecycleScope.launch {
                    repo.toggleFavoriteBoard(BoardInfo(fid = fid, stid = stid, name = boardName), isFav)
                }
            }
        }

        infoRow.addView(iconIv)
        infoRow.addView(boardTitleTv)
        infoRow.addView(favBtn)

        val pillRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, NativeThemeHelper.dp(this@ForumActivity, 12f), 0, 0)
        }
        fun makePill(label: String, onClick: () -> Unit): TextView = TextView(this).apply {
            text = "$label >"
            setTextColor(Color.WHITE)
            textSize = 12f
            background = NativeThemeHelper.roundedBg(Color.argb(95, 0, 0, 0), 14f, this@ForumActivity, Color.argb(120, 255, 255, 255), 0.8f)
            setPadding(NativeThemeHelper.dp(this@ForumActivity, 12f), NativeThemeHelper.dp(this@ForumActivity, 5f), NativeThemeHelper.dp(this@ForumActivity, 12f), NativeThemeHelper.dp(this@ForumActivity, 5f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = NativeThemeHelper.dp(this@ForumActivity, 10f)
            }
            setOnClickListener { onClick() }
        }
        val infoPill = makePill("版块说明") {
            AlertDialog.Builder(this)
                .setTitle(boardName)
                .setMessage("版块 FID: $fid${if (stid != 0) " | STID: $stid" else ""}\nNGA玩家社区PRO 零广告原生引擎")
                .setPositiveButton("确定", null)
                .show()
        }
        val topPill = makePill("版头") { viewPager.setCurrentItem(1, true) }
        subBoardPill = makePill("子版面") { showSubBoardsDialog() }
        pillRow.addView(infoPill)
        pillRow.addView(topPill)
        pillRow.addView(subBoardPill)

        bannerBox.addView(infoRow)
        bannerBox.addView(pillRow)

        // Pinned Top Toolbar inside CollapsingToolbarLayout
        val toolbar = androidx.appcompat.widget.Toolbar(this).apply {
            layoutParams = CollapsingToolbarLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(this@ForumActivity, 48f)).apply {
                collapseMode = CollapsingToolbarLayout.LayoutParams.COLLAPSE_MODE_PIN
            }
            setContentInsetsAbsolute(0, 0)
        }
        val toolbarRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val backBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_nga_back)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ForumActivity, 48f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { finish() }
        }
        collapsedTitleTv = TextView(this).apply {
            text = boardName
            setTextColor(Color.WHITE)
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            alpha = 0f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val searchBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_nga_search)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ForumActivity, 44f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { showSearchDialog() }
        }
        val moreBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_nga_more_dots)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ForumActivity, 44f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                refreshCurrentPage(scrollToTop = true)
            }
        }
        toolbarRow.addView(backBtn)
        toolbarRow.addView(collapsedTitleTv)
        toolbarRow.addView(searchBtn)
        toolbarRow.addView(moreBtn)
        toolbar.addView(toolbarRow)

        collapsing.addView(bannerBox)
        collapsing.addView(toolbar)
        appBar.addView(collapsing)

        // Pinned Sub-Tab Bar (新回复↕ | 置顶 | 热帖 | 精华)
        tabLayout = TabLayout(this).apply {
            setBackgroundColor(palette.cardBg)
            setTabTextColors(palette.textSecondary, palette.textPrimary)
            setSelectedTabIndicatorColor(palette.textPrimary)
            tabMode = TabLayout.MODE_FIXED
            layoutParams = AppBarLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(this@ForumActivity, 44f))
        }
        appBar.addView(tabLayout)

        // Smoothly fade in compact title as AppBar collapses
        appBar.addOnOffsetChangedListener { layout, verticalOffset ->
            val ratio = (-verticalOffset).toFloat() / layout.totalScrollRange.coerceAtLeast(1)
            collapsedTitleTv.alpha = ratio.coerceIn(0f, 1f)
        }

        // Finger-swipeable ViewPager2 for the 4 forum sub-tabs!
        viewPager = ViewPager2(this).apply {
            layoutParams = CoordinatorLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                behavior = AppBarLayout.ScrollingViewBehavior()
            }
            offscreenPageLimit = 1
            adapter = object : FragmentStateAdapter(this@ForumActivity) {
                override fun getItemCount(): Int = 4
                override fun createFragment(position: Int): Fragment = ForumPageFragment.newInstance(position)
            }
        }
        NativeThemeHelper.reduceViewPager2Sensitivity(viewPager)

        val tabNames = listOf("新回复 ↕", "置顶", "热帖", "精华")
        TabLayoutMediator(tabLayout, viewPager) { tab, pos ->
            tab.text = tabNames[pos]
        }.attach()

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                NativeThemeHelper.tickHaptic(tabLayout)
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) {
                if (tab.position == 0) {
                    sortByPostDate = !sortByPostDate
                    tab.text = if (sortByPostDate) "新发布 ↕" else "新回复 ↕"
                    refreshCurrentPage(scrollToTop = true)
                }
            }
        })

        // Signature Dual Dark Floating Circles: Refresh + Compose (Screenshot 3!)
        val fabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                val m = NativeThemeHelper.dp(this@ForumActivity, 16f)
                setMargins(m, m, m, NativeThemeHelper.dp(this@ForumActivity, 20f))
            }
        }
        val refreshFab = FloatingActionButton(this).apply {
            size = FloatingActionButton.SIZE_NORMAL
            setImageResource(R.drawable.ic_nga_refresh)
            imageTintList = ColorStateList.valueOf(palette.fabIcon)
            backgroundTintList = ColorStateList.valueOf(palette.fabBg)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = NativeThemeHelper.dp(this@ForumActivity, 12f)
            }
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                appBar.setExpanded(true, true)
                refreshCurrentPage(scrollToTop = true)
            }
        }
        val composeFab = FloatingActionButton(this).apply {
            size = FloatingActionButton.SIZE_NORMAL
            setImageResource(R.drawable.ic_nga_edit)
            imageTintList = ColorStateList.valueOf(palette.fabIcon)
            backgroundTintList = ColorStateList.valueOf(palette.fabBg)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                ComposeFeatureActivity.openComposer(this@ForumActivity, fid = fid, stid = stid, tid = 0, pid = 0, action = "new")
            }
        }
        fabRow.addView(refreshFab)
        fabRow.addView(composeFab)

        coordinator.addView(appBar)
        coordinator.addView(viewPager)
        coordinator.addView(fabRow)
        setContentView(coordinator)
        NativeThemeHelper.applyStatusBarTopPadding(appBar)
        NativeThemeHelper.applyNavigationBarBottomMargin(fabRow)

        val uniqueKey = "${fid}_${stid}"
        lifecycleScope.launch {
            repo.favoriteBoardsFlow.collect { list ->
                isFav = list.any { it.uniqueKey == uniqueKey }
                favBtn.text = if (isFav) "已收藏" else "收藏"
                favBtn.setTextColor(if (isFav) palette.accentGold else Color.WHITE)
                favBtn.background = NativeThemeHelper.roundedBg(
                    if (isFav) Color.argb(45, 229, 169, 60) else Color.TRANSPARENT,
                    16f,
                    this@ForumActivity,
                    if (isFav) palette.accentGold else Color.WHITE,
                    1f
                )
            }
        }
        lifecycleScope.launch {
            repo.settingsFlow.collect { s ->
                palette = NativeThemeHelper.paletteFor(this@ForumActivity, s.themeMode)
                NativeThemeHelper.styleSystemBars(this@ForumActivity, palette)
                coordinator.setBackgroundColor(palette.canvasBg)
                tabLayout.setBackgroundColor(palette.cardBg)
                tabLayout.setTabTextColors(palette.textSecondary, palette.textPrimary)
                tabLayout.setSelectedTabIndicatorColor(palette.textPrimary)
            }
        }
    }

    fun updateMeta(name: String, subs: List<SubBoardInfo>) {
        if (name.isNotBlank()) {
            boardName = name
            boardTitleTv.text = name
            collapsedTitleTv.text = name
        }
        if (subs.isNotEmpty()) {
            subBoards = subs
            subBoardPill.text = "子版面(${subs.size}) >"
        }
    }

    private fun refreshCurrentPage(scrollToTop: Boolean) {
        val tag = "f${viewPager.currentItem}"
        val frag = supportFragmentManager.findFragmentByTag(tag) as? ForumPageFragment
        frag?.reload(scrollToTop)
    }

    private fun showSearchDialog() {
        val et = EditText(this).apply {
            setText(searchKey)
            hint = "输入关键词在当前版面搜索"
        }
        AlertDialog.Builder(this)
            .setTitle("版内搜索")
            .setView(et)
            .setPositiveButton("搜索") { _, _ ->
                searchKey = et.text.toString().trim()
                refreshCurrentPage(scrollToTop = true)
            }
            .setNegativeButton("清空") { _, _ ->
                searchKey = ""
                refreshCurrentPage(scrollToTop = true)
            }
            .show()
    }

    private fun showSubBoardsDialog() {
        if (subBoards.isEmpty()) {
            AlertDialog.Builder(this).setMessage("当前版面没有子版面").setPositiveButton("确定", null).show()
            return
        }
        val names = subBoards.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("选择子版面")
            .setItems(names) { _, which ->
                val sb = subBoards[which]
                launch(
                    this,
                    BoardInfo(
                        fid = sb.fid.takeIf { it != 0 } ?: fid,
                        stid = sb.stid,
                        name = sb.name,
                        description = sb.description
                    )
                )
            }
            .show()
    }
}

class ForumPageFragment : Fragment() {

    private var subTabIndex = 0
    private var currentPage = 1
    private var isLoadingMore = false
    private var hasLoadedOnce = false
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var recycler: RecyclerView
    private lateinit var emptyTv: TextView
    private lateinit var adapter: TopicListAdapter

    companion object {
        fun newInstance(subTab: Int) = ForumPageFragment().apply {
            arguments = Bundle().apply { putInt("subTab", subTab) }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        subTabIndex = arguments?.getInt("subTab", 0) ?: 0
        val ctx = requireContext()

        val box = FrameLayout(ctx)
        swipe = SwipeRefreshLayout(ctx).apply {
            setColorSchemeColors(Color.parseColor("#E5A93C"))
            setOnRefreshListener {
                NativeThemeHelper.tickHaptic(this)
                fetch(1, reset = true)
            }
        }
        val lm = LinearLayoutManager(ctx)
        recycler = RecyclerView(ctx).apply {
            layoutManager = lm
            setItemViewCacheSize(24)
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (dy > 0 && !isLoadingMore && subTabIndex != 1) {
                        val lastPos = lm.findLastVisibleItemPosition()
                        val totalCount = rv.adapter?.itemCount ?: 0
                        if (totalCount > 0 && lastPos >= totalCount - 5) {
                            fetch(currentPage + 1, reset = false)
                        }
                    }
                }
            })
        }
        adapter = TopicListAdapter(
            showBoardHeader = false,
            onClick = { item ->
                val act = activity as? ForumActivity
                ThreadDetailActivity.launch(ctx, item.tid, item.fid, item.subject, act?.boardName.orEmpty())
            }
        )
        recycler.adapter = adapter
        swipe.addView(recycler)

        emptyTv = TextView(ctx).apply {
            gravity = Gravity.CENTER
            textSize = 14f
            visibility = View.GONE
        }
        box.addView(swipe)
        box.addView(emptyTv)

        viewLifecycleOwner.lifecycleScope.launch {
            val repo = (requireActivity().application as NgaProApp).repository
            repo.settingsFlow.collect { s ->
                val pal = NativeThemeHelper.paletteFor(ctx, s.themeMode)
                box.setBackgroundColor(pal.canvasBg)
                recycler.setBackgroundColor(pal.cardBg)
                emptyTv.setTextColor(pal.textSecondary)
                adapter.palette = pal
            }
        }

        return box
    }

    override fun onResume() {
        super.onResume()
        if (!hasLoadedOnce) {
            hasLoadedOnce = true
            fetch(1, reset = true)
        }
    }

    fun reload(scrollToTop: Boolean) {
        if (scrollToTop) recycler.scrollToPosition(0)
        fetch(1, reset = true)
    }

    private fun fetch(targetPage: Int, reset: Boolean) {
        val act = activity as? ForumActivity ?: return
        val repo = (act.application as NgaProApp).repository
        viewLifecycleOwner.lifecycleScope.launch {
            if (reset) {
                val cacheKey = "${act.fid}_${act.stid}_${subTabIndex == 3}_${subTabIndex == 0 && act.sortByPostDate}_false_0_false"
                val cached = if (act.searchKey.isBlank()) repo.getCachedTopicList(cacheKey) else null
                if (cached != null && cached.topics.isNotEmpty() && adapter.itemCount == 0) {
                    adapter.submitList(filterBySubTab(cached.topics))
                } else {
                    swipe.isRefreshing = true
                }
            } else {
                isLoadingMore = true
            }

            val res = repo.loadTopicList(
                fid = act.fid,
                stid = act.stid,
                page = targetPage,
                recommend = subTabIndex == 3,
                orderByPostDate = subTabIndex == 0 && act.sortByPostDate,
                searchKey = act.searchKey
            )
            swipe.isRefreshing = false
            isLoadingMore = false

            res.onSuccess { r ->
                act.updateMeta(r.forumName, r.subBoards)
                val incoming = filterBySubTab(r.topics)
                val finalList = if (reset) incoming else (adapter.currentList + incoming).distinctBy { it.tid }
                adapter.submitList(finalList)
                currentPage = targetPage
                emptyTv.visibility = if (finalList.isEmpty()) View.VISIBLE else View.GONE
                if (finalList.isEmpty()) emptyTv.text = "暂无帖子，下拉刷新试试"
            }.onFailure { err ->
                if (adapter.itemCount == 0) {
                    emptyTv.visibility = View.VISIBLE
                    emptyTv.text = "${err.message ?: "加载失败"}\n下拉刷新重试"
                }
            }
        }
    }

    private fun filterBySubTab(list: List<com.zhuang.ngapro.core.data.model.TopicItem>) = when (subTabIndex) {
        1 -> list.filter { it.isPinned || it.titleColorHex != null }
        2 -> list.sortedByDescending { it.replies }
        else -> list
    }
}
