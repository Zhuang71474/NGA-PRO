package com.zhuang.ngapro.nativeui

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.network.NgaJsonCleaner

class TopicListAdapter(
    private val showBoardHeader: Boolean,
    private val onClick: (TopicItem) -> Unit,
    private val onBoardClick: ((TopicItem) -> Unit)? = null
) : ListAdapter<TopicItem, TopicListAdapter.VH>(DIFF) {

    var palette: NativePalette = NativeThemeHelper.PARCHMENT
        set(value) {
            if (field != value) {
                field = value
                notifyDataSetChanged()
            }
        }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<TopicItem>() {
            override fun areItemsTheSame(oldItem: TopicItem, newItem: TopicItem) =
                oldItem.tid == newItem.tid && oldItem.pid == newItem.pid

            override fun areContentsTheSame(oldItem: TopicItem, newItem: TopicItem) = oldItem == newItem
        }
    }

    class VH(
        val root: LinearLayout,
        val boardRow: LinearLayout,
        val boardIcon: ImageView,
        val boardName: TextView,
        val timeTop: TextView,
        val titleTv: TextView,
        val authorTv: TextView,
        val metaRightTv: TextView,
        val divider: View
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            // Native Android instant ripple highlight on tap!
            foreground = resolveSelectableForeground(ctx)
        }

        val contentBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val padH = NativeThemeHelper.dp(ctx, 16f)
            val padV = NativeThemeHelper.dp(ctx, 14f)
            setPadding(padH, padV, padH, padV)
        }

        val boardRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = if (showBoardHeader) View.VISIBLE else View.GONE
            setPadding(0, 0, 0, NativeThemeHelper.dp(ctx, 6f))
        }
        val boardIcon = ImageView(ctx).apply {
            val sz = NativeThemeHelper.dp(ctx, 20f)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
        }
        val boardName = TextView(ctx).apply {
            textSize = 12.5f
            typeface = NativeThemeHelper.FONT_MEDIUM
            includeFontPadding = false
            setPadding(NativeThemeHelper.dp(ctx, 6f), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val timeTop = TextView(ctx).apply {
            textSize = 11.5f
            includeFontPadding = false
        }
        boardRow.addView(boardIcon)
        boardRow.addView(boardName)
        boardRow.addView(timeTop)

        val titleTv = TextView(ctx).apply {
            textSize = 16f
            typeface = NativeThemeHelper.FONT_REGULAR
            letterSpacing = 0.015f
            includeFontPadding = false
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(NativeThemeHelper.dp(ctx, 4.5f).toFloat(), 1.14f)
        }

        val metaRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, NativeThemeHelper.dp(ctx, 10f), 0, 0)
        }
        val authorTv = TextView(ctx).apply {
            textSize = 12f
            letterSpacing = 0.01f
            includeFontPadding = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val metaRightTv = TextView(ctx).apply {
            textSize = 12f
            letterSpacing = 0.01f
            includeFontPadding = false
            maxLines = 1
        }
        metaRow.addView(authorTv)
        metaRow.addView(metaRightTv)

        contentBox.addView(boardRow)
        contentBox.addView(titleTv)
        contentBox.addView(metaRow)

        val divider = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
        }

        root.addView(contentBox)
        root.addView(divider)

        return VH(root, boardRow, boardIcon, boardName, timeTop, titleTv, authorTv, metaRightTv, divider)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val p = palette
        holder.root.setBackgroundColor(p.cardBg)
        holder.divider.setBackgroundColor(p.divider)

        val timeStr = NgaJsonCleaner.formatRelativeTime(item.lastPost.takeIf { it > 0 } ?: item.postDate)

        if (showBoardHeader) {
            holder.boardRow.visibility = View.VISIBLE
            holder.boardName.text = item.boardName.ifBlank { "网事杂谈" }
            holder.boardName.setTextColor(p.textSecondary)
            holder.timeTop.text = timeStr
            holder.timeTop.setTextColor(p.textSecondary)
            BoardIconLoader.load(holder.boardIcon, fid = item.fid, circle = true)
            holder.boardRow.setOnClickListener {
                onBoardClick?.invoke(item) ?: onClick(item)
            }
            holder.metaRightTv.text = "${item.replies}回复"
        } else {
            holder.boardRow.visibility = View.GONE
            holder.metaRightTv.text = "$timeStr · ${item.replies}回复"
        }

        holder.titleTv.text = item.subject
        holder.titleTv.setTextColor(item.titleColorHex?.toInt() ?: p.textPrimary)
        holder.titleTv.setTypeface(null, if (item.isPinned) Typeface.BOLD else Typeface.NORMAL)

        holder.authorTv.text = item.author
        holder.authorTv.setTextColor(p.textSecondary)
        holder.metaRightTv.setTextColor(p.textSecondary)

        holder.root.setOnClickListener {
            onClick(item)
        }
    }

    private fun resolveSelectableForeground(ctx: Context): android.graphics.drawable.Drawable? {
        val outValue = TypedValue()
        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
        return androidx.core.content.ContextCompat.getDrawable(ctx, outValue.resourceId)
    }
}
