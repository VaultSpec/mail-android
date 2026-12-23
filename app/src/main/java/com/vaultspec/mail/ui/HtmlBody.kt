package com.vaultspec.mail.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

/** Senders whose images you chose to load. Held in memory while Mail is open; never written to the phone. */
private val imagesAllowed = mutableStateListOf<String>()

private val REMOTE = Regex("""(src|background)\s*=\s*["']?\s*https?:|url\(\s*["']?\s*https?:""", RegexOption.IGNORE_CASE)

/**
 * A message's HTML in a WebView that can't do anything but show it: no JavaScript, no file or content access, no
 * network until you allow images for the sender (so a tracking pixel can't tell when you open it), and links open
 * in your browser, never inside Mail. The HTML was already cleaned on the phone (MimeReader.cleanHtml).
 */
@Composable
fun HtmlBody(messageId: String, html: String, sender: String) {
    val p = Palette
    val hasRemote = REMOTE.containsMatchIn(html)
    val allowed = sender.lowercase() in imagesAllowed
    Column(Modifier.padding(top = Space.xl)) {
        if (hasRemote && !allowed) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.small)).background(p.surface)
                    .border(1.dp, p.outline, RoundedCornerShape(Radius.small)).padding(start = 14.dp, end = Space.xs, top = Space.xs, bottom = Space.xs),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Picture, null, Modifier.size(16.dp), tint = p.muted)
                Spacer(Modifier.width(10.dp))
                Text("Images aren't loaded, so the sender can't tell when you open this.", style = MaterialTheme.typography.bodySmall,
                     color = p.body, modifier = Modifier.weight(1f))
                TextButton({ imagesAllowed += sender.lowercase() }) {
                    Text("Load images", color = p.accentText, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.size(Space.md))
        }
        // White page, like a printed letter: most mail is designed for it, in light and dark mode alike
        key(messageId, allowed) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.small)).border(1.dp, p.outline, RoundedCornerShape(Radius.small)),
                factory = { ctx -> lockedWebView(ctx, allowed).apply { loadDataWithBaseURL(null, page(html, allowed), "text/html", "utf-8", null) } },
            )
        }
    }
}

private fun lockedWebView(ctx: android.content.Context, network: Boolean) = WebView(ctx).apply {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    setBackgroundColor(AndroidColor.WHITE)
    isVerticalScrollBarEnabled = false
    with(settings) {
        javaScriptEnabled = false
        javaScriptCanOpenWindowsAutomatically = false
        allowFileAccess = false
        allowContentAccess = false
        domStorageEnabled = false
        blockNetworkLoads = !network
        blockNetworkImage = !network
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(false)
        setSupportMultipleWindows(false)
        saveFormData = false
    }
    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            if (uri.scheme?.lowercase() in setOf("http", "https", "mailto")) {
                try { view.context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: ActivityNotFoundException) {}
            }
            return true
        }

        // A second lock behind blockNetworkLoads: nothing but images, and those only once allowed
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val scheme = request.url.scheme?.lowercase()
            if (scheme == "data") return null
            if (network && (scheme == "https" || scheme == "http") && request.isForMainFrame.not()) return null
            return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
        }
    }
}

private fun page(body: String, network: Boolean): String {
    val img = if (network) "data: https:" else "data:"
    return """<!doctype html><html><head><meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src $img; font-src data:">
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>html,body{margin:0;background:#fff;color:#131a2e}body{padding:16px;font:15px/1.55 sans-serif;overflow-wrap:anywhere}
img{max-width:100%;height:auto}table{max-width:100%!important}a{color:#5b46e5}</style></head><body>$body</body></html>"""
}

