package io.legado.app

import io.legado.app.model.localBook.TxtChapterSplitter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

class TxtChapterSplitterTest {

    private val charsets = listOf("UTF-8", "GB18030", "GBK", "UTF-16LE", "UTF-16BE")

    @Test
    fun multibyteCharactersUseCharacterLengthsNotByteLengths() {
        for (name in charsets) {
            val charset = Charset.forName(name)
            val text = "中文上A".repeat(1000)
            val chapters = verify(text, charset, 100)
            assertEquals(name, 40, chapters.size)
            assertTrue(chapters.all { it.characterCount == 100 })
        }
    }

    @Test
    fun supplementaryCharactersCountOnceAndAreNeverSplit() {
        for (name in charsets.filterNot { it == "GBK" }) {
            val charset = Charset.forName(name)
            val text = "\uD840\uDC00中a".repeat(4000)
            val chapters = verify(text, charset, 101)
            assertEquals(name, 12000, chapters.sumOf { it.characterCount })
            assertEquals(name, 101, chapters.first().characterCount)
        }
    }

    @Test
    fun customLengthsChangeBoundariesAndLeaveSmallTailSeparate() {
        val text = "中".repeat(3501)
        for (target in listOf(1, 7, 100, 500, 3500, 100000)) {
            val chapters = verify(text, Charsets.UTF_8, target)
            assertEquals((3501 + target - 1) / target, chapters.size)
            assertEquals(minOf(3501, target), chapters.first().characterCount)
        }
        assertEquals(1, verify(text, Charsets.UTF_8, 3500).last().characterCount)
    }

    @Test
    fun prefersNearbyLineEndWithoutDiscardingReadAhead() {
        val text = "中".repeat(84) + "\n" + "文".repeat(150)
        val chapters = verify(text, Charsets.UTF_8, 100)
        assertEquals(listOf(85, 100, 50), chapters.map { it.characterCount })
    }

    @Test
    fun distantLineEndDoesNotMakeTinyChapters() {
        val text = "中\n" + "文".repeat(198)
        assertEquals(listOf(100, 100), verify(text, Charsets.UTF_8, 100).map { it.characterCount })
    }

    @Test
    fun crlfIsNeverSeparatedIncludingAtTheTarget() {
        val text = "中".repeat(99) + "\r\n" + "文".repeat(100) + "\r\n尾"
        for (name in charsets) {
            val charset = Charset.forName(name)
            val chapters = verify(text, charset, 100)
            assertEquals(101, chapters.first().characterCount)
            val bytes = text.toByteArray(charset)
            for (chapter in chapters.dropLast(1)) {
                val before = String(bytes, chapter.start.toInt(), (chapter.end - chapter.start).toInt(), charset)
                val after = String(bytes, chapter.end.toInt(), bytes.size - chapter.end.toInt(), charset)
                assertFalse(before.endsWith("\r") && after.startsWith("\n"))
            }
        }
    }

    @Test
    fun bareCarriageReturnsAreNaturalLineEnds() {
        val text = "中".repeat(84) + "\r" + "文".repeat(150)
        assertEquals(listOf(85, 100, 50), verify(text, Charsets.UTF_8, 100).map { it.characterCount })
        assertEquals(listOf(100, 1), verify("中".repeat(99) + "\r尾", Charsets.UTF_8, 100).map { it.characterCount })
    }

    @Test
    fun bomBytesArePreservedButNotCounted() {
        for (charset in listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE)) {
            val text = "\uFEFF" + "中\uD840\uDC00\r\n".repeat(50)
            val chapters = verify(text, charset, 100)
            assertEquals(0L, chapters.first().start)
            assertEquals(200, chapters.sumOf { it.characterCount })
            assertEquals(0, verify("\uFEFF", charset, 100).single().characterCount)
        }
    }

    @Test
    fun veryLongSingleLineIsBoundedAcrossManyInputBuffers() {
        val text = "中\uD840\uDC00".repeat(300000)
        val chapters = verify(text, Charsets.UTF_8, 3500)
        assertEquals(600000, chapters.sumOf { it.characterCount })
        assertTrue(chapters.dropLast(1).all { it.characterCount == 3500 })
    }

    @Test
    fun shortReadsAndPartialSkipPreserveAbsoluteRangeOffsets() {
        for (name in charsets) {
            val charset = Charset.forName(name)
            val prefix = "前言\r\n".toByteArray(charset)
            val content = "上中文\r\n".repeat(80).toByteArray(charset)
            val bytes = prefix + content + "不要包括后记".toByteArray(charset)
            val input = object : ByteArrayInputStream(bytes) {
                override fun skip(n: Long) = 0L
                override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, minOf(len, 1))
            }
            val chapters = TxtChapterSplitter.split(
                input, charset, 100, prefix.size.toLong(), (prefix.size + content.size).toLong()
            )
            assertEquals(prefix.size.toLong(), chapters.first().start)
            assertEquals((prefix.size + content.size).toLong(), chapters.last().end)
            assertEquals(400, chapters.sumOf { it.characterCount })
            assertArrayEquals(content, reconstruct(bytes, chapters))
            for (chapter in chapters) {
                val decoded = String(bytes, chapter.start.toInt(), (chapter.end - chapter.start).toInt(), charset)
                assertFalse(decoded.contains('\uFFFD'))
            }
        }
    }

    @Test
    fun emptyAndTinyFilesDoNotLoseBytesOrInventChapters() {
        assertTrue(TxtChapterSplitter.split(ByteArrayInputStream(byteArrayOf()), Charsets.UTF_8, 100).isEmpty())
        for (text in listOf("a", "中", "\r", "\r\n", "\uD840\uDC00")) {
            verify(text, Charsets.UTF_8, 1)
        }
        val input = ByteArrayInputStream("abc".toByteArray())
        assertTrue(TxtChapterSplitter.split(input, Charsets.UTF_8, 100, 2, 2).isEmpty())
    }

    @Test
    fun malformedAndTruncatedBytesAreRetainedExactly() {
        for (name in charsets) {
            val charset = Charset.forName(name)
            val bytes = "中文".repeat(100).toByteArray(charset) + byteArrayOf(0xff.toByte(), 0x81.toByte())
            val chapters = TxtChapterSplitter.split(ByteArrayInputStream(bytes), charset, 7)
            assertArrayEquals(name, bytes, reconstruct(bytes, chapters))
            assertTrue(chapters.all { it.end > it.start && it.characterCount <= 7 })
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroLengthIsRejected() {
        TxtChapterSplitter.split(ByteArrayInputStream(byteArrayOf()), Charsets.UTF_8, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeLengthIsRejected() {
        TxtChapterSplitter.split(ByteArrayInputStream(byteArrayOf()), Charsets.UTF_8, -1)
    }

    private fun verify(text: String, charset: Charset, target: Int): List<TxtChapterSplitter.Chapter> {
        val bytes = text.toByteArray(charset)
        val chapters = TxtChapterSplitter.split(ByteArrayInputStream(bytes), charset, target)
        var offset = 0L
        val decoded = StringBuilder()
        for (chapter in chapters) {
            assertEquals(offset, chapter.start)
            assertTrue(chapter.end > chapter.start)
            assertTrue(chapter.characterCount <= target + 1)
            val part = String(bytes, chapter.start.toInt(), (chapter.end - chapter.start).toInt(), charset)
            assertFalse("$charset at ${chapter.start}", part.contains('\uFFFD'))
            val counted = if (chapter.start == 0L) part.removePrefix("\uFEFF") else part
            assertEquals(counted.codePointCount(0, counted.length), chapter.characterCount)
            decoded.append(part)
            offset = chapter.end
        }
        assertEquals(bytes.size.toLong(), offset)
        assertEquals(text, decoded.toString())
        assertArrayEquals(bytes, reconstruct(bytes, chapters))
        return chapters
    }

    private fun reconstruct(bytes: ByteArray, chapters: List<TxtChapterSplitter.Chapter>): ByteArray {
        val output = ByteArrayOutputStream()
        for (chapter in chapters) {
            output.write(bytes, chapter.start.toInt(), (chapter.end - chapter.start).toInt())
        }
        return output.toByteArray()
    }
}
