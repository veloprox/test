package dev.pfotenhain.gemeinde;

import java.util.Locale;
import java.util.Optional;

/**
 * Die Stadt-Charta: In jeder Stadt gilt höchstens eine Regel. Die Gründer:in wählt sie bei Mira
 * oder an der Stadttafel; gültig wird sie am nächsten Spieltag, wenn Mira die Akte gestempelt hat.
 * Jede Regel knüpft an ein Spielsystem an und wirkt nur in der eigenen Stadt.
 */
public enum Charta {

    FUNDGRUBE("fundgrube", "Fundgrube", "Jeden Tag zwei Erdhügel mehr zum Ausgraben.", "GOLDEN_SHOVEL"),
    ANGLERGLUECK("anglerglueck", "Anglerglück", "Fische beißen in der Stadt schneller an.", "FISHING_ROD"),
    NACHBARSCHAFT("nachbarschaft", "Gute Nachbarschaft", "Plaudern mit Nachbarn bringt mehr Freundschaft.", "CAKE"),
    FLEISS("fleiss", "Fleißige Hände", "Neue Bauprojekte kosten 10 % weniger.", "SCAFFOLDING"),
    WILDBLUMEN("wildblumen", "Wildblumen", "Blumen säen sich jede Nacht ein wenig aus.", "POPPY");

    /** So viel billiger sind Bauprojekte mit „Fleißige Hände“ (in Prozent). */
    public static final int RABATT = 10;
    /** So viele Erdhügel kommen mit „Fundgrube“ dazu. */
    public static final int EXTRA_HUEGEL = 2;
    /** So viele Freundschaftspunkte gibt es mit „Gute Nachbarschaft“ zusätzlich pro Plausch. */
    public static final int EXTRA_FREUNDSCHAFT = 1;
    /** Wartezeit beim Angeln mit „Anglerglück“ (Anteil der normalen). */
    public static final double ANGEL_ZEIT = 0.6;

    private final String id;
    private final String anzeigename;
    private final String wirkung;
    private final String symbol;

    Charta(String id, String anzeigename, String wirkung, String symbol) {
        this.id = id;
        this.anzeigename = anzeigename;
        this.wirkung = wirkung;
        this.symbol = symbol;
    }

    public String id() {
        return id;
    }

    public String anzeigename() {
        return anzeigename;
    }

    /** Ein Satz, was die Regel bewirkt. */
    public String wirkung() {
        return wirkung;
    }

    /** Minecraft-Material fürs Menü. */
    public String symbol() {
        return symbol;
    }

    public static Optional<Charta> von(String id) {
        if (id == null) return Optional.empty();
        String s = id.trim().toLowerCase(Locale.ROOT);
        for (Charta c : values()) {
            if (c.id.equals(s)) return Optional.of(c);
        }
        return Optional.empty();
    }

    /** Preis eines Bauprojekts unter dieser Regel (null = keine Regel). */
    public static long preis(long grundpreis, Charta regel) {
        if (regel != FLEISS) return grundpreis;
        return Math.max(1, grundpreis * (100 - RABATT) / 100);
    }
}
