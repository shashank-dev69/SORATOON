package com.lagradost.cloudstream3

import android.app.Activity
import java.lang.ref.WeakReference

@Suppress("unused")
object CommonActivity {
    private var activityRef: WeakReference<Activity>? = null

    var activity: Activity?
        get() = activityRef?.get()
        set(value) {
            activityRef = if (value != null) WeakReference(value) else null
        }
}
