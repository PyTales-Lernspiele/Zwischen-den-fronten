@file:OptIn(ExperimentalWasmJsInterop::class)

package de.pytales.zdf.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect

@Composable
actual fun PlattformAnzeigeSkalierung(faktor: Float) {
    SideEffect { skaliereBarrierefreiheitsEbene(faktor.toDouble()) }
}

// ComposeViewport legt den Zugänglichkeitsbaum im offenen Shadow-Root seines Host-DIV an.
private fun skaliereBarrierefreiheitsEbene(faktor: Double): Unit = js("""{
    var hosts = document.querySelectorAll("div");
    for (var i = 0; i < hosts.length; i++) {
        var root = hosts[i].shadowRoot;
        var ebene = root && root.getElementById("cmp_a11y_root");
        if (ebene) {
            ebene.style.transformOrigin = "0 0";
            ebene.style.transform = faktor > 1 ? "scale(" + faktor + ")" : "";
        }
    }
}""")
