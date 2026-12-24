package dev.pfotenhain.gui;

import java.util.Set;

/** Was in einem Menü unter einem Gegenstand zu sehen ist (Java-Spieler mit Paket, sonst ist es immer ein Feld). */
public enum Feldart {

    /** Nur das Bild: runde Knöpfe, die Überschrift, Hinweise. */
    SYMBOL,
    /** Eine Mulde wie im Inventar: Waren, Listen und Felder zum Hineinlegen. */
    FELD,
    /** Eine große Kachel zum Anklicken. Reicht der Platz rundherum nicht, bekommt die ganze Reihe Mulden. */
    WAHL;

    private static final Set<String> KNOEPFE = Set.of("knopf_ok", "knopf_nein", "pfeil_links", "pfeil_rechts");

    /**
     * Wie etwas liegt, wenn das Menü nichts anderes sagt.
     *
     * @param symbol ID des Menüsymbols (Gruppe "gui" in items.yml), null für alles andere
     * @param klick  ob beim Anklicken etwas geschieht
     */
    static Feldart von(String symbol, boolean klick) {
        if (symbol == null || symbol.equals("unbekannt")) return FELD; // "?" steht in Listen für etwas, das noch fehlt
        return klick && !KNOEPFE.contains(symbol) ? FELD : SYMBOL;
    }
}
