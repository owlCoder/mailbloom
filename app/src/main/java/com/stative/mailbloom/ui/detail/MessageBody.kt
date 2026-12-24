package com.stative.mailbloom.ui.detail

import android.os.Build
import android.os.Message
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.stative.mailbloom.ui.theme.MailTheme
import com.stative.mailbloom.ui.theme.MailType

/** The message text: sanitized-by-sandbox HTML when there is any, plain text otherwise. */
@Composable
internal fun MessageBody(
    bodyHtml: String?,
    bodyPlain: String,
    blockRemote: Boolean,
    onLinkClick: (String) -> Unit,
) {
    if (bodyHtml.isNullOrBlank()) {
        PlainTextBody(bodyPlain, onLinkClick)
    } else {
        HtmlBody(bodyHtml, blockRemote, onLinkClick)
    }
}

@Composable
private fun HtmlBody(bodyHtml: String, blockRemote: Boolean, onLinkClick: (String) -> Unit) {
    val colors = MailTheme.colors
    val latestOnLinkClick by rememberUpdatedState(onLinkClick)
    val background = colors.card.toArgb()
    val text = colors.tx.toArgb()
    val link = colors.pri.toArgb()
    val document = remember(bodyHtml, background, text, link, blockRemote) {
        wrapEmailHtml(bodyHtml, background, text, link, allowRemote = !blockRemote)
    }

    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            WebView(context).apply {
                // Remote, untrusted HTML: no scripts, no file or content access.
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(true)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (request.isForMainFrame && request.hasGesture()) latestOnLinkClick(request.url.toString())
                        // The message is never replaced by a remote page, redirects included.
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                        // target=_blank links go through the same confirmation.
                        if (isUserGesture) view.hitTestResult.extra?.let { latestOnLinkClick(it) }
                        return false
                    }
                }
                // WebView's own link menu would open a link without asking.
                setOnLongClickListener {
                    hitTestResult.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                        hitTestResult.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ||
                        hitTestResult.type == WebView.HitTestResult.EMAIL_TYPE
                }
                isVerticalScrollBarEnabled = false
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        },
        update = { webView ->
            webView.setBackgroundColor(background)
            webView.settings.blockNetworkLoads = blockRemote
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Darkens light-only email markup, which CSS alone can't reach.
                webView.settings.isAlgorithmicDarkeningAllowed = colors.dark
            }
            // Reload only on change: every recomposition would reset the scroll position.
            if (webView.tag != document) {
                webView.tag = document
                webView.loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
            }
        },
    )
}

/** Quoted lines (`>`) are set apart so a reply chain doesn't read as one wall of text. */
@Composable
private fun PlainTextBody(bodyPlain: String, onLinkClick: (String) -> Unit) {
    val colors = MailTheme.colors
    // Consecutive lines of the same kind become one block.
    val blocks = remember(bodyPlain) {
        val result = mutableListOf<Pair<Boolean, StringBuilder>>()
        bodyPlain.lineSequence().forEach { line ->
            val quoted = line.trimStart().startsWith(">")
            val content = if (quoted) line.trimStart().removePrefix(">").trimStart() else line
            val last = result.lastOrNull()
            if (last != null && last.first == quoted) last.second.append('\n').append(content)
            else result.add(quoted to StringBuilder(content))
        }
        result.map { (quoted, content) -> quoted to content.toString() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { (quoted, content) ->
            if (quoted) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 4.dp)) {
                    Box(Modifier.fillMaxHeight().width(2.dp).background(colors.line))
                    Box(Modifier.padding(start = 10.dp)) {
                        LinkedMessageText(content, MailType.bodySmall.copy(color = colors.mu), onLinkClick)
                    }
                }
            } else {
                LinkedMessageText(content, MailType.body.copy(color = colors.tx), onLinkClick)
            }
        }
    }
}
