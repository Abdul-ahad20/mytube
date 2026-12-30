package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.GestureDetector
import android.view.MotionEvent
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
    var isPaused by mutableStateOf(false)
        internal set
    var hasEnded by mutableStateOf(false)
        internal set
    var isBuffering by mutableStateOf(true)
        internal set
    var isTransitioning by mutableStateOf(false)
        internal set
    var isSeeking by mutableStateOf(false)
        internal set
    var isMuted by mutableStateOf(false)
        internal set
    var captionsEnabled by mutableStateOf(false)
        internal set
    var playbackSpeed by mutableFloatStateOf(1f)
        internal set
    var videoQuality by mutableStateOf("auto")
        internal set
    var loopEnabled by mutableStateOf(false)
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
        isSeeking = true
        webView?.post { webView?.evaluateJavascript("window.ytSeekTo && window.ytSeekTo($safe);", null) }
    }

    fun seekBy(deltaSeconds: Long) {
        val safeDelta = deltaSeconds.coerceIn(-600L, 600L)
        val optimisticTarget = (currentSeconds + safeDelta).coerceIn(
            0L,
            durationSeconds.takeIf { it > 0 } ?: Long.MAX_VALUE
        )
        currentSeconds = optimisticTarget
        isSeeking = true
        webView?.post {
            webView?.evaluateJavascript(
                "if (window.ytSeekBy) { window.ytSeekBy($safeDelta); } else if (window.ytSeekTo) { window.ytSeekTo($optimisticTarget); }",
                null
            )
        }
    }

    fun loadVideoInstant(videoId: String, startSeconds: Long = 0L) {
        if (!FormatUtils.isValidVideoId(videoId)) return
        val safeStart = startSeconds.coerceAtLeast(0L)
        isBuffering = true
        isTransitioning = true
        isPlaying = false
        isPaused = false
        hasEnded = false
        currentSeconds = safeStart
        durationSeconds = 0L
        webView?.post {
            webView?.evaluateJavascript(
                "window.ytLoadVideo && window.ytLoadVideo('$videoId', $safeStart);",
                null
            )
        }
    }

    fun toggleCaptions() {
        val next = !captionsEnabled
        captionsEnabled = next
        webView?.post {
            webView?.evaluateJavascript(
                "window.ytSetCaptions && window.ytSetCaptions(${if (next) "true" else "false"});",
                null
            )
        }
    }

    fun setPlaybackRate(rate: Float) {
        val safe = rate.coerceIn(0.25f, 2.0f)
        playbackSpeed = safe
        webView?.post {
            webView?.evaluateJavascript("window.ytSetPlaybackRate && window.ytSetPlaybackRate($safe);", null)
        }
    }

    fun setQuality(quality: String) {
        val allowed = setOf("auto", "small", "medium", "large", "hd720", "hd1080")
        val safe = if (quality in allowed) quality else "auto"
        videoQuality = safe
        webView?.post {
            webView?.evaluateJavascript("window.ytSetQuality && window.ytSetQuality('$safe');", null)
        }
    }

    fun toggleLoop() {
        loopEnabled = !loopEnabled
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

/**
 * Container FrameLayout that handles single-tap, double-tap seek zones, and vertical swipe flings
 * cleanly without relying on YouTube's built-in player chrome.
 */
private class PlayerGestureFrameLayout(
    context: Context,
    private val onSingleTap: () -> Unit,
    private val onDoubleTapZone: (deltaSeconds: Long) -> Unit,
    private val onSwipeUp: () -> Unit,
    private val onSwipeDown: () -> Unit
) : FrameLayout(context) {

    var latestOnSingleTap: () -> Unit = onSingleTap
    var latestOnDoubleTapZone: (deltaSeconds: Long) -> Unit = onDoubleTapZone
    var latestOnSwipeUp: () -> Unit = onSwipeUp
    var latestOnSwipeDown: () -> Unit = onSwipeDown

    private val density = context.resources.displayMetrics.density
    private val swipeThresholdPx = 36f * density
    private val dragThresholdPx = 50f * density
    private val swipeVelocityThresholdPx = 65f * density

    private var downX = 0f
    private var downY = 0f
    private var dragTriggered = false

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!dragTriggered) {
                    latestOnSingleTap()
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val w = width.coerceAtLeast(1).toFloat()
                val ratio = e.x / w
                when {
                    ratio < 0.38f -> latestOnDoubleTapZone(-10L)
                    ratio > 0.62f -> latestOnDoubleTapZone(10L)
                    else -> latestOnDoubleTapZone(0L) // Center zone = toggle play/pause
                }
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || dragTriggered) return false
                val diffY = e2.y - e1.y
                val diffX = e2.x - e1.x
                val isVertical = kotlin.math.abs(diffY) > kotlin.math.abs(diffX) * 1.15f
                if (isVertical &&
                    kotlin.math.abs(diffY) > swipeThresholdPx &&
                    kotlin.math.abs(velocityY) > swipeVelocityThresholdPx
                ) {
                    dragTriggered = true
                    if (diffY < 0f) latestOnSwipeUp() else latestOnSwipeDown()
                    return true
                }
                return false
            }
        }
    )

    // Consume touch events so YouTube's internal iframe links ("YouTube" logo / "More videos")
    // cannot hijack taps while our clean native MyTube overlay handles all controls.
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragTriggered = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragTriggered) {
                    val diffY = event.y - downY
                    val diffX = event.x - downX
                    val isVertical = kotlin.math.abs(diffY) > kotlin.math.abs(diffX) * 1.25f
                    if (isVertical && kotlin.math.abs(diffY) > dragThresholdPx) {
                        dragTriggered = true
                        if (diffY < 0f) latestOnSwipeUp() else latestOnSwipeDown()
                    }
                }
            }
        }
        gestureDetector.onTouchEvent(event)
        return true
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
    onCustomFullscreenChanged: ((Boolean) -> Unit)? = null,
    onDoubleTapSeek: ((deltaSeconds: Long) -> Unit)? = null,
    onSingleTapOverlay: (() -> Unit)? = null,
    onSwipeUp: (() -> Unit)? = null,
    onSwipeDown: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnEnded by rememberUpdatedState(onEnded)
    val latestOnError by rememberUpdatedState(onError)
    val latestOnFullscreen by rememberUpdatedState(onCustomFullscreenChanged)
    val latestOnDoubleTapSeek by rememberUpdatedState(onDoubleTapSeek)
    val latestOnSingleTapOverlay by rememberUpdatedState(onSingleTapOverlay)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestOnSwipeDown by rememberUpdatedState(onSwipeDown)

    val safeVideoId = remember(videoId) { videoId.takeIf { FormatUtils.isValidVideoId(it) } }
    if (safeVideoId == null) {
        DisposableEffect(videoId) {
            latestOnError("Invalid YouTube video ID.")
            onDispose { }
        }
        return
    }

    // Use the app's own strictly validated HTTPS package-domain origin as required by YouTube's
    // Android WebView embed policy to prevent Error 150 / 152 / 153 from missing Referer headers.
    val originUrl = remember(context.packageName) {
        val cleanPkg = context.packageName.replace(Regex("[^a-zA-Z0-9._-]"), "")
        "https://${cleanPkg.ifBlank { "mytube.app" }}"
    }
    val safeStart = startSeconds.coerceAtLeast(0L)
    val initialReloadKey = remember { reloadKey }
    val initialVideoId = remember { safeVideoId }
    val initialStart = remember { safeStart }
    val htmlContent = remember(originUrl, initialReloadKey) {
        buildYouTubeIFrameHtml(initialVideoId, initialStart, originUrl)
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customViewRef by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var lastLoadedVideoId by remember { mutableStateOf(initialVideoId) }
    var lastReloadKey by remember { mutableStateOf(reloadKey) }

    // Instant in-place video switching via loadVideoById — NO WebView teardown/recreation!
    LaunchedEffect(safeVideoId, reloadKey) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (reloadKey != lastReloadKey) {
            lastReloadKey = reloadKey
            lastLoadedVideoId = safeVideoId
            controller.isReady = false
            controller.isBuffering = true
            controller.isPlaying = false
            controller.isPaused = false
            controller.hasEnded = false
            controller.currentSeconds = safeStart
            controller.durationSeconds = 0L
            wv.loadDataWithBaseURL(
                originUrl,
                buildYouTubeIFrameHtml(safeVideoId, safeStart, originUrl),
                "text/html",
                "utf-8",
                originUrl
            )
        } else if (safeVideoId != lastLoadedVideoId) {
            lastLoadedVideoId = safeVideoId
            controller.loadVideoInstant(safeVideoId, safeStart)
        }
    }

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

    // Only destroy the warm WebView when the player screen itself leaves composition
    DisposableEffect(Unit) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            customViewRef = null
            controller.webView = null
            controller.isReady = false
            controller.isPlaying = false
            controller.isPaused = false
            controller.hasEnded = false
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
            val container = PlayerGestureFrameLayout(
                context = ctx,
                onSingleTap = { latestOnSingleTapOverlay?.invoke() },
                onDoubleTapZone = { delta ->
                    if (delta == 0L) {
                        controller.togglePlayPause()
                    } else {
                        controller.seekBy(delta)
                        latestOnDoubleTapSeek?.invoke(delta)
                    }
                },
                onSwipeUp = { latestOnSwipeUp?.invoke() },
                onSwipeDown = { latestOnSwipeDown?.invoke() }
            ).apply {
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
                isFocusable = false
                isFocusableInTouchMode = false
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = false
                    domStorageEnabled = true
                    runCatching { mediaPlaybackRequiresUserGesture = false }
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    runCatching { mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW }
                    allowFileAccess = false
                    allowContentAccess = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching { safeBrowsingEnabled = true }
                    }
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
                                if (duration.isFinite() && duration > 0.0) {
                                    controller.durationSeconds = duration.toLong().coerceAtMost(864_000L)
                                }
                                if (controller.captionsEnabled) {
                                    evaluateJavascript("window.ytSetCaptions && window.ytSetCaptions(true);", null)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onStateChange(stateCode: Int) {
                            post {
                                when (stateCode) {
                                    1 -> { // PLAYING
                                        controller.isReady = true
                                        controller.isPlaying = true
                                        controller.isPaused = false
                                        controller.hasEnded = false
                                        controller.isBuffering = false
                                        controller.isTransitioning = false
                                        controller.isSeeking = false
                                    }
                                    2 -> { // PAUSED
                                        controller.isPlaying = false
                                        controller.isPaused = true
                                        controller.isBuffering = false
                                        controller.isSeeking = false
                                    }
                                    3 -> controller.isBuffering = true
                                    0 -> { // ENDED
                                        controller.isPlaying = false
                                        controller.isTransitioning = false
                                        controller.isSeeking = false
                                        if (controller.loopEnabled) {
                                            controller.hasEnded = false
                                            controller.isPaused = false
                                            controller.seekTo(0L)
                                            controller.play()
                                        } else {
                                            controller.isPaused = false
                                            controller.hasEnded = true
                                            controller.isBuffering = false
                                            latestOnEnded()
                                        }
                                    }
                                    5 -> { // CUED
                                        controller.isReady = true
                                        controller.isBuffering = false
                                        controller.isTransitioning = false
                                        controller.isSeeking = false
                                    }
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onTimeUpdate(current: Double, duration: Double) {
                            post {
                                val cur = if (current.isFinite()) current.toLong().coerceIn(0L, 864_000L) else 0L
                                val dur = if (duration.isFinite()) duration.toLong().coerceIn(0L, 864_000L) else 0L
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
                                controller.isTransitioning = false
                                controller.isSeeking = false
                                val msg = when (code) {
                                    2 -> "Invalid video parameter."
                                    5 -> "The embedded player ran into an error. Try retrying."
                                    100 -> "This video was removed or marked private."
                                    101, 150, 152, 153 -> "Playback on external apps is disabled by the video owner."
                                    else -> "Unable to play video right now (error $code)."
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
                        val url = request?.url ?: return true
                        val scheme = url.scheme.orEmpty().lowercase()
                        val host = url.host.orEmpty().lowercase()
                        if (scheme == "about" || scheme == "blob") return false
                        if (scheme == "file" || scheme == "content" || scheme == "javascript" || scheme == "intent") {
                            return true
                        }
                        if (scheme == "https" && host == ctx.packageName.lowercase()) return false
                        val isAllowedEmbed = scheme == "https" && (
                            host == "www.youtube.com" ||
                                host == "youtube.com" ||
                                host == "www.youtube-nocookie.com" ||
                                host == "m.youtube.com"
                            ) && url.path.orEmpty().startsWith("/embed")
                        return if (isAllowedEmbed) {
                            false
                        } else if (scheme == "https") {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, url))
                            }
                            true
                        } else {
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
                            latestOnError("Unable to load the video player. Check your connection and retry.")
                        }
                    }
                }

                controller.webView = this
                webViewRef = this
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
            container.latestOnSingleTap = { latestOnSingleTapOverlay?.invoke() }
            container.latestOnSwipeUp = { latestOnSwipeUp?.invoke() }
            container.latestOnSwipeDown = { latestOnSwipeDown?.invoke() }
            container.latestOnDoubleTapZone = { delta ->
                if (delta == 0L) {
                    controller.togglePlayPause()
                } else {
                    controller.seekBy(delta)
                    latestOnDoubleTapSeek?.invoke(delta)
                }
            }
            val webView = webViewRef ?: container.getChildAt(0) as? WebView
            if (webView != null) {
                controller.webView = webView
            }
        }
    )
}

private fun buildYouTubeIFrameHtml(videoId: String, startSeconds: Long, originUrl: String): String {
    // videoId is strictly regex-validated ^[a-zA-Z0-9_-]{11}$ before reaching this function
    val safeOrigin = originUrl.replace(Regex("[^a-zA-Z0-9.:/_-]"), "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <meta name="referrer" content="strict-origin-when-cross-origin">
          <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline' https://www.youtube.com https://*.youtube.com https://s.ytimg.com; style-src 'unsafe-inline'; img-src https://*.ytimg.com https://*.ggpht.com https://*.youtube.com data:; media-src https://*.googlevideo.com https://*.youtube.com blob:; connect-src https://*.youtube.com https://*.googlevideo.com https://*.googleapis.com; frame-src https://www.youtube.com https://www.youtube-nocookie.com https://m.youtube.com; object-src 'none'; base-uri 'none';">
          <link rel="preconnect" href="https://www.youtube.com">
          <link rel="preconnect" href="https://www.googlevideo.com">
          <link rel="preconnect" href="https://i.ytimg.com">
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000000; overflow: hidden; }
            #player, iframe { position: absolute; top: 0; right: 0; bottom: 0; left: 0; width: 100%; height: 100%; border: 0; pointer-events: none; }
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
            var playerReady = false;
            var pendingLoad = null;
            var captionsOn = false;
            var currentRate = 1;
            var currentQuality = 'auto';
            var progressTimer = null;
            var readyTimer = setTimeout(function() {
              if (!playerReady && window.MyTubeBridge) {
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

            function applyCaptions(enable) {
              captionsOn = !!enable;
              try {
                if (!player || !playerReady) return;
                if (enable) {
                  if (player.loadModule) player.loadModule('captions');
                  if (player.setOption) {
                    var tracks = player.getOption ? player.getOption('captions', 'tracklist') : null;
                    var lang = (tracks && tracks.length > 0 && tracks[0].languageCode) ? tracks[0].languageCode : 'en';
                    player.setOption('captions', 'track', { languageCode: lang });
                  }
                } else {
                  if (player.setOption) player.setOption('captions', 'track', {});
                  if (player.unloadModule) player.unloadModule('captions');
                }
              } catch (e) {}
            }

            function applyRate(rate) {
              currentRate = Number(rate) || 1;
              try {
                if (player && playerReady && player.setPlaybackRate) {
                  player.setPlaybackRate(currentRate);
                }
              } catch (e) {}
            }

            function applyQuality(q) {
              currentQuality = q || 'auto';
              try {
                if (player && playerReady && player.setPlaybackQuality) {
                  player.setPlaybackQuality(currentQuality === 'auto' ? 'default' : currentQuality);
                }
              } catch (e) {}
            }

            function onYouTubeIframeAPIReady() {
              player = new YT.Player('player', {
                host: 'https://www.youtube-nocookie.com',
                videoId: '$videoId',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  disablekb: 1,
                  enablejsapi: 1,
                  rel: 0,
                  iv_load_policy: 3,
                  modestbranding: 1,
                  playsinline: 1,
                  fs: 0,
                  cc_load_policy: 0,
                  start: $startSeconds,
                  origin: '$safeOrigin',
                  widget_referrer: '$safeOrigin'
                },
                events: {
                  'onReady': function(e) {
                    clearReadyTimer();
                    playerReady = true;
                    if (pendingLoad) {
                      var req = pendingLoad;
                      pendingLoad = null;
                      player.loadVideoById({ videoId: req.id, startSeconds: req.start || 0 });
                    }
                    var dur = (e.target && e.target.getDuration) ? e.target.getDuration() : 0;
                    if (window.MyTubeBridge) MyTubeBridge.onPlayerReady(dur || 0);
                    if (captionsOn) applyCaptions(true);
                    if (currentRate !== 1) applyRate(currentRate);
                    if (currentQuality !== 'auto') applyQuality(currentQuality);
                    clearProgressTimer();
                    progressTimer = setInterval(function() {
                      try {
                        if (player && player.getCurrentTime && player.getPlayerState && player.getPlayerState() === 1) {
                          if (window.MyTubeBridge) {
                            MyTubeBridge.onTimeUpdate(player.getCurrentTime() || 0, player.getDuration() || 0);
                          }
                        }
                      } catch (e) {}
                    }, 1000);
                  },
                  'onStateChange': function(e) {
                    clearReadyTimer();
                    if (e.data === 1) {
                      if (captionsOn) setTimeout(function() { applyCaptions(true); }, 350);
                      if (currentRate !== 1) applyRate(currentRate);
                      if (currentQuality !== 'auto') applyQuality(currentQuality);
                    }
                    if (window.MyTubeBridge) MyTubeBridge.onStateChange(e.data);
                  },
                  'onError': function(e) {
                    clearReadyTimer();
                    if (window.MyTubeBridge) MyTubeBridge.onPlayerError(e.data);
                  }
                }
              });
            }

            window.ytLoadVideo = function(id, startSec) {
              try {
                if (player && playerReady && player.loadVideoById) {
                  player.loadVideoById({ videoId: id, startSeconds: startSec || 0 });
                } else {
                  pendingLoad = { id: id, start: startSec || 0 };
                }
              } catch (e) {}
            };
            window.ytSetCaptions = applyCaptions;
            window.ytSetPlaybackRate = applyRate;
            window.ytSetQuality = applyQuality;
            window.ytPlay = function() { try { if (player && player.playVideo) player.playVideo(); } catch (e) {} };
            window.ytPause = function() { try { if (player && player.pauseVideo) player.pauseVideo(); } catch (e) {} };
            window.ytSeekTo = function(sec) { try { if (player && player.seekTo) player.seekTo(sec, true); } catch (e) {} };
            window.ytSeekBy = function(delta) {
              try {
                if (player && player.getCurrentTime && player.seekTo) {
                  var cur = Number(player.getCurrentTime()) || 0;
                  var dur = Number(player.getDuration ? player.getDuration() : 0) || 0;
                  var target = Math.max(0, cur + delta);
                  if (dur > 0) target = Math.min(dur, target);
                  player.seekTo(target, true);
                  if (window.MyTubeBridge) MyTubeBridge.onTimeUpdate(target, dur);
                }
              } catch (e) {}
            };
            window.ytMute = function() { try { if (player && player.mute) player.mute(); } catch (e) {} };
            window.ytUnmute = function() { try { if (player && player.unMute) player.unMute(); } catch (e) {} };
            window.ytSetVolume = function(v) { try { if (player && player.setVolume) player.setVolume(v); } catch (e) {} };
            window.ytDestroy = function() {
              clearProgressTimer();
              playerReady = false;
              try { if (player && player.stopVideo) player.stopVideo(); } catch (e) {}
              try { if (player && player.destroy) player.destroy(); } catch (e) {}
              player = null;
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}
