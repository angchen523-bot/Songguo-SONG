package com.songguomusic.app.player

import com.songguomusic.app.data.model.LyricLine
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.abs

private const val PUNCTUATION = "，。！？、,!?/：；…」』”）"
private val whitespace = Regex("\\s+")

/** UTF-16 offsets at grapheme boundaries. Keep joined emoji intact on older runtimes too. */
private fun boundaries(text: String): List<Int> = buildList {
    val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
    iterator.setText(text)
    add(0)
    var index = iterator.next()
    while (index != BreakIterator.DONE) {
        if (index == text.length || (text[index - 1] != '\u200d' && text[index] != '\u200d' &&
                text.codePointAt(index) !in 0x1f3fb..0x1f3ff)) add(index)
        index = iterator.next()
    }
}

private fun String.naturalBreak(at: Int): Boolean =
    this[at - 1].isWhitespace() || this[at].isWhitespace() || this[at - 1] in PUNCTUATION

/** Balance rendered advances, avoiding broken words and punctuation at the start of the right wing. */
internal fun splitStatusLyric(line: String, advances: FloatArray? = null): Pair<String, String> {
    val text = line.trim()
    val stops = boundaries(text)
    if (stops.size <= 2) return text to ""
    val widths = FloatArray(stops.size)
    for (i in 1..stops.lastIndex) {
        var width = 0f
        if (advances != null) for (j in stops[i - 1] until stops[i]) width += advances[j]
        widths[i] = widths[i - 1] + if (advances == null) 1f else width
    }
    val total = widths.last().coerceAtLeast(1f)
    var best = Float.MAX_VALUE
    var cut = stops[1]
    for (i in 1 until stops.lastIndex) {
        val at = stops[i]
        val skew = abs(widths[i] / total - .5f)
        val score = skew + when {
            text[at] in PUNCTUATION || text[at - 1] in "「『“（" -> .30f
            text.naturalBreak(at) -> 0f
            else -> .14f
        }
        if (score <= best) {
            best = score
            cut = at
        }
    }
    return text.substring(0, cut).trimEnd() to text.substring(cut).trimStart()
}

// Keeping a six-cell slot avoids the native island resizing and changing font on every cue.
internal fun statusChipText(chip: String): String {
    val padding = (6 - chip.codePointCount(0, chip.length)).coerceAtLeast(0)
    return if (padding == 0) chip else "　".repeat(padding / 2) + chip + "　".repeat(padding - padding / 2)
}

internal data class IslandCopy(val heading: String, val subtitle: String?, val body: String, val hasLyric: Boolean)

/** Preserve title space on narrow cards and avoid repeating the song name during an intro. */
internal fun islandCopy(title: String, artist: String, line: String): IslandCopy {
    if (line.isBlank() || line == title) return IslandCopy(title, null, artist.ifBlank { "正在播放" }, false)
    val inlineArtist = artist.isNotBlank() && title.length + artist.length <= 14
    return IslandCopy(
        heading = if (inlineArtist) "$title  ·  $artist" else title,
        subtitle = artist.takeIf { !inlineArtist && it.isNotBlank() },
        body = "♪　$line",
        hasLyric = true,
    )
}

internal data class StatusLyricFrame(val line: String, val chip: String, val wings: String)

/** Build once per cue. Seeks and pauses use the same playback clock as the full lyrics. */
internal class StatusLyricCue(line: LyricLine, nextMs: Long?) {
    private val start = line.timeMs
    private val duration = listOfNotNull(line.durationMs, nextMs?.minus(start))
        .filter { it > 0 }.minOrNull() ?: 4_000L
    private val text = line.text.trim().replace(whitespace, " ")
    private val stops = boundaries(text)
    private val chip = pages(6, line)
    private val wings = pages(20, line)
    private var last: StatusLyricFrame? = null

    private data class Page(val time: Long, val value: String)

    private fun pages(limit: Int, line: LyricLine): List<Page> = buildList {
        val count = stops.lastIndex
        var from = 0
        while (from < count) {
            val remaining = count - from
            val parts = (remaining + limit - 1) / limit
            val target = from + (remaining + parts - 1) / parts
            val end = if (parts == 1) count else {
                val lower = maxOf(from + 1, target - 2, count - (parts - 1) * limit)
                val upper = minOf(from + limit, target + 2, count - 1)
                (lower..upper).minByOrNull {
                    val at = stops[it]
                    abs(it - target) + when {
                        text[at] in PUNCTUATION -> 6
                        text.naturalBreak(at) -> 0
                        else -> 3
                    }
                } ?: target
            }
            val offset = stops[from]
            val word = if (from == 0 || text != line.text || line.wordTimingsEstimated) null
                else line.words.firstOrNull { it.startChar == offset }
            val previous = lastOrNull()?.time ?: start
            // Estimate only the remaining span if a provider timed an earlier page unusually late.
            val estimated = if (from == 0) start else maxOf(start + duration * from / count,
                previous + (start + duration - previous) / (parts + 1))
            val time = word?.timeMs?.takeIf { it > previous && it < start + duration } ?: estimated
            add(Page(time, text.substring(offset, stops[end]).trim()))
            from = end
            while (from < count && text[stops[from]].isWhitespace()) from++
        }
    }

    fun frameAt(ms: Long): StatusLyricFrame {
        val short = chip.lastOrNull { it.time <= ms }?.value ?: chip.firstOrNull()?.value.orEmpty()
        val split = wings.lastOrNull { it.time <= ms }?.value ?: wings.firstOrNull()?.value.orEmpty()
        last?.let { if (it.chip == short && it.wings == split) return it }
        return StatusLyricFrame(text, short, split).also { last = it }
    }
}
