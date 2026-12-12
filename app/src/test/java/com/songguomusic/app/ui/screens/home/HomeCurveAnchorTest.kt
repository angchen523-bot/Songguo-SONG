package com.songguomusic.app.ui.screens.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeCurveAnchorTest {
    @Test fun fullWeekStaysWithinAvailableDays() {
        assertEquals(27, homeCurveAnchor(30, 1, 30))
        assertEquals(27, homeCurveAnchor(29, 1, 30))
        assertEquals(15, homeCurveAnchor(15, 1, 30))
        assertEquals(4, homeCurveAnchor(1, 1, 30))
        assertEquals(5, homeCurveAnchor(5, 1, 5))
    }
}
