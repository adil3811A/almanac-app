package com.adil.almanac

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import com.adil.almanac.ui.ONE_LINE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class OneLineTest {
    /** Only the first stroke is measured, so a second one would never be drawn. */
    @Test
    fun thePenIsNeverLifted() {
        val nodes = PathParser().parsePathString(ONE_LINE).toNodes()
        assertIs<PathNode.MoveTo>(nodes.first())
        assertEquals(1, nodes.count { it is PathNode.MoveTo || it is PathNode.RelativeMoveTo })
        assertEquals(0, nodes.count { it is PathNode.Close })
    }
}
