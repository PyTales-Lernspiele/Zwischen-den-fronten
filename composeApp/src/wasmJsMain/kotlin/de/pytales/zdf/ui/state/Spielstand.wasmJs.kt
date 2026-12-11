@file:OptIn(ExperimentalWasmJsInterop::class)

package de.pytales.zdf.ui.state

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberSpielstandSpeicher(): SpielstandSpeicher = BrowserSpielstand

private object BrowserSpielstand : SpielstandSpeicher {
    override fun lesen(): String? = leseLokal()
    override fun schreiben(stand: String) {
        check(schreibeLokal(stand))
    }
}

private fun leseLokal(): String? =
    js("(() => { try { return window.localStorage.getItem('pytales.zwischen-den-fronten.spielstand'); } catch (_) { return null; } })()")

private fun schreibeLokal(stand: String): Boolean =
    js("(() => { try { window.localStorage.setItem('pytales.zwischen-den-fronten.spielstand', stand); return true; } catch (_) { return false; } })()")
