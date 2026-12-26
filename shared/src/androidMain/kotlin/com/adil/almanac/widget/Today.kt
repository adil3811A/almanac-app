package com.adil.almanac.widget

import com.adil.almanac.data.Edition

/** The most lines that stay readable on the smallest widget. */
private const val MOST_LINES = 10

private const val TOP = 3

internal data class Headline(val id: Long, val rank: Int, val title: String)

/** The part of an edition that the widgets show. [read] has one entry per story, in order. */
internal data class Today(val date: String, val top: List<Headline>, val read: List<Boolean>) {
    /**
     * True for a gold line. One line per story, as in the app. With more stories than lines, the lines show
     * the share that is read: the first is gold as soon as one story is read, the last when all are.
     */
    val lines: List<Boolean>
        get() {
            if (read.size <= MOST_LINES) return read
            val done = read.count { it }
            val gold = if (done == 0) 0 else (MOST_LINES * done / read.size).coerceAtLeast(1)
            return List(MOST_LINES) { it < gold }
        }
}

internal fun Edition.today(count: Int): Today {
    val wanted = stories.take(count)
    return Today(date, wanted.take(TOP).map { Headline(it.id, it.rank, it.title) }, wanted.map { it.read })
}
