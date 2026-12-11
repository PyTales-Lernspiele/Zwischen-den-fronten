package de.pytales.zdf.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

@Composable
internal actual fun rememberSpielstandSpeicher(): SpielstandSpeicher = remember {
    val daten = System.getenv("LOCALAPPDATA") ?: System.getenv("XDG_DATA_HOME")
    val verzeichnis = daten?.let { Path.of(it) } ?: Path.of(System.getProperty("user.home"), ".local", "share")
    DateiSpielstand(verzeichnis.resolve("pytales/zwischen-den-fronten/spielstand.json"))
}

internal class DateiSpielstand(private val ziel: Path) : SpielstandSpeicher {
    override fun lesen(): String? = if (Files.exists(ziel)) Files.readString(ziel) else null

    override fun schreiben(stand: String) {
        Files.createDirectories(ziel.parent)
        val neu = Files.createTempFile(ziel.parent, "spielstand-", ".tmp")
        try {
            Files.writeString(neu, stand)
            try {
                Files.move(neu, ziel, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(neu, ziel, StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(neu)
        }
    }
}
