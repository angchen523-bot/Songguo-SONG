package com.songguomusic.app.player

import com.songguomusic.app.data.model.LyricLine
import com.songguomusic.app.data.model.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class StatusLyricCueTest {
    @Test fun expandedCardKeepsShortCreditsInlineAndProtectsLongTitles() {
        assertEquals(IslandCopy("归途  ·  松聆", null, "♪　听见风来", true),
            islandCopy("归途", "松聆", "听见风来"))
        val longTitle = "一首很长很长的歌名和现场录音版本"
        assertEquals(IslandCopy(longTitle, "松聆", "♪　听见风来", true),
            islandCopy(longTitle, "松聆", "听见风来"))
        assertEquals(IslandCopy("归途", null, "松聆", false), islandCopy("归途", "松聆", "归途"))
    }

    @Test fun shortChipsKeepTheirSlotAndLastLineRespectsDuration() {
        assertEquals("　春夏秋冬　", statusChipText("春夏秋冬"))
        assertEquals("一二三四五六", statusChipText("一二三四五六"))
        val cue = StatusLyricCue(LyricLine(0, "一二三四五六七八", durationMs = 8000), null)
        assertEquals("一二三四", cue.frameAt(3999).chip)
        assertEquals("五六七八", cue.frameAt(4000).chip)
    }

    @Test fun shortLineAndEmptyInput() {
        assertEquals("" to "", splitStatusLyric("  "))
        assertEquals("星" to "", splitStatusLyric("星"))
        val cue = StatusLyricCue(LyricLine(0, "  春天\n来了  "), null)
        assertEquals(StatusLyricFrame("春天 来了", "春天 来了", "春天 来了"), cue.frameAt(0))
        assertSame(cue.frameAt(0), cue.frameAt(3000))
    }

    @Test fun playbackPositionAndBackwardSeeksSelectTheRightPage() {
        val cue = StatusLyricCue(LyricLine(1200, "春夏秋冬东西南北"), 5200)
        assertEquals("春夏秋冬", cue.frameAt(3199).chip)
        assertEquals("东西南北", cue.frameAt(3200).chip)
        assertEquals("春夏秋冬东西南北", cue.frameAt(4000).wings)
        assertEquals("春夏秋冬", cue.frameAt(1200).chip)
    }

    @Test fun realWordTimestampOverridesEvenPageTiming() {
        val lyric = LyricLine(1000, "一二三四五六七八", words = listOf(
            LyricWord("五", 3700, 300, 4, 5),
        ))
        val cue = StatusLyricCue(lyric, 5000)
        assertEquals("一二三四", cue.frameAt(3699).chip)
        assertEquals("五六七八", cue.frameAt(3700).chip)
    }

    @Test fun mixedWidthsAndPunctuation() {
        assertEquals("一二" to "iiii", splitStatusLyric("一二iiii", floatArrayOf(2f, 2f, 1f, 1f, 1f, 1f)))
        assertEquals("山河，" to "星月", splitStatusLyric("山河，星月"))
    }

    @Test fun pagesPreserveGraphemesAndEveryCharacter() {
        val emoji = "👩🏽‍🎤"
        val text = "山川月" + emoji + "风雨星光"
        val cue = StatusLyricCue(LyricLine(0, text), 4000)
        assertEquals("山川月$emoji", cue.frameAt(0).chip)
        assertEquals("风雨星光", cue.frameAt(2000).chip)
        val long = "春夏秋冬东西南北日月星辰山川湖海风雨雷电云雾"
        val pages = StatusLyricCue(LyricLine(0, long), 4400)
        val frames = (0L..4400L step 50).map { pages.frameAt(it) }
        assertEquals(long, frames.map { it.chip }.distinct().joinToString(""))
        assertEquals(long, frames.map { it.wings }.distinct().joinToString(""))
        assertEquals(long, frames.last().line)
    }
}
