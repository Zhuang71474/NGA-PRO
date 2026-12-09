package com.zhuang.ngapro.nativeui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsetsController
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.zhuang.ngapro.R
import com.zhuang.ngapro.core.data.model.ThemeMode

data class NativePalette(
    val isDark: Boolean,
    val topBarBg: Int,
    val topBarContent: Int,
    val topBarMuted: Int,
    val canvasBg: Int,
    val cardBg: Int,
    val railBg: Int,
    val quoteBg: Int,
    val divider: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val authorGold: Int,
    val accentGold: Int,
    val stickyRed: Int,
    val fabBg: Int,
    val fabIcon: Int,
    val bottomBarBg: Int,
    val statsCardBg: Int
)

object NativeThemeHelper {

    val FONT_REGULAR: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    val FONT_MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    val PARCHMENT = NativePalette(
        isDark = false,
        topBarBg = Color.parseColor("#1A1A1A"),
        topBarContent = Color.parseColor("#FFFFFF"),
        topBarMuted = Color.parseColor("#A0A0A0"),
        canvasBg = Color.parseColor("#F5EED8"),
        cardBg = Color.parseColor("#FFF9E8"),
        railBg = Color.parseColor("#EFE6CC"),
        quoteBg = Color.parseColor("#F1E8CE"),
        divider = Color.parseColor("#EAE0C5"),
        textPrimary = Color.parseColor("#2D2924"),
        textSecondary = Color.parseColor("#978E7A"),
        authorGold = Color.parseColor("#C99546"),
        accentGold = Color.parseColor("#E5A93C"),
        stickyRed = Color.parseColor("#C84333"),
        fabBg = Color.parseColor("#1B1B1B"),
        fabIcon = Color.parseColor("#E5A93C"),
        bottomBarBg = Color.parseColor("#F6EFE0"),
        statsCardBg = Color.parseColor("#262626")
    )

    val AMOLED_DARK = NativePalette(
        isDark = true,
        topBarBg = Color.parseColor("#0A0A0A"),
        topBarContent = Color.parseColor("#F3ECE0"),
        topBarMuted = Color.parseColor("#8C8C8C"),
        canvasBg = Color.parseColor("#000000"),
        cardBg = Color.parseColor("#121212"),
        railBg = Color.parseColor("#0D0D0D"),
        quoteBg = Color.parseColor("#1C1B18"),
        divider = Color.parseColor("#242424"),
        textPrimary = Color.parseColor("#EAE2D0"),
        textSecondary = Color.parseColor("#8E8778"),
        authorGold = Color.parseColor("#E5B153"),
        accentGold = Color.parseColor("#E5A93C"),
        stickyRed = Color.parseColor("#E56455"),
        fabBg = Color.parseColor("#222222"),
        fabIcon = Color.parseColor("#E5A93C"),
        bottomBarBg = Color.parseColor("#0D0D0D"),
        statsCardBg = Color.parseColor("#1B1B1B")
    )

    fun paletteFor(context: Context, mode: ThemeMode): NativePalette {
        val useDark = when (mode) {
            ThemeMode.PARCHMENT -> false
            ThemeMode.AMOLED_DARK -> true
            ThemeMode.SYSTEM -> {
                val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }
        return if (useDark) AMOLED_DARK else PARCHMENT
    }

    fun applyHighestRefreshRate(activity: Activity) {
        runCatching {
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            } ?: return
            val currentMode = currentDisplay.mode
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return
            val params = activity.window.attributes
            params.preferredDisplayModeId = bestMode.modeId
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                params.preferredRefreshRate = bestMode.refreshRate
            }
            activity.window.attributes = params
        }
    }

    fun styleSystemBars(activity: Activity, palette: NativePalette) {
        activity.window.statusBarColor = palette.topBarBg
        activity.window.navigationBarColor = palette.bottomBarBg
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = activity.window.insetsController
            controller?.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS)
            val navFlag = if (palette.isDark) 0 else WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            controller?.setSystemBarsAppearance(navFlag, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
        }
    }

    fun roundedBg(color: Int, radiusDp: Float, context: Context, strokeColor: Int? = null, strokeWidthDp: Float = 0f): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(context, radiusDp).toFloat()
            if (strokeColor != null && strokeWidthDp > 0f) {
                setStroke(dp(context, strokeWidthDp), strokeColor)
            }
        }
    }

    fun dp(context: Context, value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()

    fun tickHaptic(view: View) {
        runCatching {
            val flag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(flag)
        }
    }

    fun applyStatusBarTopPadding(view: View) {
        val baseTop = view.paddingTop
        val baseHeight = view.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.setPadding(v.paddingLeft, baseTop + top, v.paddingRight, v.paddingBottom)
            if (baseHeight > 0) {
                v.layoutParams = v.layoutParams?.apply { height = baseHeight + top }
            }
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }

    fun applyNavigationBarBottomPadding(view: View) {
        val baseBottom = view.paddingBottom
        val baseHeight = view.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, baseBottom + bottom)
            if (baseHeight > 0) {
                v.layoutParams = v.layoutParams?.apply { height = baseHeight + bottom }
            }
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }

    fun applyNavigationBarBottomMargin(view: View) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val baseBottom = lp.bottomMargin
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            (v.layoutParams as? ViewGroup.MarginLayoutParams)?.let { mlp ->
                mlp.bottomMargin = baseBottom + bottom
                v.layoutParams = mlp
            }
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }

    /**
     * Prevents ViewPager2 from hijacking vertical scrolling on slight diagonal thumb movement.
     */
    fun reduceViewPager2Sensitivity(pager: androidx.viewpager2.widget.ViewPager2, factor: Float = 2.4f) {
        runCatching {
            val rvField = androidx.viewpager2.widget.ViewPager2::class.java.getDeclaredField("mRecyclerView")
            rvField.isAccessible = true
            val rv = rvField.get(pager) as androidx.recyclerview.widget.RecyclerView
            val slopField = androidx.recyclerview.widget.RecyclerView::class.java.getDeclaredField("mTouchSlop")
            slopField.isAccessible = true
            val currentSlop = slopField.get(rv) as Int
            slopField.set(rv, (currentSlop * factor).toInt())
        }
    }

    fun applySnappySlideTransition(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                R.anim.slide_in_right,
                R.anim.slide_out_left_parallax
            )
            activity.overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                R.anim.slide_in_left_parallax,
                R.anim.slide_out_right
            )
        }
    }

    fun applyRipple(view: View, borderless: Boolean = false) {
        val outValue = TypedValue()
        val attr = if (borderless) android.R.attr.selectableItemBackgroundBorderless else android.R.attr.selectableItemBackground
        if (view.context.theme.resolveAttribute(attr, outValue, true)) {
            view.foreground = androidx.core.content.ContextCompat.getDrawable(view.context, outValue.resourceId)
        }
    }
}
