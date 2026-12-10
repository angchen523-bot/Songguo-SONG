package com.songguomusic.app.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitStatusLyricTest {
    @Test fun oneChineseLineIsDistributedWithoutDuplication() {
        val lyric = "都明白什么都变了"
        val (left, right) = splitStatusLyric(lyric)
        assertEquals("都明白什", left)
        assertEquals("么都变了", right)
        assertEquals(lyric, left + right)
    }

    @Test fun englishNameIsNotBrokenWhenSpaceIsNearby() {
        val (left, right) = splitStatusLyric("制作人: Kevin Hoo/蔡健雅")
        assertEquals("制作人: Kevin", left)
        assertEquals("Hoo/蔡健雅", right)
    }
}
