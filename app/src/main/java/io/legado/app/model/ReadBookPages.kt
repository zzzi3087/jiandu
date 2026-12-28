package io.legado.app.model

import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.help.book.BookHelp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

object ReadBookPages {
    enum class Status { IDLE, COUNTING, READY, FAILED }

    data class State(
        val status: Status = Status.IDLE,
        val completedChapters: Int = 0,
        val totalChapters: Int = 0,
        val estimated: Boolean = false,
        val index: BookCharIndex? = null
    )

    private val mutableState = MutableStateFlow(State())
    val state = mutableState.asStateFlow()
    private var job: Job? = null
    private var generation = 0L
    private var bookUrl: String? = null
    private val contentHashes = hashMapOf<Int, Int>()
    private val missingChapters = hashSetOf<Int>()

    /**
     * 全书位置百分比, 统计未完成时返回 null
     */
    fun bookPercent(bookUrl: String?, chapterIndex: Int, characterOffset: Int = 0): String? {
        if (bookUrl != null && bookUrl != this.bookUrl) return null
        val index = state.value.index ?: return null
        if (index.totalCharacters <= 0) return null
        return String.format(
            Locale.getDefault(), "%.2f%%", index.percent(chapterIndex, characterOffset)
        )
    }

    @Synchronized
    fun invalidate() {
        generation++
        job?.cancel()
        job = null
        bookUrl = null
        contentHashes.clear()
        missingChapters.clear()
        mutableState.value = State()
    }

    @Synchronized
    fun onContentLoaded(book: Book, chapterIndex: Int, content: String) {
        if (book.bookUrl != bookUrl) return
        if (missingChapters.remove(chapterIndex) ||
            contentHashes[chapterIndex]?.let { it != content.hashCode() } == true
        ) invalidate()
    }

    @Synchronized
    fun prepare(retry: Boolean = false) {
        if (job?.isActive == true || state.value.index != null) return
        if (!retry && state.value.status != Status.IDLE) return
        val currentBook = ReadBook.book ?: return
        val chapterCount = ReadBook.simulatedChapterSize
        if (chapterCount <= 0) return
        val book = currentBook.copy(readConfig = currentBook.readConfig?.copy())
        val token = generation
        bookUrl = book.bookUrl
        contentHashes.clear()
        missingChapters.clear()
        mutableState.value = State(Status.COUNTING, totalChapters = chapterCount)
        job = ReadBook.launch(IO, start = CoroutineStart.LAZY) {
            try {
                val chapters = appDb.bookChapterDao.getChapterList(book.bookUrl).take(chapterCount)
                check(chapters.size == chapterCount)
                val lengths = IntArray(chapterCount)
                var knownChapters = 0
                var knownCharacters = 0L
                for (index in 0 until chapterCount) {
                    ensureActive()
                    val chapter = chapters[index]
                    check(chapter.index == index)
                    val content = BookHelp.getContent(book, chapter) ?: run {
                        synchronized(this@ReadBookPages) { missingChapters.add(index) }
                        delay(2)
                        continue
                    }
                    synchronized(this@ReadBookPages) {
                        if (token != generation) return@launch
                        contentHashes[index] = content.hashCode()
                    }
                    lengths[index] = content.length.coerceAtLeast(1)
                    knownChapters++
                    knownCharacters += lengths[index]
                    publish(
                        token,
                        State(Status.COUNTING, index + 1, chapterCount, knownChapters < index + 1)
                    )
                    delay(2)
                }
                ensureActive()
                val average = if (knownChapters > 0) {
                    max(1, (knownCharacters / knownChapters).toInt())
                } else {
                    1
                }
                for (index in lengths.indices) {
                    if (lengths[index] <= 0) lengths[index] = average
                }
                publish(
                    token,
                    State(
                        Status.READY,
                        chapterCount,
                        chapterCount,
                        knownChapters < chapterCount,
                        BookCharIndex(lengths)
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.put("全书位置统计失败", e)
                publish(token, State(Status.FAILED))
            }
        }.also { it.start() }
    }

    @Synchronized
    private fun publish(token: Long, value: State) {
        if (token == generation) mutableState.value = value
    }
}
