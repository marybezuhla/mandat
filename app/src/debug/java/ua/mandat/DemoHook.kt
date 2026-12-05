package ua.mandat

import android.content.Context
import ua.mandat.backup.BackupData
import ua.mandat.data.DemoData
import ua.mandat.data.MandatDb
import java.io.File

/**
 * Debug build only. Right after the database opens, replaces its content with the invented demo base
 * (the one the screen tests use), dated so its "today" is the real today, once [DemoActivity] asked for it.
 */
object DemoHook {
    fun pending(context: Context) = File(context.filesDir, "demo-pending")

    /** Set by [DemoActivity]: the store screenshots leave out the «screenshots are allowed» banner. */
    fun storeScreenshots(context: Context) = File(context.filesDir, "store-screenshots").exists()

    fun afterOpen(context: Context, db: MandatDb) {
        val flag = pending(context)
        if (!flag.exists()) return
        val gz = context.assets.open(DemoData.RESOURCE.removePrefix("/")).use { it.readBytes() }
        BackupData.restore(db, DemoData.prepare(gz, ua.mandat.ui.Dates.today()))
        flag.delete()
    }
}
