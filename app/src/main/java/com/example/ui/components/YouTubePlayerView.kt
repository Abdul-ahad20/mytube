package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.util.FormatUtils

@Stable
class YouTubePlayerController {
    internal var webView: WebView? = null

    var isReady by mutableStateOf(false)
        internal set
    var isPlaying by mutableStateOf(false)
        internal set
    var isBuffering by mutableStateOf(true)
        internal set
    var isMuted by mutableStateOf(false)
        internal set
    var currentSeconds by mutableLongStateOf(0L)
        internal set
    var durationSeconds by mutableLongStateOf(0L)
        internal set

    fun play() {
        webView?.post { webView?.evaluateJavascript("window.ytPlay && window.ytPlay();", null) }
    }

    fun pause() {
        webView?.post { webView?.evaluateJavascript("window.ytPause && window.ytPause();", null) }
    }

    fun togglePlayPause() {
        if (isPlaying) pause() else play()
    }

    fun seekTo(seconds: Long) {
        val safe = seconds.coerceAtLeast(0L)
        currentSeconds = safe
        webView?.post { webView?.evaluateJavascript("window.ytSeekTo && window.ytSeekTo($safe);", null) }
    }

    fun seekBy(deltaSeconds: Long) {
        val target = (currentSeconds + deltaSeconds).coerceIn(
            0L,
            durationSeconds.takeIf { it > 0 } ?: Long.MAX_VALUE
        )
        seekTo(target)
    }

    fun toggleMute() {
        val next = !isMuted
        isMuted = next
        webView?.post {
            val fn = if (next) "window.ytMute && window.ytMute();" else "window.ytUnmute && window.ytUnmute();"
            webView?.evaluateJavascript(fn, null)
        }
    }

    fun setVolume(percent: Int) {
        val safe = percent.coerceIn(0, 100)
        webView?.post { webView?.evaluateJavascript("window.ytSetVolume && window.ytSetVolume($safe);", null) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeIFramePlayer(
    videoId: String,
    startSeconds: Long,
    controller: YouTubePlayerController,
    onProgress: (positionSeconds: Long, durationSeconds: Long) -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    reloadKey: Int = 0,
    onCustomFullscreenChanged: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnError by rememberUpdatedState(onError)
    val latestOnFullscreen by rememberUpdatedState(onCustomFullscreenChanged)

    val safeVideoId = remember(videoId) { videoId.takeIf { FormatUtils.isValidVideoId(it) } }
    if (safeVideoId == null) {
        DisposableEffect(videoId) {
            latestOnError("Invalid YouTube video ID.")
            onDispose { }
        }
        return
    }

    // Use the app's own HTTPS package-domain origin as required by YouTube's Android WebView embed policy
    // to prevent Error 150 / 152 / 153 from missing or rejected Referer headers.
    val originUrl = remember(context.packageName) {
        "https://${context.packageName}"
    }
    val loadTag = remember(safeVideoId, reloadKey) { "${safeVideoId}_$reloadKey" }
    val safeStart = remember(safeVideoId, reloadKey) { startSeconds.coerceAtLeast(0L) }
    val htmlContent = remember(safeVideoId, safeStart, originUrl, reloadKey) {
        buildYouTubeIFrameHtml(safeVideoId, safeStart, originUrl)
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customViewRef by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Pause audio/playback cleanly when the app goes to background or the screen stops
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    wv.evaluateJavascript("window.ytPause && window.ytPause();", null)
                    wv.onPause()
                    controller.isPlaying = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    wv.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Reset controller state & destroy WebView cleanly when switching videos or retrying
    DisposableEffect(loadTag) {
        controller.isReady = false
        controller.isBuffering = true
        controller.isPlaying = false
        controller.currentSeconds = safeStart
        controller.durationSeconds = 0L
        onDispose {
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            customViewRef = null
            controller.webView = null
            controller.isPlaying = false
            controller.isBuffering = false
            webViewRef?.apply {
                evaluateJavascript("window.ytDestroy && window.ytDestroy();", null)
                stopLoading()
                loadUrl("about:blank")
                removeJavascriptInterface("MyTubeBridge")
                clearHistory()
                onPause()
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val container = FrameLayout(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
            }

            val webView = WebView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                isFocusable = true
                isFocusableInTouchMode = true
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = false
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    allowFileAccess = false
                    allowContentAccess = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    setSupportZoom(false)
                    builtInZoomControls = false
                    displayZoomControls = false
                }

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPlayerReady(duration: Double) {
                            post {
                                controller.isReady = true
                                controller.isBuffering = false
                                if (duration > 0) controller.durationSeconds = duration.toLong()
                            }
                        }

                        @JavascriptInterface
                        fun onStateChange(stateCode: Int) {
                            post {
                                when (stateCode) {
                                    1 -> { // PLAYING
                                        controller.isPlaying = true
                                        controller.isBuffering = false
                                    }
                                    2 -> { // PAUSED
                                        controller.isPlaying = false
                                        controller.isBuffering = false
                                    }
                                    3 -> controller.isBuffering = true
                                    0 -> { // ENDED
                                        controller.isPlaying = false
                                        controller.isBuffering = false
                                        latestOnEnded()
                                    }
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onTimeUpdate(current: Double, duration: Double) {
                            post {
                                val cur = current.toLong().coerceAtLeast(0L)
                                val dur = duration.toLong().coerceAtLeast(0L)
                                controller.currentSeconds = cur
                                if (dur > 0L) controller.durationSeconds = dur
                                latestOnProgress(cur, dur)
                            }
                        }

                        @JavascriptInterface
                        fun onPlayerError(code: Int) {
                            post {
                                controller.isPlaying = false
                                controller.isBuffering = false
                                val msg = when (code) {
                                    2 -> "Invalid video parameter."
                                    5 -> "The embedded player ran into an error. Try opening this video in YouTube."
                                    100 -> "This video was removed or marked private."
                                    101, 150, 152, 153 -> "Playback on external apps is disabled by the video owner. Open it in YouTube instead."
                                    else -> "Unable to play video inside MyTube (error $code)."
                                }
                                latestOnError(msg)
                            }
                        }
                    },
                    "MyTubeBridge"
                )

                webChromeClient = object : WebChromeClient() {
                    override fun getDefaultVideoPoster(): Bitmap =
                        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view == null) return
                        if (customViewRef != null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        customViewRef = view
                        customViewCallback = callback
                        container.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        visibility = View.GONE
                        latestOnFullscreen?.invoke(true)
                    }

                    override fun onHideCustomView() {
                        val view = customViewRef ?: return
                        container.removeView(view)
                        customViewRef = null
                        customViewCallback?.onCustomViewHidden()
                        customViewCallback = null
                        visibility = View.VISIBLE
                        latestOnFullscreen?.invoke(false)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url ?: return false
                        val scheme = url.scheme.orEmpty().lowercase()
                        val host = url.host.orEmpty().lowercase()
                        if (scheme == "about" || scheme == "data" || scheme == "blob") return false
                        if (host == ctx.packageName.lowercase()) return false
                        val isAllowedEmbed = (host == "www.youtube.com" ||
                            host == "youtube.com" ||
                            host == "www.youtube-nocookie.com" ||
                            host == "m.youtube.com") &&
                            url.path.orEmpty().startsWith("/embed")
                        return if (isAllowedEmbed) {
                            false
                        } else {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, url))
                            }
                            true
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            controller.isBuffering = false
                            latestOnError("Unable to load the video player. Check your connection or open in YouTube.")
                        }
                    }
                }

                controller.webView = this
                webViewRef = this
                tag = loadTag
                loadDataWithBaseURL(
                    originUrl,
                    htmlContent,
                    "text/html",
                    "utf-8",
                    originUrl
                )
            }

            container.addView(webView)
            container
        },
        update = { container ->
            val webView = webViewRef ?: container.getChildAt(0) as? WebView
            if (webView != null) {
                controller.webView = webView
                if (webView.tag != loadTag) {
                    webView.tag = loadTag
                    controller.isReady = false
                    controller.isBuffering = true
                    controller.isPlaying = false
                    controller.currentSeconds = safeStart
                    controller.durationSeconds = 0L
                    webView.loadDataWithBaseURL(
                        originUrl,
                        htmlContent,
                        "text/html",
                        "utf-8",
                        originUrl
                    )
                }
            }
        }
    )
}

private fun buildYouTubeIFrameHtml(videoId: String, startSeconds: Long, originUrl: String): String {
    // videoId is strictly regex-validated ^[a-zA-Z0-9_-]{11}$ before reaching this function
    val safeOrigin = originUrl.replace("'", "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <meta name="referrer" content="strict-origin-when-cross-origin">
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
            #player, iframe { position: absolute; inset: 0; width: 100%; height: 100%; border: 0; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script>
            var tag = document.createElement('script');
            tag.src = "https://www.youtube.com/iframe_api";
            tag.onerror = function() {
              if (window.MyTubeBridge) MyTubeBridge.onPlayerError(5);
            };
            var firstScriptTag = document.getElementsByTagName('script')[0];
            firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

            var player = null;
            var progressTimer = null;
            var readyTimer = setTimeout(function() {
              if (!player && window.MyTubeBridge) {
                MyTubeBridge.onPlayerError(5);
              }
            }, 12000);

            function clearProgressTimer() {
              if (progressTimer) {
                clearInterval(progressTimer);
                progressTimer = null;
              }
            }

            function clearReadyTimer() {
              if (readyTimer) {
                clearTimeout(readyTimer);
                readyTimer = null;
              }
            }

            function onYouTubeIframeAPIReady() {
              player = new YT.Player('player', {
                videoId: '$videoId',
                playerVars: {
                  autoplay: 1,
                  controls: 1,
                  enablejsapi: 1,
                  rel: 0,
                  playsinline: 1,
                  fs: 1,
                  start: $startSeconds,
                  origin: '$safeOrigin',
                  widget_referrer: '$safeOrigin'
                },
                events: {
                  'onReady': function(e) {
                    clearReadyTimer();
                    var dur = (e.target && e.target.getDuration) ? e.target.getDuration() : 0;
                    if (window.MyTubeBridge) MyTubeBridge.onPlayerReady(dur || 0);
                    clearProgressTimer();
                    progressTimer = setInterval(function() {
                      try {
                        if (player && player.getCurrentTime && player.getPlayerState && player.getPlayerState() === 1) {
                          if (window.MyTubeBridge) {
                            MyTubeBridge.onTimeUpdate(player.getCurrentTime() || 0, player.getDuration() || 0);
                          }
                        }
                      } catch (_) {}
                    }, 3000);
                  },
                  'onStateChange': function(e) {
                    clearReadyTimer();
                    if (window.MyTubeBridge) MyTubeBridge.onStateChange(e.data);
                  },
                  'onError': function(e) {
                    clearReadyTimer();
                    clearProgressTimer();
                    if (window.MyTubeBridge) MyTubeBridge.onPlayerError(e.data);
                  }
                }
              });
            }

            window.ytPlay = function() { try { if (player && player.playVideo) player.playVideo(); } catch (_) {} };
            window.ytPause = function() { try { if (player && player.pauseVideo) player.pauseVideo(); } catch (_) {} };
            window.ytSeekTo = function(sec) { try { if (player && player.seekTo) player.seekTo(sec, true); } catch (_) {} };
            window.ytMute = function() { try { if (player && player.mute) player.mute(); } catch (_) {} };
            window.ytUnmute = function() { try { if (player && player.unMute) player.unMute(); } catch (_) {} };
            window.ytSetVolume = function(v) { try { if (player && player.setVolume) player.setVolume(v); } catch (_) {} };
            window.ytDestroy = function() {
              clearProgressTimer();
              try { if (player && player.stopVideo) player.stopVideo(); } catch (_) {}
              try { if (player && player.destroy) player.destroy(); } catch (_) {}
              player = null;
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}
