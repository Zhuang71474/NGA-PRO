package com.zhuang.ngapro.nativeui

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.R
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.FloorItem
import com.zhuang.ngapro.core.data.model.ThreadDetailResult
import com.zhuang.ngapro.core.ubb.UbbParser
import kotlinx.coroutines.launch

class ThreadDetailActivity : AppCompatActivity() {

    companion object {
        fun launch(context: Context, tid: Int, fid: Int, subject: String, boardName: String) {
            val intent = Intent(context, ThreadDetailActivity::class.java).apply {
                putExtra("tid", tid)
                putExtra("fid", fid)
                putExtra("subject", subject)
                putExtra("board", boardName)
            }
            context.startActivity(intent)
        }
    }

    private var tid: Int = 0
    private var fidHint: Int = 0
    private var subjectHint: String = ""
    private var boardNameHint: String = ""

    private var detail: ThreadDetailResult? = null
    private var loadedFloors: MutableList<FloorItem> = mutableListOf()
    private var currentPage = 1
    private var highestLoadedPage = 1
    private var onlyOp = false
    private var isAppending = false
    private var settings = AppSettings()
    private var palette = NativeThemeHelper.PARCHMENT

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var recycler: RecyclerView
    private lateinit var emptyTv: TextView
    private lateinit var pageLabelTv: TextView
    private lateinit var opPill: TextView
    private lateinit var bottomControlsRow: LinearLayout
    private lateinit var adapter: FloorAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NativeThemeHelper.applyHighestRefreshRate(this)

        tid = intent.getIntExtra("tid", 0)
        fidHint = intent.getIntExtra("fid", 0)
        subjectHint = intent.getStringExtra("subject").orEmpty()
        boardNameHint = intent.getStringExtra("board").orEmpty()

        val repo = (application as NgaProApp).repository

        val root = FrameLayout(this).apply {
            setBackgroundColor(palette.canvasBg)
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Official Screenshot 4 Dark Top Bar: < 主题 | [楼主] [✨AI总结] [···]
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(palette.topBarBg)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(this@ThreadDetailActivity, 52f))
            setPadding(NativeThemeHelper.dp(this@ThreadDetailActivity, 4f), 0, NativeThemeHelper.dp(this@ThreadDetailActivity, 6f), 0)
        }

        val backBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_nga_back)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ThreadDetailActivity, 44f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { finish() }
        }
        val titleTv = TextView(this).apply {
            text = "主题"
            setTextColor(Color.parseColor("#F0EFEA"))
            textSize = 17.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        opPill = TextView(this).apply {
            text = "楼主"
            textSize = 12f
            setTextColor(Color.parseColor("#E3D9CB"))
            background = NativeThemeHelper.roundedBg(Color.parseColor("#463E37"), 5f, this@ThreadDetailActivity)
            setPadding(NativeThemeHelper.dp(this@ThreadDetailActivity, 11f), NativeThemeHelper.dp(this@ThreadDetailActivity, 5f), NativeThemeHelper.dp(this@ThreadDetailActivity, 11f), NativeThemeHelper.dp(this@ThreadDetailActivity, 5f))
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                onlyOp = !onlyOp
                updateOpPillStyle()
                loadPage(1, append = false)
            }
        }
        val aiPill = TextView(this).apply {
            text = "✨ AI总结"
            textSize = 11.5f
            setTextColor(palette.accentGold)
            background = NativeThemeHelper.roundedBg(Color.parseColor("#2D2518"), 14f, this@ThreadDetailActivity, palette.accentGold, 0.8f)
            setPadding(NativeThemeHelper.dp(this@ThreadDetailActivity, 10f), NativeThemeHelper.dp(this@ThreadDetailActivity, 5f), NativeThemeHelper.dp(this@ThreadDetailActivity, 10f), NativeThemeHelper.dp(this@ThreadDetailActivity, 5f))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = NativeThemeHelper.dp(this@ThreadDetailActivity, 8f)
            }
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                triggerAiSummaryDialog()
            }
        }
        val moreBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_nga_more_dots)
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ThreadDetailActivity, 44f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { anchor -> showMorePopup(anchor) }
        }

        topBar.addView(backBtn)
        topBar.addView(titleTv)
        topBar.addView(opPill)
        topBar.addView(aiPill)
        topBar.addView(moreBtn)

        // Native SwipeRefreshLayout + RecyclerView (144Hz native OverScroller physics!)
        val contentBox = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        swipe = SwipeRefreshLayout(this).apply {
            setColorSchemeColors(Color.parseColor("#E5A93C"))
            setOnRefreshListener {
                NativeThemeHelper.tickHaptic(this)
                loadPage(1, append = false, pull = true)
            }
        }
        val lm = LinearLayoutManager(this)
        recycler = RecyclerView(this).apply {
            layoutManager = lm
            setItemViewCacheSize(16)
            setPadding(0, 0, 0, NativeThemeHelper.dp(this@ThreadDetailActivity, 96f))
            clipToPadding = false
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (dy > 14 && bottomControlsRow.alpha > 0.9f) {
                        bottomControlsRow.animate().alpha(0.25f).setDuration(160).start()
                    } else if (dy < -14 && bottomControlsRow.alpha < 0.9f) {
                        bottomControlsRow.animate().alpha(1f).setDuration(160).start()
                    }
                    // Seamless continuous pagination when scrolling near bottom
                    val totalPages = detail?.totalPages ?: 1
                    if (dy > 0 && !isAppending && highestLoadedPage < totalPages) {
                        val last = lm.findLastVisibleItemPosition()
                        val totalCount = rv.adapter?.itemCount ?: 0
                        if (totalCount > 1 && last >= totalCount - 3) {
                            loadPage(highestLoadedPage + 1, append = true)
                        }
                    }
                }
            })
        }

        adapter = FloorAdapter(
            onImageClick = { url, all ->
                ComposeFeatureActivity.openGallery(this, ArrayList(all), all.indexOf(url).coerceAtLeast(0))
            },
            onLinkClick = { url ->
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            },
            onTopicClick = { nextTid ->
                launch(this, nextTid, 0, "主题 $nextTid", "")
            },
            onVote = { floor, like ->
                lifecycleScope.launch {
                    val msg = repo.voteFloor(tid, floor.pid, like).fold({ it }, { it.message ?: "操作失败" })
                    Toast.makeText(this@ThreadDetailActivity, msg, Toast.LENGTH_SHORT).show()
                }
            },
            onQuote = { floor ->
                val effFid = detail?.fid?.takeIf { it != 0 } ?: fidHint
                val prefix = "[quote][pid=${floor.pid},${floor.tid},$currentPage]Reply[/pid] [b]Post by [uid=${floor.authorId}]${floor.author}[/uid] (${floor.postDate}):[/b]\n\n${floor.content.take(120)}[/quote]\n"
                ComposeFeatureActivity.openComposer(this, effFid, 0, tid, floor.pid, "quote", prefix)
            },
            onComment = { floor ->
                val effFid = detail?.fid?.takeIf { it != 0 } ?: fidHint
                ComposeFeatureActivity.openComposer(this, effFid, 0, tid, floor.pid, "comment")
            },
            onBlock = { floor ->
                lifecycleScope.launch {
                    repo.blockUser(floor.authorId.toString(), floor.author)
                    Toast.makeText(this@ThreadDetailActivity, "已屏蔽 ${floor.author}", Toast.LENGTH_SHORT).show()
                    loadPage(currentPage, append = false)
                }
            }
        )
        recycler.adapter = adapter
        swipe.addView(recycler)

        emptyTv = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 14f
            visibility = View.GONE
            setPadding(NativeThemeHelper.dp(this@ThreadDetailActivity, 24f), 0, NativeThemeHelper.dp(this@ThreadDetailActivity, 24f), 0)
            setOnClickListener { loadPage(currentPage, append = false) }
        }
        contentBox.addView(swipe)
        contentBox.addView(emptyTv)

        col.addView(topBar)
        col.addView(contentBox)
        root.addView(col)

        // Signature Floating Dark Capsule `< 1/N >` + Reply FAB (Screenshot 4!)
        bottomControlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                val m = NativeThemeHelper.dp(this@ThreadDetailActivity, 16f)
                setMargins(m, m, m, NativeThemeHelper.dp(this@ThreadDetailActivity, 20f))
            }
        }

        val pagerPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = NativeThemeHelper.roundedBg(palette.fabBg, 24f, this@ThreadDetailActivity)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, NativeThemeHelper.dp(this@ThreadDetailActivity, 48f)).apply {
                marginEnd = NativeThemeHelper.dp(this@ThreadDetailActivity, 12f)
            }
            setPadding(NativeThemeHelper.dp(this@ThreadDetailActivity, 6f), 0, NativeThemeHelper.dp(this@ThreadDetailActivity, 6f), 0)
        }
        val prevBtn = TextView(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ThreadDetailActivity, 38f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener {
                if (currentPage > 1) {
                    NativeThemeHelper.tickHaptic(it)
                    loadPage(currentPage - 1, append = false)
                }
            }
        }
        pageLabelTv = TextView(this).apply {
            text = "1/1"
            textSize = 15f
            setTextColor(palette.fabIcon)
            setTypeface(null, Typeface.BOLD)
            setPadding(NativeThemeHelper.dp(this@ThreadDetailActivity, 12f), 0, NativeThemeHelper.dp(this@ThreadDetailActivity, 12f), 0)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                showJumpPageDialog()
            }
        }
        val nextBtn = TextView(this).apply {
            text = "›"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(NativeThemeHelper.dp(this@ThreadDetailActivity, 38f), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener {
                val total = detail?.totalPages ?: 1
                if (currentPage < total) {
                    NativeThemeHelper.tickHaptic(it)
                    loadPage(currentPage + 1, append = false)
                }
            }
        }
        pagerPill.addView(prevBtn)
        pagerPill.addView(pageLabelTv)
        pagerPill.addView(nextBtn)

        val replyFab = FloatingActionButton(this).apply {
            size = FloatingActionButton.SIZE_NORMAL
            setImageResource(R.drawable.ic_nga_edit)
            imageTintList = ColorStateList.valueOf(palette.fabIcon)
            backgroundTintList = ColorStateList.valueOf(palette.fabBg)
            setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                val effFid = detail?.fid?.takeIf { it != 0 } ?: fidHint
                ComposeFeatureActivity.openComposer(this@ThreadDetailActivity, effFid, 0, tid, 0, "reply")
            }
        }
        bottomControlsRow.addView(pagerPill)
        bottomControlsRow.addView(replyFab)
        root.addView(bottomControlsRow)

        setContentView(root)
        NativeThemeHelper.applyStatusBarTopPadding(topBar)
        NativeThemeHelper.applyNavigationBarBottomMargin(bottomControlsRow)

        lifecycleScope.launch {
            repo.settingsFlow.collect { s ->
                settings = s
                palette = NativeThemeHelper.paletteFor(this@ThreadDetailActivity, s.themeMode)
                NativeThemeHelper.styleSystemBars(this@ThreadDetailActivity, palette)
                root.setBackgroundColor(palette.canvasBg)
                topBar.setBackgroundColor(palette.topBarBg)
                emptyTv.setTextColor(palette.textSecondary)
                adapter.updateConfig(palette, s.fontSizeSp, s.showImages, s.domain)
            }
        }

        loadPage(1, append = false)
    }

    private fun updateOpPillStyle() {
        opPill.setTextColor(if (onlyOp) Color.parseColor("#1A1A1A") else Color.parseColor("#E0D5C5"))
        opPill.background = NativeThemeHelper.roundedBg(
            if (onlyOp) palette.accentGold else Color.parseColor("#423A32"),
            6f,
            this
        )
    }

    private fun loadPage(page: Int, append: Boolean, pull: Boolean = false) {
        val repo = (application as NgaProApp).repository
        val filterAuthorId = if (onlyOp) detail?.authorId ?: 0 else 0

        lifecycleScope.launch {
            if (append) {
                isAppending = true
            } else if (!pull) {
                val cached = repo.getCachedThreadDetail(tid, page, filterAuthorId)
                if (cached != null && cached.floors.isNotEmpty()) {
                    applyThreadData(cached, page, append = false, scrollToTop = false)
                } else {
                    swipe.isRefreshing = true
                }
            }

            val res = repo.loadThreadDetail(
                tid = tid,
                page = page,
                authorId = filterAuthorId,
                boardNameHint = boardNameHint
            )
            swipe.isRefreshing = false
            isAppending = false

            res.onSuccess { r ->
                applyThreadData(r, page, append = append, scrollToTop = !append && !pull)
            }.onFailure { err ->
                if (loadedFloors.isEmpty()) {
                    emptyTv.visibility = View.VISIBLE
                    emptyTv.text = "${err.message ?: "帖子加载失败"}\n点击重试"
                } else {
                    Toast.makeText(this@ThreadDetailActivity, "翻页失败: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun applyThreadData(r: ThreadDetailResult, page: Int, append: Boolean, scrollToTop: Boolean) {
        detail = r
        emptyTv.visibility = View.GONE
        if (append) {
            val merged = (loadedFloors + r.floors).distinctBy { "${it.pid}_${it.lou}" }
            loadedFloors = merged.toMutableList()
            highestLoadedPage = page
            currentPage = page
        } else {
            loadedFloors = r.floors.toMutableList()
            currentPage = page
            highestLoadedPage = page
        }
        val title = r.subject.ifBlank { subjectHint }
        if (append) {
            adapter.appendFloors(loadedFloors)
        } else {
            adapter.submit(title, r.authorId, loadedFloors)
        }
        pageLabelTv.text = "$currentPage/${r.totalPages.coerceAtLeast(1)}"
        if (scrollToTop) recycler.scrollToPosition(0)
    }

    private fun showJumpPageDialog() {
        val total = detail?.totalPages?.coerceAtLeast(1) ?: 1
        var selected = currentPage
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val p = NativeThemeHelper.dp(this@ThreadDetailActivity, 20f)
            setPadding(p, p, p, p)
        }
        val label = TextView(this).apply {
            text = "第 $selected 页 / 共 $total 页"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
        }
        val seek = SeekBar(this).apply {
            max = (total - 1).coerceAtLeast(0)
            progress = (selected - 1).coerceAtLeast(0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = NativeThemeHelper.dp(this@ThreadDetailActivity, 14f)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    selected = p + 1
                    label.text = "第 $selected 页 / 共 $total 页"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }
        box.addView(label)
        if (total > 1) box.addView(seek)
        AlertDialog.Builder(this)
            .setTitle("快速跳页")
            .setView(box)
            .setPositiveButton("跳转") { _, _ -> loadPage(selected, append = false) }
            .setNeutralButton("末页") { _, _ -> loadPage(total, append = false) }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun triggerAiSummaryDialog() {
        val dlg = AlertDialog.Builder(this)
            .setTitle("✨ AI 长帖智能总结")
            .setMessage("正在分析主楼与高赞回复，请稍候…")
            .setNegativeButton("关闭", null)
            .create()
        dlg.show()

        val repo = (application as NgaProApp).repository
        lifecycleScope.launch {
            val snap = detail?.copy(floors = loadedFloors)
            val res = repo.summarizeThread(tid, detail?.subject ?: subjectHint, snap)
            if (isFinishing || isDestroyed) return@launch
            res.onSuccess { summary ->
                dlg.setMessage(summary)
            }.onFailure { err ->
                dlg.setMessage("${err.message}\n\n请前往「我的 → PRO设置」配置 OpenAI 兼容 API 地址和 Key。")
            }
        }
    }

    private fun showMorePopup(anchor: View) {
        val repo = (application as NgaProApp).repository
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, "收藏该主题")
        popup.menu.add(0, 2, 1, "刷新当前页")
        popup.menu.add(0, 3, 2, "在浏览器打开")
        if (detail != null && detail!!.authorId != 0) {
            popup.menu.add(0, 4, 3, "屏蔽楼主 (${detail!!.author})")
        }
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> lifecycleScope.launch {
                    val msg = repo.addFavorite(tid).fold({ it }, { it.message ?: "收藏失败" })
                    Toast.makeText(this@ThreadDetailActivity, msg, Toast.LENGTH_SHORT).show()
                }
                2 -> loadPage(currentPage, append = false, pull = true)
                3 -> runCatching {
                    val url = "${settings.domain.trimEnd('/')}/read.php?tid=$tid"
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
                4 -> detail?.let { d ->
                    lifecycleScope.launch {
                        repo.blockUser(d.authorId.toString(), d.author)
                        Toast.makeText(this@ThreadDetailActivity, "已屏蔽 ${d.author}", Toast.LENGTH_SHORT).show()
                        loadPage(currentPage, append = false)
                    }
                }
            }
            true
        }
        popup.show()
    }

    private class FloorAdapter(
        private val onImageClick: (String, List<String>) -> Unit,
        private val onLinkClick: (String) -> Unit,
        private val onTopicClick: (Int) -> Unit,
        private val onVote: (FloorItem, Boolean) -> Unit,
        private val onQuote: (FloorItem) -> Unit,
        private val onComment: (FloorItem) -> Unit,
        private val onBlock: (FloorItem) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var threadTitle = ""
        private var opAuthorId = 0
        private var floors: List<FloorItem> = emptyList()
        private var palette = NativeThemeHelper.PARCHMENT
        private var fontSizeSp = 16
        private var showImages = true
        private var domain = "https://bbs.nga.cn"
        private val tempRevealedPids = mutableSetOf<Int>()

        fun submit(title: String, opId: Int, list: List<FloorItem>) {
            threadTitle = title
            opAuthorId = opId
            floors = list.toList()
            notifyDataSetChanged()
        }

        fun appendFloors(mergedList: List<FloorItem>) {
            val oldSize = floors.size
            floors = mergedList.toList()
            val added = floors.size - oldSize
            if (added > 0 && oldSize > 0) {
                notifyItemRangeInserted(oldSize + 1, added)
            } else {
                notifyDataSetChanged()
            }
        }

        fun updateConfig(p: NativePalette, fontSp: Int, showImg: Boolean, dom: String) {
            palette = p
            fontSizeSp = fontSp
            showImages = showImg
            domain = dom
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int = if (position == 0) 0 else 1
        override fun getItemCount(): Int = if (floors.isEmpty()) 0 else floors.size + 1

        class TitleVH(val box: LinearLayout, val titleTv: TextView, val div: View) : RecyclerView.ViewHolder(box)

        class FloorVH(
            val wrapper: LinearLayout,
            val card: LinearLayout,
            val avatarIv: ImageView,
            val authorTv: TextView,
            val metaTv: TextView,
            val louTv: TextView,
            val headerDiv: View,
            val bodyBox: LinearLayout,
            val attachBox: LinearLayout,
            val commentBox: LinearLayout,
            val timeTv: TextView,
            val clientIv: ImageView,
            val div: View,
            val likeWrap: LinearLayout,
            val likeIv: ImageView,
            val likeCountTv: TextView,
            val dislikeWrap: LinearLayout,
            val dislikeIv: ImageView,
            val dislikeCountTv: TextView,
            val replyBtn: ImageView,
            val moreBtn: ImageView,
            val outerDiv: View
        ) : RecyclerView.ViewHolder(wrapper)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val ctx = parent.context
            if (viewType == 0) {
                val box = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                val titleTv = TextView(ctx).apply {
                    textSize = 18.5f
                    setTypeface(null, Typeface.BOLD)
                    setLineSpacing(NativeThemeHelper.dp(ctx, 4f).toFloat(), 1.12f)
                    val pH = NativeThemeHelper.dp(ctx, 16f)
                    val pV = NativeThemeHelper.dp(ctx, 14f)
                    setPadding(pH, pV, pH, pV)
                }
                val div = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(ctx, 1f)) }
                box.addView(titleTv)
                box.addView(div)
                return TitleVH(box, titleTv, div)
            }

            val wrapper = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
            }

            // Author header band (matches official Screenshot 1)
            val headerRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val pH = NativeThemeHelper.dp(ctx, 16f)
                setPadding(pH, NativeThemeHelper.dp(ctx, 12f), pH, NativeThemeHelper.dp(ctx, 10f))
            }
            val avSz = NativeThemeHelper.dp(ctx, 40f)
            val avatarIv = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(avSz, avSz)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            val nameCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = NativeThemeHelper.dp(ctx, 10f)
                }
            }
            val authorTv = TextView(ctx).apply {
                textSize = 15f
            }
            val metaTv = TextView(ctx).apply {
                textSize = 11.5f
                setPadding(0, NativeThemeHelper.dp(ctx, 2f), 0, 0)
            }
            nameCol.addView(authorTv)
            nameCol.addView(metaTv)

            val louTv = TextView(ctx).apply {
                textSize = 12.5f
                gravity = Gravity.CENTER
            }
            headerRow.addView(avatarIv)
            headerRow.addView(nameCol)
            headerRow.addView(louTv)

            val headerDiv = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
            }

            val bodyPadH = NativeThemeHelper.dp(ctx, 16f)
            val bodyBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(bodyPadH, NativeThemeHelper.dp(ctx, 14f), bodyPadH, NativeThemeHelper.dp(ctx, 6f))
            }
            val attachBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                setPadding(bodyPadH, NativeThemeHelper.dp(ctx, 6f), bodyPadH, 0)
            }
            val commentBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                val pad = NativeThemeHelper.dp(ctx, 10f)
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(bodyPadH, NativeThemeHelper.dp(ctx, 8f), bodyPadH, 0)
                }
            }

            // Timestamp + device icon row
            val timeRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                setPadding(bodyPadH, NativeThemeHelper.dp(ctx, 10f), bodyPadH, NativeThemeHelper.dp(ctx, 8f))
            }
            val timeTv = TextView(ctx).apply {
                textSize = 11.5f
            }
            val clientIv = ImageView(ctx).apply {
                val sz = NativeThemeHelper.dp(ctx, 13f)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    marginStart = NativeThemeHelper.dp(ctx, 5f)
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                visibility = View.GONE
            }
            timeRow.addView(timeTv)
            timeRow.addView(clientIv)

            val div = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
            }

            // Sleek monochrome outline action bar (official Screenshot 1)
            val footerRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(NativeThemeHelper.dp(ctx, 12f), NativeThemeHelper.dp(ctx, 4f), NativeThemeHelper.dp(ctx, 12f), NativeThemeHelper.dp(ctx, 4f))
            }
            val iconSz = NativeThemeHelper.dp(ctx, 19f)
            val btnPadH = NativeThemeHelper.dp(ctx, 8f)
            val btnPadV = NativeThemeHelper.dp(ctx, 8f)

            val likeWrap = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(btnPadH, btnPadV, btnPadH, btnPadV)
                NativeThemeHelper.applyRipple(this, borderless = true)
            }
            val likeIv = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_nga_thumb_up)
                layoutParams = LinearLayout.LayoutParams(iconSz, iconSz)
            }
            val likeCountTv = TextView(ctx).apply {
                textSize = 12f
                setPadding(NativeThemeHelper.dp(ctx, 4f), 0, 0, 0)
            }
            likeWrap.addView(likeIv)
            likeWrap.addView(likeCountTv)

            val dislikeWrap = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(btnPadH, btnPadV, btnPadH, btnPadV)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = NativeThemeHelper.dp(ctx, 16f)
                }
                NativeThemeHelper.applyRipple(this, borderless = true)
            }
            val dislikeIv = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_nga_thumb_down)
                layoutParams = LinearLayout.LayoutParams(iconSz, iconSz)
            }
            val dislikeCountTv = TextView(ctx).apply {
                textSize = 12f
                setPadding(NativeThemeHelper.dp(ctx, 4f), 0, 0, 0)
            }
            dislikeWrap.addView(dislikeIv)
            dislikeWrap.addView(dislikeCountTv)

            val fSpacer = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }

            val replyBtn = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_nga_comment)
                setPadding(btnPadH, btnPadV, btnPadH, btnPadV)
                layoutParams = LinearLayout.LayoutParams(iconSz + btnPadH * 2, iconSz + btnPadV * 2)
                scaleType = ImageView.ScaleType.FIT_CENTER
                NativeThemeHelper.applyRipple(this, borderless = true)
            }
            val moreBtn = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_nga_plus)
                setPadding(btnPadH, btnPadV, btnPadH, btnPadV)
                layoutParams = LinearLayout.LayoutParams(iconSz + btnPadH * 2, iconSz + btnPadV * 2).apply {
                    marginStart = NativeThemeHelper.dp(ctx, 10f)
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                NativeThemeHelper.applyRipple(this, borderless = true)
            }

            footerRow.addView(likeWrap)
            footerRow.addView(dislikeWrap)
            footerRow.addView(fSpacer)
            footerRow.addView(replyBtn)
            footerRow.addView(moreBtn)

            card.addView(headerRow)
            card.addView(headerDiv)
            card.addView(bodyBox)
            card.addView(attachBox)
            card.addView(commentBox)
            card.addView(timeRow)
            card.addView(div)
            card.addView(footerRow)

            val outerDiv = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(ctx, 1f))
            }

            wrapper.addView(card)
            wrapper.addView(outerDiv)
            return FloorVH(
                wrapper, card, avatarIv, authorTv, metaTv, louTv, headerDiv,
                bodyBox, attachBox, commentBox, timeTv, clientIv, div,
                likeWrap, likeIv, likeCountTv, dislikeWrap, dislikeIv, dislikeCountTv,
                replyBtn, moreBtn, outerDiv
            )
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (position == 0) {
                val h = holder as TitleVH
                val titleBg = if (palette.isDark) palette.cardBg else Color.parseColor("#FFF9E8")
                h.box.setBackgroundColor(titleBg)
                h.titleTv.text = threadTitle
                h.titleTv.setTextColor(palette.textPrimary)
                h.div.setBackgroundColor(if (palette.isDark) palette.divider else Color.parseColor("#E9DFC4"))
                return
            }

            val h = holder as FloorVH
            val floorIndex = position - 1
            val floor = floors[floorIndex]
            val ctx = h.itemView.context

            // Official alternating parchment floor bands (#FFF9E8 / #FAF2DC in light, #121212 / #181818 in AMOLED dark)
            val floorBg = if (palette.isDark) {
                if (floorIndex % 2 == 0) Color.parseColor("#121212") else Color.parseColor("#181818")
            } else {
                if (floorIndex % 2 == 0) Color.parseColor("#FFF9E8") else Color.parseColor("#FAF2DC")
            }
            val innerHairline = if (palette.isDark) Color.parseColor("#222222") else Color.parseColor("#EFE6CE")
            val outerBorder = if (palette.isDark) Color.parseColor("#2A2A2A") else Color.parseColor("#E6DCBF")
            val iconTint = if (palette.isDark) Color.parseColor("#888888") else Color.parseColor("#8E8673")

            h.card.setBackgroundColor(floorBg)
            h.headerDiv.setBackgroundColor(innerHairline)
            h.div.setBackgroundColor(innerHairline)
            h.outerDiv.setBackgroundColor(outerBorder)

            // Blocked floor collapsed placeholder
            if (floor.isBlocked && floor.pid !in tempRevealedPids) {
                h.avatarIv.setImageResource(R.drawable.ic_nga_default_avatar)
                h.authorTv.text = "已屏蔽 ${floor.lou}楼（${floor.author}）"
                h.authorTv.setTextColor(palette.textSecondary)
                h.metaTv.text = "点击临时展开查看"
                h.metaTv.setTextColor(palette.authorGold)
                h.louTv.text = ""
                h.louTv.background = null
                h.bodyBox.removeAllViews()
                h.attachBox.visibility = View.GONE
                h.commentBox.visibility = View.GONE
                h.timeTv.text = ""
                h.clientIv.visibility = View.GONE
                h.card.setOnClickListener {
                    tempRevealedPids.add(floor.pid)
                    notifyItemChanged(position)
                }
                return
            }
            h.card.setOnClickListener(null)

            h.avatarIv.background = null
            if (floor.avatarUrl.isNotBlank()) {
                Glide.with(h.avatarIv)
                    .load(floor.avatarUrl)
                    .placeholder(R.drawable.ic_nga_default_avatar)
                    .error(R.drawable.ic_nga_default_avatar)
                    .transform(CircleCrop())
                    .into(h.avatarIv)
            } else {
                Glide.with(h.avatarIv).clear(h.avatarIv)
                h.avatarIv.setImageResource(R.drawable.ic_nga_default_avatar)
            }

            val opSuffix = if (floor.authorId == opAuthorId && floor.lou > 0) "  [楼主]" else ""
            val muteSuffix = if (floor.isMuted) "  (禁言)" else ""
            h.authorTv.text = "${floor.author}$opSuffix$muteSuffix"
            h.authorTv.setTextColor(if (palette.isDark) palette.accentGold else Color.parseColor("#CFA060"))

            val repDisplay = floor.reputation.toString().removeSuffix(".0")
            val metaText = buildString {
                if (floor.memberGroup.isNotBlank()) append("级别:${floor.memberGroup} ")
                if (repDisplay.isNotBlank()) append("威望:$repDisplay ")
                if (floor.postCount.isNotBlank()) append("发帖:${floor.postCount}")
            }.trim()
            h.metaTv.text = metaText
            h.metaTv.setTextColor(if (palette.isDark) palette.textSecondary else Color.parseColor("#9B927D"))

            if (floor.lou == 0) {
                h.louTv.text = "楼主"
                h.louTv.textSize = 11.5f
                h.louTv.setTextColor(Color.parseColor("#D49B3E"))
                h.louTv.background = NativeThemeHelper.roundedBg(Color.TRANSPARENT, 4f, ctx, Color.parseColor("#E5A93C"), 1f)
                h.louTv.setPadding(NativeThemeHelper.dp(ctx, 11f), NativeThemeHelper.dp(ctx, 3.5f), NativeThemeHelper.dp(ctx, 11f), NativeThemeHelper.dp(ctx, 3.5f))
            } else {
                h.louTv.text = "${floor.lou}楼"
                h.louTv.textSize = 13f
                h.louTv.setTextColor(if (palette.isDark) palette.textSecondary else Color.parseColor("#A49B85"))
                h.louTv.background = null
                h.louTv.setPadding(0, 0, 0, 0)
            }

            val blocks = floor.parsedBlocks.ifEmpty { UbbParser.parse(floor.content, domain) }
            val allImages = floor.allImages.ifEmpty {
                (UbbParser.extractImageUrls(blocks) + floor.attachments.map { it.url }).distinct()
            }

            UbbSpannableRenderer.renderInto(
                container = h.bodyBox,
                blocks = blocks,
                palette = palette,
                fontSizeSp = fontSizeSp,
                showImages = showImages,
                onImageClick = { url -> onImageClick(url, allImages) },
                onLinkClick = onLinkClick,
                onTopicClick = onTopicClick
            )

            // Extra attachments
            val inlineSet = UbbParser.extractImageUrls(blocks).toSet()
            val extraAtt = floor.attachments.filter { it.url !in inlineSet }
            h.attachBox.removeAllViews()
            if (extraAtt.isNotEmpty() && showImages) {
                h.attachBox.visibility = View.VISIBLE
                extraAtt.forEach { att ->
                    val iv = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            NativeThemeHelper.dp(ctx, 210f)
                        ).apply { topMargin = NativeThemeHelper.dp(ctx, 6f) }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setOnClickListener { onImageClick(att.url, allImages) }
                    }
                    Glide.with(iv)
                        .load(att.thumbUrl)
                        .transform(CenterCrop(), RoundedCorners(NativeThemeHelper.dp(ctx, 8f)))
                        .into(iv)
                    h.attachBox.addView(iv)
                }
            } else {
                h.attachBox.visibility = View.GONE
            }

            // Comments / 贴条
            h.commentBox.removeAllViews()
            if (floor.comments.isNotEmpty()) {
                h.commentBox.visibility = View.VISIBLE
                h.commentBox.background = NativeThemeHelper.roundedBg(palette.quoteBg, 8f, ctx)
                h.commentBox.addView(TextView(ctx).apply {
                    text = "贴条（${floor.comments.size}）"
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(palette.textSecondary)
                })
                floor.comments.forEach { c ->
                    h.commentBox.addView(TextView(ctx).apply {
                        text = "${c.author}: ${c.content} (${c.postDate})"
                        textSize = 13f
                        setTextColor(palette.textPrimary)
                        setPadding(0, NativeThemeHelper.dp(ctx, 4f), 0, 0)
                    })
                }
            } else {
                h.commentBox.visibility = View.GONE
            }

            h.timeTv.text = floor.postDate
            h.timeTv.setTextColor(if (palette.isDark) palette.textSecondary else Color.parseColor("#B2AA96"))
            when (floor.fromClientModel) {
                "android" -> {
                    h.clientIv.visibility = View.VISIBLE
                    h.clientIv.setImageResource(R.drawable.ic_nga_android)
                }
                "ios" -> {
                    h.clientIv.visibility = View.VISIBLE
                    h.clientIv.setImageResource(R.drawable.ic_nga_apple)
                }
                else -> h.clientIv.visibility = View.GONE
            }

            h.likeIv.setColorFilter(iconTint)
            h.likeCountTv.text = if (floor.score > 0) floor.score.toString() else ""
            h.likeCountTv.visibility = if (floor.score > 0) View.VISIBLE else View.GONE
            h.likeCountTv.setTextColor(iconTint)
            h.likeWrap.setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                onVote(floor, true)
            }

            h.dislikeIv.setColorFilter(iconTint)
            h.dislikeCountTv.text = if (floor.score2 > 0) floor.score2.toString() else ""
            h.dislikeCountTv.visibility = if (floor.score2 > 0) View.VISIBLE else View.GONE
            h.dislikeCountTv.setTextColor(iconTint)
            h.dislikeWrap.setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                onVote(floor, false)
            }

            h.replyBtn.setColorFilter(iconTint)
            h.replyBtn.setOnClickListener {
                NativeThemeHelper.tickHaptic(it)
                onQuote(floor)
            }

            h.moreBtn.setColorFilter(iconTint)
            h.moreBtn.setOnClickListener { anchor ->
                val pop = PopupMenu(ctx, anchor)
                pop.menu.add(0, 1, 0, "发表贴条")
                pop.menu.add(0, 2, 1, "复制本楼文本")
                pop.menu.add(0, 3, 2, "屏蔽该用户 (${floor.author})")
                pop.setOnMenuItemClickListener { m ->
                    when (m.itemId) {
                        1 -> onComment(floor)
                        2 -> {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("nga_floor", floor.content))
                            Toast.makeText(ctx, "已复制楼层内容", Toast.LENGTH_SHORT).show()
                        }
                        3 -> onBlock(floor)
                    }
                    true
                }
                pop.show()
            }
        }
    }
}
