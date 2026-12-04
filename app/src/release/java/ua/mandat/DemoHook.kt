package ua.mandat

import android.content.Context
import ua.mandat.data.MandatDb

/** Release builds: nothing (the debug build loads the invented demo base here for store screenshots). */
object DemoHook {
    @Suppress("UNUSED_PARAMETER")
    fun afterOpen(context: Context, db: MandatDb) = Unit
}
