package com.zhuang.ngapro.nativeui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.zhuang.ngapro.NgaProApp
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.ui.components.ImageGalleryOverlay
import com.zhuang.ngapro.ui.screens.composer.ComposerScreen
import com.zhuang.ngapro.ui.screens.login.LoginScreen
import com.zhuang.ngapro.ui.screens.settings.SettingsScreen
import com.zhuang.ngapro.ui.theme.NgaProTheme

/**
 * Hosts secondary PRO utility screens (Login WebView, Composer + Emoticons + Image Upload,
 * PRO Settings/Blocklist/AI Config, and Pinch-Zoom Image Gallery).
 */
class ComposeFeatureActivity : ComponentActivity() {

    companion object {
        fun openLogin(ctx: Context) {
            ctx.startActivity(Intent(ctx, ComposeFeatureActivity::class.java).putExtra("mode", "login"))
        }

        fun openSettings(ctx: Context) {
            ctx.startActivity(Intent(ctx, ComposeFeatureActivity::class.java).putExtra("mode", "settings"))
        }

        fun openComposer(
            ctx: Context,
            fid: Int,
            stid: Int,
            tid: Int,
            pid: Int,
            action: String,
            prefix: String = ""
        ) {
            ctx.startActivity(
                Intent(ctx, ComposeFeatureActivity::class.java).apply {
                    putExtra("mode", "composer")
                    putExtra("fid", fid)
                    putExtra("stid", stid)
                    putExtra("tid", tid)
                    putExtra("pid", pid)
                    putExtra("action", action)
                    putExtra("prefix", prefix)
                }
            )
        }

        fun openGallery(ctx: Context, images: ArrayList<String>, initialIndex: Int) {
            ctx.startActivity(
                Intent(ctx, ComposeFeatureActivity::class.java).apply {
                    putExtra("mode", "gallery")
                    putStringArrayListExtra("images", images)
                    putExtra("index", initialIndex)
                }
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        NativeThemeHelper.applyHighestRefreshRate(this)

        val repo = (application as NgaProApp).repository
        val mode = intent.getStringExtra("mode") ?: "settings"

        setContent {
            val settings by repo.settingsFlow.collectAsState(initial = AppSettings())
            NgaProTheme(themeMode = settings.themeMode) {
                when (mode) {
                    "login" -> LoginScreen(
                        repo = repo,
                        onBack = { finish() },
                        onLoginSuccess = { finish() }
                    )

                    "composer" -> ComposerScreen(
                        repo = repo,
                        fid = intent.getIntExtra("fid", -7),
                        stid = intent.getIntExtra("stid", 0),
                        tid = intent.getIntExtra("tid", 0),
                        pid = intent.getIntExtra("pid", 0),
                        action = intent.getStringExtra("action") ?: "reply",
                        initialPrefix = intent.getStringExtra("prefix").orEmpty(),
                        onBack = { finish() },
                        onSuccess = { finish() }
                    )

                    "gallery" -> ImageGalleryOverlay(
                        images = intent.getStringArrayListExtra("images").orEmpty(),
                        initialIndex = intent.getIntExtra("index", 0),
                        onDismiss = { finish() }
                    )

                    else -> SettingsScreen(
                        repo = repo,
                        onBack = { finish() }
                    )
                }
            }
        }
    }
}
