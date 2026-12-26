package com.adil.almanac.widget

import com.adil.almanac.data.Edition

/** Lines on the smallest widget. */
internal const val LINES = 10

private const val TOP = 3

internal data class Headline(val id: Long, val rank: Int, val title: String)

/** The part of an edition that the widgets show. */
internal data class Today(val date: String, val top: List<Headline>, val read: Int, val total: Int) {
    /** All lines are gold only when every story is read, and one is as soon as the first is. */
    val goldLines: Int
        get() = if (read == 0) 0 else (LINES * read / total).coerceAtLeast(1)
}

internal fun Edition.today(count: Int): Today {
    val wanted = stories.take(count)
    return Today(date, wanted.take(TOP).map { Headline(it.id, it.rank, it.title) }, wanted.count { it.read }, wanted.size)
}
