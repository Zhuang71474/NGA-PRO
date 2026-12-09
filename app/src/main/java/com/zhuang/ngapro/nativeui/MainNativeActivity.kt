package com.zhuang.ngapro.nativeui

import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.zhuang.ngapro.NgaProApp
import kotlinx.coroutines.launch

class MainNativeActivity : AppCompatActivity() {

    private val tabTitles = listOf("首页", "社区", "消息", "我的")
    private lateinit var viewPager: ViewPager2
    private lateinit var bottomBar: LinearLayout
    private lateinit var divider: View
    private val tabTextViews = mutableListOf<TextView>()
    private var currentTab = 1
    private var initialTabApplied = false
    private var palette: NativePalette = NativeThemeHelper.PARCHMENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NativeThemeHelper.applyHighestRefreshRate(this)
        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt("tab", 1)
            initialTabApplied = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        viewPager = ViewPager2(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            isUserInputEnabled = false
            offscreenPageLimit = 3
            adapter = object : FragmentStateAdapter(this@MainNativeActivity) {
                override fun getItemCount(): Int = 4
                override fun createFragment(position: Int): Fragment = when (position) {
                    0 -> HomeFragment()
                    1 -> CommunityFragment()
                    2 -> MessagesFragment()
                    else -> ProfileFragment()
                }
            }
        }

        divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
        }

        bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, NativeThemeHelper.dp(this@MainNativeActivity, 52f))
        }

        tabTitles.forEachIndexed { idx, label ->
            val tv = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                val outValue = TypedValue()
                theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
                background = ContextCompat.getDrawable(this@MainNativeActivity, outValue.resourceId)
                setOnClickListener {
                    if (currentTab != idx) {
                        NativeThemeHelper.tickHaptic(it)
                        switchToTab(idx)
                    }
                }
            }
            tabTextViews.add(tv)
            bottomBar.addView(tv)
        }

        root.addView(viewPager)
        root.addView(divider)
        root.addView(bottomBar)
        setContentView(root)
        NativeThemeHelper.applyNavigationBarBottomPadding(bottomBar)

        viewPager.setCurrentItem(currentTab, false)
        refreshBottomBarStyle()

        lifecycleScope.launch {
            val repo = (application as NgaProApp).repository
            repo.settingsFlow.collect { s ->
                if (!initialTabApplied) {
                    initialTabApplied = true
                    val target = if (s.defaultStartCommunity) 1 else 0
                    if (currentTab != target) switchToTab(target)
                }
                palette = NativeThemeHelper.paletteFor(this@MainNativeActivity, s.themeMode)
                NativeThemeHelper.styleSystemBars(this@MainNativeActivity, palette)
                root.setBackgroundColor(palette.canvasBg)
                divider.setBackgroundColor(palette.divider)
                bottomBar.setBackgroundColor(palette.bottomBarBg)
                refreshBottomBarStyle()
            }
        }
    }

    fun switchToTab(index: Int) {
        currentTab = index.coerceIn(0, 3)
        viewPager.setCurrentItem(currentTab, false)
        refreshBottomBarStyle()
    }

    private fun refreshBottomBarStyle() {
        tabTextViews.forEachIndexed { idx, tv ->
            val active = idx == currentTab
            tv.setTextColor(if (active) palette.textPrimary else palette.textSecondary)
            tv.textSize = if (active) 16f else 15f
            tv.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", currentTab)
    }
}
