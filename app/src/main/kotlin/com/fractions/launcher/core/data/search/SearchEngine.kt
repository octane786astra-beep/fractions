package com.fractions.launcher.core.data.search

import java.net.URLEncoder

/**
 * The web search engines to choose from. [id] is what `Settings.searchEngine` stores.
 * We never ask them anything ourselves: a search opens the results page in the browser.
 */
enum class SearchEngine(val id: String, val title: String, private val search: String) {
    DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q="),
    ECOSIA("ecosia", "Ecosia", "https://www.ecosia.org/search?q="),
    BRAVE("brave", "Brave", "https://search.brave.com/search?q="),
    GOOGLE("google", "Google", "https://www.google.com/search?q="),
    BING("bing", "Bing", "https://www.bing.com/search?q="),
    METAGER("metager", "MetaGer", "https://metager.org/?eingabe="),
    QWANT("qwant", "Qwant", "https://www.qwant.com/?q="),
    STARTPAGE("startpage", "Startpage", "https://www.startpage.com/do/search?q="),
    SWISSCOWS("swisscows", "Swisscows", "https://swisscows.com/en/web?query="),
    ;

    fun searchUrl(query: String): String = search + URLEncoder.encode(query, "UTF-8")

    companion object {
        fun of(id: String?): SearchEngine? = entries.firstOrNull { it.id == id }
    }
}
