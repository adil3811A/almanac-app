package com.adil.almanac

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import com.adil.almanac.ui.Picture
import com.adil.almanac.ui.PictureFrame
import com.adil.almanac.ui.PictureStage
import com.adil.almanac.ui.StoryItem
import com.adil.almanac.ui.expandedPlace
import com.adil.almanac.ui.hasPicture
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

private val Room = Rect(20f, 100f, 1060f, 2200f)
private val Slot = Rect(66f, 700f, 1014f, 1131f)

@OptIn(ExperimentalCoroutinesApi::class)
class PictureStageTest {
    @Test
    fun onlyAStoryWithAPictureGetsSpaceForOne() {
        fun story(image: String) = StoryItem(1, 1, "", "", "", "", "", false, "", false, imageUrl = image)
        assertTrue(story("https://example.com/a.jpg").hasPicture)
        assertFalse(story("").hasPicture)
    }

    private val picture = Picture(1, object : Painter() {
        override val intrinsicSize = Size(1200f, 630f)
        override fun DrawScope.onDraw() = Unit
    })

    /** 60 frames a second in the test's own time. */
    private fun TestScope.stage() = PictureStage(this + object : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(16)
            return onFrame(testScheduler.currentTime * 1_000_000)
        }
    })

    @Test
    fun opensAndReturns() = runTest {
        val stage = stage()
        stage.open(picture, Slot)
        assertTrue(stage.isOpen)
        advanceUntilIdle()
        assertEquals(1f, stage.progress.value)
        stage.close()
        assertFalse(stage.isOpen)
        assertNotNull(stage.picture, "It stays until it is back in its place")
        advanceUntilIdle()
        assertEquals(0f, stage.progress.value)
        assertNull(stage.picture)
    }

    @Test
    fun putBackHalfwayLeavesNothingBehind() = runTest {
        val stage = stage()
        stage.open(picture, Slot)
        advanceTimeBy(100)
        stage.putBack()
        advanceUntilIdle()
        assertEquals(0f, stage.progress.value)
        assertNull(stage.picture)
        assertFalse(stage.isOpen)
    }

    @Test
    fun aTapHalfwayTurnsItRoundWithoutAJump() = runTest {
        val stage = stage()
        stage.open(picture, Slot)
        advanceTimeBy(100)
        val before = stage.progress.value
        assertTrue(before in 0.1f..0.95f, "$before")
        stage.toggle()
        assertEquals(before, stage.progress.value)
        advanceTimeBy(40)
        val back = stage.progress.value
        assertTrue(back < before)
        stage.toggle()
        assertEquals(back, stage.progress.value)
        advanceUntilIdle()
        assertEquals(1f, stage.progress.value)
        assertNotNull(stage.picture, "The cancelled way back must not remove it")
    }

    @Test
    fun aCancelledBackSwipeOpensItAgain() = runTest {
        val stage = stage()
        stage.open(picture, Slot)
        advanceUntilIdle()
        stage.pull(0.5f)
        assertEquals(0.85f, stage.progress.value, 0.001f)
        stage.letGo()
        advanceUntilIdle()
        assertEquals(1f, stage.progress.value)
        assertTrue(stage.isOpen)
    }

    @Test
    fun expandedShowsTheWholePictureInsideTheRoom() {
        for (size in listOf(Size(1200f, 630f), Size(1600f, 900f), Size(500f, 500f), Size(600f, 2400f), Size(4000f, 400f))) {
            val place = expandedPlace(size, Room)
            assertEquals(size.width / size.height, place.width / place.height, 0.01f)
            assertTrue(place.left >= Room.left - 0.5f && place.right <= Room.right + 0.5f, "$size")
            assertTrue(place.top >= Room.top - 0.5f && place.bottom <= Room.bottom + 0.5f, "$size")
            assertTrue((place.center - Room.center).getDistance() < 0.5f)
        }
    }

    @Test
    fun theFrameStartsOnTheSlotAndNeverShowsAnEdge() {
        val to = expandedPlace(Size(1200f, 630f), Room)
        fun near(a: Float, b: Float) = abs(a - b) < 0.5f
        val start = PictureFrame(Slot, to, 0f)
        assertTrue(near(to.center.x + start.shift.x, Slot.center.x) && near(to.center.y + start.shift.y, Slot.center.y))
        val end = PictureFrame(Slot, to, 1f)
        assertEquals(Offset.Zero, end.shift)
        assertEquals(1f, end.scale, 0.001f)
        for (step in 0..20) {
            val p = step / 20f
            val frame = PictureFrame(Slot, to, p)
            // The scaled picture is at least as large as the frame it is seen through.
            assertTrue(to.width * frame.scale >= Slot.width + (to.width - Slot.width) * p - 0.5f)
            assertTrue(to.height * frame.scale >= Slot.height + (to.height - Slot.height) * p - 0.5f)
        }
    }
}
