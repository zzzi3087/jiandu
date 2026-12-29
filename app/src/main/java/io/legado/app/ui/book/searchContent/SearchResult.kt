package io.legado.app.ui.book.searchContent

import android.text.Spanned
import android.text.TextUtils
import androidx.core.text.HtmlCompat
import io.legado.app.help.config.AppConfig

data class SearchResult(
    val resultCount: Int = 0,
    val resultCountWithinChapter: Int = 0,
    val resultText: String = "",
    val chapterTitle: String = "",
    val query: String = "",
    val pageSize: Int = 0,
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
    val queryIndexInResult: Int = 0,
    val queryIndexInChapter: Int = 0,
    val isRegex: Boolean = false,
    val resultTextCutStart: Boolean = false,
    val resultTextCutEnd: Boolean = false
) {
    fun getHtmlCompat(
        textColor: String,
        accentColor: String,
        includeChapterTitle: Boolean = true
    ): Spanned {
        if (query.isNotBlank()) {
            if (isRegex) { // 正则表达式高亮处理
                try {
                    val startAt = queryIndexInResult.coerceIn(0, resultText.length)
                    var match = Regex(query).find(resultText, startAt)
                    if (match == null) {
                        match = Regex(query).find(resultText)
                    }
                    if (match != null) {
                        return buildHtml(
                            textColor, accentColor, includeChapterTitle,
                            resultText.take(match.range.first),
                            match.value,
                            resultText.substring(match.range.last + 1)
                        )
                    } else {
                        return getNormalHtml(textColor)
                    }
                } catch (e: Exception) {
                    return getNormalHtml(textColor)
                }
            } else {
                // 普通搜索高亮, 优先按 queryIndexInResult 精确定位
                var queryIndexInSurrounding = if (
                    queryIndexInResult in 0..(resultText.length - query.length) &&
                    resultText.startsWith(query, queryIndexInResult)
                ) {
                    queryIndexInResult
                } else {
                    resultText.indexOf(query, queryIndexInResult.coerceAtLeast(0))
                }
                if (queryIndexInSurrounding < 0) {
                    queryIndexInSurrounding = resultText.indexOf(query)
                }
                if (queryIndexInSurrounding >= 0) {
                    return buildHtml(
                        textColor, accentColor, includeChapterTitle,
                        resultText.take(queryIndexInSurrounding),
                        query,
                        resultText.substring(queryIndexInSurrounding + query.length)
                    )
                } else {
                    return getNormalHtml(textColor)
                }
            }
        } else {
            return getNormalHtml(textColor)
        }
    }

    private fun buildHtml(
        textColor: String,
        accentColor: String,
        includeChapterTitle: Boolean,
        leftString: String,
        matchedText: String,
        rightString: String
    ): Spanned {
        val prefix = if (resultTextCutStart) "…" else ""
        val suffix = if (resultTextCutEnd) "…" else ""
        val left = TextUtils.htmlEncode(leftString.normalizeSnippet())
        val matched = TextUtils.htmlEncode(matchedText)
        val right = TextUtils.htmlEncode(rightString.normalizeSnippet())
        val safeTitle = TextUtils.htmlEncode(chapterTitle)
        // 检查是否为墨水屏模式
        val html = if (AppConfig.isEInkMode) {
            // 墨水屏模式：使用下划线
            buildString {
                if (includeChapterTitle) {
                    append("<u>${safeTitle}</u>")
                    append("<br>")
                }
                append(prefix)
                append(left)
                append("<u>${matched}</u>")
                append(right)
                append(suffix)
            }
        } else {
            // 普通模式：使用颜色
            buildString {
                if (includeChapterTitle) {
                    append(safeTitle.colorTextForHtml(accentColor))
                    append("<br>")
                }
                append((prefix + left).colorTextForHtml(textColor))
                append(matched.colorTextForHtml(accentColor))
                append((right + suffix).colorTextForHtml(textColor))
            }
        }
        return HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY)
    }

    private fun getNormalHtml(textColor: String): Spanned {
        val text = TextUtils.htmlEncode(resultText.normalizeSnippet())
        val html = if (AppConfig.isEInkMode) {
            text
        } else {
            text.colorTextForHtml(textColor)
        }
        return HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY)
    }

    private fun String.colorTextForHtml(textColor: String) =
        "<font color=#${textColor}>$this</font>"

    private fun String.normalizeSnippet(): String =
        if (contains(Regex("[\\u4e00-\\u9fff]"))) {
            replace(Regex("[\\s\\u3000]+"), "")
        } else {
            replace(Regex("\\s+"), " ")
        }

}
