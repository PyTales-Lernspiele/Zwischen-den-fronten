package de.pytales.zdf.ui.state

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberSpielstandSpeicher(): SpielstandSpeicher {
    val kontext = LocalContext.current.applicationContext
    return remember(kontext) {
        val prefs = kontext.getSharedPreferences("zwischen-den-fronten", Context.MODE_PRIVATE)
        object : SpielstandSpeicher {
            override fun lesen(): String? = prefs.getString("spielstand", null)
            override fun schreiben(stand: String) {
                check(prefs.edit().putString("spielstand", stand).commit())
            }
        }
    }
}
