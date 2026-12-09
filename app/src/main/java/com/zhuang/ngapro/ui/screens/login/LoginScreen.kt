package com.zhuang.ngapro.ui.screens.login

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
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
import com.zhuang.ngapro.ui.theme.LocalNgaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val LOGIN_ENDPOINTS = listOf(
    "bbs.nga.cn" to "https://bbs.nga.cn/nuke.php?__lib=login&__act=account&login",
    "nga.178.com" to "https://nga.178.com/nuke.php?__lib=login&__act=account&login",
    "ngabbs.com" to "https://ngabbs.com/nuke.php?__lib=login&__act=account&login",
    "网页版登录框" to "https://bbs.nga.cn/nuke.php?__lib=login&__act=login_ui"
)

private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 15; V2408A) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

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
    var selectedEndpointIdx by remember { mutableIntStateOf(0) }
    var progress by remember { mutableIntStateOf(0) }
    var capturedOnce by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun scanAllCookies(showNotFoundToast: Boolean = false) {
        if (capturedOnce) return
        val cm = CookieManager.getInstance()
        cm.flush()
        val combined = listOfNotNull(
            webViewRef?.url?.let { cm.getCookie(it) },
            cm.getCookie("https://bbs.nga.cn"),
            cm.getCookie("https://nga.178.com"),
            cm.getCookie("https://ngabbs.com"),
            cm.getCookie("https://account.178.com")
        ).joinToString("; ")

        val uid = Regex("ngaPassportUid=([^;\\s]+)").find(combined)?.groupValues?.get(1).orEmpty()
        val cid = Regex("ngaPassportCid=([^;\\s]+)").find(combined)?.groupValues?.get(1).orEmpty()
        if (uid.isNotBlank() && cid.isNotBlank()) {
            capturedOnce = true
            scope.launch {
                repo.saveAndActivateAccount(uid, cid)
                Toast.makeText(context, "登录成功（UID:$uid）", Toast.LENGTH_SHORT).show()
                onLoginSuccess()
            }
        } else if (showNotFoundToast) {
            Toast.makeText(context, "尚未检测到登录 Cookie，请先完成页面登录", Toast.LENGTH_SHORT).show()
        }
    }

    // Periodically poll WebView cookies because NGA's login dialog succeeds via AJAX/iframe without top-level reload
    LaunchedEffect(selectedTab, capturedOnce) {
        while (selectedTab == 0 && !capturedOnce) {
            delay(1500)
            scanAllCookies(showNotFoundToast = false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.cardBg)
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
            // Quick login endpoint switcher bar (solves gray overlay / blocked domain issues)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("节点:", color = colors.textSecondary, fontSize = 12.sp)
                LOGIN_ENDPOINTS.forEachIndexed { idx, (label, url) ->
                    val active = idx == selectedEndpointIdx
                    Text(
                        text = label,
                        color = if (active) Color(0xFF1A1A1A) else colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.accentGold else colors.railBg)
                            .clickable {
                                selectedEndpointIdx = idx
                                webViewRef?.loadUrl(url)
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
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

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.WHITE)
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        with(this.settings) {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            builtInZoomControls = false
                            setSupportMultipleWindows(false)
                            javaScriptCanOpenWindowsAutomatically = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            userAgentString = MOBILE_CHROME_UA
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }

                            override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                if (!message.isNullOrBlank()) {
                                    Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
                                }
                                result?.confirm()
                                scanAllCookies(showNotFoundToast = false)
                                return true
                            }

                            override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                                result?.confirm()
                                scanAllCookies(showNotFoundToast = false)
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val u = request?.url?.toString() ?: return false
                                if (u.startsWith("http://") || u.startsWith("https://")) {
                                    view?.loadUrl(u)
                                    return true
                                }
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                scanAllCookies(showNotFoundToast = false)
                            }
                        }
                        webViewRef = this
                        loadUrl(LOGIN_ENDPOINTS[selectedEndpointIdx].second)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            var uidInput by remember { mutableStateOf(settings.activeUid) }
            var cidInput by remember { mutableStateOf(settings.activeCid) }
            var rawCookieInput by remember { mutableStateOf("") }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("手动粘贴完整 Cookie（自动识别 UID 与 CID）", color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = rawCookieInput,
                    onValueChange = { text ->
                        rawCookieInput = text
                        Regex("ngaPassportUid=([^;\\s]+)").find(text)?.groupValues?.get(1)?.let { uidInput = it }
                        Regex("ngaPassportCid=([^;\\s]+)").find(text)?.groupValues?.get(1)?.let { cidInput = it }
                    },
                    label = { Text("粘贴 ngaPassportUid=...; ngaPassportCid=...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uidInput,
                    onValueChange = { uidInput = it },
                    label = { Text("ngaPassportUid") },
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
                        if (uidInput.isBlank() || cidInput.isBlank()) {
                            Toast.makeText(context, "请填写完整的 UID 和 CID", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        scope.launch {
                            repo.saveAndActivateAccount(uidInput.trim(), cidInput.trim())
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
