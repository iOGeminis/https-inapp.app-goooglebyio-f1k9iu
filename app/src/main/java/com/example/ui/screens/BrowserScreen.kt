package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.SearchUrlResolver
import com.example.ui.state.BrowserUiState

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    isBookmarked: Boolean,
    savedWebViewState: Bundle,
    onBackToSearch: () -> Unit,
    onSubmitAddress: (String) -> Unit,
    onHomeClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onPageStarted: (String) -> Unit,
    onPageFinished: (url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onHistoryStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onSslError: () -> Unit,
    onLoadError: (String?) -> Unit,
    onRendererCrashed: () -> Unit,
    onRetryAfterCrash: () -> Unit,
    onNavigationRequestConsumed: (Long) -> Unit,
    onNotifyMessage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isWebViewTerminated by remember(uiState.webViewGeneration) { mutableStateOf(false) }
    var isEditingAddress by remember { mutableStateOf(false) }
    var addressDraft by remember { mutableStateOf(uiState.currentUrl) }

    LaunchedEffect(uiState.currentUrl, isEditingAddress) {
        if (!isEditingAddress) {
            addressDraft = uiState.currentUrl
        }
    }

    LaunchedEffect(uiState.navigationRequest, webViewRef, isWebViewTerminated) {
        val request = uiState.navigationRequest
        val view = webViewRef
        if (request != null && view != null && !isWebViewTerminated) {
            if (SearchUrlResolver.isSafeWebUrl(request.url)) {
                view.loadUrl(request.url)
            }
            onNavigationRequestConsumed(request.id)
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef, isWebViewTerminated) {
        val observer = LifecycleEventObserver { _, event ->
            val view = webViewRef
            if (view != null && !isWebViewTerminated) {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> view.onResume()
                    Lifecycle.Event.ON_PAUSE -> view.onPause()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(uiState.webViewGeneration) {
        onDispose {
            val view = webViewRef
            webViewRef = null
            if (view != null) {
                if (!isWebViewTerminated) {
                    runCatching { view.saveState(savedWebViewState) }
                }
                teardownWebViewSafely(view)
            }
        }
    }

    BackHandler {
        val view = webViewRef
        if (isEditingAddress) {
            isEditingAddress = false
        } else if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onBackToSearch()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Address & Action Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackToSearch,
                        modifier = Modifier.testTag("browser_back_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_home),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable(enabled = !isEditingAddress) {
                                addressDraft = uiState.currentUrl
                                isEditingAddress = true
                            }
                            .testTag("browser_address_bar")
                    ) {
                        if (isEditingAddress) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = addressDraft,
                                    onValueChange = { addressDraft = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            isEditingAddress = false
                                            onSubmitAddress(addressDraft)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("browser_address_input"),
                                    decorationBox = { innerTextField ->
                                        if (addressDraft.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.browser_url_placeholder),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        innerTextField()
                                    }
                                )
                                IconButton(
                                    onClick = { isEditingAddress = false },
                                    modifier = Modifier.testTag("browser_close_address_edit")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_close_url_edit),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val secure = SearchUrlResolver.isSecureUrl(uiState.currentUrl)
                                Icon(
                                    imageVector = if (secure) Icons.Rounded.Lock else Icons.Rounded.Warning,
                                    contentDescription = stringResource(
                                        if (secure) R.string.cd_secure_site else R.string.cd_unsecure_site
                                    ),
                                    tint = if (secure) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = SearchUrlResolver.displayHost(uiState.currentUrl),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("browser_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(R.string.cd_toggle_bookmark),
                            tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            val view = webViewRef ?: return@IconButton
                            if (uiState.isLoading) view.stopLoading() else view.reload()
                        },
                        modifier = Modifier.testTag("browser_reload_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = stringResource(
                                if (uiState.isLoading) R.string.cd_nav_stop else R.string.cd_nav_reload
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.isLoading) {
                    LinearProgressIndicator(
                        progress = { (uiState.loadProgress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        // WebView Viewport
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!uiState.rendererCrashed) {
                key(uiState.webViewGeneration) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("browser_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                // Use software layer when falling back after a renderer/GPU crash
                                setLayerType(
                                    if (uiState.useSoftwareLayer) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_NONE,
                                    null
                                )

                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.useWideViewPort = true
                                settings.loadWithOverviewMode = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.setSupportMultipleWindows(false)
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    settings.safeBrowsingEnabled = true
                                    setRendererPriorityPolicy(
                                        WebView.RENDERER_PRIORITY_IMPORTANT,
                                        true
                                    )
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        onProgressChanged(newProgress)
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val targetUri = request?.url ?: return true
                                        val scheme = targetUri.scheme?.lowercase() ?: return true
                                        if (scheme == "https" || scheme == "http") {
                                            return false
                                        }
                                        // Handle known external intents safely without blocking normal web browsing
                                        if (scheme in setOf("tel", "mailto", "geo", "sms", "market")) {
                                            try {
                                                val externalIntent = Intent(Intent.ACTION_VIEW, targetUri)
                                                ctx.startActivity(externalIntent)
                                            } catch (_: ActivityNotFoundException) {
                                                onNotifyMessage(R.string.browser_external_error)
                                            }
                                        }
                                        return true
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        if (url != null) {
                                            onPageStarted(url)
                                        }
                                        onHistoryStateChanged(view?.canGoBack() == true, view?.canGoForward() == true)
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (url != null) {
                                            onPageFinished(
                                                url,
                                                view?.title.orEmpty(),
                                                view?.canGoBack() == true,
                                                view?.canGoForward() == true
                                            )
                                        }
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        error: SslError?
                                    ) {
                                        // Never bypass SSL errors — cancel safely and show error banner
                                        handler?.cancel()
                                        onSslError()
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        // Ignore benign cancellations during rapid navigation redirects
                                        if (request?.isForMainFrame == true && error?.errorCode != -1) {
                                            onLoadError(error?.description?.toString())
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?
                                    ): Boolean {
                                        isWebViewTerminated = true
                                        webViewRef = null
                                        savedWebViewState.clear()
                                        if (view != null) {
                                            teardownWebViewSafely(view)
                                        }
                                        onRendererCrashed()
                                        return true
                                    }
                                }

                                webViewRef = this

                                if (!savedWebViewState.isEmpty && uiState.navigationRequest == null) {
                                    restoreState(savedWebViewState)
                                } else if (uiState.navigationRequest == null && SearchUrlResolver.isSafeWebUrl(uiState.currentUrl)) {
                                    loadUrl(uiState.currentUrl)
                                }
                            }
                        },
                        update = { view ->
                            val targetLayer = if (uiState.useSoftwareLayer) {
                                View.LAYER_TYPE_SOFTWARE
                            } else {
                                View.LAYER_TYPE_NONE
                            }
                            if (view.layerType != targetLayer) {
                                view.setLayerType(targetLayer, null)
                            }
                        }
                    )
                }
            }

            if (uiState.rendererCrashed) {
                BrowserOverlayError(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.browser_renderer_error_title),
                    message = stringResource(R.string.browser_renderer_error_message),
                    actionLabel = stringResource(R.string.browser_renderer_recover),
                    onAction = onRetryAfterCrash
                )
            } else if (uiState.sslErrorActive) {
                BrowserOverlayError(
                    icon = Icons.Rounded.Security,
                    title = stringResource(R.string.browser_ssl_error_title),
                    message = stringResource(R.string.browser_ssl_error_message),
                    actionLabel = stringResource(R.string.cd_nav_home),
                    onAction = onHomeClick
                )
            } else if (uiState.loadErrorMessage != null) {
                BrowserOverlayError(
                    icon = Icons.Rounded.Warning,
                    title = stringResource(R.string.browser_load_error_title),
                    message = stringResource(R.string.browser_load_error_message),
                    actionLabel = stringResource(R.string.browser_retry),
                    onAction = {
                        val view = webViewRef
                        if (view != null && !isWebViewTerminated) {
                            view.reload()
                        } else {
                            onRetryAfterCrash()
                        }
                    }
                )
            }
        }

        // Compact Bottom Browser Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = uiState.canGoBack,
                        modifier = Modifier.testTag("browser_nav_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_nav_back),
                            tint = if (uiState.canGoBack) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                            }
                        )
                    }

                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = uiState.canGoForward,
                        modifier = Modifier.testTag("browser_nav_forward")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_nav_forward),
                            tint = if (uiState.canGoForward) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                            }
                        )
                    }

                    IconButton(
                        onClick = onHomeClick,
                        modifier = Modifier.testTag("browser_nav_home")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.cd_nav_home),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = {
                            if (SearchUrlResolver.isSafeWebUrl(uiState.currentUrl)) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, uiState.currentTitle)
                                    putExtra(Intent.EXTRA_TEXT, uiState.currentUrl)
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        shareIntent,
                                        context.getString(R.string.browser_share_title)
                                    )
                                )
                            }
                        },
                        modifier = Modifier.testTag("browser_nav_share")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_nav_share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            if (SearchUrlResolver.isSafeWebUrl(uiState.currentUrl)) {
                                try {
                                    val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uiState.currentUrl))
                                    context.startActivity(viewIntent)
                                } catch (_: ActivityNotFoundException) {
                                    onNotifyMessage(R.string.browser_external_error)
                                }
                            }
                        },
                        modifier = Modifier.testTag("browser_nav_external")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.cd_nav_external),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserOverlayError(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.testTag("browser_error_action_button")
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

private fun teardownWebViewSafely(view: WebView) {
    runCatching {
        view.stopLoading()
        view.onPause()
        view.webChromeClient = null
        view.webViewClient = WebViewClient()
        (view.parent as? ViewGroup)?.removeView(view)
        view.removeAllViews()
        view.destroy()
    }
}
