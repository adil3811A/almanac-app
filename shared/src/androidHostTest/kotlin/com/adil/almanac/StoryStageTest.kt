package com.adil.almanac

import com.adil.almanac.ui.StoryItem
import com.adil.almanac.ui.StoryStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class StoryStageTest {
    private val stories = listOf(1L, 5L, 8L).map { StoryItem(it, it.toInt(), "Title $it", "", "", "", "", false, "", false) }
    private val read = mutableListOf<Long>()

    private fun TestScope.reading(id: Long) = StoryStage(this, read::add).apply {
        shown = stories
        restore(stories.first { it.id == id }, visit = 3)
    }

    @Test
    fun swipingChangesTheStoryAndMarksItRead() = runTest {
        val stage = reading(1)
        assertNull(stage.turned)
        stage.turnTo(stories[1])
        assertEquals(5L, stage.story?.id)
        assertEquals(5L, stage.turned)
        assertEquals(listOf(5L), read)
        assertEquals(3, stage.visit)
    }

    @Test
    fun stayingOnTheStoryChangesNothing() = runTest {
        val stage = reading(1)
        stage.turnTo(stories[0])
        assertNull(stage.turned)
        assertEquals(emptyList(), read)
    }

    @Test
    fun aNewEditionDoesNotMoveThePages() = runTest {
        val stage = reading(5)
        stage.shown = stories.reversed()
        assertEquals(stories, stage.pages)
    }

    @Test
    fun aStoryOutsideTheTopicIsAloneOnItsPage() = runTest {
        val stage = StoryStage(this, read::add)
        stage.shown = stories.drop(1)
        stage.restore(stories[0], visit = 1)
        assertEquals(listOf(stories[0]), stage.pages)
        assertFalse(stage.pages.any { it.id == 5L })
    }
}
