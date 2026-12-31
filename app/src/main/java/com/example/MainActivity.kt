package com.example

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDestination
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.HomeSearchScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.state.BrowserViewModel
import com.example.ui.state.UiEvent
import com.example.ui.theme.BuscadorMxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BuscadorMxTheme {
                BuscadorMxApp()
            }
        }
    }
}

private data class NavTabItem(
    val destination: AppDestination,
    val labelResId: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun BuscadorMxApp(
    viewModel: BrowserViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val isCurrentBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val savedWebViewState = remember { Bundle() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(context.getString(event.messageResId))
                }
            }
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()?.trim().orEmpty()
            if (spokenText.isNotEmpty()) {
                viewModel.submitSearch(spokenText)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.cd_voice_search))
        }
        try {
            voiceSearchLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.notifyMessage(R.string.browser_voice_error)
        }
    }

    val navItems = remember {
        listOf(
            NavTabItem(
                destination = AppDestination.SEARCH,
                labelResId = R.string.nav_search,
                selectedIcon = Icons.Rounded.Search,
                unselectedIcon = Icons.Outlined.Search,
                testTag = "nav_tab_search"
            ),
            NavTabItem(
                destination = AppDestination.BROWSE,
                labelResId = R.string.nav_browse,
                selectedIcon = Icons.Rounded.Public,
                unselectedIcon = Icons.Outlined.Public,
                testTag = "nav_tab_browse"
            ),
            NavTabItem(
                destination = AppDestination.SAVED,
                labelResId = R.string.nav_saved,
                selectedIcon = Icons.Rounded.Bookmarks,
                unselectedIcon = Icons.Outlined.Bookmarks,
                testTag = "nav_tab_saved"
            )
        )
    }

    // Back handler for Saved tab returning to Search home
    BackHandler(enabled = uiState.destination == AppDestination.SAVED) {
        viewModel.selectDestination(AppDestination.SEARCH)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = uiState.destination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelResId)
                                    )
                                },
                                label = { Text(stringResource(item.labelResId)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { item ->
                            val selected = uiState.destination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelResId)
                                    )
                                },
                                label = { Text(stringResource(item.labelResId)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (uiState.destination) {
                        AppDestination.SEARCH -> {
                            HomeSearchScreen(
                                searchQuery = uiState.searchQuery,
                                selectedMode = uiState.selectedMode,
                                recentHistory = history,
                                onQueryChange = viewModel::updateSearchQuery,
                                onSubmitSearch = { viewModel.submitSearch() },
                                onModeSelect = { mode ->
                                    viewModel.selectSearchMode(mode, launchIfQueryPresent = true)
                                },
                                onVoiceSearch = launchVoiceSearch,
                                onOpenGoogleMx = viewModel::openGoogleMxHome,
                                onOpenUrl = { url, title ->
                                    viewModel.openUrl(url, title = title)
                                },
                                onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                onClearHistory = viewModel::clearHistory
                            )
                        }

                        AppDestination.BROWSE -> {
                            BrowserScreen(
                                uiState = uiState,
                                isBookmarked = isCurrentBookmarked,
                                savedWebViewState = savedWebViewState,
                                onBackToSearch = {
                                    viewModel.selectDestination(AppDestination.SEARCH)
                                },
                                onSubmitAddress = { address ->
                                    viewModel.submitSearch(address)
                                },
                                onHomeClick = viewModel::openGoogleMxHome,
                                onToggleBookmark = viewModel::toggleCurrentBookmark,
                                onPageStarted = viewModel::onPageStarted,
                                onPageFinished = viewModel::onPageFinished,
                                onProgressChanged = viewModel::onProgressChanged,
                                onHistoryStateChanged = viewModel::onHistoryStateChanged,
                                onSslError = viewModel::onSslError,
                                onLoadError = viewModel::onLoadError,
                                onRendererCrashed = viewModel::onRendererCrashed,
                                onRetryAfterCrash = viewModel::retryAfterRendererCrash,
                                onNavigationRequestConsumed = viewModel::onNavigationRequestConsumed,
                                onNotifyMessage = viewModel::notifyMessage
                            )
                        }

                        AppDestination.SAVED -> {
                            SavedScreen(
                                bookmarks = bookmarks,
                                history = history,
                                filterQuery = uiState.savedFilterQuery,
                                onFilterChange = viewModel::updateSavedFilter,
                                onOpenUrl = { url, title ->
                                    viewModel.openUrl(url, title = title)
                                },
                                onDeleteBookmark = viewModel::deleteBookmark,
                                onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                onClearHistory = viewModel::clearHistory
                            )
                        }
                    }
                }
            }
        }
    }
}
