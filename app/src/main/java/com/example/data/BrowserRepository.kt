package com.example.data

import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao
) {
    val history: Flow<List<HistoryEntry>> = historyDao.observeAll()
    val bookmarks: Flow<List<BookmarkEntry>> = bookmarkDao.observeAll()

    suspend fun recordVisit(
        title: String,
        url: String,
        queryText: String,
        isSearchQuery: Boolean
    ) {
        if (!SearchUrlResolver.isSafeWebUrl(url)) return
        val cleanTitle = title.trim().ifBlank { SearchUrlResolver.extractTitleFallback(queryText, url) }
        historyDao.upsert(
            HistoryEntry(
                title = cleanTitle.take(120),
                url = url,
                queryText = queryText.trim().take(200),
                isSearchQuery = isSearchQuery,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    /**
     * Toggles a bookmark and returns true if added, false if removed.
     */
    suspend fun toggleBookmark(title: String, url: String): Boolean {
        if (!SearchUrlResolver.isSafeWebUrl(url)) return false
        val existing = bookmarkDao.findByUrl(url)
        return if (existing != null) {
            bookmarkDao.deleteByUrl(url)
            false
        } else {
            val cleanTitle = title.trim().ifBlank { SearchUrlResolver.displayHost(url) }
            bookmarkDao.upsert(
                BookmarkEntry(
                    title = cleanTitle.take(120),
                    url = url,
                    createdAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }
}
