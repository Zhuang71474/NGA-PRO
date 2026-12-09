package com.zhuang.ngapro.nativeui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.bumptech.glide.load.resource.bitmap.FitCenter
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.zhuang.ngapro.core.data.model.BoardInfo
import kotlin.math.abs

/**
 * Loads official NGA board icons with 3-tier priority:
 * 1) Bundled offline assets (`assets/board_icons/p{fid}.png` or `p_{abs(fid)}.png`) — 0ms instant load.
 * 2) Current NGA CDN (`https://img4.nga.cn/ngabbs/nga_classic/f/app/{id}.png` / `ficon/{stid}v.png`).
 * 3) Official NGA paw fallback (`assets/board_icons/default_board_icon.png`).
 */
object BoardIconLoader {

    private const val ASSET_DIR = "board_icons"
    private const val DEFAULT_ICON_ASSET = "default_board_icon.png"

    @Volatile
    private var bundledFiles: Set<String>? = null

    @Volatile
    private var defaultDrawableCache: Drawable? = null

    private fun getBundledFiles(ctx: Context): Set<String> {
        bundledFiles?.let { return it }
        return synchronized(this) {
            bundledFiles ?: (runCatching { ctx.assets.list(ASSET_DIR)?.toSet() }.getOrNull() ?: emptySet())
                .also { bundledFiles = it }
        }
    }

    fun getDefaultPawDrawable(ctx: Context): Drawable? {
        defaultDrawableCache?.let { return it }
        return synchronized(this) {
            defaultDrawableCache ?: runCatching {
                ctx.assets.open("$ASSET_DIR/$DEFAULT_ICON_ASSET").use { stream ->
                    BitmapDrawable(ctx.resources, BitmapFactory.decodeStream(stream))
                }
            }.getOrNull()?.also { defaultDrawableCache = it }
        }
    }

    private fun assetFileNameFor(id: Int): String =
        if (id > 0) "p$id.png" else "p_${abs(id)}.png"

    fun resolveLocalAssetUri(ctx: Context, fid: Int, stid: Int = 0, iconId: Int = fid): String? {
        if (stid != 0) return null
        val files = getBundledFiles(ctx)
        val byIcon = assetFileNameFor(iconId)
        if (byIcon in files) return "file:///android_asset/$ASSET_DIR/$byIcon"
        val byFid = assetFileNameFor(fid)
        if (byFid in files) return "file:///android_asset/$ASSET_DIR/$byFid"
        return null
    }

    fun resolveRemoteUrl(fid: Int, stid: Int = 0, iconId: Int = fid): String =
        if (stid != 0) {
            "https://img4.nga.cn/proxy/cache_attach/ficon/${stid}v.png"
        } else {
            "https://img4.nga.cn/ngabbs/nga_classic/f/app/${iconId}.png"
        }

    fun load(
        imageView: ImageView,
        board: BoardInfo,
        circle: Boolean = false,
        cornerRadiusDp: Float = 10f
    ) {
        load(imageView, fid = board.fid, stid = board.stid, iconId = board.iconId, circle = circle, cornerRadiusDp = cornerRadiusDp)
    }

    fun load(
        imageView: ImageView,
        fid: Int,
        stid: Int = 0,
        iconId: Int = fid,
        circle: Boolean = false,
        cornerRadiusDp: Float = 10f
    ) {
        val ctx = imageView.context
        val localUri = resolveLocalAssetUri(ctx, fid, stid, iconId)
        val model: Any = localUri ?: resolveRemoteUrl(fid, stid, iconId)
        val fallback = getDefaultPawDrawable(ctx)

        val request = Glide.with(imageView)
            .load(model)
            .let { req ->
                if (fallback != null) req.placeholder(fallback).error(fallback) else req
            }

        if (circle) {
            request.transform(CircleCrop()).into(imageView)
        } else if (cornerRadiusDp > 0f) {
            request.transform(FitCenter(), RoundedCorners(NativeThemeHelper.dp(ctx, cornerRadiusDp))).into(imageView)
        } else {
            request.transform(CenterCrop()).into(imageView)
        }
    }

    fun loadDefaultPaw(imageView: ImageView) {
        val ctx = imageView.context
        Glide.with(imageView)
            .load("file:///android_asset/$ASSET_DIR/$DEFAULT_ICON_ASSET")
            .transform(FitCenter())
            .into(imageView)
    }
}
