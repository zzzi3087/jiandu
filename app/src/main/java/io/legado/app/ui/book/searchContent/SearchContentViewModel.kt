package io.legado.app.ui.book.searchContent


import android.app.Application
import io.legado.app.base.BaseViewModel
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.config.AppConfig
import io.legado.app.utils.ChineseUtils
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class SearchContentViewModel(application: Application) : BaseViewModel(application) {
    data class CachedSearch(
        val bookUrl: String,
        val query: String,
        val results: List<SearchResult>,
        val resultCount: Int,
        val scrollPosition: Int = 0
    )

    companion object {
        var replaceEnabled: Boolean = false
        var regexReplace: Boolean = false
        @Volatile
        private var cachedSearch: CachedSearch? = null

        fun getCache(bookUrl: String): CachedSearch? {
            return cachedSearch?.takeIf { it.bookUrl == bookUrl && it.query.isNotBlank() }
        }

        fun saveCache(
            bookUrl: String,
            query: String,
            results: List<SearchResult>,
            resultCount: Int,
            scrollPosition: Int = 0
        ) {
            if (bookUrl.isBlank() || query.isBlank()) return
            cachedSearch = CachedSearch(bookUrl, query, results.toList(), resultCount, scrollPosition)
        }

        fun updateCacheScroll(bookUrl: String, scrollPosition: Int) {
            cachedSearch?.takeIf { it.bookUrl == bookUrl }?.let {
                cachedSearch = it.copy(scrollPosition = scrollPosition)
            }
        }

        fun clearCache() {
            cachedSearch = null
        }
    }
    var bookUrl: String = ""
    var book: Book? = null
    private var contentProcessor: ContentProcessor? = null
    var lastQuery: String = ""
    var searchResultCounts = 0
    val cacheChapterNames = hashSetOf<String>()
    val searchResultList: MutableList<SearchResult> = mutableListOf()

    fun initBook(bookUrl: String, success: () -> Unit) {
        this.bookUrl = bookUrl
        execute {
            book = appDb.bookDao.getBook(bookUrl)
            book?.let {
                contentProcessor = ContentProcessor.get(it.name, it.origin)
            }
        }.onSuccess {
            success.invoke()
        }
    }

    suspend fun searchChapter(
        query: String,
        chapter: BookChapter
    ): List<SearchResult> {
        val searchResultsWithinChapter: MutableList<SearchResult> = mutableListOf()
        val book = book ?: return searchResultsWithinChapter
        val chapterContent = BookHelp.getContent(book, chapter) ?: return searchResultsWithinChapter
        currentCoroutineContext().ensureActive()
        chapter.title = when (AppConfig.chineseConverterType) {
            1 -> ChineseUtils.t2s(chapter.title)
            2 -> ChineseUtils.s2t(chapter.title)
            else -> chapter.title
        }
        currentCoroutineContext().ensureActive()
        val mContent = contentProcessor!!.getContent(
            book, chapter, chapterContent, useReplace = replaceEnabled
        ).toString()
        val positions = searchPosition(mContent, query)
        positions.forEachIndexed { index, position ->
            currentCoroutineContext().ensureActive()
            val construct = getResultAndQueryIndex(mContent, position, query)
            val result = SearchResult(
                resultCountWithinChapter = index,
                resultText = construct.text,
                chapterTitle = chapter.title,
                query = query,
                chapterIndex = chapter.index,
                queryIndexInResult = construct.queryIndexInResult,
                queryIndexInChapter = position,
                isRegex = regexReplace,
                resultTextCutStart = construct.cutStart,
                resultTextCutEnd = construct.cutEnd
            )
            searchResultsWithinChapter.add(result)
        }
        searchResultCounts += searchResultsWithinChapter.size
        return searchResultsWithinChapter
    }

    private suspend fun searchPosition(content: String, pattern: String): List<Int> {
        val position: MutableList<Int> = mutableListOf()
        if (regexReplace) { // 正则表达式搜索
            try {
                Regex(pattern).findAll(content).forEach { match ->
                    currentCoroutineContext().ensureActive()
                    position.add(match.range.first)
                }
            } catch (e: Exception) {
                return position
            }
        } else {
            var index = content.indexOf(pattern)
            while (index >= 0) {
                currentCoroutineContext().ensureActive()
                position.add(index)
                index = content.indexOf(pattern, index + pattern.length)
            }
        }
        return position
    }

    private fun getResultAndQueryIndex(
        content: String,
        queryIndexInContent: Int,
        query: String
    ): ResultText {
        // 左右移动20个字符，构建关键词周边文字，在搜索结果里显示
        // 判断段落，只在关键词所在段落内分割
        // 利用标点符号分割完整的句
        // length和设置结合，自由调整周边文字长度
        val length = 20
        var po1 = queryIndexInContent - length
        var po2 = queryIndexInContent + query.length + length
        if (po1 < 0) {
            po1 = 0
        }
        if (po2 > content.length) {
            po2 = content.length
        }
        return ResultText(
            queryIndexInContent - po1,
            content.substring(po1, po2),
            po1 > 0,
            po2 < content.length
        )
    }

    private data class ResultText(
        val queryIndexInResult: Int,
        val text: String,
        val cutStart: Boolean,
        val cutEnd: Boolean
    )

}