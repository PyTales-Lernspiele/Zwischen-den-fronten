package de.pytales.zdf.engine

import de.pytales.zdf.model.Quelle

private fun edition(nummer: Int, stelle: String) =
    "https://www.gutenberg.org/files/$nummer/$nummer-h/$nummer-h.htm#$stelle"

private fun marc(titel: String, datum: String, seiten: String, abschnitt: String, kontext: String) = Quelle(
    kurz = titel,
    voll = "Franz Marc, Briefe, Aufzeichnungen und Aphorismen, Band I, Berlin 1920, Brief vom $datum, S. $seiten.",
    art = "brief",
    einordnung = kontext,
    url = edition(53845, abschnitt),
)

private fun mcauley(titel: String, seiten: String, ersteSeite: Int, kontext: String) = Quelle(
    kurz = titel,
    voll = "Mary Ethel McAuley, Germany in War Time. What an American Girl Saw and Heard, 1917, S. $seiten.",
    art = "erinnerung",
    einordnung = kontext,
    url = edition(46186, "Page_$ersteSeite"),
)

private val familienunterstuetzung = Quelle(
    kurz = "Wer als Angehöriger zählt",
    voll = "Deutscher Reichstag, Sitzung vom 4. August 1914, zweite Sitzung, Drucksache Nr. 2, Beratung der Änderung des Familienunterstützungsgesetzes.",
    art = "akte",
    einordnung = "Der Reichstag besprach, für welche Kinder ein Unterhaltsanspruch nachgewiesen sein musste. In derselben Sitzung baten Städte angesichts der Teuerung um höhere Beträge.",
    url = "https://github.com/DominikBeese/DeuParl-v2/blob/845e10c718dce5d782de7a133293bc4d43166785/Reichstag%20Data/1910s/19140804-rtdkr-13.2-002.txt#L110-L120",
)

private val getreide = Quelle(
    kurz = "Wer über Brotgetreide verfügte",
    voll = "Karl Helfferich, Der Weltkrieg, Band II, Berlin 1919, S. 234–236.",
    art = "erinnerung",
    einordnung = "Der frühere Staatssekretär schildert rückblickend, wie Brotgetreide ab 1915 erfasst wurde. Kommunalverbände mussten es abliefern. Er beschreibt die Sicht der Verwaltung.",
    url = edition(48921, "Page_234"),
)

private val quittung = Quelle(
    kurz = "Der Anspruch auf einen Beleg",
    voll = "IV. Haager Abkommen vom 18. Oktober 1907, Anlage, Landkriegsordnung, Art. 46 und 52.",
    art = "gesetz",
    einordnung = "Artikel 52 verlangte für Sachleistungen möglichst Barzahlung. Andernfalls sollte eine Empfangsbestätigung ausgestellt und bald bezahlt werden. Ob eine Familie Geld erhielt, steht in keinem solchen Schein.",
    url = "https://ihl-databases.icrc.org/en/ihl-treaties/hague-conv-iv-1907",
)

fun rollenQuelle(rolle: String, jahr: Int): Quelle = when (rolle) {
    "front" -> if (jahr == 1916 || jahr == 1917)
        marc("Wenn der Postsack fehlt", "25. Oktober 1914", "18–19", "chapter-1-23",
            "Im Dorfquartier versucht Marc zu erklären, warum Briefe fehlen. Er berichtet vom Brand in einer Poststelle und von Verwechslungen zwischen Einheiten.")
    else marc("Wenn Päckchen schneller sind", "22. September 1914", "8–9", "chapter-1-8",
        "Marc zählt auf, was angekommen ist. Zu den drei Päckchen fehlen ihm die erwarteten Briefe. Die Angehörigen zu Hause konnten das erst aus seiner Antwort erfahren.")
    "offizier" -> if (jahr == 1914) Quelle(
        kurz = "Ein Leutnant bittet um ein Gruppenbild",
        voll = "Irvin S. Cobb, The Red Glutton. With the German Army at the Front, London, S. 364–365.",
        art = "erinnerung",
        einordnung = "Ein bayerischer Leutnant sieht Cobbs Kamera und bittet um ein Foto von sich und seinen Männern vor dem Eisenbahnwagen. Cobb beschreibt, wie der Offizier sich in Positur stellt.",
        url = edition(61177, "Page_364"),
    ) else if (jahr == 1915)
        marc("Das Fenster auf dem Foto", "20. Februar 1915", "37–38", "chapter-1-45",
            "Marc legt das Foto seines Quartiers bei. Damit die Empfängerin es lesen kann, erklärt er, welches Fenster zu seinem Zimmer gehört.")
    else marc("Ein Bild von August", "22. Februar 1916", "112–113", "chapter-3-30",
        "Marc dankt Elisabeth Macke für ein Foto ihres gefallenen Mannes August aus Tunis. Marc erkennt seinen Freund sofort. Bei einer Person im Hintergrund fragt er nach, ob es Paul Klee sei.")
    "etappe" -> quittung
    "lazarett" -> if (jahr == 1914)
        marc("Die neue Anschrift", "2. Oktober 1914", "11", "chapter-1-11",
            "Der Patient nennt Garnisonslazarett und Zimmernummer. Er schreibt der Familie selbst, wie es ihm geht und an welche Anschrift sie antworten kann.")
    else marc("Ein Brief ohne Antwort", "6. August 1915", "140–141", "chapter-5-7",
        "Ein Verwundeter hat aus dem Feldlazarett geschrieben. Auf Marcs Antwort folgte keine weitere Nachricht. Nun fragt Marc Lisbeth, ob sie den Aufenthaltsort herausfinden kann.")
    "landwirtschaft" -> if (jahr == 1914) Quelle(
        kurz = "Wenn bei der Ernte Hände fehlen",
        voll = "Harriet Jephson, A War-time Journal. Germany 1914, London 1915, Eintrag vom 7. August 1914, S. 17.",
        art = "tagebuch",
        einordnung = "Jephson liest einen Aushang, der Kinder zur Ernte ruft. Der Grund steht dabei. Die Männer, die sonst auf dem Feld arbeiten, sind zum Heer eingezogen worden.",
        url = edition(23533, "Page_17"),
    ) else getreide
    "verwaltung" -> familienunterstuetzung
    "ruestung" -> if (jahr == 1916 || jahr == 1917)
        mcauley("Wo warten die Kinder?", "154–156", 155,
            "McAuley besuchte Betreuungshäuser für Kinder arbeitender Frauen. Schulkinder erhielten mittags eine Mahlzeit und konnten auch nach Unterrichtsschluss bleiben.")
    else mcauley("Arbeit in der Fabrik", "28–30", 28,
        "McAuley berichtet von einem Gespräch mit Gertrud Bäumer über Frauen in der Munitionsfertigung. Sie beschreibt die körperliche Last der Arbeit. Der Lohnzettel der Spielfigur ist erfunden.")
    "haushalt" -> if (jahr == 1914)
        mcauley("Arbeiten in der Wohnung", "29–31", 29,
            "McAuley beschreibt, wie der Nationale Frauendienst Näharbeit an Frauen vermittelte, die wegen ihrer Kinder zu Hause blieben.")
    else mcauley("Was auf den Karten steht", "49–53", 49,
        "McAuley erklärt die Abschnitte einer Berliner Brotkarte und die Zusatzkarten. Sie schreibt als Amerikanerin, die während des Krieges in Deutschland lebte.")
    "wohlfahrt" -> mcauley("Anstehen mit dem eigenen Eimer", "151–154", 151,
        "McAuley beschreibt, wie Vereine Mahlzeiten ausgaben. Zu einer fahrenden Küche kamen Menschen mit eigenen Eimern. Bei anderen Küchen wurden Kartoffel- und Fleischkarten abgeschnitten.")
    else -> error("Keine Quellenzuordnung für die Rolle $rolle")
}
