package ua.mandat

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Debug build only. Asks for the invented demo base to be loaded the next time Mandat is unlocked
 * ([DemoHook]), allows screenshots (they are forbidden by default) without their banner, then opens the app.
 */
class DemoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DemoHook.pending(this).writeText("1")
        java.io.File(filesDir, "store-screenshots").writeText("1")
        getSharedPreferences("appearance", Context.MODE_PRIVATE).edit().putBoolean("screenshots", true).commit()
        startActivity(Intent(this, ua.mandat.ui.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
