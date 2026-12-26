package com.adil.almanac.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.adil.almanac.data.RepositorySource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The story a tap on a widget asks for. */
const val EXTRA_STORY = "com.adil.almanac.STORY"

/** Android gives a receiver about ten seconds. */
private const val REFRESH_MS = 7_000L

private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** The size on the home screen, in dp. It decides how many lines fit. */
internal data class Room(val width: Int, val height: Int)

/** Drawn from the saved edition, so the widgets work offline. */
abstract class AlmanacWidget internal constructor() : AppWidgetProvider() {
    /** The size in the design. */
    internal abstract val drawn: Room

    internal abstract fun draw(context: Context, today: Today?, room: Room): RemoteViews

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) { source ->
        // The saved edition first, then the newest one if the backend answers in time.
        show(context, source.today().first())
        withTimeoutOrNull(REFRESH_MS) { source.repository.refresh() }
        show(context, source.today().first())
    }

    /** The reader has made the widget larger or smaller. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        work(context) { source -> show(context, source.today().first()) }

    private fun work(context: Context, block: suspend (RepositorySource) -> Unit) {
        val source = context.applicationContext as? RepositorySource ?: return
        val pending = goAsync()
        background.launch {
            try {
                block(source)
            } finally {
                pending.finish()
            }
        }
    }

    internal fun show(context: Context, today: Today?) {
        // Null on the few phones without widgets.
        val manager = AppWidgetManager.getInstance(context) ?: return
        for (id in manager.getAppWidgetIds(ComponentName(context, javaClass))) {
            val options = manager.getAppWidgetOptions(id)
            // Upright, a home screen gives the smallest width and the largest height.
            val room = Room(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: drawn.width,
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: drawn.height,
            )
            manager.updateAppWidget(id, draw(context, today, room))
        }
    }

    /** Shows today's stories in the phone's list of widgets too. Android refuses if it is asked too often. */
    internal fun showInPicker(context: Context, today: Today) {
        if (Build.VERSION.SDK_INT < 35) return
        AppWidgetManager.getInstance(context)?.setWidgetPreview(
            ComponentName(context, javaClass), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, draw(context, today, drawn),
        )
    }
}

private val Widgets = listOf(TodayWidget(), SquareWidget(), WideWidget(), DayWidget())

private fun RepositorySource.today(): Flow<Today?> =
    combine(repository.edition, storiesADay) { edition, count -> edition?.today(count) }.distinctUntilChanged()

/** Redraws the widgets whenever they would look different. */
fun <T> keepWidgetsFresh(app: T) where T : Context, T : RepositorySource {
    background.launch {
        var shown: List<Headline>? = null
        app.today().collect { today ->
            Widgets.forEach { it.show(app, today) }
            if (today != null && today.top != shown) {
                shown = today.top
                Widgets.forEach { it.showInPicker(app, today) }
            }
        }
    }
}

fun canAddWidget(context: Context): Boolean =
    Build.VERSION.SDK_INT >= 26 && AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

/** Shows the phone's own "add widget" box, for the large widget. */
fun addTodayWidget(context: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    AppWidgetManager.getInstance(context)?.requestPinAppWidget(ComponentName(context, TodayWidget::class.java), null, null)
}

/** What a tap does: opens the story, or just the app. */
internal fun open(context: Context, story: Long?): PendingIntent {
    val intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
    if (story != null) {
        // The address only makes each story's intent different, or Android would reuse one for all.
        intent.putExtra(EXTRA_STORY, story).setData(Uri.parse("almanac://story/$story"))
    }
    return PendingIntent.getActivity(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
