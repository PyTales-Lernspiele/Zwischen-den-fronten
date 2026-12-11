package de.pytales.zdf.ui.state

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface SpielstandSpeicher {
    fun lesen(): String?
    fun schreiben(stand: String)
}

@Composable
internal expect fun rememberSpielstandSpeicher(): SpielstandSpeicher

@Serializable
internal data class Spielstand(val version: Int, val zustand: SpielUiState) {
    companion object {
        private const val VERSION = 1
        private val json = Json { ignoreUnknownKeys = true }

        fun kodieren(zustand: SpielUiState): String =
            json.encodeToString(serializer(), Spielstand(VERSION, zustand))

        fun dekodieren(text: String): SpielUiState {
            val stand = json.decodeFromString(serializer(), text)
            require(stand.version == VERSION) { "Unbekannte Spielstandversion" }
            return stand.zustand
        }
    }
}
