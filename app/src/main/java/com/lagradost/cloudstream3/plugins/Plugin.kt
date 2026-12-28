package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources
import kotlin.Throws

/**
 * Android Plugin base class matching CloudStream 3's `com.lagradost.cloudstream3.plugins.Plugin` ABI
 * so compiled `.cs3` extensions can be loaded via DexClassLoader without modification.
 */
@Suppress("unused")
abstract class Plugin : BasePlugin() {
    @Throws(Throwable::class)
    open fun load(context: Context) {
        load()
    }

    var resources: Resources? = null

    var openSettings: ((context: Context) -> Unit)? = null
}
