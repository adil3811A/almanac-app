package com.adil.almanac.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.adil.almanac.shared.R
import com.adil.almanac.ui.dayAndMonth

// Sizes are in dp and come from docs/prototype/Widget.dc.html. The paddings are the same as in the layouts.
// Android ignores an app's own fonts in widgets, so the words are drawn as pictures. TalkBack still reads them.

private const val GOLD = 0xFFCDAE74.toInt()
private const val GREY = 0xFF9A9791.toInt()
private const val BARS = 22

/** The date and the top three stories. */
class TodayWidget : AlmanacWidget() {
    override val drawn = Room(380, 258)

    override fun draw(context: Context, today: Today?, room: Room) =
        RemoteViews(context.packageName, R.layout.widget_today).apply {
            val words = WidgetText(context)
            val stories = today?.top.orEmpty()
            val inside = room.width - 40
            var height = room.height - 38
            if (today != null) {
                val date = dayAndMonth(today.date)
                val picture = words.headline(date, 24f, 28, inside - BARS - 8, 1, tracking = -0.02f)
                setPicture(R.id.widget_date, picture, date)
                height -= picture.heightDp
            }
            setViewVisibility(R.id.widget_empty, if (stories.isEmpty()) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(android.R.id.background, open(context, null))

            // The headlines take the lines they need, and share what is left as space between them.
            // With large text not all of them get two lines, and the first stories come first.
            val lines = (height / (24 * words.scale)).toInt()
            val titles = stories.mapIndexed { i, story ->
                val most = lines / Rows.size + if (i < lines % Rows.size) 1 else 0
                words.headline(lastWordsTogether(story.title), 19f, 24, inside - 26, most.coerceIn(1, 3))
            }
            val gap = ((height - titles.sumOf { it.heightDp }) / Rows.size).coerceIn(0, 24)
            Rows.forEachIndexed { i, row ->
                val story = stories.getOrNull(i)
                setViewVisibility(row.view, if (story == null) View.GONE else View.VISIBLE)
                if (story != null) {
                    setPicture(row.rank, words.small(story.rank.toString(), 14f, 24, if (i == 0) GOLD else GREY), story.rank.toString())
                    setPicture(row.title, titles[i], story.title)
                    setViewPadding(row.view, 0, words.px(gap / 2f), 0, words.px(gap / 2f))
                    setOnClickPendingIntent(row.view, open(context, story.id))
                }
            }
        }
}

/** The date and the top story, two by two. */
class SquareWidget : AlmanacWidget() {
    override val drawn = Room(184, 188)

    override fun draw(context: Context, today: Today?, room: Room) =
        RemoteViews(context.packageName, R.layout.widget_square).apply {
            val words = WidgetText(context)
            val story = today?.top?.firstOrNull()
            val inside = room.width - 36
            setViewVisibility(R.id.widget_empty, if (story == null) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(android.R.id.background, open(context, story?.id))
            if (today == null || story == null) return@apply
            val whole = dayAndMonth(today.date)
            val date = words.headline(shortDate(today.date), 20f, 24, inside - BARS - 8, 1, tracking = -0.02f)
            setPicture(R.id.widget_date, date, whole)
            val lines = ((room.height - 32 - date.heightDp - 8) / (24 * words.scale)).toInt().coerceIn(1, 6)
            setPicture(R.id.widget_title_1, words.headline(story.title, 20f, 24, inside, lines), story.title)
        }
}

/** The top story, two by one. */
class WideWidget : AlmanacWidget() {
    override val drawn = Room(184, 88)

    override fun draw(context: Context, today: Today?, room: Room) =
        RemoteViews(context.packageName, R.layout.widget_wide).apply {
            val words = WidgetText(context)
            val story = today?.top?.firstOrNull()
            setViewVisibility(R.id.widget_empty, if (story == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_story_1, if (story == null) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(android.R.id.background, open(context, story?.id))
            if (story == null) return@apply
            val lines = ((room.height - 16) / (20 * words.scale)).toInt().coerceIn(1, 4)
            setPicture(R.id.widget_rank_1, words.small(story.rank.toString(), 14f, 20, GOLD), story.rank.toString())
            setPicture(R.id.widget_title_1, words.headline(story.title, 16f, 20, room.width - 44, lines), story.title)
        }
}

/** The day, and how much of it is read. One by one. */
class DayWidget : AlmanacWidget() {
    override val drawn = Room(86, 88)

    override fun draw(context: Context, today: Today?, room: Room) =
        RemoteViews(context.packageName, R.layout.widget_day).apply {
            setViewVisibility(R.id.widget_empty, if (today == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_day, if (today == null) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(android.R.id.background, open(context, null))
            if (today == null) return@apply
            val words = WidgetText(context)
            val day = today.date.substringAfterLast('-').trimStart('0')
            setPicture(
                R.id.widget_date, words.headline(day, 38f, 36, room.width, 1, tracking = -0.02f),
                "${dayAndMonth(today.date)}, ${today.read.count { it }} of ${today.read.size} read",
            )
            setImageViewBitmap(R.id.widget_lines, words.lines(today.lines))
        }
}

/** So that the last line never holds a single word. */
private fun lastWordsTogether(title: String): String {
    val space = title.trimEnd().lastIndexOf(' ')
    return if (space < 0) title else title.replaceRange(space, space + 1, "\u00A0")
}

/** "25 Dec". */
private fun shortDate(date: String) = dayAndMonth(date).let { whole ->
    val month = whole.substringAfter(' ', "")
    if (month.isEmpty()) whole else "${whole.substringBefore(' ')} ${month.take(3)}"
}

private fun RemoteViews.setPicture(view: Int, words: WidgetText.Picture, spoken: String) {
    setImageViewBitmap(view, words.picture)
    setContentDescription(view, spoken)
}

private class Row(val view: Int, val rank: Int, val title: Int)

private val Rows = listOf(
    Row(R.id.widget_story_1, R.id.widget_rank_1, R.id.widget_title_1),
    Row(R.id.widget_story_2, R.id.widget_rank_2, R.id.widget_title_2),
    Row(R.id.widget_story_3, R.id.widget_rank_3, R.id.widget_title_3),
)
