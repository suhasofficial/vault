package com.suhasofficially.vault.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchAndScrollTest {
    @Test fun quickReadStillShowsTheSwirlAndOneFlight() {
        val timeline = LaunchTimeline()
        assertEquals(0f, timeline.frame(0, true), .001f)
        assertEquals(.25f, timeline.frame(500, true), .001f)
        assertEquals(.5f, timeline.frame(1000, true), .001f)
        assertEquals(.7f, timeline.frame(1400, true), .001f)
        assertEquals(.85f, timeline.frame(1700, true), .001f)
        assertTrue(timeline.frame(1980, true) < 1f)
        assertEquals(1f, timeline.frame(2000, true), .001f)
    }

    @Test fun slowReadHoldsTheFullWalletAndStillGivesItTheWholeFlight() {
        val timeline = LaunchTimeline()
        assertEquals(.7f, timeline.frame(2000, false), .001f)
        assertEquals(.7f, timeline.frame(3100, false), .001f)
        assertEquals(.7f, timeline.frame(3210, true), .001f)
        assertEquals(.85f, timeline.frame(3510, true), .001f)
        assertEquals(1f, timeline.frame(3810, true), .001f)
    }

    @Test fun rotationMatchesTheLaunchWindowAndKeepsMovingWhileHomeLoads() {
        val timeline = LaunchTimeline()
        assertEquals(90f, timeline.rotation(0L, 1200L), .001f)
        assertTrue(timeline.rotation(3000L, 1200L) > timeline.rotation(2000L, 1200L))
        assertEquals(.7f, timeline.frame(2000, false), .001f)
        assertEquals(.7f, timeline.frame(3000, false), .001f)
    }

    @Test fun pullsResistEquallyAtBothEndsAndHandBackReverseMotion() = runBlocking {
        val edge = EdgeSpring(84f, this)
        val finger = NestedScrollSource.UserInput
        for (sign in listOf(1f, -1f)) {
            val dy = 60f * sign
            assertEquals(Offset(0f, dy), edge.onPostScroll(Offset.Zero, Offset(50f, dy), finger))
            val first = edge.displacement * sign
            assertTrue(first > 0 && first < 30f)
            edge.onPostScroll(Offset.Zero, Offset(0f, dy), finger)
            assertTrue(edge.displacement * sign in first..(first * 2f))
            assertEquals(Offset(0f, -2f * dy), edge.onPreScroll(Offset(4f, -3f * dy), finger))
            assertEquals(0f, edge.displacement, 0f)
        }
        edge.onPostScroll(Offset.Zero, Offset(0f, 10000f), finger)
        assertTrue(edge.displacement in 1f..84f)
    }

    @Test fun ordinaryScrollHorizontalAndProgrammaticMovementLeaveListStill() = runBlocking {
        val edge = EdgeSpring(84f, this)
        val move = Offset(0f, 50f)
        assertEquals(Offset.Zero, edge.onPostScroll(move, Offset.Zero, NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, edge.onPostScroll(Offset.Zero, Offset(22f, 0f), NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, edge.onPostScroll(Offset.Zero, move, NestedScrollSource.SideEffect))
        assertEquals(0f, edge.displacement, 0f)
    }
}
