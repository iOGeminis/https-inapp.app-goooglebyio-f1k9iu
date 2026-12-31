package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppDestination
import com.example.data.BookmarkEntry
import com.example.data.BrowserRepository
import com.example.data.GOOGLE_MX_HOME_URL
import com.example.data.HistoryEntry
import com.example.data.SearchMode
import com.example.data.SearchUrlResolver
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowserNavigationRequest(
    val id: Long,
    val url: String
)

data class BrowserUiState(
    val destination: AppDestination = AppDestination.SEARCH,
    val searchQuery: String = "",
    val selectedMode: SearchMode = SearchMode.ALL,
    val currentUrl: String = GOOGLE_MX_HOME_URL,
    val currentTitle: String = "Google México",
    val loadProgress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val sslErrorActive: Boolean = false,
    val loadErrorMessage: String? = null,
    val rendererCrashed: Boolean = false,
    val useSoftwareLayer: Boolean = false,
    val webViewGeneration: Int = 0,
    val savedFilterQuery: String = "",
    val navigationRequest: BrowserNavigationRequest? = null,
    val hasOpenedBrowserOnce: Boolean = false
)

sealed class UiEvent {
    data class ShowMessage(val messageResId: Int) : UiEvent()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BrowserRepository

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var requestCounter: Long = 0L

    init {
        val db = AppDatabase.getInstance(application)
        repository = BrowserRepository(
            historyDao = db.historyDao(),
            bookmarkDao = db.bookmarkDao()
        )
    }

    val history: StateFlow<List<HistoryEntry>> = repository.history
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val bookmarks: StateFlow<List<BookmarkEntry>> = repository.bookmarks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val isCurrentPageBookmarked: StateFlow<Boolean> = combine(
        _uiState,
        bookmarks
    ) { state, savedList ->
        savedList.any { it.url == state.currentUrl }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    fun selectDestination(destination: AppDestination) {
        _uiState.update { current ->
            val shouldInitRequest = destination == AppDestination.BROWSE && !current.hasOpenedBrowserOnce
            current.copy(
                destination = destination,
                hasOpenedBrowserOnce = current.hasOpenedBrowserOnce || destination == AppDestination.BROWSE,
                navigationRequest = if (shouldInitRequest) {
                    nextRequest(GOOGLE_MX_HOME_URL)
                } else {
                    current.navigationRequest
                }
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateSavedFilter(query: String) {
        _uiState.update { it.copy(savedFilterQuery = query) }
    }

    fun selectSearchMode(mode: SearchMode, launchIfQueryPresent: Boolean = false) {
        val query = _uiState.value.searchQuery.trim()
        _uiState.update { it.copy(selectedMode = mode) }
        if (launchIfQueryPresent && query.isNotEmpty()) {
            submitSearch(query, mode)
        }
    }

    fun submitSearch(rawInput: String = _uiState.value.searchQuery, mode: SearchMode = _uiState.value.selectedMode) {
        val trimmed = rawInput.trim()
        val resolvedUrl = SearchUrlResolver.resolveInput(trimmed, mode)
        val isSearchQuery = trimmed.isNotEmpty() && !trimmed.startsWith("http", ignoreCase = true) &&
            !resolvedUrl.equals("https://$trimmed", ignoreCase = true)

        _uiState.update {
            it.copy(
                searchQuery = trimmed,
                selectedMode = mode,
                destination = AppDestination.BROWSE,
                currentUrl = resolvedUrl,
                currentTitle = SearchUrlResolver.extractTitleFallback(trimmed, resolvedUrl),
                sslErrorActive = false,
                loadErrorMessage = null,
                hasOpenedBrowserOnce = true,
                navigationRequest = nextRequest(resolvedUrl)
            )
        }

        if (trimmed.isNotEmpty()) {
            viewModelScope.launch {
                repository.recordVisit(
                    title = SearchUrlResolver.extractTitleFallback(trimmed, resolvedUrl),
                    url = resolvedUrl,
                    queryText = trimmed,
                    isSearchQuery = isSearchQuery
                )
            }
        }
    }

    fun openUrl(url: String, title: String = "", queryLabel: String = "", isSearch: Boolean = false) {
        val normalized = SearchUrlResolver.resolveInput(url, SearchMode.ALL)
        _uiState.update {
            it.copy(
                destination = AppDestination.BROWSE,
                currentUrl = normalized,
                currentTitle = title.ifBlank { SearchUrlResolver.displayHost(normalized) },
                sslErrorActive = false,
                loadErrorMessage = null,
                hasOpenedBrowserOnce = true,
                navigationRequest = nextRequest(normalized)
            )
        }

        viewModelScope.launch {
            repository.recordVisit(
                title = title.ifBlank { SearchUrlResolver.displayHost(normalized) },
                url = normalized,
                queryText = queryLabel.ifBlank { title },
                isSearchQuery = isSearch
            )
        }
    }

    fun openGoogleMxHome() {
        openUrl(GOOGLE_MX_HOME_URL, title = "Google México", queryLabel = "google.com.mx", isSearch = false)
    }

    fun openShortcutMode(mode: SearchMode) {
        val target = SearchUrlResolver.modeUrl(mode, _uiState.value.searchQuery)
        openUrl(target, title = "Google MX", queryLabel = _uiState.value.searchQuery, isSearch = _uiState.value.searchQuery.isNotBlank())
    }

    fun onNavigationRequestConsumed(requestId: Long) {
        _uiState.update { current ->
            if (current.navigationRequest?.id == requestId) {
                current.copy(navigationRequest = null)
            } else {
                current
            }
        }
    }

    fun onPageStarted(url: String) {
        _uiState.update {
            it.copy(
                currentUrl = url,
                isLoading = true,
                sslErrorActive = false,
                loadErrorMessage = null
            )
        }
    }

    fun onPageFinished(url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) {
        val cleanTitle = title.trim().ifBlank { SearchUrlResolver.displayHost(url) }
        _uiState.update {
            it.copy(
                currentUrl = url,
                currentTitle = cleanTitle,
                isLoading = false,
                loadProgress = 100,
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
        if (SearchUrlResolver.isSafeWebUrl(url) && !_uiState.value.sslErrorActive) {
            viewModelScope.launch {
                repository.recordVisit(
                    title = cleanTitle,
                    url = url,
                    queryText = cleanTitle,
                    isSearchQuery = url.contains("/search?", ignoreCase = true)
                )
            }
        }
    }

    fun onProgressChanged(progress: Int) {
        _uiState.update {
            it.copy(
                loadProgress = progress,
                isLoading = progress in 1..99
            )
        }
    }

    fun onHistoryStateChanged(canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.update {
            it.copy(
                canGoBack = canGoBack,
                canGoForward = canGoForward
            )
        }
    }

    fun onSslError() {
        _uiState.update {
            it.copy(
                isLoading = false,
                sslErrorActive = true,
                loadErrorMessage = null
            )
        }
    }

    fun onLoadError(description: String?) {
        _uiState.update {
            it.copy(
                isLoading = false,
                loadErrorMessage = description ?: "ERR_CONNECTION"
            )
        }
    }

    fun onRendererCrashed() {
        _uiState.update { current ->
            if (!current.useSoftwareLayer) {
                // Auto-recover once by falling back to software layer rendering
                // (avoids crashes on devices/emulators without a GPU rendernode)
                current.copy(
                    isLoading = false,
                    rendererCrashed = false,
                    useSoftwareLayer = true,
                    webViewGeneration = current.webViewGeneration + 1,
                    navigationRequest = nextRequest(current.currentUrl)
                )
            } else {
                // Already on software layer — show recovery overlay to avoid crash loops
                current.copy(
                    isLoading = false,
                    rendererCrashed = true,
                    loadErrorMessage = null
                )
            }
        }
    }

    fun retryAfterRendererCrash() {
        _uiState.update { current ->
            current.copy(
                isLoading = false,
                rendererCrashed = false,
                sslErrorActive = false,
                loadErrorMessage = null,
                webViewGeneration = current.webViewGeneration + 1,
                navigationRequest = nextRequest(current.currentUrl)
            )
        }
    }

    fun toggleCurrentBookmark() {
        val state = _uiState.value
        viewModelScope.launch {
            val added = repository.toggleBookmark(state.currentTitle, state.currentUrl)
            _events.tryEmit(
                UiEvent.ShowMessage(
                    if (added) com.example.R.string.browser_bookmark_added
                    else com.example.R.string.browser_bookmark_removed
                )
            )
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _events.tryEmit(UiEvent.ShowMessage(com.example.R.string.browser_history_cleared))
        }
    }

    fun notifyMessage(messageResId: Int) {
        _events.tryEmit(UiEvent.ShowMessage(messageResId))
    }

    private fun nextRequest(url: String): BrowserNavigationRequest {
        requestCounter += 1L
        return BrowserNavigationRequest(id = requestCounter, url = url)
    }
}
