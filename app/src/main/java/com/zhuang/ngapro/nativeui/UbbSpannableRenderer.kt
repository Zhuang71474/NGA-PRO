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

    private val emoticonBitmapCache = LruCache<String, Bitmap>(160)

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
        container.removeAllViews()
        val ctx = container.context
        val gap = NativeThemeHelper.dp(ctx, 8f)

        blocks.forEachIndexed { idx, block ->
            val view = buildBlockView(
                ctx = ctx,
                block = block,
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
                if (idx > 0) topMargin = gap
            }
            container.addView(view, lp)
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
                TextView(ctx).apply {
                    textSize = fontSizeSp.toFloat()
                    setTextColor(palette.textPrimary)
                    setLineSpacing(NativeThemeHelper.dp(ctx, 4f).toFloat(), 1.15f)
                    val ssb = buildSpannable(ctx, block.inlines, palette, fontSizeSp, onLinkClick, onTopicClick)
                    text = ssb
                    if (block.inlines.any { it is UbbInline.Link || it is UbbInline.TopicRef }) {
                        movementMethod = LinkMovementMethod.getInstance()
                        highlightColor = Color.TRANSPARENT
                    }
                }
            }

            is UbbBlock.Quote -> {
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    background = NativeThemeHelper.roundedBg(palette.quoteBg, 8f, ctx, palette.divider, 0.7f)
                    val padH = NativeThemeHelper.dp(ctx, 10f)
                    val padV = NativeThemeHelper.dp(ctx, 8f)
                    setPadding(padH, padV, padH, padV)
                    renderInto(
                        container = this,
                        blocks = block.children,
                        palette = palette,
                        fontSizeSp = (fontSizeSp - 2).coerceAtLeast(13),
                        showImages = showImages,
                        onImageClick = onImageClick,
                        onLinkClick = onLinkClick,
                        onTopicClick = onTopicClick
                    )
                }
            }

            is UbbBlock.Collapse -> {
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    background = NativeThemeHelper.roundedBg(palette.quoteBg, 8f, ctx, palette.divider, 0.7f)
                    val contentBox = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        visibility = View.GONE
                        val pad = NativeThemeHelper.dp(ctx, 10f)
                        setPadding(pad, 0, pad, pad)
                    }
                    var rendered = false
                    val header = TextView(ctx).apply {
                        text = "▸ 折叠：${block.title}"
                        textSize = 13f
                        setTextColor(palette.authorGold)
                        setTypeface(null, Typeface.BOLD)
                        val padH = NativeThemeHelper.dp(ctx, 12f)
                        val padV = NativeThemeHelper.dp(ctx, 9f)
                        setPadding(padH, padV, padH, padV)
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
                                text = "▾ 收起：${block.title}"
                            } else {
                                contentBox.visibility = View.GONE
                                text = "▸ 折叠：${block.title}"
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
                    ImageView(ctx).apply {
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
                            .transition(DrawableTransitionOptions.withCrossFade(180))
                            .into(this)
                    }
                } else {
                    TextView(ctx).apply {
                        text = "🖼 省流模式：点击查看大图"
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
