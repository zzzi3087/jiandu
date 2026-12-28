package io.legado.app.model.localBook

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** Character targets with original, end-exclusive byte offsets; never re-encode source text. */
internal object TxtChapterSplitter {

    data class Chapter(val start: Long, val end: Long, val characterCount: Int)

    /**
     * Counts Unicode code points, including whitespace, but not the initial BOM.
     * Prefers a line end in the last 20% of the target. Otherwise cuts at the target,
     * even for a single huge line. CRLF stays together (at most one extra character).
     * The final short chapter is not merged. Memory use is independent of line length.
     */
    fun split(
        input: InputStream,
        charset: Charset,
        targetLength: Int,
        fileStart: Long = 0L,
        fileEnd: Long = Long.MAX_VALUE
    ): List<Chapter> {
        require(targetLength > 0)
        require(fileStart >= 0 && fileEnd >= fileStart)
        var skipped = 0L
        while (skipped < fileStart) {
            val count = input.skip(fileStart - skipped)
            if (count > 0) {
                skipped += count
            } else {
                if (input.read() == -1) return emptyList()
                skipped++
            }
        }
        val reader = CodePointReader(input, charset, fileStart, fileEnd)
        val chapters = ArrayList<Chapter>()
        var start = fileStart
        var count = 0
        var lineEnd = fileStart
        var lineCount = 0
        var previousEnd = fileStart
        var previousWasCr = false
        var first = true
        val minimumLineCount = targetLength - targetLength / 5

        fun emit(end: Long, characterCount: Int) {
            chapters.add(Chapter(start, end, characterCount))
            start = end
            count -= characterCount
            lineEnd = end
            lineCount = 0
        }

        while (true) {
            val codePoint = reader.next()
            if (codePoint == -1) break
            if (first && fileStart == 0L && codePoint == 0xfeff) {
                first = false
                continue
            }
            first = false
            if (previousWasCr && codePoint != '\n'.code) {
                lineEnd = previousEnd
                lineCount = count
                if (count >= targetLength) emit(lineEnd, lineCount)
            }
            count++
            if (codePoint == '\n'.code) {
                lineEnd = reader.offset
                lineCount = count
            }
            if (count >= targetLength && codePoint != '\r'.code) {
                if (lineCount >= minimumLineCount) {
                    emit(lineEnd, lineCount)
                } else {
                    emit(reader.offset, count)
                }
            }
            previousWasCr = codePoint == '\r'.code
            previousEnd = reader.offset
        }
        if (start < reader.offset) {
            emit(reader.offset, count)
        }
        return chapters
    }

    private class CodePointReader(
        private val input: InputStream,
        charset: Charset,
        start: Long,
        end: Long
    ) {
        private val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
        private val bytes = ByteBuffer.allocate(8192).apply { limit(0) }
        private val chars = CharBuffer.allocate(2)
        private var remaining = end - start
        private var eof = false
        private var finished = false
        var offset = start
            private set

        fun next(): Int {
            if (finished) return -1
            chars.clear()
            chars.limit(1)
            while (true) {
                val before = bytes.position()
                val result = decoder.decode(bytes, chars, eof)
                offset += bytes.position() - before
                if (eof && result.isUnderflow) finished = true
                if (chars.position() > 0) {
                    return if (chars.position() == 2) {
                        Character.toCodePoint(chars[0], chars[1])
                    } else {
                        chars[0].code
                    }
                }
                if (finished) return -1
                if (result.isOverflow) {
                    // Supplementary characters need two UTF-16 units atomically.
                    chars.limit(2)
                } else {
                    refill()
                }
            }
        }

        private fun refill() {
            bytes.compact()
            if (remaining == 0L) {
                eof = true
            } else {
                val length = minOf(bytes.remaining().toLong(), remaining).toInt()
                check(length > 0) { "Encoded character exceeds input buffer" }
                val read = input.read(bytes.array(), bytes.position(), length)
                if (read == -1) {
                    eof = true
                } else if (read == 0) {
                    val byte = input.read()
                    if (byte == -1) {
                        eof = true
                    } else {
                        bytes.put(byte.toByte())
                        remaining--
                    }
                } else {
                    bytes.position(bytes.position() + read)
                    remaining -= read
                }
            }
            bytes.flip()
        }
    }
}
