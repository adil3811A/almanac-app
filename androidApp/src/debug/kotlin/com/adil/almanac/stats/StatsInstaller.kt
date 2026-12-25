package com.adil.almanac.stats

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.net.Uri
import android.os.Bundle

/** Shows [StatsWindow] over every activity. Android creates this before the app starts. Holds no data. */
class StatsInstaller : ContentProvider(), Application.ActivityLifecycleCallbacks {
    private val windows = HashMap<Activity, StatsWindow>()

    override fun onCreate(): Boolean {
        (context?.applicationContext as? Application)?.registerActivityLifecycleCallbacks(this)
        return true
    }

    override fun onActivityStarted(activity: Activity) {
        windows[activity] = StatsWindow(activity).also { it.show() }
    }

    override fun onActivityStopped(activity: Activity) {
        windows.remove(activity)?.close()
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?) = null
    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
}
