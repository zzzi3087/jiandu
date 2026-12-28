package io.legado.app.model

/**
 * 全书位置索引, 以字符数为准, 不做排版
 */
class BookCharIndex(private val chapterLengths: IntArray) {

    data class Position(val chapterIndex: Int, val characterOffset: Int)

    private val chapterStarts = LongArray(chapterLengths.size + 1)

    init {
        require(chapterLengths.isNotEmpty())
        chapterLengths.forEachIndexed { index, length ->
            chapterStarts[index + 1] = chapterStarts[index] + length.coerceAtLeast(1)
        }
    }

    val totalCharacters: Long get() = chapterStarts.last()

    /** 进度条需要 Int 范围 */
    val seekMax: Int
        get() = (totalCharacters - 1).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    fun charIndex(chapterIndex: Int, characterOffset: Int): Int {
        val chapter = chapterIndex.coerceIn(chapterLengths.indices)
        val offset = characterOffset.coerceIn(0, chapterLengths[chapter])
        return (chapterStarts[chapter] + offset).coerceIn(0L, seekMax.toLong()).toInt()
    }

    fun position(charIndex: Int): Position {
        val target = charIndex.coerceIn(0, seekMax).toLong()
        var low = 0
        var high = chapterLengths.lastIndex
        while (low < high) {
            val middle = (low + high + 1) ushr 1
            if (chapterStarts[middle] <= target) low = middle else high = middle - 1
        }
        return Position(low, (target - chapterStarts[low]).toInt())
    }

    fun percent(chapterIndex: Int, characterOffset: Int): Double {
        val chapter = chapterIndex.coerceIn(chapterLengths.indices)
        val offset = characterOffset.coerceIn(0, chapterLengths[chapter])
        val total = totalCharacters
        if (total <= 0) return 0.0
        return (chapterStarts[chapter] + offset) * 100.0 / total
    }
}
