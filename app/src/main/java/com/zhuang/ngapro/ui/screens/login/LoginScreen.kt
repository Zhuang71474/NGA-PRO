package com.zhuang.ngapro.ui.screens.login

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.repo.NgaRepository
import com.zhuang.ngapro.core.network.PassportCookieParser
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class LoginModeOption(
    val label: String,
    val url: String,
    val autoExpandPassword: Boolean
)

private val LOGIN_MODES = listOf(
    LoginModeOption(
        label = "账号密码",
        url = "https://bbs.nga.cn/nuke.php?__lib=login&__act=account&login",
        autoExpandPassword = true
    ),
    LoginModeOption(
        label = "扫码登录",
        url = "https://bbs.nga.cn/nuke.php?__lib=login&__act=account&qrlogin",
        autoExpandPassword = false
    ),
    LoginModeOption(
        label = "直连表单",
        url = "https://bbs.nga.cn/nuke/account_copy.html?login",
        autoExpandPassword = true
    ),
    LoginModeOption(
        label = "178备用",
        url = "https://nga.178.com/nuke.php?__lib=login&__act=account&login",
        autoExpandPassword = true
    )
)

private val COOKIE_SYNC_ORIGINS = listOf(
    "https://bbs.nga.cn",
    "https://nga.178.com",
    "https://ngabbs.com",
    "https://img.nga.cn",
    "https://img4.nga.cn",
    "https://img.nga.178.com",
    "https://img8.nga.cn"
)

/**
 * NGA's outer login wrapper renders a solid #808080 gray page containing `<iframe id="iff" src="/nuke/account_copy.html">`.
 * On mobile high-DPI WebView, `#iff` can collapse or sit off-screen behind the gray backdrop unless explicitly fitted.
 */
private const val FIT_LOGIN_PAGE_JS = """
(() => {
    try {
        let vp = document.querySelector('meta[name="viewport"]');
        if (!vp) {
            vp = document.createElement('meta');
            vp.name = 'viewport';
            document.head.appendChild(vp);
        }
        vp.content = 'width=device-width, initial-scale=1.0, maximum-scale=2.0';
        if (!document.getElementById('ngapro-login-fix')) {
            const style = document.createElement('style');
            style.id = 'ngapro-login-fix';
            style.textContent = `
                html, body {
                    width: 100% !important;
                    min-height: 100% !important;
                    height: var(--ngapro-vh, 100vh) !important;
                    margin: 0 !important;
                    padding: 0 !important;
                    background: #FFF8E7 !important;
                    overflow-x: hidden !important;
                }
                #iff {
                    display: block !important;
                    position: relative !important;
                    left: 0 !important;
                    top: 0 !important;
                    width: min(100%, 520px) !important;
                    height: var(--ngapro-vh, 100vh) !important;
                    margin: 0 auto !important;
                    border: 0 !important;
                    visibility: visible !important;
                    opacity: 1 !important;
                    background: #FFFFFF !important;
                }
            `;
            document.head.appendChild(style);
            const syncVh = () => document.documentElement.style.setProperty(
                '--ngapro-vh', Math.max(320, window.innerHeight) + 'px'
            );
            syncVh();
            window.addEventListener('resize', syncVh, { passive: true });
        }
    } catch (e) {}
})();
"""

private fun autoShowPasswordForm(view: WebView, attempt: Int = 0) {
    if (attempt >= 35 || !view.isAttachedToWindow) return
    val js = """
        (() => {
            try {
                const frame = document.querySelector('#iff');
                const targetDoc = frame ? frame.contentDocument : document;
                const targetWin = frame ? frame.contentWindow : window;
                if (!targetDoc) return 'wait';
                if (targetDoc.querySelector('input[type=password]')) return 'done';
                const links = Array.from(targetDoc.querySelectorAll('a, button, span'));
                const pwdBtn = links.find(el => {
                    const t = (el.textContent || '').trim();
                    return t === '使用密码登录' || t === '密码登录' || t === '账号密码登录';
                });
                if (pwdBtn) {
                    pwdBtn.click();
                    if (!targetDoc.querySelector('input[type=password]') && targetWin && typeof targetWin._loginUI === 'function') {
                        targetWin._loginUI();
                    }
                    return targetDoc.querySelector('input[type=password]') ? 'done' : 'wait';
                }
                return 'wait';
            } catch (e) {
                return 'err';
            }
        })()
    """.trimIndent()
    view.evaluateJavascript(js) { raw ->
        val res = raw?.trim('"').orEmpty()
        if (res != "done" && res != "err") {
            view.postDelayed({ autoShowPasswordForm(view, attempt + 1) }, 350L)
        }
    }
}

private fun syncPassportCookiesToWebView(uid: String, cid: String) {
    val cm = CookieManager.getInstance()
    cm.setAcceptCookie(true)
    cm.setCookie("https://bbs.nga.cn", "ngaPassportUid=$uid; Domain=.nga.cn; Path=/; Secure")
    cm.setCookie("https://bbs.nga.cn", "ngaPassportCid=$cid; Domain=.nga.cn; Path=/; Secure")
    COOKIE_SYNC_ORIGINS.forEach { origin ->
        cm.setCookie(origin, "ngaPassportUid=$uid; Path=/; Secure")
        cm.setCookie(origin, "ngaPassportCid=$cid; Path=/; Secure")
    }
    runCatching { cm.flush() }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(
    repo: NgaRepository,
    onBack: () -> Unit,
    onLoginSuccess: () -> Unit
) {
    val colors = LocalNgaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by repo.settingsFlow.collectAsState(initial = AppSettings())
    val savedAccounts by repo.savedAccountsFlow.collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) } // 0: 网页登录, 1: Cookie / 多账号
    var selectedModeIdx by remember { mutableIntStateOf(0) }
    var reloadSeq by remember { mutableIntStateOf(0) }
    var progress by remember { mutableIntStateOf(0) }
    var webError by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var capturedOnce by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val activeMode = LOGIN_MODES[selectedModeIdx]

    BackHandler(enabled = selectedTab == 0 && canGoBack) {
        webViewRef?.goBack()
    }

    fun scanAllCookies(showNotFoundToast: Boolean = false) {
        if (capturedOnce) return
        val cm = CookieManager.getInstance()
        runCatching { cm.flush() }
        val creds = PassportCookieParser.parse(
            webViewRef?.url?.let { cm.getCookie(it) },
            cm.getCookie("https://bbs.nga.cn"),
            cm.getCookie("https://nga.178.com"),
            cm.getCookie("https://ngabbs.com"),
            cm.getCookie("https://account.178.com"),
            cm.getCookie("https://passport.178.com")
        )
        if (creds.isValid) {
            capturedOnce = true
            syncPassportCookiesToWebView(creds.uid, creds.cid)
            scope.launch {
                repo.saveAndActivateAccount(creds.uid, creds.cid)
                Toast.makeText(context, "登录成功（UID:${creds.uid}）", Toast.LENGTH_SHORT).show()
                onLoginSuccess()
            }
        } else if (showNotFoundToast) {
            Toast.makeText(context, "尚未检测到有效登录 Cookie，请先完成页面登录", Toast.LENGTH_SHORT).show()
        }
    }

    // Poll cookies because NGA's login iframe completes via AJAX without top-level page reload
    LaunchedEffect(selectedTab, capturedOnce) {
        while (selectedTab == 0 && !capturedOnce) {
            delay(800)
            scanAllCookies(showNotFoundToast = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.cardBg)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.topBarBg)
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            Text(
                text = "账号登录与切换",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (selectedTab == 0) {
                IconButton(onClick = {
                    webError = null
                    reloadSeq++
                }) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = Color.White)
                }
                TextButton(onClick = { scanAllCookies(showNotFoundToast = true) }) {
                    Text("读取登录", color = colors.accentGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = colors.railBg,
            contentColor = colors.textPrimary
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("网页登录（推荐）") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Cookie / 多账号") })
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("方式:", color = colors.textSecondary, fontSize = 12.sp)
                LOGIN_MODES.forEachIndexed { idx, mode ->
                    val active = idx == selectedModeIdx
                    Text(
                        text = mode.label,
                        color = if (active) Color(0xFF1A1A1A) else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.accentGold else colors.railBg)
                            .clickable {
                                selectedModeIdx = idx
                                webError = null
                                reloadSeq++
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }

            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = colors.accentGold,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                key(activeMode.url, reloadSeq) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(android.graphics.Color.WHITE)
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                with(this.settings) {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    setSupportZoom(true)
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    setSupportMultipleWindows(false)
                                    javaScriptCanOpenWindowsAutomatically = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }

                                    override fun onJsAlert(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        result: JsResult?
                                    ): Boolean {
                                        if (!message.isNullOrBlank()) {
                                            Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
                                        }
                                        result?.confirm()
                                        scanAllCookies(showNotFoundToast = false)
                                        return true
                                    }

                                    override fun onJsConfirm(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        result: JsResult?
                                    ): Boolean {
                                        result?.confirm()
                                        scanAllCookies(showNotFoundToast = false)
                                        return true
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        if (request == null) return false
                                        // Never intercept subframes (such as #iff / account_copy.html or Tencent Captcha)
                                        if (!request.isForMainFrame) return false
                                        val scheme = request.url?.scheme?.lowercase().orEmpty()
                                        // Return false so Chromium handles http/https natively (preserving POST/Referer/redirects)
                                        return scheme != "http" && scheme != "https"
                                    }

                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?
                                    ) {
                                        webError = null
                                        canGoBack = view?.canGoBack() == true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        canGoBack = view?.canGoBack() == true
                                        if (view != null) {
                                            view.evaluateJavascript(FIT_LOGIN_PAGE_JS, null)
                                            if (activeMode.autoExpandPassword) {
                                                autoShowPasswordForm(view)
                                            }
                                        }
                                        scanAllCookies(showNotFoundToast = false)
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        val isMainOrLoginFrame = request?.isForMainFrame == true ||
                                            request?.url?.path?.contains("account_copy.html") == true
                                        if (isMainOrLoginFrame) {
                                            webError = "登录页加载失败（${error?.errorCode ?: -1}）：${error?.description ?: "网络异常"}"
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?
                                    ) {
                                        val isMainOrLoginFrame = request?.isForMainFrame == true ||
                                            request?.url?.path?.contains("account_copy.html") == true
                                        if (isMainOrLoginFrame && (errorResponse?.statusCode ?: 200) >= 400) {
                                            webError = "登录页返回 HTTP ${errorResponse?.statusCode}，请切换上方「直连表单」或「178备用」"
                                        }
                                    }
                                }
                                webViewRef = this
                                loadUrl(activeMode.url)
                            }
                        },
                        onRelease = { view ->
                            if (webViewRef === view) webViewRef = null
                            view.stopLoading()
                            view.onPause()
                            view.removeAllViews()
                            (view.parent as? ViewGroup)?.removeView(view)
                            view.destroy()
                        }
                    )
                }

                webError?.let { err ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.cardBg)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(err, color = colors.textPrimary, fontSize = 14.sp)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    webError = null
                                    reloadSeq++
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentGold)
                            ) {
                                Text("重试", color = Color(0xFF1A1A1A), fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    selectedModeIdx = (selectedModeIdx + 1) % LOGIN_MODES.size
                                    webError = null
                                    reloadSeq++
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.railBg)
                            ) {
                                Text("切换登录方式", color = colors.textPrimary)
                            }
                        }
                    }
                }
            }
        } else {
            var uidInput by remember { mutableStateOf(settings.activeUid) }
            var cidInput by remember { mutableStateOf(settings.activeCid) }
            var rawCookieInput by remember { mutableStateOf("") }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("手动粘贴完整 Cookie（自动识别 UID 与 CID）", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = rawCookieInput,
                    onValueChange = { text ->
                        rawCookieInput = text
                        val parsed = PassportCookieParser.parse(text)
                        if (parsed.uid.isNotBlank()) uidInput = parsed.uid
                        if (parsed.cid.isNotBlank()) cidInput = parsed.cid
                    },
                    label = { Text("粘贴 ngaPassportUid=...; ngaPassportCid=...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uidInput,
                    onValueChange = { uidInput = it },
                    label = { Text("ngaPassportUid（纯数字）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cidInput,
                    onValueChange = { cidInput = it },
                    label = { Text("ngaPassportCid") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val u = uidInput.trim()
                        val c = cidInput.trim()
                        if (!PassportCookieParser.isValidUid(u) || c.isBlank()) {
                            Toast.makeText(context, "请填写有效的数字 UID 和 CID", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        syncPassportCookiesToWebView(u, c)
                        scope.launch {
                            repo.saveAndActivateAccount(u, c)
                            Toast.makeText(context, "账号保存并登录成功", Toast.LENGTH_SHORT).show()
                            onLoginSuccess()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存并登录", color = colors.topBarBg, fontWeight = FontWeight.Bold)
                }

                if (savedAccounts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = colors.divider)
                    Text("已保存账号（点击切换）", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    savedAccounts.forEach { acc ->
                        val active = acc.uid == settings.activeUid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.accentGold.copy(alpha = 0.16f) else colors.railBg)
                                .clickable {
                                    syncPassportCookiesToWebView(acc.uid, acc.cid)
                                    scope.launch {
                                        repo.switchAccount(acc)
                                        Toast.makeText(context, "已切换至 ${acc.username}", Toast.LENGTH_SHORT).show()
                                        onLoginSuccess()
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${acc.username}${if (active) "（当前）" else ""}",
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text("UID: ${acc.uid}", color = colors.textSecondary, fontSize = 12.sp)
                            }
                            IconButton(onClick = { scope.launch { repo.removeAccount(acc.uid) } }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "移除", tint = colors.stickyRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
