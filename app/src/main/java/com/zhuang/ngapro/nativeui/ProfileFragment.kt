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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.R
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.ThemeMode
import com.zhuang.ngapro.core.data.model.TopicItem
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private val tabs = listOf("主题", "回复", "收藏", "历史")
    private var currentSettings = AppSettings()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val repo = (requireActivity().application as NgaProApp).repository
        var pal = NativeThemeHelper.PARCHMENT

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pal.canvasBg)
        }

        // Official Screenshot 1 Dark Header Section
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pal.topBarBg)
            val pH = NativeThemeHelper.dp(ctx, 14f)
            setPadding(pH, 0, pH, NativeThemeHelper.dp(ctx, 14f))
        }

        val actionBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(ctx, 48f))
        }
        val settingsBtn = ImageButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_manage)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                ComposeFeatureActivity.openSettings(ctx)
            }
        }
        val spacer = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
        val loginBtn = ImageButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_edit)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                ComposeFeatureActivity.openLogin(ctx)
            }
        }
        val themeBtn = ImageButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_day)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                viewLifecycleOwner.lifecycleScope.launch {
                    val next = if (pal.isDark) ThemeMode.PARCHMENT else ThemeMode.AMOLED_DARK
                    repo.settingsRepo.setThemeMode(next)
                }
            }
        }
        actionBar.addView(settingsBtn)
        actionBar.addView(spacer)
        actionBar.addView(loginBtn)
        actionBar.addView(themeBtn)

        val identityRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, NativeThemeHelper.dp(ctx, 6f), 0, NativeThemeHelper.dp(ctx, 12f))
            setOnClickListener { ComposeFeatureActivity.openLogin(ctx) }
        }
        val avatarSz = NativeThemeHelper.dp(ctx, 64f)
        val avatarIv = ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(avatarSz, avatarSz)
            background = NativeThemeHelper.roundedBg(Color.parseColor("#2D2A24"), 32f, ctx, pal.accentGold, 2.5f)
            val pad = NativeThemeHelper.dp(ctx, 3f)
            setPadding(pad, pad, pad, pad)
            setImageResource(R.drawable.ic_nga_default_avatar)
        }
        val nameCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = NativeThemeHelper.dp(ctx, 14f)
            }
        }
        val usernameTv = TextView(ctx).apply {
            text = "点击登录 NGA 账号"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        }
        val subInfoTv = TextView(ctx).apply {
            text = "支持网页登录 / Cookie导入 / 多账号切换"
            setTextColor(Color.parseColor("#9E9E9E"))
            textSize = 12.5f
            setPadding(0, NativeThemeHelper.dp(ctx, 4f), 0, 0)
        }
        nameCol.addView(usernameTv)
        nameCol.addView(subInfoTv)
        identityRow.addView(avatarIv)
        identityRow.addView(nameCol)

        // Dark 4-column stats card (Screenshot 1)
        val statsCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = NativeThemeHelper.roundedBg(pal.statsCardBg, 10f, ctx)
            val pV = NativeThemeHelper.dp(ctx, 12f)
            setPadding(0, pV, 0, pV)
        }
        fun makeStat(label: String): Pair<LinearLayout, TextView> {
            val c = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val valTv = TextView(ctx).apply { text = "0"; setTextColor(Color.WHITE); textSize = 16f; setTypeface(null, Typeface.BOLD) }
            val lblTv = TextView(ctx).apply { text = label; setTextColor(Color.parseColor("#9E9E9E")); textSize = 12f; setPadding(0, 4, 0, 0) }
            c.addView(valTv)
            c.addView(lblTv)
            return c to valTv
        }
        val (s1, postsVal) = makeStat("发帖")
        val (s2, fameVal) = makeStat("威望")
        val (s3, histVal) = makeStat("足迹")
        val (s4, blockVal) = makeStat("已屏蔽")
        s4.setOnClickListener { ComposeFeatureActivity.openSettings(ctx) }
        statsCard.addView(s1)
        statsCard.addView(s2)
        statsCard.addView(s3)
        statsCard.addView(s4)

        header.addView(actionBar)
        header.addView(identityRow)
        header.addView(statsCard)

        val tabLayout = TabLayout(ctx).apply {
            setBackgroundColor(pal.cardBg)
            setTabTextColors(pal.textSecondary, pal.textPrimary)
            setSelectedTabIndicatorColor(pal.textPrimary)
            tabMode = TabLayout.MODE_FIXED
        }
        val pager = ViewPager2(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            offscreenPageLimit = 1
            adapter = object : FragmentStateAdapter(this@ProfileFragment) {
                override fun getItemCount(): Int = tabs.size
                override fun createFragment(position: Int): Fragment = ProfileTabListFragment.newInstance(position)
            }
        }
        NativeThemeHelper.reduceViewPager2Sensitivity(pager)
        NativeThemeHelper.applyStatusBarTopPadding(header)
        TabLayoutMediator(tabLayout, pager) { tab, pos -> tab.text = tabs[pos] }.attach()

        root.addView(header)
        root.addView(tabLayout)
        root.addView(pager)

        viewLifecycleOwner.lifecycleScope.launch {
            repo.readHistoryFlow.collect { histVal.text = it.size.toString() }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repo.blockedUsersFlow.collect { blockVal.text = it.size.toString() }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            repo.settingsFlow.collect { s ->
                currentSettings = s
                pal = NativeThemeHelper.paletteFor(ctx, s.themeMode)
                root.setBackgroundColor(pal.canvasBg)
                header.setBackgroundColor(pal.topBarBg)
                statsCard.background = NativeThemeHelper.roundedBg(pal.statsCardBg, 10f, ctx)
                tabLayout.setBackgroundColor(pal.cardBg)
                tabLayout.setTabTextColors(pal.textSecondary, pal.textPrimary)
                tabLayout.setSelectedTabIndicatorColor(pal.textPrimary)

                if (s.isLoggedIn) {
                    usernameTv.text = s.activeUsername.ifBlank { "UID:${s.activeUid}" }
                    subInfoTv.text = "UID:${s.activeUid}"
                    val profile = repo.fetchUserProfile(s.activeUid).getOrNull()
                    if (profile != null) {
                        if (profile.username.isNotBlank()) usernameTv.text = profile.username
                        subInfoTv.text = "UID:${s.activeUid}  |  级别:${profile.group.ifBlank { "会员" }}  威望:${profile.fame}"
                        postsVal.text = profile.postCount
                        fameVal.text = profile.fame
                        if (profile.avatarUrl.isNotBlank()) {
                            Glide.with(avatarIv)
                                .load(profile.avatarUrl)
                                .placeholder(R.drawable.ic_nga_default_avatar)
                                .error(R.drawable.ic_nga_default_avatar)
                                .transform(CircleCrop())
                                .into(avatarIv)
                        } else {
                            avatarIv.setImageResource(R.drawable.ic_nga_default_avatar)
                        }
                    }
                } else {
                    usernameTv.text = "点击登录 NGA 账号"
                    subInfoTv.text = "支持网页登录 / Cookie导入 / 多账号切换"
                    postsVal.text = "0"
                    fameVal.text = "0"
                }
            }
        }

        return root
    }
}

class ProfileTabListFragment : Fragment() {
    private var tabIndex = 0
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var recycler: RecyclerView
    private lateinit var emptyTv: TextView
    private lateinit var adapter: TopicListAdapter

    companion object {
        fun newInstance(idx: Int) = ProfileTabListFragment().apply {
            arguments = Bundle().apply { putInt("idx", idx) }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        tabIndex = arguments?.getInt("idx", 0) ?: 0
        val ctx = requireContext()
        val repo = (requireActivity().application as NgaProApp).repository

        val box = FrameLayout(ctx)
        swipe = SwipeRefreshLayout(ctx).apply {
            setColorSchemeColors(Color.parseColor("#E5A93C"))
            setOnRefreshListener { loadRemote() }
        }
        recycler = RecyclerView(ctx).apply { layoutManager = LinearLayoutManager(ctx) }
        adapter = TopicListAdapter(
            showBoardHeader = true,
            onClick = { item -> ThreadDetailActivity.launch(ctx, item.tid, item.fid, item.subject, item.boardName) }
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

        if (tabIndex == 3) {
            swipe.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                repo.readHistoryFlow.collect { history ->
                    val list = history.map {
                        TopicItem(
                            tid = it.tid,
                            fid = it.fid,
                            subject = it.subject,
                            author = it.author,
                            boardName = it.boardName,
                            replies = it.replies,
                            lastPost = it.visitedAt / 1000L
                        )
                    }
                    adapter.submitList(list)
                    emptyTv.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    emptyTv.text = "还没有浏览记录"
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repo.settingsFlow.collect { s ->
                val pal = NativeThemeHelper.paletteFor(ctx, s.themeMode)
                box.setBackgroundColor(pal.canvasBg)
                recycler.setBackgroundColor(pal.cardBg)
                emptyTv.setTextColor(pal.textSecondary)
                adapter.palette = pal
                if (tabIndex != 3) {
                    if (s.isLoggedIn) {
                        loadRemote()
                    } else {
                        adapter.submitList(emptyList())
                        emptyTv.text = "登录后查看记录"
                        emptyTv.visibility = View.VISIBLE
                    }
                }
            }
        }
        return box
    }

    private fun loadRemote() {
        val repo = (requireActivity().application as NgaProApp).repository
        viewLifecycleOwner.lifecycleScope.launch {
            val uid = repo.settingsFlow.collectOneUid() ?: return@launch
            swipe.isRefreshing = true
            val res = when (tabIndex) {
                0 -> repo.loadTopicList(authorId = uid, page = 1)
                1 -> repo.loadTopicList(authorId = uid, searchPost = true, page = 1)
                else -> repo.loadTopicList(favor = true, page = 1)
            }
            swipe.isRefreshing = false
            res.onSuccess {
                adapter.submitList(it.topics)
                emptyTv.visibility = if (it.topics.isEmpty()) View.VISIBLE else View.GONE
                emptyTv.text = "暂无记录"
            }
        }
    }

    private suspend fun kotlinx.coroutines.flow.Flow<AppSettings>.collectOneUid(): Int? {
        var uid: Int? = null
        try {
            collect {
                uid = it.activeUid.toIntOrNull()
                throw kotlin.coroutines.cancellation.CancellationException()
            }
        } catch (_: kotlin.coroutines.cancellation.CancellationException) {
        }
        return uid
    }
}
