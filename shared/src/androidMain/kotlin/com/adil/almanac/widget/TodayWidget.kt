package com.adil.almanac.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.adil.almanac.data.Edition
import com.adil.almanac.data.EditionRepository
import com.adil.almanac.shared.R
import com.adil.almanac.ui.dayAndMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Implemented by the application, because Android creates the widget without the app's screens. */
interface WidgetSource {
    val repository: EditionRepository
}

/** The story a tap on the widget asks for. */
const val EXTRA_STORY = "com.adil.almanac.STORY"

private const val STORIES = 3

// In dp, the same as in widget_today.xml.
private const val SIDE = 20
private const val RANK = 26
private const val TOP = 66
private const val LINE = 24

/** Android gives a receiver about ten seconds. */
private const val REFRESH_MS = 7_000L

private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * The top three stories on the home screen. Drawn from the saved edition, so it works offline.
 * Android ignores an app's own fonts in widgets, so the words are drawn as pictures. TalkBack still
 * reads them.
 */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val source = context.applicationContext as? WidgetSource ?: return
        val pending = goAsync()
        background.launch {
            try {
                // The saved edition first, then the newest one if the backend answers in time.
                show(context, source.repository.edition.first())
                withTimeoutOrNull(REFRESH_MS) { source.repository.refresh() }
                show(context, source.repository.edition.first())
            } finally {
                pending.finish()
            }
        }
    }

    /** The reader has made the widget larger or smaller. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        val source = context.applicationContext as? WidgetSource ?: return
        val pending = goAsync()
        background.launch {
            try {
                show(context, source.repository.edition.first())
            } finally {
                pending.finish()
            }
        }
    }
}

/** The size on the home screen decides how many lines fit. */
private data class Room(val width: Int, val height: Int)

/** Redraws the widgets whenever the app saves a different top three. */
fun <T> keepWidgetsFresh(app: T) where T : Context, T : WidgetSource {
    background.launch {
        app.repository.edition
            .map { edition -> edition?.copy(stories = edition.stories.take(STORIES).map { it.copy(read = false) }) }
            .distinctUntilChanged()
            .collect { show(app, it) }
    }
}

fun canAddWidget(context: Context): Boolean =
    Build.VERSION.SDK_INT >= 26 && AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

/** Shows the phone's own "add widget" box. */
fun addTodayWidget(context: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    AppWidgetManager.getInstance(context)?.requestPinAppWidget(ComponentName(context, TodayWidget::class.java), null, null)
}

private fun show(context: Context, edition: Edition?) {
    // Null on the few phones without widgets.
    val manager = AppWidgetManager.getInstance(context) ?: return
    val widget = ComponentName(context, TodayWidget::class.java)
    for (id in manager.getAppWidgetIds(widget)) {
        val options = manager.getAppWidgetOptions(id)
        // Upright, a home screen gives the smallest width and the largest height.
        val room = Room(
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 340,
            options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 240,
        )
        manager.updateAppWidget(id, draw(context, edition, room))
    }
}

private fun draw(context: Context, edition: Edition?, room: Room) =
    RemoteViews(context.packageName, R.layout.widget_today).apply {
        val words = WidgetText(context)
        val stories = edition?.stories.orEmpty().take(STORIES)
        val inside = room.width - 2 * SIDE
        if (edition != null) {
            val date = dayAndMonth(edition.date)
            setImageViewBitmap(R.id.widget_date, words.headline(date, 24f, inside - 30, 1).picture)
            setContentDescription(R.id.widget_date, date)
        }
        setViewVisibility(R.id.widget_empty, if (stories.isEmpty()) View.VISIBLE else View.GONE)
        setOnClickPendingIntent(android.R.id.background, open(context, null))

        // The headlines take the lines they need, and share what is left as space between them.
        val height = room.height - TOP
        val lines = (height / STORIES / (LINE * words.scale)).toInt().coerceIn(1, 3)
        val titles = stories.map { words.headline(it.title, 19f, inside - RANK, lines) }
        val left = height - titles.sumOf { it.heightDp }
        val gap = (left / STORIES).coerceIn(0, 24)
        Rows.forEachIndexed { i, row ->
            val story = stories.getOrNull(i)
            setViewVisibility(row.view, if (story == null) View.GONE else View.VISIBLE)
            if (story != null) {
                setTextViewText(row.rank, story.rank.toString())
                setImageViewBitmap(row.title, titles[i].picture)
                setContentDescription(row.title, story.title)
                setViewPadding(row.view, 0, words.px(gap / 2f), 0, words.px(gap / 2f))
                setOnClickPendingIntent(row.view, open(context, story.id))
            }
        }
    }

private fun open(context: Context, story: Long?): PendingIntent {
    val intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
    if (story != null) {
        // The address only makes each story's intent different, or Android would reuse one for all.
        intent.putExtra(EXTRA_STORY, story).setData(Uri.parse("almanac://story/$story"))
    }
    return PendingIntent.getActivity(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

private class Row(val view: Int, val rank: Int, val title: Int)

private val Rows = listOf(
    Row(R.id.widget_story_1, R.id.widget_rank_1, R.id.widget_title_1),
    Row(R.id.widget_story_2, R.id.widget_rank_2, R.id.widget_title_2),
    Row(R.id.widget_story_3, R.id.widget_rank_3, R.id.widget_title_3),
)
