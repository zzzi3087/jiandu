package io.legado.app

import io.legado.app.model.BookCharIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class BookCharIndexTest {

    // 9 个短章(每章 100 字) + 1 个超长章(3000 字)
    private val index = BookCharIndex(IntArray(9) { 100 } + intArrayOf(3000))

    @Test
    fun percentUsesCharacterPositionNotChapterIndex() {
        assertEquals(3900L, index.totalCharacters)
        assertEquals(900 * 100.0 / 3900, index.percent(9, 0), 0.0001)
        val middle = index.position(1950)
        assertEquals(9, middle.chapterIndex)
        assertEquals(1050, middle.characterOffset)
    }

    @Test
    fun positionClampsOutsideRange() {
        assertEquals(BookCharIndex.Position(0, 0), index.position(-5))
        val last = index.position(Int.MAX_VALUE)
        assertEquals(9, last.chapterIndex)
        assertEquals(2999, last.characterOffset)
    }

    @Test
    fun charIndexMapsBackToGlobalPosition() {
        assertEquals(0, index.charIndex(0, 0))
        assertEquals(900, index.charIndex(9, 0))
        assertEquals(1950, index.charIndex(9, 1050))
        assertEquals(3899, index.charIndex(9, Int.MAX_VALUE))
        assertEquals(900, index.charIndex(99, 0))
        assertEquals(0, index.charIndex(-3, 0))
    }

    @Test
    fun seekMaxIsLastCharacter() {
        assertEquals(3899, index.seekMax)
    }

    @Test
    fun emptyChapterLengthsCountAsOneCharacter() {
        val empty = BookCharIndex(intArrayOf(0, 0, 0))
        assertEquals(3L, empty.totalCharacters)
        assertEquals(1, empty.position(1).chapterIndex)
    }
}
