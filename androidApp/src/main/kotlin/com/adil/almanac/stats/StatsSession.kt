package com.adil.almanac.stats

import android.app.Activity
import android.app.Application
import android.os.Bundle

/** Shows [StatsWindow] over every screen while it is on. Starts off, and is off again once the app has closed. */
class StatsSession(app: Application) : Application.ActivityLifecycleCallbacks {
    private var on = false

    // Every activity on screen, with its window while the session is on.
    private val windows = HashMap<Activity, StatsWindow?>()

    init {
        app.registerActivityLifecycleCallbacks(this)
    }

    fun toggle() {
        on = !on
        for (entry in windows) {
            entry.value?.close()
            entry.setValue(if (on) open(entry.key) else null)
        }
    }

    override fun onActivityStarted(activity: Activity) {
        windows[activity] = if (on) open(activity) else null
    }

    override fun onActivityStopped(activity: Activity) {
        windows.remove(activity)?.close()
    }

    private fun open(activity: Activity) = StatsWindow(activity).also { it.show() }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
