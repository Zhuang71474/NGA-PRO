package com.zhuang.ngapro.nativeui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.core.data.model.NotificationItem
import com.zhuang.ngapro.core.network.NgaJsonCleaner
import kotlinx.coroutines.launch

class MessagesFragment : Fragment() {

    private var palette: NativePalette = NativeThemeHelper.PARCHMENT
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var recycler: RecyclerView
    private lateinit var emptyTv: TextView
    private lateinit var topBar: LinearLayout
    private lateinit var rootCol: LinearLayout
    private lateinit var adapter: NotificationAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val repo = (requireActivity().application as NgaProApp).repository

        rootCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.canvasBg)
        }

        topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(palette.topBarBg)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(ctx, 52f))
            setPadding(NativeThemeHelper.dp(ctx, 16f), 0, NativeThemeHelper.dp(ctx, 12f), 0)
        }

        val titleTv = TextView(ctx).apply {
            text = "消息提醒"
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val readAllTv = TextView(ctx).apply {
            text = "全部已读"
            setTextColor(palette.accentGold)
            textSize = 13f
            setPadding(NativeThemeHelper.dp(ctx, 8f), NativeThemeHelper.dp(ctx, 6f), NativeThemeHelper.dp(ctx, 8f), NativeThemeHelper.dp(ctx, 6f))
            setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    repo.clearNotifications()
                    refresh()
                }
            }
        }
        topBar.addView(titleTv)
        topBar.addView(readAllTv)

        val contentBox = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        swipe = SwipeRefreshLayout(ctx).apply {
            setColorSchemeColors(Color.parseColor("#E5A93C"))
            setOnRefreshListener { refresh() }
        }
        recycler = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
        }
        adapter = NotificationAdapter { noti ->
            if (noti.tid != 0) {
                ThreadDetailActivity.launch(ctx, noti.tid, 0, noti.subject, "")
            }
        }
        recycler.adapter = adapter
        swipe.addView(recycler)

        emptyTv = TextView(ctx).apply {
            text = "登录后查看回复、@提醒与私信（点击登录）"
            textSize = 14f
            gravity = Gravity.CENTER
            visibility = View.GONE
            setOnClickListener { ComposeFeatureActivity.openLogin(ctx) }
        }

        contentBox.addView(swipe)
        contentBox.addView(emptyTv)
        rootCol.addView(topBar)
        rootCol.addView(contentBox)
        NativeThemeHelper.applyStatusBarTopPadding(topBar)

        viewLifecycleOwner.lifecycleScope.launch {
            repo.settingsFlow.collect { s ->
                palette = NativeThemeHelper.paletteFor(ctx, s.themeMode)
                rootCol.setBackgroundColor(palette.canvasBg)
                topBar.setBackgroundColor(palette.topBarBg)
                recycler.setBackgroundColor(palette.cardBg)
                emptyTv.setTextColor(palette.textSecondary)
                adapter.palette = palette
                adapter.notifyDataSetChanged()
                if (s.isLoggedIn) {
                    refresh()
                } else {
                    adapter.submit(emptyList())
                    emptyTv.text = "登录 NGA 账号后查看消息提醒（点击登录）"
                    emptyTv.visibility = View.VISIBLE
                }
            }
        }

        return rootCol
    }

    private fun refresh() {
        val repo = (requireActivity().application as NgaProApp).repository
        viewLifecycleOwner.lifecycleScope.launch {
            swipe.isRefreshing = true
            repo.fetchNotifications()
                .onSuccess { list ->
                    adapter.submit(list)
                    emptyTv.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    if (list.isEmpty()) emptyTv.text = "暂时没有新的回复或提醒"
                }
                .onFailure {
                    if (adapter.itemCount == 0) {
                        emptyTv.visibility = View.VISIBLE
                        emptyTv.text = "加载失败，下拉刷新重试"
                    }
                }
            swipe.isRefreshing = false
        }
    }

    private class NotificationAdapter(
        private val onClick: (NotificationItem) -> Unit
    ) : RecyclerView.Adapter<NotificationAdapter.VH>() {
        private var items: List<NotificationItem> = emptyList()
        var palette: NativePalette = NativeThemeHelper.PARCHMENT

        fun submit(list: List<NotificationItem>) {
            items = list
            notifyDataSetChanged()
        }

        class VH(val root: LinearLayout, val headerTv: TextView, val timeTv: TextView, val subjectTv: TextView, val div: View) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val root = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val inner = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                val pH = NativeThemeHelper.dp(ctx, 16f)
                val pV = NativeThemeHelper.dp(ctx, 12f)
                setPadding(pH, pV, pH, pV)
            }
            val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            val headerTv = TextView(ctx).apply {
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val timeTv = TextView(ctx).apply { textSize = 12f }
            top.addView(headerTv)
            top.addView(timeTv)
            val subjectTv = TextView(ctx).apply {
                textSize = 15f
                maxLines = 2
                setPadding(0, NativeThemeHelper.dp(ctx, 6f), 0, 0)
            }
            inner.addView(top)
            inner.addView(subjectTv)
            val div = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1) }
            root.addView(inner)
            root.addView(div)
            return VH(root, headerTv, timeTv, subjectTv, div)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.root.setBackgroundColor(palette.cardBg)
            holder.div.setBackgroundColor(palette.divider)
            holder.headerTv.text = "${if (item.unread) "● " else ""}${item.fromUser}  ${item.typeLabel}"
            holder.headerTv.setTextColor(palette.authorGold)
            holder.timeTv.text = NgaJsonCleaner.formatRelativeTime(item.timestamp)
            holder.timeTv.setTextColor(palette.textSecondary)
            holder.subjectTv.text = item.subject
            holder.subjectTv.setTextColor(palette.textPrimary)
            holder.root.setOnClickListener { onClick(item) }
        }
    }
}
