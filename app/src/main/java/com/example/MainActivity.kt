package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.InterfaceMode
import com.example.core.model.LibraryTab
import com.example.core.model.ThemeMode
import com.example.core.model.VideoItem
import com.example.core.util.DeviceUtils
import com.example.ui.MyTubeViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.GoogleSignInOutcome
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signInWithGoogle
import com.example.ui.auth.signOutFromMyTube
import com.example.ui.components.MyTubeBrandMark
import com.example.ui.phone.PhoneHomeScreen
import com.example.ui.phone.PhoneLibraryScreen
import com.example.ui.phone.PhonePlayerScreen
import com.example.ui.phone.PhoneProfileScreen
import com.example.ui.phone.PhoneSearchScreen
import com.example.ui.phone.PhoneShortsScreen
import com.example.ui.theme.MyTubeTheme
import com.example.ui.tv.TvMyTubeApp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class PhoneTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    SHORTS("Shorts", Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    SEARCH("Search", Icons.Filled.Search, Icons.Outlined.Search),
    LIBRARY("Library", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MyTubeApplication).container

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val auth = remember { Firebase.auth }

            var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
            var authLoading by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }
            var showSplash by rememberSaveable { mutableStateOf(true) }

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            LaunchedEffect(Unit) {
                if (auth.currentUser == null) {
                    val restored = attemptAutoSignIn(context)
                    if (restored != null) {
                        currentUser = restored
                    }
                }
                delay(550)
                showSplash = false
            }

            val user = currentUser
            if (user == null) {
                MyTubeTheme(themeMode = ThemeMode.DARK, reducedMotion = false) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AuthScreen(
                            isLoading = authLoading,
                            errorMessage = authError,
                            onContinueWithGoogle = {
                                if (authLoading) return@AuthScreen
                                authLoading = true
                                authError = null
                                scope.launch {
                                    when (val outcome = signInWithGoogle(context)) {
                                        is GoogleSignInOutcome.Success -> {
                                            currentUser = outcome.user
                                        }
                                        GoogleSignInOutcome.Cancelled -> Unit
                                        is GoogleSignInOutcome.Error -> {
                                            authError = outcome.message
                                        }
                                    }
                                    authLoading = false
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        AnimatedVisibility(
                            visible = showSplash,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                MyTubeBrandMark(showTagline = true)
                            }
                        }
                    }
                }
            } else {
                key(user.uid) {
                    AuthenticatedMyTubeApp(
                        container = container,
                        user = user,
                        showSplash = showSplash,
                        onSignOut = {
                            scope.launch {
                                container.libraryRepository.clearAllLocalUserData()
                                signOutFromMyTube(context)
                                currentUser = null
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedMyTubeApp(
    container: AppContainer,
    user: FirebaseUser,
    showSplash: Boolean,
    onSignOut: () -> Unit
) {
    val viewModel: MyTubeViewModel = viewModel(
        key = user.uid,
        factory = MyTubeViewModel.Factory(container, user)
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val shortsState by viewModel.shortsState.collectAsStateWithLifecycle()
    val exploreCat by viewModel.exploreCategory.collectAsStateWithLifecycle()
    val exploreVideos by viewModel.exploreVideos.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val savedVideos by viewModel.savedVideos.collectAsStateWithLifecycle()
    val selectedLibraryTab by viewModel.selectedLibraryTab.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val personalization by viewModel.personalizationSummary.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val isTvHardware = remember { DeviceUtils.isTelevisionDevice(context) }
    val useTvUi = when (settings.interfaceMode) {
        InterfaceMode.TV -> true
        InterfaceMode.PHONE -> false
        InterfaceMode.AUTO -> isTvHardware
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val shareVideo: (VideoItem) -> Unit = { video ->
        if (com.example.core.util.FormatUtils.isValidVideoId(video.id)) {
            val url = "https://www.youtube.com/watch?v=${video.id}"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, video.title)
                putExtra(Intent.EXTRA_TEXT, "${video.title}\n$url")
            }
            runCatching { context.startActivity(Intent.createChooser(intent, "Share video")) }
        }
    }

    val openInYouTube: (VideoItem) -> Unit = { video ->
        if (com.example.core.util.FormatUtils.isValidVideoId(video.id)) {
            val url = Uri.parse("https://www.youtube.com/watch?v=${video.id}")
            val intent = Intent(Intent.ACTION_VIEW, url)
            runCatching { context.startActivity(intent) }
        }
    }

    val userPhotoUrl = user.photoUrl?.toString()
    val userEmail = user.email

    MyTubeTheme(
        themeMode = settings.themeMode,
        reducedMotion = settings.reducedMotion
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (useTvUi) {
                TvMyTubeApp(
                    homeState = homeState,
                    shortsState = shortsState,
                    exploreCategory = exploreCat,
                    exploreVideos = exploreVideos,
                    searchState = searchState,
                    searchHistory = searchHistory,
                    watchHistory = watchHistory,
                    continueWatching = continueWatching,
                    savedVideos = savedVideos,
                    playerState = playerState,
                    settings = settings,
                    personalization = personalization,
                    onLoadShorts = viewModel::loadShortsFeed,
                    onSelectExploreCategory = viewModel::selectExploreCategory,
                    onSearchQueryChange = viewModel::onSearchQueryChanged,
                    onSearchSubmit = viewModel::submitSearch,
                    onClearSearch = viewModel::clearSearchInput,
                    onRemoveSearchHistory = viewModel::removeSearchHistoryItem,
                    onRefreshHome = { viewModel.loadHomeFeed(forceRefresh = true) },
                    onRefreshRecommendations = viewModel::refreshRecommendations,
                    onOpenVideo = viewModel::openVideo,
                    onClosePlayer = viewModel::closePlayer,
                    onPlaybackProgress = viewModel::onPlaybackProgress,
                    onPlaybackEnded = viewModel::onPlaybackEnded,
                    onPlaybackError = viewModel::onPlaybackError,
                    onRetryPlayback = viewModel::retryPlayback,
                    onCancelAutoplay = viewModel::cancelAutoplay,
                    onSaveToggle = viewModel::toggleSaveVideo,
                    onLikeToggle = viewModel::toggleLikeVideo,
                    onOpenInYouTube = openInYouTube,
                    onDisplayNameChange = viewModel::setDisplayName,
                    onToggleInterest = viewModel::toggleInterest,
                    onThemeChange = viewModel::setThemeMode,
                    onInterfaceModeChange = viewModel::setInterfaceMode,
                    onAutoplayChange = viewModel::setAutoplayEnabled,
                    onReducedMotionChange = viewModel::setReducedMotion,
                    onRegionChange = viewModel::setRegionCode,
                    onClearSearchHistory = viewModel::clearAllSearchHistory,
                    onClearWatchHistory = viewModel::clearWatchHistory,
                    onResetPersonalization = viewModel::resetPersonalization,
                    userEmail = userEmail,
                    userPhotoUrl = userPhotoUrl,
                    onSignOut = onSignOut,
                    onDeleteAccount = { viewModel.deleteAccount(onSignOut) },
                    modifier = if (playerState.activeVideo != null) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    }
                )
            } else {
                var currentTab by rememberSaveable { mutableStateOf(PhoneTab.HOME) }
                val homeVerticalState = rememberLazyListState()

                val openLibraryAt: (LibraryTab) -> Unit = { tab ->
                    viewModel.selectLibraryTab(tab)
                    currentTab = PhoneTab.LIBRARY
                }

                BackHandler(enabled = playerState.activeVideo == null && currentTab != PhoneTab.HOME) {
                    currentTab = PhoneTab.HOME
                }

                if (playerState.activeVideo != null) {
                    PhonePlayerScreen(
                        state = playerState,
                        onBack = viewModel::closePlayer,
                        onRelatedVideoClick = viewModel::openVideo,
                        onProgress = viewModel::onPlaybackProgress,
                        onEnded = viewModel::onPlaybackEnded,
                        onError = viewModel::onPlaybackError,
                        onRetryPlayback = viewModel::retryPlayback,
                        onToggleAutoplay = viewModel::setAutoplayEnabled,
                        onCancelAutoplay = viewModel::cancelAutoplay,
                        onToggleFullscreen = viewModel::setFullscreen,
                        onSaveToggle = viewModel::toggleSaveVideo,
                        onLikeToggle = viewModel::toggleLikeVideo,
                        onNotInterested = viewModel::markNotInterested,
                        onShare = shareVideo,
                        onOpenInYouTube = openInYouTube,
                        modifier = if (playerState.isFullscreen) Modifier.fillMaxSize()
                        else Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 0.dp
                            ) {
                                PhoneTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("bottom_nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                if (settings.reducedMotion) {
                                    fadeIn() togetherWith fadeOut()
                                } else {
                                    (fadeIn() + slideInHorizontally { it / 16 }) togetherWith
                                        (fadeOut() + slideOutHorizontally { -it / 16 })
                                }
                            },
                            label = "phoneTabTransition",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) { tab ->
                            when (tab) {
                                PhoneTab.HOME -> PhoneHomeScreen(
                                    state = homeState,
                                    verticalListState = homeVerticalState,
                                    userPhotoUrl = userPhotoUrl,
                                    onCategorySelected = viewModel::selectHomeCategory,
                                    onSearchClick = { currentTab = PhoneTab.SEARCH },
                                    onProfileClick = { currentTab = PhoneTab.PROFILE },
                                    onOpenLibraryClick = { openLibraryAt(LibraryTab.SAVED) },
                                    onRefresh = { viewModel.loadHomeFeed(forceRefresh = true) },
                                    onRefreshRecommendations = viewModel::refreshRecommendations,
                                    onVideoClick = viewModel::openVideo,
                                    onSaveToggle = viewModel::toggleSaveVideo,
                                    onLikeToggle = viewModel::toggleLikeVideo,
                                    onNotInterested = viewModel::markNotInterested,
                                    onShare = shareVideo,
                                    onOpenInYouTube = openInYouTube
                                )
                                PhoneTab.SHORTS -> PhoneShortsScreen(
                                    shortsState = shortsState,
                                    onLoadShorts = viewModel::loadShortsFeed,
                                    onLikeToggle = viewModel::toggleLikeVideo,
                                    onSaveToggle = viewModel::toggleSaveVideo,
                                    onShare = shareVideo,
                                    onOpenInYouTube = openInYouTube,
                                    onOpenLibrary = { openLibraryAt(LibraryTab.SAVED) },
                                    onShortViewed = viewModel::recordShortViewed
                                )
                                PhoneTab.SEARCH -> PhoneSearchScreen(
                                    state = searchState,
                                    recentSearches = searchHistory,
                                    onQueryChange = viewModel::onSearchQueryChanged,
                                    onSubmitSearch = viewModel::submitSearch,
                                    onClearInput = viewModel::clearSearchInput,
                                    onSortSelected = viewModel::updateSearchSort,
                                    onDurationSelected = viewModel::updateSearchDuration,
                                    onLoadMore = viewModel::loadMoreSearchResults,
                                    onRemoveHistory = viewModel::removeSearchHistoryItem,
                                    onClearAllHistory = viewModel::clearAllSearchHistory,
                                    onVideoClick = viewModel::openVideo,
                                    onSaveToggle = viewModel::toggleSaveVideo,
                                    onNotInterested = viewModel::markNotInterested,
                                    onOpenInYouTube = openInYouTube,
                                    onOpenLibrary = { openLibraryAt(LibraryTab.SAVED) }
                                )
                                PhoneTab.LIBRARY -> PhoneLibraryScreen(
                                    selectedTab = selectedLibraryTab,
                                    onTabSelected = viewModel::selectLibraryTab,
                                    watchHistory = watchHistory,
                                    continueWatching = continueWatching,
                                    savedVideos = savedVideos,
                                    onVideoClick = viewModel::openVideo,
                                    onRemoveHistoryItem = viewModel::removeHistoryItem,
                                    onClearHistory = viewModel::clearWatchHistory,
                                    onRemoveSaved = viewModel::removeSavedVideo,
                                    onSaveToggle = viewModel::toggleSaveVideo,
                                    onOpenInYouTube = openInYouTube,
                                    onExploreClick = { currentTab = PhoneTab.HOME }
                                )
                                PhoneTab.PROFILE -> PhoneProfileScreen(
                                    settings = settings,
                                    personalization = personalization,
                                    savedCount = savedVideos.size,
                                    historyCount = watchHistory.size,
                                    continueCount = continueWatching.size,
                                    userEmail = userEmail,
                                    userPhotoUrl = userPhotoUrl,
                                    onOpenLibraryTab = openLibraryAt,
                                    onDisplayNameChange = viewModel::setDisplayName,
                                    onToggleInterest = viewModel::toggleInterest,
                                    onThemeChange = viewModel::setThemeMode,
                                    onInterfaceModeChange = viewModel::setInterfaceMode,
                                    onAutoplayChange = viewModel::setAutoplayEnabled,
                                    onReducedMotionChange = viewModel::setReducedMotion,
                                    onRegionChange = viewModel::setRegionCode,
                                    onClearSearchHistory = viewModel::clearAllSearchHistory,
                                    onClearWatchHistory = viewModel::clearWatchHistory,
                                    onResetPersonalization = viewModel::resetPersonalization,
                                    onRefreshRecommendations = viewModel::refreshRecommendations,
                                    onSignOut = onSignOut,
                                    onDeleteAccount = { viewModel.deleteAccount(onSignOut) }
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    MyTubeBrandMark(showTagline = true)
                }
            }
        }
    }
}
