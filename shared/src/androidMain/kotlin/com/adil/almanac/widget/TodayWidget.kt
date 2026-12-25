package com.adil.almanac.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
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

/** Android gives a receiver about ten seconds. */
private const val REFRESH_MS = 7_000L

private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/**
 * The top three stories on the home screen. Drawn from the saved edition, so it works offline.
 * Plain RemoteViews instead of Glance, because Glance can't use the app's own fonts.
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
}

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
    if (manager.getAppWidgetIds(widget).isEmpty()) return
    manager.updateAppWidget(widget, draw(context, edition))
}

private fun draw(context: Context, edition: Edition?) = RemoteViews(context.packageName, R.layout.widget_today).apply {
    val stories = edition?.stories.orEmpty().take(STORIES)
    if (edition != null) setTextViewText(R.id.widget_date, dayAndMonth(edition.date))
    setViewVisibility(R.id.widget_empty, if (stories.isEmpty()) View.VISIBLE else View.GONE)
    setOnClickPendingIntent(android.R.id.background, open(context, null))
    Rows.forEachIndexed { i, row ->
        val story = stories.getOrNull(i)
        setViewVisibility(row.view, if (story == null) View.INVISIBLE else View.VISIBLE)
        if (story != null) {
            setTextViewText(row.rank, story.rank.toString())
            setTextViewText(row.title, story.title)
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
