package ua.mandat

import android.content.Context
import ua.mandat.data.MandatDb

/** Release builds: nothing (the debug build loads the invented demo base here for store screenshots). */
object DemoHook {
    @Suppress("UNUSED_PARAMETER")
    fun afterOpen(context: Context, db: MandatDb) = Unit

    /** The «screenshots are allowed» banner always shows in release builds. */
    @Suppress("UNUSED_PARAMETER")
    fun storeScreenshots(context: Context) = false
}
