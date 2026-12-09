package com.zhuang.ngapro.nativeui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.BoardInfo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private val tabTitles = listOf("关注", "推荐", "热帖", "精华")
    private lateinit var viewPager: ViewPager2
    private lateinit var rootContainer: FrameLayout
    private lateinit var topBar: LinearLayout
    private lateinit var tabLayout: TabLayout

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val p = NativeThemeHelper.PARCHMENT

        rootContainer = FrameLayout(ctx).apply {
            setBackgroundColor(p.canvasBg)
        }

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Official Dark Charcoal Top Bar with finger-swipeable ViewPager2 TabLayout
        topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(p.topBarBg)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                NativeThemeHelper.dp(ctx, 52f)
            )
            setPadding(NativeThemeHelper.dp(ctx, 4f), 0, NativeThemeHelper.dp(ctx, 4f), 0)
        }

        val menuBtn = ImageButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_sort_by_size)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(ctx, 44f), NativeThemeHelper.dp(ctx, 44f))
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                ComposeFeatureActivity.openSettings(ctx)
            }
        }

        tabLayout = TabLayout(ctx).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setTabTextColors(Color.parseColor("#A0A0A0"), Color.WHITE)
            setSelectedTabIndicatorColor(Color.WHITE)
            tabMode = TabLayout.MODE_FIXED
            tabGravity = TabLayout.GRAVITY_FILL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }

        val searchBtn = ImageButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_search)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(ctx, 42f), NativeThemeHelper.dp(ctx, 42f))
            setOnClickListener {
                (activity as? MainNativeActivity)?.switchToTab(1)
            }
        }

        topBar.addView(menuBtn)
        topBar.addView(tabLayout)
        topBar.addView(searchBtn)

        viewPager = ViewPager2(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            offscreenPageLimit = 1
            adapter = object : FragmentStateAdapter(this@HomeFragment) {
                override fun getItemCount(): Int = tabTitles.size
                override fun createFragment(position: Int): Fragment = HomeFeedPageFragment.newInstance(position)
            }
        }
        NativeThemeHelper.reduceViewPager2Sensitivity(viewPager)
        NativeThemeHelper.applyStatusBarTopPadding(topBar)

        TabLayoutMediator(tabLayout, viewPager) { tab, pos ->
            tab.text = tabTitles[pos]
        }.attach()
        viewPager.setCurrentItem(1, false) // 默认「推荐」

        col.addView(topBar)
        col.addView(viewPager)
        rootContainer.addView(col)

        // Official dark circular Compose FAB
        val fab = FloatingActionButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_edit)
            imageTintList = android.content.res.ColorStateList.valueOf(p.fabIcon)
            backgroundTintList = android.content.res.ColorStateList.valueOf(p.fabBg)
            val margin = NativeThemeHelper.dp(ctx, 16f)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply { setMargins(margin, margin, margin, margin) }
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                ComposeFeatureActivity.openComposer(ctx, fid = -7, stid = 0, tid = 0, pid = 0, action = "new")
            }
        }
        rootContainer.addView(fab)

        viewLifecycleOwner.lifecycleScope.launch {
            val repo = (requireActivity().application as NgaProApp).repository
            repo.settingsFlow.collect { s ->
                val pal = NativeThemeHelper.paletteFor(ctx, s.themeMode)
                rootContainer.setBackgroundColor(pal.canvasBg)
                topBar.setBackgroundColor(pal.topBarBg)
            }
        }

        return rootContainer
    }
}

class HomeFeedPageFragment : Fragment() {

    private var tabIndex: Int = 1
    private var hasLoadedOnce = false
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var recycler: RecyclerView
    private lateinit var emptyTv: TextView
    private lateinit var adapter: TopicListAdapter

    companion object {
        fun newInstance(index: Int) = HomeFeedPageFragment().apply {
            arguments = Bundle().apply { putInt("idx", index) }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        tabIndex = arguments?.getInt("idx", 1) ?: 1
        val ctx = requireContext()

        val box = FrameLayout(ctx)
        swipe = SwipeRefreshLayout(ctx).apply {
            setColorSchemeColors(Color.parseColor("#E5A93C"))
        }
        recycler = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            setHasFixedSize(false)
            setItemViewCacheSize(20)
        }
        emptyTv = TextView(ctx).apply {
            text = "加载中…"
            textSize = 14f
            gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        adapter = TopicListAdapter(
            showBoardHeader = true,
            onClick = { item ->
                ThreadDetailActivity.launch(ctx, item.tid, item.fid, item.subject, item.boardName)
            },
            onBoardClick = { item ->
                ForumActivity.launch(ctx, BoardInfo(fid = item.fid, name = item.boardName.ifBlank { "网事杂谈" }))
            }
        )
        recycler.adapter = adapter
        swipe.addView(recycler)
        box.addView(swipe)
        box.addView(emptyTv)

        swipe.setOnRefreshListener {
            NativeThemeHelper.tickHaptic(swipe)
            load(pull = true)
        }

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
            load(pull = false)
        }
    }

    private fun load(pull: Boolean) {
        val repo = (requireActivity().application as NgaProApp).repository
        viewLifecycleOwner.lifecycleScope.launch {
            val cacheKey = when (tabIndex) {
                0 -> "414_0_false_false_false_0_false"
                3 -> "-7_0_true_false_false_0_false"
                else -> "-7_0_false_false_false_0_false"
            }
            if (!pull) {
                val cached = repo.getCachedTopicList(cacheKey)
                if (cached != null && cached.topics.isNotEmpty()) {
                    val list = if (tabIndex == 2) cached.topics.sortedByDescending { it.replies } else cached.topics
                    adapter.submitList(list)
                } else {
                    swipe.isRefreshing = true
                }
            }
            val res = when (tabIndex) {
                0 -> repo.loadTopicList(fid = 414, page = 1)
                1 -> repo.loadTopicList(fid = -7, page = 1)
                2 -> repo.loadTopicList(fid = -7, page = 1, orderByPostDate = false)
                else -> repo.loadTopicList(fid = -7, page = 1, recommend = true)
            }
            swipe.isRefreshing = false
            res.onSuccess { r ->
                val list = if (tabIndex == 2) r.topics.sortedByDescending { it.replies } else r.topics
                adapter.submitList(list)
                emptyTv.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                if (list.isEmpty()) emptyTv.text = "暂无内容，下拉刷新试试"
            }.onFailure { err ->
                if (adapter.itemCount == 0) {
                    emptyTv.visibility = View.VISIBLE
                    emptyTv.text = "${err.message ?: "加载失败"}\n下拉刷新重试"
                }
            }
        }
    }
}
