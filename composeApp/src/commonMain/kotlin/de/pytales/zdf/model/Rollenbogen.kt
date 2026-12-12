package de.pytales.zdf.model

import kotlinx.serialization.Serializable

@Serializable
data class Rollenbogen(
    val id: String,
    val person: String,
    val ort: String,
    val frage: String,
    val jahre: List<Rollenszene>,
) {
    companion object {
        val ids = listOf("front", "offizier", "etappe", "lazarett", "ruestung", "landwirtschaft", "verwaltung", "haushalt", "wohlfahrt")
    }
}

@Serializable
data class Rollenszene(
    val titel: String,
    val bildId: String,
    val text: String,
    val a: List<String>,
    val b: List<String>,
    val ort: String? = null,
    val uebung: Uebung? = null,
    val rueckgriff: Rueckgriff? = null,
    val vertiefung: Rollenszene? = null,
    val alternative: Alternativszene? = null,
    val wirkungA: Map<WertSchluessel, Int> = emptyMap(),
    val wirkungB: Map<WertSchluessel, Int> = emptyMap(),
)

@Serializable
data class Alternativszene(val jahr: Int, val szene: Rollenszene)

@Serializable
data class Rueckgriff(val jahr: Int, val a: String, val b: String)

@Serializable
data class Uebung(
    val art: String,
    val titel: String,
    val felder: List<List<String>>,
    val kombinationen: List<String> = emptyList(),
) {
    fun fertig(spur: List<Int>): Boolean = when (art) {
        "wege" -> spur.any { it in 0..1 } && spur.any { it in 2..3 }
        else -> felder.indices.all { it in spur }
    }

    fun waehle(spur: List<Int>, index: Int): List<Int> {
        if (index !in felder.indices || index in spur) return spur
        if (art == "post" && index != spur.size) return spur
        return if (art == "wege") (spur.filter { it / 2 != index / 2 } + index).sorted() else spur + index
    }

    fun plan(spur: List<Int>): String? {
        if (art != "wege" || !fertig(spur)) return null
        return kombinationen.getOrNull(spur.first { it < 2 } * 2 + spur.first { it >= 2 } - 2)
    }
}
