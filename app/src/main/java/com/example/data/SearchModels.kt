package com.example.data

import android.net.Uri
import java.net.URLEncoder

const val GOOGLE_MX_HOME_URL = "https://www.google.com.mx/"

enum class AppDestination {
    SEARCH,
    BROWSE,
    SAVED
}

enum class SearchMode(val queryParam: String?, val baseUrl: String) {
    ALL(null, "https://www.google.com.mx/search"),
    IMAGES("isch", "https://www.google.com.mx/search"),
    NEWS("nws", "https://www.google.com.mx/search"),
    VIDEOS("vid", "https://www.google.com.mx/search"),
    MAPS(null, "https://www.google.com.mx/maps/search/"),
    SHOPPING("shop", "https://www.google.com.mx/search")
}

data class QuickShortcut(
    val id: String,
    val titleResId: Int,
    val subtitle: String,
    val url: String
)

object SearchUrlResolver {

    private val domainPattern = Regex(
        pattern = "^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(/.*)?$"
    )

    fun resolveInput(rawInput: String, mode: SearchMode = SearchMode.ALL): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return GOOGLE_MX_HOME_URL

        // Explicit web URL
        if (trimmed.startsWith("https://", ignoreCase = true)) {
            return if (isSafeWebUrl(trimmed)) trimmed else buildSearchUrl(trimmed, mode)
        }
        if (trimmed.startsWith("http://", ignoreCase = true)) {
            val upgraded = "https://" + trimmed.substring(7)
            return if (isSafeWebUrl(upgraded)) upgraded else buildSearchUrl(trimmed, mode)
        }

        // Bare domain like google.mx or es.wikipedia.org/wiki/México
        if (!trimmed.contains(' ') && domainPattern.matches(trimmed)) {
            val candidate = "https://$trimmed"
            if (isSafeWebUrl(candidate)) return candidate
        }

        return buildSearchUrl(trimmed, mode)
    }

    fun isSafeWebUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        return (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    }

    fun isSecureUrl(url: String): Boolean {
        return url.startsWith("https://", ignoreCase = true)
    }

    fun displayHost(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
        val host = uri.host?.removePrefix("www.") ?: return url
        return host
    }

    fun extractTitleFallback(rawInput: String, url: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isNotEmpty() && !trimmed.startsWith("http", ignoreCase = true)) {
            return trimmed
        }
        return displayHost(url)
    }

    fun modeUrl(mode: SearchMode, query: String): String {
        if (query.isBlank()) {
            return when (mode) {
                SearchMode.ALL -> GOOGLE_MX_HOME_URL
                SearchMode.IMAGES -> "https://www.google.com.mx/imghp?hl=es-419"
                SearchMode.NEWS -> "https://news.google.com/?hl=es-419&gl=MX&ceid=MX:es-419"
                SearchMode.VIDEOS -> "https://www.google.com.mx/search?tbm=vid&hl=es-419&gl=mx&q=tendencias+mexico"
                SearchMode.MAPS -> "https://www.google.com.mx/maps?hl=es-419"
                SearchMode.SHOPPING -> "https://shopping.google.com.mx/?hl=es-419"
            }
        }
        return buildSearchUrl(query.trim(), mode)
    }

    private fun buildSearchUrl(query: String, mode: SearchMode): String {
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        return when (mode) {
            SearchMode.MAPS -> "${mode.baseUrl}?api=1&query=$encoded"
            SearchMode.ALL -> "${mode.baseUrl}?q=$encoded&hl=es-419&gl=mx"
            else -> "${mode.baseUrl}?q=$encoded&tbm=${mode.queryParam}&hl=es-419&gl=mx"
        }
    }
}
