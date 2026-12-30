package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.model.AppError
import com.example.core.model.AppSettings
import com.example.core.model.HomeShelf
import com.example.core.model.InterfaceMode
import com.example.core.model.LibraryTab
import com.example.core.model.PersonalizationSummary
import com.example.core.model.SearchDurationFilter
import com.example.core.model.SearchFilters
import com.example.core.model.SearchHistoryItem
import com.example.core.model.SearchSortOrder
import com.example.core.model.ThemeMode
import com.example.core.model.UiState
import com.example.core.model.VideoCategory
import com.example.core.model.VideoItem
import com.example.core.model.WatchHistorySummary
import com.example.data.remote.ApiResult
import com.example.data.remote.SavedVideoDoc
import com.example.data.remote.WatchHistoryDoc
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedCategory: VideoCategory = VideoCategory.ALL,
    val spotlightVideo: VideoItem? = null,
    val shelvesState: UiState<List<HomeShelf>> = UiState.Loading,
    val isRefreshing: Boolean = false
)

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val filters: SearchFilters = SearchFilters(),
    val suggestions: List<String> = emptyList(),
    val resultsState: UiState<List<VideoItem>> = UiState.Idle,
    val nextPageToken: String? = null,
    val isLoadingMore: Boolean = false
)

data class PlayerUiState(
    val activeVideo: VideoItem? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val isLoadingRelated: Boolean = false,
    val isSaved: Boolean = false,
    val isLiked: Boolean = false,
    val isFullscreen: Boolean = false,
    val playbackError: String? = null,
    val reloadToken: Int = 0,
    val autoplayCountdownSec: Int? = null,
    val autoplayEnabled: Boolean = true
)

class MyTubeViewModel(
    private val container: AppContainer,
    private val authenticatedUser: FirebaseUser? = null
) : ViewModel() {

    private val youTubeRepo = container.youTubeRepository
    private val libraryRepo = container.libraryRepository
    private val preferencesRepo = container.preferencesRepository
    private val firestoreRepo = container.firestoreRepository
    private val recEngine = container.recommendationEngine
    private val relatedEngine = container.relatedVideosEngine

    private val uid: String? = authenticatedUser?.uid
    private var lastCloudProgressWriteMs: Long = 0L
    private var lastCloudProgressVideoId: String? = null
    private var isApplyingCloudPrefs: Boolean = false

    private val cloudWatchHistoryFlow = uid?.let { firestoreRepo.observeWatchHistory(it) } ?: flowOf(emptyList())
    private val cloudSavedVideosFlow = uid?.let { firestoreRepo.observeSavedVideos(it) } ?: flowOf(emptyList())

    val settings: StateFlow<AppSettings> = preferencesRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val searchHistory: StateFlow<List<SearchHistoryItem>> = libraryRepo.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistorySummary>> = combine(
        libraryRepo.watchHistoryFlow,
        cloudWatchHistoryFlow,
        cloudSavedVideosFlow
    ) { local, cloudHistory, cloudMarks ->
        mergeWatchHistory(local, cloudHistory, cloudMarks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<VideoItem>> = watchHistory.map { summaries ->
        summaries.filter { s ->
            val dur = s.durationSeconds
            val pos = s.positionSeconds
            dur > 30L && pos >= 10L && (pos.toFloat() / dur.toFloat()) < 0.92f
        }.map { it.video }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedVideos: StateFlow<List<VideoItem>> = combine(
        libraryRepo.savedVideosFlow,
        cloudSavedVideosFlow,
        watchHistory
    ) { localSaved, cloudDocs, history ->
        mergeSavedVideos(localSaved, cloudDocs, history)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalizationSummary: StateFlow<PersonalizationSummary> = combine(
        recEngine.summaryFlow,
        settings
    ) { summary, appSettings ->
        summary.copy(selectedInterestsCount = appSettings.selectedInterests.size)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        PersonalizationSummary(emptyList(), emptyList(), 0, 0)
    )

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _exploreCategory = MutableStateFlow(VideoCategory.ALL)
    val exploreCategory: StateFlow<VideoCategory> = _exploreCategory.asStateFlow()

    private val _exploreVideos = MutableStateFlow<UiState<List<VideoItem>>>(UiState.Idle)
    val exploreVideos: StateFlow<UiState<List<VideoItem>>> = _exploreVideos.asStateFlow()

    private val _shortsState = MutableStateFlow<UiState<List<VideoItem>>>(UiState.Idle)
    val shortsState: StateFlow<UiState<List<VideoItem>>> = _shortsState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _selectedLibraryTab = MutableStateFlow(LibraryTab.HISTORY)
    val selectedLibraryTab: StateFlow<LibraryTab> = _selectedLibraryTab.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var rawHomeShelves: List<HomeShelf> = emptyList()
    private var homeLoadJob: Job? = null
    private var exploreLoadJob: Job? = null
    private var shortsLoadJob: Job? = null
    private var searchDebounceJob: Job? = null
    private var searchExecJob: Job? = null
    private var relatedJob: Job? = null
    private var countdownJob: Job? = null
    private val seenShortIds = LinkedHashSet<String>()
    private var shortsRefreshCycle = 0

    val popularTopics = listOf(
        "Trending Music", "Gaming Highlights", "Latest Tech", "World News",
        "Science Explained", "Sports Moments", "Cinema Trailers", "Space Discovery",
        "Live Performances", "Documentaries", "Design & Art", "Coding Tutorials"
    )

    private fun isNormalLongForm(video: VideoItem): Boolean =
        video.isLive || video.durationSeconds >= VideoItem.LONG_FORM_MIN_SECONDS

    init {
        viewModelScope.launch {
            settings.collect { appSettings ->
                _playerState.update { state ->
                    if (state.autoplayEnabled != appSettings.autoplayEnabled) {
                        state.copy(autoplayEnabled = appSettings.autoplayEnabled)
                    } else state
                }
            }
        }
        viewModelScope.launch {
            youTubeRepo.clearExpiredAndOldCache()
            if (authenticatedUser != null) {
                firestoreRepo.upsertUserProfile(authenticatedUser)
                observeCloudPreferences(authenticatedUser.uid)
            }
            loadHomeFeed(forceRefresh = false)
            observeReactiveOverlays()
        }
    }

    private fun observeCloudPreferences(userId: String) {
        viewModelScope.launch {
            firestoreRepo.observeUserPreferences(userId).collect { cloudPrefs ->
                val googleName = authenticatedUser?.displayName?.trim()?.takeIf { it.isNotBlank() }
                if (cloudPrefs == null) {
                    val initialSettings = if (googleName != null && settings.value.displayName == "MyTube Viewer") {
                        preferencesRepo.setDisplayName(googleName)
                        settings.value.copy(displayName = googleName)
                    } else {
                        settings.value
                    }
                    firestoreRepo.saveUserPreferences(initialSettings)
                    return@collect
                }
                isApplyingCloudPrefs = true
                try {
                    val mapped = cloudPrefs.toAppSettings()
                    val current = settings.value
                    if (current.themeMode != mapped.themeMode) preferencesRepo.setThemeMode(mapped.themeMode)
                    if (current.interfaceMode != mapped.interfaceMode) preferencesRepo.setInterfaceMode(mapped.interfaceMode)
                    if (current.regionCode != mapped.regionCode) preferencesRepo.setRegionCode(mapped.regionCode)
                    val resolvedName = if (mapped.displayName == "MyTube Viewer" && googleName != null) googleName else mapped.displayName
                    if (current.displayName != resolvedName) preferencesRepo.setDisplayName(resolvedName)
                    if (current.autoplayEnabled != mapped.autoplayEnabled) preferencesRepo.setAutoplayEnabled(mapped.autoplayEnabled)
                    if (current.reducedMotion != mapped.reducedMotion) preferencesRepo.setReducedMotion(mapped.reducedMotion)
                    val missingInterests = mapped.selectedInterests - current.selectedInterests
                    missingInterests.forEach { preferencesRepo.toggleInterest(it) }
                } finally {
                    isApplyingCloudPrefs = false
                }
            }
        }
    }

    private fun syncPreferencesToCloud() {
        if (uid == null || isApplyingCloudPrefs) return
        viewModelScope.launch {
            delay(150)
            firestoreRepo.saveUserPreferences(settings.value)
        }
    }

    private fun mergeWatchHistory(
        local: List<WatchHistorySummary>,
        cloud: List<WatchHistoryDoc>,
        cloudMarks: List<SavedVideoDoc>
    ): List<WatchHistorySummary> {
        val marksMap = cloudMarks.associateBy { it.videoId }
        val byId = LinkedHashMap<String, WatchHistorySummary>()
        cloud.forEach { doc ->
            val mark = marksMap[doc.videoId]
            byId[doc.videoId] = doc.toSummary(
                isSaved = mark?.isSaved ?: false,
                isLiked = mark?.isLiked ?: false
            )
        }
        local.forEach { item ->
            val existing = byId[item.video.id]
            val mark = marksMap[item.video.id]
            if (existing == null || item.lastWatchedAt > existing.lastWatchedAt) {
                byId[item.video.id] = item.copy(
                    video = item.video.copy(
                        isSaved = mark?.isSaved ?: item.video.isSaved,
                        isLiked = mark?.isLiked ?: item.video.isLiked
                    )
                )
            }
        }
        return byId.values.sortedByDescending { it.lastWatchedAt }
    }

    private fun mergeSavedVideos(
        local: List<VideoItem>,
        cloudDocs: List<SavedVideoDoc>,
        history: List<WatchHistorySummary>
    ): List<VideoItem> {
        val historyMap = history.associateBy { it.video.id }
        val byId = LinkedHashMap<String, VideoItem>()
        cloudDocs.filter { it.isSaved }.forEach { doc ->
            val h = historyMap[doc.videoId]
            byId[doc.videoId] = doc.toVideoItem(
                resumePositionSeconds = h?.positionSeconds ?: 0L,
                lastWatchedAt = h?.lastWatchedAt ?: 0L
            )
        }
        local.forEach { item ->
            if (!byId.containsKey(item.id)) {
                byId[item.id] = item
            }
        }
        return byId.values.toList()
    }

    private fun observeReactiveOverlays() {
        viewModelScope.launch {
            combine(
                libraryRepo.savedIdsFlow,
                libraryRepo.likedIdsFlow,
                libraryRepo.blockedIdsFlow,
                continueWatching,
                watchHistory,
                cloudSavedVideosFlow
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val localSavedIds = values[0] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val localLikedIds = values[1] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val blockedIds = values[2] as Set<String>
                @Suppress("UNCHECKED_CAST")
                val continueList = values[3] as List<VideoItem>
                @Suppress("UNCHECKED_CAST")
                val historyList = values[4] as List<WatchHistorySummary>
                @Suppress("UNCHECKED_CAST")
                val cloudMarks = values[5] as List<SavedVideoDoc>

                val savedIds = localSavedIds + cloudMarks.filter { it.isSaved }.map { it.videoId }.toSet()
                val likedIds = localLikedIds + cloudMarks.filter { it.isLiked }.map { it.videoId }.toSet()
                OverlaySnapshot(savedIds, likedIds, blockedIds, continueList, historyList)
            }.collect { snap ->
                val activeId = _playerState.value.activeVideo?.id
                if (activeId != null) {
                    _playerState.update {
                        it.copy(
                            isSaved = snap.savedIds.contains(activeId),
                            isLiked = snap.likedIds.contains(activeId)
                        )
                    }
                }
                if (rawHomeShelves.isNotEmpty() || snap.continueList.isNotEmpty() || snap.historyList.isNotEmpty()) {
                    rebuildDisplayedHomeShelves(snap)
                }
            }
        }
    }

    private data class OverlaySnapshot(
        val savedIds: Set<String>,
        val likedIds: Set<String>,
        val blockedIds: Set<String>,
        val continueList: List<VideoItem>,
        val historyList: List<WatchHistorySummary>
    )

    fun selectLibraryTab(tab: LibraryTab) {
        _selectedLibraryTab.value = tab
    }

    fun selectHomeCategory(category: VideoCategory) {
        if (_homeState.value.selectedCategory == category) return
        _homeState.update { it.copy(selectedCategory = category) }
        viewModelScope.launch {
            rebuildDisplayedHomeShelves(currentOverlaySnapshot())
        }
        if (category != VideoCategory.ALL && rawHomeShelves.none { it.category == category }) {
            loadCategoryIntoHome(category)
        }
    }

    fun loadHomeFeed(forceRefresh: Boolean = false) {
        homeLoadJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            if (forceRefresh) {
                _homeState.update { it.copy(isRefreshing = true) }
            } else {
                _homeState.update { it.copy(shelvesState = UiState.Loading) }
            }
            val region = settings.value.regionCode.ifBlank { "US" }
            val hasKey = youTubeRepo.hasConfiguredApiKey()
            val localSnap = currentOverlaySnapshot()

            if (!hasKey && youTubeRepo.getCachedPool(1).isEmpty()) {
                rawHomeShelves = emptyList()
                val localOnly = buildLocalOnlyShelves(localSnap)
                _homeState.update {
                    it.copy(
                        isRefreshing = false,
                        spotlightVideo = null,
                        shelvesState = if (localOnly.isNotEmpty()) {
                            UiState.Success(localOnly, fromCache = true)
                        } else {
                            UiState.Error(AppError.ServiceUnavailable)
                        }
                    )
                }
                return@launch
            }

            // Fetch real YouTube Data API v3 charts (very quota-efficient: 1 unit each!)
            val fetched = coroutineScope {
                val trendingDef = async { youTubeRepo.getMostPopular(region, null, 24, forceRefresh) }
                val musicDef = async { youTubeRepo.getMostPopular(region, VideoCategory.MUSIC.youtubeCategoryId, 14, forceRefresh) }
                val gamingDef = async { youTubeRepo.getMostPopular(region, VideoCategory.GAMING.youtubeCategoryId, 14, forceRefresh) }
                val techDef = async { youTubeRepo.getMostPopular(region, VideoCategory.TECHNOLOGY.youtubeCategoryId, 14, forceRefresh) }
                val entertainmentDef = async { youTubeRepo.getMostPopular(region, VideoCategory.ENTERTAINMENT.youtubeCategoryId, 14, forceRefresh) }
                val sportsDef = async { youTubeRepo.getMostPopular(region, VideoCategory.SPORTS.youtubeCategoryId, 14, forceRefresh) }
                val educationDef = async { youTubeRepo.getMostPopular(region, VideoCategory.EDUCATION.youtubeCategoryId, 14, forceRefresh) }
                val newsDef = async { youTubeRepo.getMostPopular(region, VideoCategory.NEWS.youtubeCategoryId, 14, forceRefresh) }
                val filmDef = async { youTubeRepo.getMostPopular(region, VideoCategory.FILM.youtubeCategoryId, 14, forceRefresh) }

                HomeFetchBundle(
                    trending = trendingDef.await(),
                    music = musicDef.await(),
                    gaming = gamingDef.await(),
                    tech = techDef.await(),
                    entertainment = entertainmentDef.await(),
                    sports = sportsDef.await(),
                    education = educationDef.await(),
                    news = newsDef.await(),
                    film = filmDef.await()
                )
            }

            val allRemote = mutableListOf<HomeShelf>()
            val candidatePool = mutableListOf<VideoItem>()
            var firstError: AppError? = null

            fun consume(
                result: ApiResult<com.example.core.model.SearchPageResult>,
                id: String,
                title: String,
                category: VideoCategory?
            ) {
                when (result) {
                    is ApiResult.Success -> {
                        val longVideos = result.data.videos.filter(::isNormalLongForm)
                        if (longVideos.isNotEmpty()) {
                            allRemote.add(HomeShelf(id = id, title = title, category = category, videos = longVideos))
                            candidatePool.addAll(longVideos)
                        }
                    }
                    is ApiResult.Failure -> if (firstError == null) firstError = result.error
                }
            }

            val trendingVideos = (fetched.trending as? ApiResult.Success)?.data?.videos.orEmpty().filter(::isNormalLongForm)
            consume(fetched.trending, "trending", "Trending Now", null)

            val popularRightNow = trendingVideos.sortedByDescending { it.viewCount ?: 0L }.take(14)
            if (popularRightNow.isNotEmpty()) {
                allRemote.add(HomeShelf("popular", "Popular Videos", "Most watched right now", null, popularRightNow))
            }

            consume(fetched.music, "music", "Music", VideoCategory.MUSIC)
            consume(fetched.gaming, "gaming", "Gaming", VideoCategory.GAMING)
            consume(fetched.tech, "technology", "Technology", VideoCategory.TECHNOLOGY)
            consume(fetched.entertainment, "entertainment", "Entertainment", VideoCategory.ENTERTAINMENT)
            consume(fetched.sports, "sports", "Sports", VideoCategory.SPORTS)
            consume(fetched.education, "education", "Education", VideoCategory.EDUCATION)
            consume(fetched.news, "news", "News", VideoCategory.NEWS)
            consume(fetched.film, "film", "Film & Animation", VideoCategory.FILM)

            // Build Recently Uploaded shelf strictly from long-form (>= 5 min) videos
            val combinedUnique = (candidatePool + youTubeRepo.getCachedPool(180))
                .distinctBy { it.id }
                .filter(::isNormalLongForm)
            val recentlyUploaded = combinedUnique
                .filter { it.publishedAt.isNotBlank() }
                .sortedByDescending { it.publishedAt }
                .take(14)
            if (recentlyUploaded.isNotEmpty()) {
                allRemote.add(
                    HomeShelf(
                        id = "recently_uploaded",
                        title = "Recently Uploaded",
                        subtitle = "Newest releases across categories",
                        videos = recentlyUploaded
                    )
                )
            }

            val recentIds = localSnap.historyList.take(8).map { it.video.id }.toSet()
            val recommended = recEngine.rankForHome(
                candidates = combinedUnique,
                recentlyWatchedIds = recentIds,
                selectedInterestIds = settings.value.selectedInterests,
                maxItems = 18
            )
            if (recommended.isNotEmpty()) {
                allRemote.add(
                    0,
                    HomeShelf(
                        id = "recommended",
                        title = "Recommended for You",
                        subtitle = if (localSnap.historyList.isNotEmpty() || settings.value.selectedInterests.isNotEmpty()) {
                            "Tailored to your activity & interests"
                        } else {
                            "Picked fresh for you"
                        },
                        videos = recommended,
                        isPersonalized = true
                    )
                )
            }

            if (allRemote.isEmpty()) {
                _homeState.update {
                    it.copy(
                        isRefreshing = false,
                        spotlightVideo = null,
                        shelvesState = UiState.Error(firstError ?: AppError.EmptyResults)
                    )
                }
            } else {
                val spotlight = trendingVideos.firstOrNull { !localSnap.blockedIds.contains(it.id) }
                    ?: recommended.firstOrNull()
                _homeState.update { it.copy(spotlightVideo = spotlight, isRefreshing = false) }
                rawHomeShelves = allRemote
                rebuildDisplayedHomeShelves(localSnap)
            }
        }
    }

    private fun loadCategoryIntoHome(category: VideoCategory) {
        val catId = category.youtubeCategoryId ?: return
        viewModelScope.launch {
            val region = settings.value.regionCode.ifBlank { "US" }
            when (val res = youTubeRepo.getMostPopular(region, catId, 16)) {
                is ApiResult.Success -> {
                    val longVideos = res.data.videos.filter(::isNormalLongForm)
                    if (longVideos.isNotEmpty()) {
                        rawHomeShelves = rawHomeShelves + HomeShelf(
                            id = category.id,
                            title = category.label,
                            category = category,
                            videos = longVideos
                        )
                        rebuildDisplayedHomeShelves(currentOverlaySnapshot())
                    }
                }
                is ApiResult.Failure -> Unit
            }
        }
    }

    private fun buildLocalOnlyShelves(snap: OverlaySnapshot): List<HomeShelf> {
        val shelves = mutableListOf<HomeShelf>()
        if (snap.continueList.isNotEmpty()) {
            shelves.add(HomeShelf("continue_watching", "Continue Watching", "Pick up where you left off", null, snap.continueList))
        }
        val recently = snap.historyList.map { it.video }.take(15)
        if (recently.isNotEmpty()) {
            shelves.add(HomeShelf("recently_watched", "Recently Watched", null, null, recently))
        }
        return shelves
    }

    private fun rebuildDisplayedHomeShelves(snap: OverlaySnapshot) {
        val selected = _homeState.value.selectedCategory
        val decoratedRemote = rawHomeShelves.mapNotNull { shelf ->
            val filteredVideos = shelf.videos
                .filterNot { snap.blockedIds.contains(it.id) }
                .filter(::isNormalLongForm)
                .map { v ->
                    v.copy(
                        isSaved = snap.savedIds.contains(v.id),
                        isLiked = snap.likedIds.contains(v.id)
                    )
                }
            if (filteredVideos.isEmpty()) null else shelf.copy(videos = filteredVideos)
        }

        val combined = mutableListOf<HomeShelf>()
        if (selected == VideoCategory.ALL) {
            decoratedRemote.firstOrNull { it.id == "recommended" }?.let { combined.add(it) }
            val longContinue = snap.continueList.filter(::isNormalLongForm)
            if (longContinue.isNotEmpty()) {
                combined.add(HomeShelf("continue_watching", "Continue Watching", "Resume where you left off", null, longContinue))
            }
            decoratedRemote.firstOrNull { it.id == "trending" }?.let { combined.add(it) }
            decoratedRemote.firstOrNull { it.id == "popular" }?.let { combined.add(it) }
            decoratedRemote.firstOrNull { it.id == "recently_uploaded" }?.let { combined.add(it) }
            val recentVideos = snap.historyList.map { it.video }.filter(::isNormalLongForm).take(14)
            if (recentVideos.isNotEmpty()) {
                combined.add(HomeShelf("recently_watched", "Recently Watched", null, null, recentVideos))
            }
            decoratedRemote
                .filterNot { it.id in setOf("recommended", "trending", "popular", "recently_uploaded") }
                .forEach { combined.add(it) }
        } else {
            decoratedRemote
                .filter { shelf ->
                    shelf.category == selected || shelf.videos.any { it.categoryId == selected.youtubeCategoryId }
                }
                .forEach { shelf ->
                    if (shelf.category == selected) {
                        combined.add(shelf)
                    } else {
                        val matching = shelf.videos.filter { it.categoryId == selected.youtubeCategoryId }
                        if (matching.isNotEmpty()) combined.add(shelf.copy(videos = matching))
                    }
                }
        }

        val currentSpotlight = _homeState.value.spotlightVideo?.let { spot ->
            if (snap.blockedIds.contains(spot.id)) null
            else spot.copy(
                isSaved = snap.savedIds.contains(spot.id),
                isLiked = snap.likedIds.contains(spot.id)
            )
        }

        if (combined.isNotEmpty()) {
            _homeState.update {
                it.copy(
                    spotlightVideo = if (selected == VideoCategory.ALL) currentSpotlight else null,
                    shelvesState = UiState.Success(combined)
                )
            }
        } else if (rawHomeShelves.isNotEmpty()) {
            _homeState.update { it.copy(spotlightVideo = null, shelvesState = UiState.Error(AppError.EmptyResults)) }
        }
    }

    private suspend fun currentOverlaySnapshot(): OverlaySnapshot = OverlaySnapshot(
        savedIds = libraryRepo.savedIdsFlow.first() + savedVideos.value.map { it.id }.toSet(),
        likedIds = libraryRepo.likedIdsFlow.first(),
        blockedIds = libraryRepo.blockedIdsFlow.first(),
        continueList = continueWatching.value,
        historyList = watchHistory.value
    )

    fun refreshRecommendations() {
        viewModelScope.launch {
            val pool = youTubeRepo.getCachedPool(240).filter(::isNormalLongForm)
            if (pool.isEmpty()) {
                loadHomeFeed(forceRefresh = true)
                return@launch
            }
            val snap = currentOverlaySnapshot()
            val recentIds = snap.historyList.take(5).map { it.video.id }.toSet()
            val updated = recEngine.rankForHome(
                candidates = pool,
                recentlyWatchedIds = recentIds,
                selectedInterestIds = settings.value.selectedInterests,
                maxItems = 18
            )
            val newRecShelf = HomeShelf(
                id = "recommended",
                title = "Recommended for You",
                subtitle = "Refreshed from your activity & interests",
                videos = updated,
                isPersonalized = true
            )
            rawHomeShelves = listOf(newRecShelf) + rawHomeShelves.filterNot { it.id == "recommended" }
            rebuildDisplayedHomeShelves(snap)
            _messages.emit("Recommendations refreshed")
        }
    }

    // Explore
    fun selectExploreCategory(category: VideoCategory, forceRefresh: Boolean = false) {
        _exploreCategory.value = category
        exploreLoadJob?.cancel()
        exploreLoadJob = viewModelScope.launch {
            _exploreVideos.value = UiState.Loading
            val region = settings.value.regionCode.ifBlank { "US" }
            val result = when (category) {
                VideoCategory.ALL -> youTubeRepo.getMostPopular(region, null, 24, forceRefresh)
                VideoCategory.SCIENCE -> youTubeRepo.searchVideos(
                    query = "science documentary innovation explained",
                    regionCode = region,
                    maxResults = 20,
                    forceRefresh = forceRefresh
                )
                else -> youTubeRepo.getMostPopular(
                    regionCode = region,
                    categoryId = category.youtubeCategoryId,
                    maxResults = 20,
                    forceRefresh = forceRefresh
                )
            }
            when (result) {
                is ApiResult.Success -> {
                    val savedIds = libraryRepo.savedIdsFlow.first() + savedVideos.value.map { it.id }.toSet()
                    val blocked = libraryRepo.blockedIdsFlow.first()
                    val items = result.data.videos
                        .filterNot { blocked.contains(it.id) }
                        .filter(::isNormalLongForm)
                        .map { it.copy(isSaved = savedIds.contains(it.id)) }
                    _exploreVideos.value = if (items.isEmpty()) UiState.Error(AppError.EmptyResults)
                    else UiState.Success(items, fromCache = result.fromCache)
                }
                is ApiResult.Failure -> _exploreVideos.value = UiState.Error(result.error)
            }
        }
    }

    // Dedicated Shorts Feed (strictly < 5 minutes, strongly personalized & anti-repeat)
    fun recordShortViewed(video: VideoItem) {
        if (!video.isShortForm) return
        if (seenShortIds.size >= 200) {
            val firstKey = seenShortIds.firstOrNull()
            if (firstKey != null) seenShortIds.remove(firstKey)
        }
        seenShortIds.add(video.id)
        viewModelScope.launch {
            recEngine.recordVideoWatched(video, completionRatio = 0.8f)
        }
    }

    fun loadShortsFeed(forceRefresh: Boolean = false) {
        if (!forceRefresh && _shortsState.value is UiState.Success) return
        shortsLoadJob?.cancel()
        shortsLoadJob = viewModelScope.launch {
            _shortsState.value = UiState.Loading
            val region = settings.value.regionCode.ifBlank { "US" }
            val savedIds = libraryRepo.savedIdsFlow.first() + savedVideos.value.map { it.id }.toSet()
            val likedIds = libraryRepo.likedIdsFlow.first()
            val blocked = libraryRepo.blockedIdsFlow.first()
            val recentWatchedIds = watchHistory.value.take(25).map { it.video.id }.toSet()
            val selectedInterests = settings.value.selectedInterests

            // Build personalized Shorts queries from user's real watch history, selected interests & recent searches
            val summary = personalizationSummary.value
            val querySeeds = buildList {
                summary.topCategories.take(2).forEach { (label, _) ->
                    add("$label #shorts")
                }
                summary.topChannels.firstOrNull()?.let { (ch, _) ->
                    add("$ch #shorts")
                }
                searchHistory.value.take(2).forEach { item ->
                    if (item.query.isNotBlank()) add("${item.query} #shorts")
                }
                selectedInterests.take(2).forEach { id ->
                    VideoCategory.entries.firstOrNull { it.id == id }?.let { add("${it.label} #shorts") }
                }
                add("#shorts trending")
                add("viral funny moments #shorts")
                add("highlights amazing #shorts")
            }.map { it.trim() }.distinct()

            val primaryIdx = shortsRefreshCycle % querySeeds.size
            val secondaryIdx = (shortsRefreshCycle + 1) % querySeeds.size
            shortsRefreshCycle++

            val q1 = querySeeds[primaryIdx]
            val q2 = querySeeds[secondaryIdx]

            val (res1, res2) = coroutineScope {
                val d1 = async {
                    youTubeRepo.searchVideos(
                        query = q1,
                        filters = SearchFilters(
                            order = if (shortsRefreshCycle % 2 == 0) SearchSortOrder.DATE else SearchSortOrder.RELEVANCE,
                            duration = SearchDurationFilter.SHORT
                        ),
                        regionCode = region,
                        maxResults = 20,
                        forceRefresh = forceRefresh
                    )
                }
                val d2 = async {
                    if (q2 != q1) {
                        youTubeRepo.searchVideos(
                            query = q2,
                            filters = SearchFilters(
                                order = SearchSortOrder.RELEVANCE,
                                duration = SearchDurationFilter.SHORT
                            ),
                            regionCode = region,
                            maxResults = 16,
                            forceRefresh = forceRefresh
                        )
                    } else null
                }
                d1.await() to d2.await()
            }

            val remoteShorts = buildList {
                (res1 as? ApiResult.Success)?.data?.videos?.let(::addAll)
                (res2 as? ApiResult.Success)?.data?.videos?.let(::addAll)
            }

            val cachedShorts = youTubeRepo.getCachedPool(280)
            val combinedCandidates = (remoteShorts + cachedShorts).distinctBy { it.id }

            // If user already watched every single eligible short in pool, reset seen set to keep feed alive
            val eligibleCount = combinedCandidates.count { it.isShortForm && it.isEmbeddable && !blocked.contains(it.id) }
            if (eligibleCount > 0 && seenShortIds.size >= eligibleCount) {
                seenShortIds.clear()
            }

            val ranked = recEngine.rankShortsForUser(
                candidates = combinedCandidates,
                seenShortIds = seenShortIds,
                recentlyWatchedIds = recentWatchedIds,
                selectedInterestIds = selectedInterests,
                maxItems = 30
            ).map { v ->
                v.copy(
                    isSaved = savedIds.contains(v.id),
                    isLiked = likedIds.contains(v.id)
                )
            }

            _shortsState.value = when {
                ranked.isNotEmpty() -> UiState.Success(ranked, fromCache = remoteShorts.isEmpty())
                res1 is ApiResult.Failure -> UiState.Error(res1.error)
                else -> UiState.Error(AppError.EmptyResults)
            }
        }
    }

    // Search
    fun onSearchQueryChanged(newQuery: String) {
        _searchState.update { it.copy(query = newQuery) }
        searchDebounceJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _searchState.update { it.copy(suggestions = emptyList()) }
            return
        }
        val lower = trimmed.lowercase()
        val historyMatches = searchHistory.value
            .map { it.query }
            .filter { it.lowercase().contains(lower) }
            .take(4)
        // Show matching history items immediately with zero typing lag
        val instant = historyMatches
            .distinctBy { s -> s.lowercase() }
            .take(6)
        _searchState.update { it.copy(suggestions = instant) }

        searchDebounceJob = viewModelScope.launch {
            delay(180)
            val region = settings.value.regionCode.ifBlank { "US" }
            val liveSuggestions = youTubeRepo.getSearchSuggestions(
                query = trimmed,
                regionCode = region,
                maxResults = 8
            )
            val cachedTitleMatches = youTubeRepo.getCachedPool(80)
                .filter(::isNormalLongForm)
                .map { it.title }
                .filter { it.lowercase().contains(lower) }
                .take(3)
            val merged = (historyMatches + liveSuggestions + cachedTitleMatches)
                .distinctBy { s -> s.lowercase() }
                .take(10)
            // Guard against stale async responses overwriting newer typing
            if (_searchState.value.query.trim().equals(trimmed, ignoreCase = true)) {
                _searchState.update { it.copy(suggestions = merged) }
            }
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val target = (queryOverride ?: _searchState.value.query).trim()
        if (target.isEmpty()) {
            _searchState.update { it.copy(resultsState = UiState.Error(AppError.EmptyResults)) }
            return
        }
        _searchState.update {
            it.copy(
                query = target,
                submittedQuery = target,
                suggestions = emptyList(),
                nextPageToken = null
            )
        }
        executeSearch(target, _searchState.value.filters, pageToken = null, append = false)
        viewModelScope.launch {
            libraryRepo.addSearchQuery(target)
            recEngine.recordSearchQuery(target)
        }
    }

    fun updateSearchSort(order: SearchSortOrder) {
        val updated = _searchState.value.filters.copy(order = order)
        _searchState.update { it.copy(filters = updated) }
        if (_searchState.value.submittedQuery.isNotBlank()) {
            executeSearch(_searchState.value.submittedQuery, updated, pageToken = null, append = false)
        }
    }

    fun updateSearchDuration(duration: SearchDurationFilter) {
        val updated = _searchState.value.filters.copy(duration = duration)
        _searchState.update { it.copy(filters = updated) }
        if (_searchState.value.submittedQuery.isNotBlank()) {
            executeSearch(_searchState.value.submittedQuery, updated, pageToken = null, append = false)
        }
    }

    fun loadMoreSearchResults() {
        val state = _searchState.value
        val token = state.nextPageToken ?: return
        if (state.isLoadingMore || state.submittedQuery.isBlank()) return
        executeSearch(state.submittedQuery, state.filters, pageToken = token, append = true)
    }

    fun clearSearchInput() {
        _searchState.update {
            it.copy(
                query = "",
                submittedQuery = "",
                suggestions = emptyList(),
                resultsState = UiState.Idle,
                nextPageToken = null
            )
        }
    }

    fun removeSearchHistoryItem(query: String) {
        viewModelScope.launch { libraryRepo.removeSearchQuery(query) }
    }

    fun clearAllSearchHistory() {
        viewModelScope.launch {
            libraryRepo.clearSearchHistory()
            _messages.emit("Search history cleared")
        }
    }

    private fun executeSearch(
        query: String,
        filters: SearchFilters,
        pageToken: String?,
        append: Boolean
    ) {
        searchExecJob?.cancel()
        searchExecJob = viewModelScope.launch {
            if (append) {
                _searchState.update { it.copy(isLoadingMore = true) }
            } else {
                _searchState.update { it.copy(resultsState = UiState.Loading) }
            }
            val region = settings.value.regionCode.ifBlank { "US" }
            when (
                val res = youTubeRepo.searchVideos(
                    query = query,
                    filters = filters,
                    regionCode = region,
                    pageToken = pageToken,
                    maxResults = 20
                )
            ) {
                is ApiResult.Success -> {
                    val savedIds = libraryRepo.savedIdsFlow.first() + savedVideos.value.map { it.id }.toSet()
                    val blocked = libraryRepo.blockedIdsFlow.first()
                    val incoming = res.data.videos
                        .filterNot { blocked.contains(it.id) }
                        .filter(::isNormalLongForm)
                        .map { it.copy(isSaved = savedIds.contains(it.id)) }
                    if (append) {
                        val existing = (_searchState.value.resultsState as? UiState.Success)?.data.orEmpty()
                        _searchState.update {
                            it.copy(
                                resultsState = UiState.Success((existing + incoming).distinctBy { v -> v.id }, fromCache = res.fromCache),
                                nextPageToken = res.data.nextPageToken,
                                isLoadingMore = false
                            )
                        }
                    } else {
                        _searchState.update {
                            it.copy(
                                resultsState = if (incoming.isEmpty()) UiState.Error(AppError.EmptyResults)
                                else UiState.Success(incoming, fromCache = res.fromCache),
                                nextPageToken = res.data.nextPageToken,
                                isLoadingMore = false
                            )
                        }
                    }
                }
                is ApiResult.Failure -> {
                    _searchState.update {
                        it.copy(
                            isLoadingMore = false,
                            resultsState = if (append) it.resultsState else UiState.Error(res.error)
                        )
                    }
                }
            }
        }
    }

    // Video Player
    fun openVideo(video: VideoItem) {
        countdownJob?.cancel()
        relatedJob?.cancel()
        _playerState.update {
            PlayerUiState(
                activeVideo = video,
                relatedVideos = emptyList(),
                isLoadingRelated = true,
                isSaved = video.isSaved,
                isLiked = video.isLiked,
                autoplayEnabled = settings.value.autoplayEnabled
            )
        }
        viewModelScope.launch {
            libraryRepo.recordWatchStart(video)
            if (uid != null) {
                firestoreRepo.upsertWatchHistory(video)
            }
            val savedIds = libraryRepo.savedIdsFlow.first() + savedVideos.value.map { it.id }.toSet()
            val likedIds = libraryRepo.likedIdsFlow.first()
            _playerState.update {
                it.copy(
                    isSaved = savedIds.contains(video.id),
                    isLiked = likedIds.contains(video.id)
                )
            }
            recEngine.recordVideoWatched(video, video.watchProgress)

            val enriched = if (video.tags.isEmpty() || video.description.isBlank()) {
                when (val fetched = youTubeRepo.getVideoById(video.id)) {
                    is ApiResult.Success -> fetched.data.copy(
                        resumePositionSeconds = video.resumePositionSeconds,
                        isSaved = savedIds.contains(video.id),
                        isLiked = likedIds.contains(video.id)
                    )
                    is ApiResult.Failure -> video
                }
            } else video

            _playerState.update {
                if (it.activeVideo?.id == video.id) it.copy(activeVideo = enriched) else it
            }
            loadRelatedFor(enriched)
        }
    }

    private fun loadRelatedFor(video: VideoItem) {
        relatedJob?.cancel()
        relatedJob = viewModelScope.launch {
            val region = settings.value.regionCode.ifBlank { "US" }
            val savedIds = libraryRepo.savedIdsFlow.first() + savedVideos.value.map { it.id }.toSet()

            // Immediately display cached context-ranked suggestions while fresh results load
            val instant = relatedEngine.getInstantCachedRelated(video, regionCode = region, maxItems = 20)
            if (instant.isNotEmpty()) {
                _playerState.update { state ->
                    if (state.activeVideo?.id == video.id) {
                        state.copy(
                            relatedVideos = instant.map { it.copy(isSaved = savedIds.contains(it.id)) },
                            isLoadingRelated = false
                        )
                    } else state
                }
            } else {
                _playerState.update { it.copy(isLoadingRelated = true) }
            }

            val related = relatedEngine.loadRelatedVideos(video, regionCode = region, maxItems = 20)
            _playerState.update { state ->
                if (state.activeVideo?.id == video.id) {
                    state.copy(
                        relatedVideos = if (related.isNotEmpty()) {
                            related.map { it.copy(isSaved = savedIds.contains(it.id)) }
                        } else state.relatedVideos,
                        isLoadingRelated = false
                    )
                } else state
            }
        }
    }

    fun onPlaybackProgress(videoId: String, positionSeconds: Long, durationSeconds: Long) {
        if (positionSeconds <= 0L) return
        viewModelScope.launch {
            libraryRepo.updateWatchProgress(videoId, positionSeconds, durationSeconds)
            val now = System.currentTimeMillis()
            if (uid != null && (videoId != lastCloudProgressVideoId || now - lastCloudProgressWriteMs >= 15_000L)) {
                lastCloudProgressVideoId = videoId
                lastCloudProgressWriteMs = now
                firestoreRepo.updateWatchProgress(videoId, positionSeconds, durationSeconds)
            }
            val active = _playerState.value.activeVideo
            if (active != null && active.id == videoId && durationSeconds > 0L) {
                val ratio = positionSeconds.toFloat() / durationSeconds.toFloat()
                if (ratio >= 0.5f && active.watchProgress < 0.5f) {
                    recEngine.recordVideoWatched(active, ratio)
                }
            }
        }
    }

    fun onPlaybackError(message: String) {
        _playerState.update { it.copy(playbackError = message) }
    }

    fun retryPlayback() {
        _playerState.update {
            it.copy(
                playbackError = null,
                reloadToken = it.reloadToken + 1
            )
        }
    }

    fun onPlaybackEnded() {
        val nextVideo = _playerState.value.relatedVideos.firstOrNull() ?: return
        if (!_playerState.value.autoplayEnabled) return
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (sec in 5 downTo 1) {
                if (!_playerState.value.autoplayEnabled) {
                    _playerState.update { it.copy(autoplayCountdownSec = null) }
                    return@launch
                }
                _playerState.update { it.copy(autoplayCountdownSec = sec) }
                delay(1000)
            }
            _playerState.update { it.copy(autoplayCountdownSec = null) }
            openVideo(nextVideo)
        }
    }

    fun cancelAutoplay() {
        countdownJob?.cancel()
        _playerState.update { it.copy(autoplayCountdownSec = null) }
    }

    fun setFullscreen(fullscreen: Boolean) {
        _playerState.update { it.copy(isFullscreen = fullscreen) }
    }

    fun closePlayer() {
        countdownJob?.cancel()
        relatedJob?.cancel()
        _playerState.value = PlayerUiState(autoplayEnabled = settings.value.autoplayEnabled)
    }

    // Library & Feedback Actions
    fun toggleSaveVideo(video: VideoItem) {
        viewModelScope.launch {
            val saved = libraryRepo.toggleSaved(video)
            val liked = libraryRepo.likedIdsFlow.first().contains(video.id)
            if (uid != null) {
                firestoreRepo.upsertSavedState(video, isSaved = saved, isLiked = liked)
            }
            recEngine.recordVideoSaved(video, saved)
            if (_playerState.value.activeVideo?.id == video.id) {
                _playerState.update { it.copy(isSaved = saved) }
            }
            _messages.emit(if (saved) "Saved to Library" else "Removed from Saved")
        }
    }

    fun toggleLikeVideo(video: VideoItem) {
        viewModelScope.launch {
            val liked = libraryRepo.toggleLiked(video)
            val saved = libraryRepo.savedIdsFlow.first().contains(video.id)
            if (uid != null) {
                firestoreRepo.upsertSavedState(video, isSaved = saved, isLiked = liked)
            }
            recEngine.recordVideoLiked(video, liked)
            if (_playerState.value.activeVideo?.id == video.id) {
                _playerState.update { it.copy(isLiked = liked) }
            }
            _messages.emit(if (liked) "Liked video" else "Like removed")
        }
    }

    fun markNotInterested(video: VideoItem) {
        viewModelScope.launch {
            libraryRepo.markNotInterested(video)
            recEngine.recordNotInterested(video)
            _messages.emit("We'll show fewer videos like this")
        }
    }

    fun removeHistoryItem(videoId: String) {
        viewModelScope.launch {
            libraryRepo.removeHistoryItem(videoId)
            if (uid != null) firestoreRepo.deleteWatchHistoryItem(videoId)
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            libraryRepo.clearWatchHistory()
            if (uid != null) firestoreRepo.clearWatchHistory()
            _messages.emit("Watch history cleared")
        }
    }

    fun removeSavedVideo(videoId: String) {
        viewModelScope.launch {
            libraryRepo.removeSaved(videoId)
            if (uid != null) firestoreRepo.removeSavedVideo(videoId)
        }
    }

    fun resetPersonalization() {
        viewModelScope.launch {
            recEngine.resetPersonalization()
            preferencesRepo.clearSelectedInterests()
            syncPreferencesToCloud()
            _messages.emit("Personalization reset")
            refreshRecommendations()
        }
    }

    // Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepo.setThemeMode(mode)
            syncPreferencesToCloud()
        }
    }

    fun setAutoplayEnabled(enabled: Boolean) {
        if (!enabled) {
            countdownJob?.cancel()
        }
        _playerState.update {
            it.copy(
                autoplayEnabled = enabled,
                autoplayCountdownSec = if (!enabled) null else it.autoplayCountdownSec
            )
        }
        viewModelScope.launch {
            preferencesRepo.setAutoplayEnabled(enabled)
            syncPreferencesToCloud()
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setReducedMotion(enabled)
            syncPreferencesToCloud()
        }
    }

    fun setInterfaceMode(mode: InterfaceMode) {
        viewModelScope.launch {
            preferencesRepo.setInterfaceMode(mode)
            syncPreferencesToCloud()
        }
    }

    fun setRegionCode(code: String) {
        viewModelScope.launch {
            preferencesRepo.setRegionCode(code)
            syncPreferencesToCloud()
            youTubeRepo.clearApiResponseCache()
            loadHomeFeed(forceRefresh = true)
        }
    }

    fun setDisplayName(name: String) {
        viewModelScope.launch {
            preferencesRepo.setDisplayName(name)
            if (uid != null) {
                firestoreRepo.updateProfileDisplayName(name)
                syncPreferencesToCloud()
            }
            _messages.emit("Profile updated")
        }
    }

    fun toggleInterest(category: VideoCategory) {
        viewModelScope.launch {
            preferencesRepo.toggleInterest(category.id)
            syncPreferencesToCloud()
            refreshRecommendations()
        }
    }

    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            val result = firestoreRepo.deleteAllUserDataAndAccount()
            result.fold(
                onSuccess = {
                    libraryRepo.clearAllLocalUserData()
                    preferencesRepo.clearSelectedInterests()
                    _messages.emit("Account deleted")
                    onComplete()
                },
                onFailure = { err ->
                    val message = if (err is FirebaseAuthRecentLoginRequiredException) {
                        "For security, please sign out and sign back in before deleting your account."
                    } else {
                        "Could not delete account right now. Please try again."
                    }
                    _messages.emit(message)
                }
            )
        }
    }

    private data class HomeFetchBundle(
        val trending: ApiResult<com.example.core.model.SearchPageResult>,
        val music: ApiResult<com.example.core.model.SearchPageResult>,
        val gaming: ApiResult<com.example.core.model.SearchPageResult>,
        val tech: ApiResult<com.example.core.model.SearchPageResult>,
        val entertainment: ApiResult<com.example.core.model.SearchPageResult>,
        val sports: ApiResult<com.example.core.model.SearchPageResult>,
        val education: ApiResult<com.example.core.model.SearchPageResult>,
        val news: ApiResult<com.example.core.model.SearchPageResult>,
        val film: ApiResult<com.example.core.model.SearchPageResult>
    )

    class Factory(
        private val container: AppContainer,
        private val authenticatedUser: FirebaseUser? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MyTubeViewModel(container, authenticatedUser) as T
        }
    }
}
