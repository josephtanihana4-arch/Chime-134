package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.blocker.WebBlockFilter
import com.example.cloud.HabitCategory
import com.example.security.VaultSecurityConfig
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.DeepVaultNavy
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SovereignGold
import java.net.URLEncoder

private const val GOOGLE_HOME_URL = "https://www.google.com"

private const val LOGIN_HABIT_DETECTOR_JS = """
(function() {
  try {
    function inspectDom() {
      var pwd = document.querySelector('input[type="password"], input[autocomplete*="current-password"], input[autocomplete*="username"], input[name*="pass" i], input[name*="pin" i]');
      var hasPwd = pwd !== null;
      var title = document.title || '';
      var bodyText = (document.body && document.body.innerText) ? document.body.innerText.slice(0, 1200) : '';
      if (window.VaultHabitBridge && typeof window.VaultHabitBridge.onDomInspected === 'function') {
        window.VaultHabitBridge.onDomInspected(window.location.href || '', title, bodyText, hasPwd);
      }
    }
    inspectDom();
    setTimeout(inspectDom, 550);
    setTimeout(inspectDom, 1500);
    if (!window.__vaultHabitHooked) {
      window.__vaultHabitHooked = true;
      document.addEventListener('focusin', function(e) {
        if (e && e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'FORM')) {
          setTimeout(inspectDom, 150);
        }
      }, true);
      document.addEventListener('submit', function() {
        inspectDom();
      }, true);
      if (typeof MutationObserver !== 'undefined' && document.body) {
        var timer = null;
        var observer = new MutationObserver(function() {
          if (timer) clearTimeout(timer);
          timer = setTimeout(inspectDom, 350);
        });
        observer.observe(document.body, { childList: true, subtree: true });
      }
    }
  } catch (err) {}
})();
"""

private class VaultLoginHabitBridge(
    private val onDomSignals: (url: String, title: String, bodySample: String, hasPasswordInput: Boolean) -> Unit
) {
    @JavascriptInterface
    fun onDomInspected(url: String?, title: String?, bodySample: String?, hasPasswordInput: Boolean) {
        onDomSignals(
            url.orEmpty(),
            title.orEmpty(),
            bodySample.orEmpty(),
            hasPasswordInput
        )
    }
}

private data class SearchBlockAlert(
    val title: String,
    val target: String,
    val detail: String,
    val isSearchQuery: Boolean
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SafeGoogleSearchScreen(
    config: VaultSecurityConfig,
    initialUrl: String? = null,
    onBlockedAttempt: (
        targetLabel: String,
        url: String,
        isSearchQuery: Boolean,
        shouldAutoLearn: Boolean,
        habitCategory: HabitCategory
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val currentConfig by rememberUpdatedState(config)
    val currentOnBlocked by rememberUpdatedState(onBlockedAttempt)

    var searchInput by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf(GOOGLE_HOME_URL) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var blockAlert by remember { mutableStateOf<SearchBlockAlert?>(null) }
    var lastHandledBlockedKey by remember { mutableStateOf("") }

    fun evaluateUrlBlock(rawUrl: String): SearchBlockAlert? {
        val cfg = currentConfig
        val isShieldArmed = cfg.isProtectionActive ||
            cfg.hasActiveTwoYearLock ||
            cfg.isUnlockForbiddenInTwoYearUnit
        if (!isShieldArmed) return null

        val allRules = cfg.customBlockedUrls + cfg.learnedBankPortals
        val blocked = WebBlockFilter.isBlockedUrl(
            url = rawUrl,
            blockAiStudio = cfg.isAiStudioWebBlockerEnabled,
            blockOnlineAndPrepaidBanks = cfg.isOnlineBankingWebBlockerEnabled,
            customBlockedUrls = allRules,
            learnedHabitTerms = cfg.learnedHabitTerms
        )
        if (!blocked) return null

        val searchQuery = WebBlockFilter.extractSearchQueryFromUrl(rawUrl)
        val host = WebBlockFilter.extractHostFromUrl(rawUrl)
        return if (searchQuery != null) {
            SearchBlockAlert(
                title = "Forbidden Bank Search Blocked",
                target = searchQuery,
                detail = "VaultLock's built-in Google Search Engine detected a forbidden bank, prepaid card, or Yahoo Mail search query and blocked it.",
                isSearchQuery = true
            )
        } else {
            SearchBlockAlert(
                title = "Forbidden Banking Website Blocked",
                target = host.ifBlank { rawUrl },
                detail = "VaultLock blocked navigation to this banking, prepaid, or restricted site and learned the portal.",
                isSearchQuery = false
            )
        }
    }

    val webView = remember(context) {
        WebView(context).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            addJavascriptInterface(
                VaultLoginHabitBridge { inspectedUrl, title, bodySample, hasPasswordInput ->
                    post {
                        val activeUrl = inspectedUrl.ifBlank { url ?: currentUrl }
                        val cfg = currentConfig
                        val isShieldArmed = cfg.isProtectionActive ||
                            cfg.hasActiveTwoYearLock ||
                            cfg.isUnlockForbiddenInTwoYearUnit
                        if (!isShieldArmed || !cfg.isOnlineBankingWebBlockerEnabled) return@post

                        val urlAlert = evaluateUrlBlock(activeUrl)
                        val domSignal = WebBlockFilter.analyzeWebPageDomSignals(
                            url = activeUrl,
                            title = title,
                            bodyTextSample = bodySample,
                            hasPasswordInput = hasPasswordInput,
                            learnedHabitTerms = cfg.learnedHabitTerms
                        )
                        if (urlAlert != null || domSignal != null) {
                            stopLoading()
                            val host = WebBlockFilter.extractHostFromUrl(activeUrl).ifBlank { activeUrl }
                            val alertKey = "dom:$host:${urlAlert?.isSearchQuery ?: false}"
                            if (lastHandledBlockedKey != alertKey) {
                                lastHandledBlockedKey = alertKey
                                val isSearch = urlAlert?.isSearchQuery == true
                                val category = when {
                                    isSearch -> HabitCategory.SEARCH_HABIT
                                    domSignal != null -> HabitCategory.FORM_LOGIN_HABIT
                                    else -> HabitCategory.WEB_PORTAL_LOGIN
                                }
                                val label = urlAlert?.target ?: title.ifBlank { host }
                                currentOnBlocked(label, activeUrl, isSearch, !isSearch, category)
                            }
                            blockAlert = urlAlert ?: SearchBlockAlert(
                                title = "Website Banking Login Form Blocked & Learned",
                                target = title.ifBlank { host },
                                detail = "VaultLock detected a banking login form ($domSignal) on $host, blocked login access, and learned your habit to Firebase.",
                                isSearchQuery = false
                            )
                            if (canGoBack()) {
                                goBack()
                            } else {
                                loadUrl(GOOGLE_HOME_URL)
                            }
                        }
                    }
                },
                "VaultHabitBridge"
            )

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    loadProgress = newProgress
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    val activeUrl = view?.url ?: currentUrl
                    val cfg = currentConfig
                    val isShieldArmed = cfg.isProtectionActive ||
                        cfg.hasActiveTwoYearLock ||
                        cfg.isUnlockForbiddenInTwoYearUnit
                    if (isShieldArmed &&
                        cfg.isOnlineBankingWebBlockerEnabled &&
                        WebBlockFilter.isSuspiciousBankPageTitle(title, activeUrl)
                    ) {
                        view?.stopLoading()
                        val host = WebBlockFilter.extractHostFromUrl(activeUrl).ifBlank { activeUrl }
                        val alertKey = "title:$host"
                        if (lastHandledBlockedKey != alertKey) {
                            lastHandledBlockedKey = alertKey
                            currentOnBlocked(host, activeUrl, false, true, HabitCategory.FORM_LOGIN_HABIT)
                        }
                        blockAlert = SearchBlockAlert(
                            title = "Detected & Auto-Learned Bank Portal",
                            target = title?.ifBlank { host } ?: host,
                            detail = "Page content matched a banking login portal ($host). VaultLock blocked it and learned the portal.",
                            isSearchQuery = false
                        )
                        if (view?.canGoBack() == true) {
                            view.goBack()
                        } else {
                            view?.loadUrl(GOOGLE_HOME_URL)
                        }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                private fun interceptIfBlocked(view: WebView?, url: String?): Boolean {
                    val target = url?.trim().orEmpty()
                    if (target.isBlank()) return false

                    if (target.startsWith("intent://", ignoreCase = true) ||
                        target.startsWith("market://", ignoreCase = true)
                    ) {
                        val alert = evaluateUrlBlock(target)
                        if (alert != null) {
                            view?.stopLoading()
                            blockAlert = alert
                            if (lastHandledBlockedKey != target) {
                                lastHandledBlockedKey = target
                                val category = if (alert.isSearchQuery) {
                                    HabitCategory.SEARCH_HABIT
                                } else {
                                    HabitCategory.WEB_PORTAL_LOGIN
                                }
                                currentOnBlocked(alert.target, target, alert.isSearchQuery, !alert.isSearchQuery, category)
                            }
                        }
                        return true
                    }

                    val alert = evaluateUrlBlock(target)
                    if (alert != null) {
                        view?.stopLoading()
                        blockAlert = alert
                        val key = "${alert.isSearchQuery}:${alert.target}"
                        if (lastHandledBlockedKey != key) {
                            lastHandledBlockedKey = key
                            val category = if (alert.isSearchQuery) {
                                HabitCategory.SEARCH_HABIT
                            } else {
                                HabitCategory.WEB_PORTAL_LOGIN
                            }
                            currentOnBlocked(alert.target, target, alert.isSearchQuery, !alert.isSearchQuery, category)
                        }
                        return true
                    }
                    return false
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    if (url.isBlank()) return false
                    if (interceptIfBlocked(view, url)) return true
                    val scheme = Uri.parse(url).scheme?.lowercase().orEmpty()
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val target = url.orEmpty()
                    if (interceptIfBlocked(view, target)) {
                        if (view?.canGoBack() == true) {
                            view.goBack()
                        } else {
                            view?.loadUrl(GOOGLE_HOME_URL)
                        }
                        return
                    }
                    currentUrl = target
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    val target = url.orEmpty()
                    if (interceptIfBlocked(view, target)) {
                        if (view?.canGoBack() == true) {
                            view.goBack()
                        } else {
                            view?.loadUrl(GOOGLE_HOME_URL)
                        }
                        return
                    }
                    currentUrl = target
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    canGoBack = view?.canGoBack() == true
                    canGoForward = view?.canGoForward() == true
                    if (!url.isNullOrBlank()) {
                        currentUrl = url
                    }
                    val cfg = currentConfig
                    val isShieldArmed = cfg.isProtectionActive ||
                        cfg.hasActiveTwoYearLock ||
                        cfg.isUnlockForbiddenInTwoYearUnit
                    if (isShieldArmed && cfg.isOnlineBankingWebBlockerEnabled) {
                        view?.evaluateJavascript(LOGIN_HABIT_DETECTOR_JS, null)
                    }
                }
            }

            val startTarget = initialUrl?.takeIf { it.isNotBlank() && evaluateUrlBlock(it) == null }
                ?: GOOGLE_HOME_URL
            loadUrl(startTarget)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.removeJavascriptInterface("VaultHabitBridge")
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler(enabled = canGoBack || blockAlert != null) {
        if (blockAlert != null) {
            blockAlert = null
            lastHandledBlockedKey = ""
        } else if (webView.canGoBack()) {
            webView.goBack()
        }
    }

    fun submitSearchOrUrl() {
        focusManager.clearFocus()
        val raw = searchInput.trim()
        if (raw.isEmpty()) return

        val allRules = config.customBlockedUrls + config.learnedBankPortals
        val isShieldArmed = config.isProtectionActive ||
            config.hasActiveTwoYearLock ||
            config.isUnlockForbiddenInTwoYearUnit

        val isBlockedInput = isShieldArmed && WebBlockFilter.isBlockedSearchInput(
            rawInput = raw,
            blockAiStudio = config.isAiStudioWebBlockerEnabled,
            blockOnlineAndPrepaidBanks = config.isOnlineBankingWebBlockerEnabled,
            customBlockedUrls = allRules,
            learnedHabitTerms = config.learnedHabitTerms
        )

        if (isBlockedInput) {
            val isUrlLike = raw.contains("://") || (!raw.contains(' ') && raw.contains('.'))
            val encoded = try {
                URLEncoder.encode(raw, "UTF-8")
            } catch (_: Exception) {
                raw.replace(' ', '+')
            }
            val syntheticUrl = if (isUrlLike) {
                if (raw.contains("://")) raw else "https://$raw"
            } else {
                "https://www.google.com/search?q=$encoded"
            }
            val habitCategory = if (isUrlLike) {
                HabitCategory.WEB_PORTAL_LOGIN
            } else {
                HabitCategory.SEARCH_HABIT
            }
            onBlockedAttempt(raw, syntheticUrl, !isUrlLike, isUrlLike, habitCategory)
            blockAlert = SearchBlockAlert(
                title = if (isUrlLike) "Forbidden Banking Website Blocked" else "Forbidden Bank Search Blocked",
                target = raw,
                detail = if (isUrlLike) {
                    "VaultLock blocked access to $raw and registered it in your 2-year bank shield."
                } else {
                    "Built-in Google Search detected forbidden bank or learned habit keywords in \"$raw\" and blocked the search."
                },
                isSearchQuery = !isUrlLike
            )
            return
        }

        blockAlert = null
        lastHandledBlockedKey = ""
        val destination = if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        ) {
            raw
        } else if (!raw.contains(' ') && raw.contains('.')) {
            "https://$raw"
        } else {
            val encoded = try {
                URLEncoder.encode(raw, "UTF-8")
            } catch (_: Exception) {
                raw.replace(' ', '+')
            }
            "https://www.google.com/search?q=$encoded"
        }
        webView.loadUrl(destination)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Guard & Search Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Google Search • Bank Detector Active",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldShield
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = EmeraldShield.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${config.learnedBankPortals.size} portals • ${config.learnedHabitTerms.size} habits",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldShield,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = { searchInput = it },
                        placeholder = { Text("Search Google or enter URL...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Google Search"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearchOrUrl() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("google_search_input")
                    )
                    Button(
                        onClick = { submitSearchOrUrl() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldShield,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("google_search_submit_button")
                    ) {
                        Text("Go", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (webView.canGoBack()) webView.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        IconButton(
                            onClick = { if (webView.canGoForward()) webView.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Forward"
                            )
                        }
                        IconButton(
                            onClick = { webView.reload() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reload"
                            )
                        }
                        IconButton(
                            onClick = {
                                blockAlert = null
                                lastHandledBlockedKey = ""
                                webView.loadUrl(GOOGLE_HOME_URL)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Google Home"
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = WebBlockFilter.extractHostFromUrl(currentUrl).ifBlank { "www.google.com" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        color = EmeraldShield,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Live Google WebView + Forbidden Bank Shield Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                factory = { webView },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("google_search_webview")
            )

            blockAlert?.let { alert ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianVoid.copy(alpha = 0.96f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = DeepVaultNavy,
                        border = BorderStroke(1.5.dp, CrimsonLock),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CrimsonLock.copy(alpha = 0.16f),
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = "Blocked Forbidden Bank",
                                        tint = CrimsonLock,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            Text(
                                text = "GOOGLE SEARCH BANK DETECTOR",
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonLock,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianVoid,
                                border = BorderStroke(1.dp, CrimsonLock.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = SovereignGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = alert.target,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SovereignGold
                                    )
                                }
                            }
                            Text(
                                text = alert.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    blockAlert = null
                                    lastHandledBlockedKey = ""
                                    searchInput = ""
                                    webView.loadUrl(GOOGLE_HOME_URL)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldShield,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("search_block_return_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Return to Safe Google Search", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
