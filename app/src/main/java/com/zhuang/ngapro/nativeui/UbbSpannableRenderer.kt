package com.zhuang.ngapro.nativeui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.zhuang.ngapro.core.ubb.UbbBlock
import com.zhuang.ngapro.core.ubb.UbbInline

object UbbSpannableRenderer {

    private val emoticonBitmapCache = LruCache<String, Bitmap>(220)

    /**
     * Pre-decodes emoticon bitmaps off the UI thread so 120/144Hz RecyclerView binding does zero disk I/O.
     */
    fun warmEmoticons(ctx: Context, blocks: List<UbbBlock>) {
        blocks.forEach { block ->
            when (block) {
                is UbbBlock.RichParagraph -> {
                    block.inlines.forEach { inline ->
                        if (inline is UbbInline.Emoticon) {
                            loadEmoticonBitmap(ctx, inline.assetPath)
                        }
                    }
                }
                is UbbBlock.Quote -> warmEmoticons(ctx, block.children)
                is UbbBlock.Collapse -> warmEmoticons(ctx, block.children)
                else -> Unit
            }
        }
    }

    fun renderInto(
        container: LinearLayout,
        blocks: List<UbbBlock>,
        palette: NativePalette,
        fontSizeSp: Int,
        showImages: Boolean,
        onImageClick: (String) -> Unit,
        onLinkClick: (String) -> Unit,
        onTopicClick: (Int) -> Unit
    ) {
        val ctx = container.context

        // Fast-path view reuse: 90%+ of NGA replies are a single RichParagraph — reuse existing TextView in place!
        if (blocks.size == 1 && blocks[0] is UbbBlock.RichParagraph) {
            val para = blocks[0] as UbbBlock.RichParagraph
            val existingTv = if (container.childCount == 1 && container.getChildAt(0) is TextView) {
                container.getChildAt(0) as TextView
            } else {
                container.removeAllViews()
                TextView(ctx).also { tv ->
                    container.addView(
                        tv,
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    )
                }
            }
            bindParagraph(existingTv, para, palette, fontSizeSp, onLinkClick, onTopicClick)
            return
        }

        container.removeAllViews()
        val gap = NativeThemeHelper.dp(ctx, 8f)

        var i = 0
        var addedCount = 0
        while (i < blocks.size) {
            val current = blocks[i]
            // Group consecutive images into a clean 2-col or 3-col compact thumbnail grid
            if (current is UbbBlock.Image && showImages) {
                val imgRun = mutableListOf<UbbBlock.Image>()
                while (i < blocks.size && blocks[i] is UbbBlock.Image) {
                    imgRun.add(blocks[i] as UbbBlock.Image)
                    i++
                }
                val view = if (imgRun.size == 1) {
                    buildSingleImageView(ctx, imgRun[0], palette, onImageClick)
                } else {
                    buildImageGridView(ctx, imgRun, palette, onImageClick)
                }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { if (addedCount > 0) topMargin = gap }
                container.addView(view, lp)
                addedCount++
                continue
            }

            val view = buildBlockView(
                ctx = ctx,
                block = current,
                palette = palette,
                fontSizeSp = fontSizeSp,
                showImages = showImages,
                onImageClick = onImageClick,
                onLinkClick = onLinkClick,
                onTopicClick = onTopicClick
            )
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                if (addedCount > 0) topMargin = gap
            }
            container.addView(view, lp)
            addedCount++
            i++
        }
    }

    private fun bindParagraph(
        tv: TextView,
        block: UbbBlock.RichParagraph,
        palette: NativePalette,
        fontSizeSp: Int,
        onLinkClick: (String) -> Unit,
        onTopicClick: (Int) -> Unit
    ) {
        val ctx = tv.context
        tv.typeface = NativeThemeHelper.FONT_REGULAR
        tv.textSize = fontSizeSp.toFloat()
        tv.letterSpacing = 0.022f
        tv.includeFontPadding = false
        tv.setTextColor(palette.textPrimary)
        tv.setLineSpacing(NativeThemeHelper.dp(ctx, 6.5f).toFloat(), 1.16f)
        tv.text = buildSpannable(ctx, block.inlines, palette, fontSizeSp, onLinkClick, onTopicClick)
        val hasClickable = block.inlines.any { it is UbbInline.Link || it is UbbInline.TopicRef }
        if (hasClickable) {
            tv.movementMethod = LinkMovementMethod.getInstance()
            tv.highlightColor = Color.TRANSPARENT
        } else if (tv.movementMethod != null) {
            tv.movementMethod = null
        }
    }

    private fun buildSingleImageView(
        ctx: Context,
        block: UbbBlock.Image,
        palette: NativePalette,
        onImageClick: (String) -> Unit
    ): View = ImageView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            NativeThemeHelper.dp(ctx, 220f)
        )
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = NativeThemeHelper.roundedBg(palette.railBg, 8f, ctx)
        setOnClickListener { onImageClick(block.url) }
        Glide.with(ctx)
            .load(block.thumbUrl)
            .transform(CenterCrop(), RoundedCorners(NativeThemeHelper.dp(ctx, 8f)))
            .transition(DrawableTransitionOptions.withCrossFade(140))
            .into(this)
    }

    fun buildImageGridView(
        ctx: Context,
        images: List<UbbBlock.Image>,
        palette: NativePalette,
        onImageClick: (String) -> Unit
    ): View {
        val cols = if (images.size == 2 || images.size == 4) 2 else 3
        val cellHeight = NativeThemeHelper.dp(ctx, if (cols == 2) 150f else 112f)
        val gap = NativeThemeHelper.dp(ctx, 6f)

        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            images.chunked(cols).forEachIndexed { rIdx, rowImgs ->
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { if (rIdx > 0) topMargin = gap }
                }
                for (c in 0 until cols) {
                    val img = rowImgs.getOrNull(c)
                    if (img != null) {
                        val iv = ImageView(ctx).apply {
                            layoutParams = LinearLayout.LayoutParams(0, cellHeight, 1f).apply {
                                if (c > 0) marginStart = gap
                            }
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            background = NativeThemeHelper.roundedBg(palette.railBg, 8f, ctx)
                            setOnClickListener { onImageClick(img.url) }
                            Glide.with(ctx)
                                .load(img.thumbUrl)
                                .transform(CenterCrop(), RoundedCorners(NativeThemeHelper.dp(ctx, 8f)))
                                .transition(DrawableTransitionOptions.withCrossFade(140))
                                .into(this)
                        }
                        row.addView(iv)
                    } else {
                        row.addView(View(ctx).apply {
                            layoutParams = LinearLayout.LayoutParams(0, cellHeight, 1f).apply {
                                if (c > 0) marginStart = gap
                            }
                        })
                    }
                }
                addView(row)
            }
        }
    }

    private fun buildBlockView(
        ctx: Context,
        block: UbbBlock,
        palette: NativePalette,
        fontSizeSp: Int,
        showImages: Boolean,
        onImageClick: (String) -> Unit,
        onLinkClick: (String) -> Unit,
        onTopicClick: (Int) -> Unit
    ): View {
        return when (block) {
            is UbbBlock.RichParagraph -> {
                TextView(ctx).also { tv ->
                    bindParagraph(tv, block, palette, fontSizeSp, onLinkClick, onTopicClick)
                }
            }

            is UbbBlock.Quote -> {
                // Official-style warm quote card with subtle gold left indicator bar
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    val bgColor = if (palette.isDark) Color.parseColor("#1D1D1D") else Color.parseColor("#F1E8CE")
                    val borderColor = if (palette.isDark) Color.parseColor("#2B2B2B") else Color.parseColor("#E3D7B8")
                    background = NativeThemeHelper.roundedBg(bgColor, 6f, ctx, borderColor, 0.8f)

                    val accentBar = View(ctx).apply {
                        setBackgroundColor(if (palette.isDark) palette.accentGold else Color.parseColor("#D4A14E"))
                        layoutParams = LinearLayout.LayoutParams(
                            NativeThemeHelper.dp(ctx, 3f),
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    val inner = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        val padH = NativeThemeHelper.dp(ctx, 10f)
                        val padV = NativeThemeHelper.dp(ctx, 8f)
                        setPadding(padH, padV, padH, padV)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    renderInto(
                        container = inner,
                        blocks = block.children,
                        palette = palette,
                        fontSizeSp = (fontSizeSp - 2).coerceAtLeast(13),
                        showImages = showImages,
                        onImageClick = onImageClick,
                        onLinkClick = onLinkClick,
                        onTopicClick = onTopicClick
                    )
                    addView(accentBar)
                    addView(inner)
                }
            }

            is UbbBlock.Collapse -> {
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    val bgColor = if (palette.isDark) Color.parseColor("#1D1D1D") else Color.parseColor("#F1E8CE")
                    val borderColor = if (palette.isDark) Color.parseColor("#2E2E2E") else Color.parseColor("#DFD3B2")
                    background = NativeThemeHelper.roundedBg(bgColor, 6f, ctx, borderColor, 0.8f)
                    val contentBox = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        visibility = View.GONE
                        val pad = NativeThemeHelper.dp(ctx, 10f)
                        setPadding(pad, 0, pad, pad)
                    }
                    var rendered = false
                    val header = TextView(ctx).apply {
                        text = "+  ${block.title}"
                        textSize = 13f
                        setTextColor(if (palette.isDark) palette.accentGold else Color.parseColor("#9C7029"))
                        setTypeface(null, Typeface.BOLD)
                        val padH = NativeThemeHelper.dp(ctx, 12f)
                        val padV = NativeThemeHelper.dp(ctx, 9f)
                        setPadding(padH, padV, padH, padV)
                        NativeThemeHelper.applyRipple(this)
                        setOnClickListener {
                            NativeThemeHelper.tickHaptic(it)
                            if (contentBox.visibility == View.GONE) {
                                if (!rendered) {
                                    renderInto(
                                        container = contentBox,
                                        blocks = block.children,
                                        palette = palette,
                                        fontSizeSp = fontSizeSp,
                                        showImages = showImages,
                                        onImageClick = onImageClick,
                                        onLinkClick = onLinkClick,
                                        onTopicClick = onTopicClick
                                    )
                                    rendered = true
                                }
                                contentBox.visibility = View.VISIBLE
                                text = "-  ${block.title}"
                            } else {
                                contentBox.visibility = View.GONE
                                text = "+  ${block.title}"
                            }
                        }
                    }
                    addView(header)
                    addView(contentBox)
                }
            }

            is UbbBlock.Code -> {
                HorizontalScrollView(ctx).apply {
                    background = NativeThemeHelper.roundedBg(
                        if (palette.isDark) Color.parseColor("#1E1E1E") else Color.parseColor("#2B2720"),
                        8f,
                        ctx
                    )
                    val pad = NativeThemeHelper.dp(ctx, 10f)
                    setPadding(pad, pad, pad, pad)
                    addView(TextView(ctx).apply {
                        text = block.code
                        textSize = 12f
                        typeface = Typeface.MONOSPACE
                        setTextColor(Color.parseColor("#E6DEC3"))
                    })
                }
            }

            is UbbBlock.Image -> {
                if (showImages) {
                    buildSingleImageView(ctx, block, palette, onImageClick)
                } else {
                    TextView(ctx).apply {
                        text = "省流模式：点击查看大图"
                        textSize = 13f
                        setTextColor(palette.authorGold)
                        background = NativeThemeHelper.roundedBg(palette.quoteBg, 8f, ctx, palette.divider, 0.7f)
                        val pad = NativeThemeHelper.dp(ctx, 12f)
                        setPadding(pad, pad, pad, pad)
                        setOnClickListener { onImageClick(block.url) }
                    }
                }
            }

            is UbbBlock.DiceResult -> {
                TextView(ctx).apply {
                    text = "🎲 ${block.text}"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(palette.textPrimary)
                    background = NativeThemeHelper.roundedBg(palette.quoteBg, 8f, ctx, palette.accentGold, 0.8f)
                    val pad = NativeThemeHelper.dp(ctx, 10f)
                    setPadding(pad, pad, pad, pad)
                }
            }

            is UbbBlock.LesserNuke -> {
                TextView(ctx).apply {
                    text = "用户因此贴被暂时禁言${if (block.text.isNotBlank()) "\n${block.text}" else ""}"
                    textSize = 13f
                    setTextColor(palette.stickyRed)
                    background = NativeThemeHelper.roundedBg(Color.argb(20, 200, 67, 51), 8f, ctx, palette.stickyRed, 1f)
                    val pad = NativeThemeHelper.dp(ctx, 10f)
                    setPadding(pad, pad, pad, pad)
                    gravity = Gravity.START
                }
            }
        }
    }

    private fun buildSpannable(
        ctx: Context,
        inlines: List<UbbInline>,
        palette: NativePalette,
        fontSizeSp: Int,
        onLinkClick: (String) -> Unit,
        onTopicClick: (Int) -> Unit
    ): SpannableStringBuilder {
        val ssb = SpannableStringBuilder()
        inlines.forEach { inline ->
            val start = ssb.length
            when (inline) {
                is UbbInline.Text -> {
                    ssb.append(inline.text)
                    val end = ssb.length
                    if (inline.bold && inline.italic) {
                        ssb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else if (inline.bold) {
                        ssb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else if (inline.italic) {
                        ssb.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    if (inline.underline) {
                        ssb.setSpan(UnderlineSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    if (inline.strike) {
                        ssb.setSpan(StrikethroughSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    parseColorInt(inline.color, palette.isDark)?.let { c ->
                        ssb.setSpan(ForegroundColorSpan(c), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    inline.sizePercent?.let { pct ->
                        val ratio = (pct.coerceIn(75, 145)) / 100f
                        ssb.setSpan(RelativeSizeSpan(ratio), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }

                is UbbInline.Emoticon -> {
                    val bmp = loadEmoticonBitmap(ctx, inline.assetPath)
                    if (bmp != null) {
                        ssb.append("[emo]")
                        val end = ssb.length
                        val isLineArt = inline.category == "ac" || inline.category == "a2"
                        val sizePx = NativeThemeHelper.dp(ctx, if (isLineArt) 36f else 30f)
                        val drawable = BitmapDrawable(ctx.resources, bmp).apply {
                            setBounds(0, 0, sizePx, sizePx)
                            if (palette.isDark && isLineArt) {
                                colorFilter = ColorMatrixColorFilter(
                                    ColorMatrix(
                                        floatArrayOf(
                                            -1f, 0f, 0f, 0f, 255f,
                                            0f, -1f, 0f, 0f, 255f,
                                            0f, 0f, -1f, 0f, 255f,
                                            0f, 0f, 0f, 1f, 0f
                                        )
                                    )
                                )
                            }
                        }
                        ssb.setSpan(ImageSpan(drawable, ImageSpan.ALIGN_BOTTOM), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else {
                        ssb.append("[${inline.name}]")
                    }
                }

                is UbbInline.Link -> {
                    ssb.append(inline.label)
                    val end = ssb.length
                    ssb.setSpan(object : ClickableSpan() {
                        override fun onClick(widget: View) = onLinkClick(inline.url)
                        override fun updateDrawState(ds: TextPaint) {
                            ds.color = Color.parseColor("#3181F4")
                            ds.isUnderlineText = true
                        }
                    }, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }

                is UbbInline.TopicRef -> {
                    ssb.append(inline.label)
                    val end = ssb.length
                    ssb.setSpan(object : ClickableSpan() {
                        override fun onClick(widget: View) = onTopicClick(inline.tid)
                        override fun updateDrawState(ds: TextPaint) {
                            ds.color = Color.parseColor("#3181F4")
                            ds.isUnderlineText = false
                        }
                    }, start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }

                is UbbInline.ReplyRef -> {
                    ssb.append(inline.label)
                    val end = ssb.length
                    ssb.setSpan(ForegroundColorSpan(palette.authorGold), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                    ssb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return ssb
    }

    private fun loadEmoticonBitmap(ctx: Context, assetPath: String): Bitmap? {
        emoticonBitmapCache.get(assetPath)?.let { return it }
        return runCatching {
            ctx.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.also { emoticonBitmapCache.put(assetPath, it) }
    }

    private fun parseColorInt(raw: String?, isDark: Boolean): Int? {
        if (raw.isNullOrBlank()) return null
        return when (raw.lowercase().trim()) {
            "red", "crimson", "firebrick" -> if (isDark) Color.parseColor("#FF6B6B") else Color.parseColor("#C84333")
            "blue", "royalblue", "darkblue" -> if (isDark) Color.parseColor("#64B5F6") else Color.parseColor("#2563EB")
            "green", "seagreen", "limegreen" -> if (isDark) Color.parseColor("#81C784") else Color.parseColor("#15803D")
            "orange", "coral", "orangered" -> Color.parseColor("#EA580C")
            "purple", "indigo" -> if (isDark) Color.parseColor("#CE93D8") else Color.parseColor("#7E22CE")
            "silver", "gray", "grey" -> Color.parseColor("#8C826E")
            "chocolate", "sienna", "burlywood" -> Color.parseColor("#C7933E")
            else -> runCatching { Color.parseColor("#${raw.removePrefix("#")}") }.getOrNull()
        }
    }
}
