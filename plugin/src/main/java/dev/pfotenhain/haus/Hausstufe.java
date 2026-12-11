package dev.pfotenhain.haus;

import dev.pfotenhain.sprache.T;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Die Ausbaustufen des eigenen Hauses. Jede Stufe baut Bruno über Nacht; bezahlt wird sie mit einem
 * Kredit bei Penny. Innen wächst zuerst das Hauptzimmer (7 → 9 → 11), dann kommen Dachboden,
 * Hinterzimmer, zwei Seitenzimmer und der Keller dazu. Außen wird das Haus größer und schöner.
 */
public enum Hausstufe {

    HAEUSCHEN(T.k("Häuschen"), T.k("ein gemütliches Zimmer (7 × 7)"), 0),
    HAUS(T.k("Haus"), T.k("ein größeres Zimmer (9 × 9)"), 25_000),
    GROSSES_HAUS(T.k("Großes Haus"), T.k("ein großes Zimmer (11 × 11) und Hecken vor dem Haus"), 60_000),
    DACHBODEN(T.k("Haus mit Dachboden"), T.k("einen Dachboden über dem großen Zimmer, mit Leiter und Luke"), 120_000),
    HINTERZIMMER(T.k("Haus mit Hinterzimmer"), T.k("ein Zimmer hinter dem großen Zimmer und ein Vordach"), 200_000),
    WESTZIMMER(T.k("Haus mit Westzimmer"), T.k("ein Zimmer links vom großen Zimmer und Blumenkästen"), 300_000),
    OSTZIMMER(T.k("Haus mit Ostzimmer"), T.k("ein Zimmer rechts vom großen Zimmer und Fensterläden"), 420_000),
    KELLER(T.k("Haus mit Keller"), T.k("einen Keller unter dem großen Zimmer und einen Blitzableiter"), 560_000);

    private final String name;
    private final String neu;
    private final long standardPreis;

    Hausstufe(String name, String neu, long standardPreis) {
        this.name = name;
        this.neu = neu;
        this.standardPreis = standardPreis;
    }

    public int nummer() {
        return ordinal();
    }

    /** "Großes Haus" */
    public String anzeigename() {
        return T.t(name);
    }

    /** Was mit dieser Stufe dazukommt, z. B. "einen Keller unter dem großen Zimmer". */
    public String neu() {
        return T.t(neu);
    }

    /** Preis laut Plan (config.yml haus.preise kann ihn ändern). */
    public long standardPreis() {
        return standardPreis;
    }

    /** Halbe Innenbreite des Hauptzimmers: 3, 4 oder 5 (also 7, 9 oder 11 Blöcke). */
    public int haupt() {
        return switch (this) {
            case HAEUSCHEN -> 3;
            case HAUS -> 4;
            default -> 5;
        };
    }

    /** Die Zimmer dieser Stufe. */
    public Set<Raumplan.Raum> raeume() {
        Set<Raumplan.Raum> r = EnumSet.of(Raumplan.Raum.HAUPT);
        if (ordinal() >= DACHBODEN.ordinal()) r.add(Raumplan.Raum.OBEN);
        if (ordinal() >= HINTERZIMMER.ordinal()) r.add(Raumplan.Raum.HINTEN);
        if (ordinal() >= WESTZIMMER.ordinal()) r.add(Raumplan.Raum.LINKS);
        if (ordinal() >= OSTZIMMER.ordinal()) r.add(Raumplan.Raum.RECHTS);
        if (ordinal() >= KELLER.ordinal()) r.add(Raumplan.Raum.KELLER);
        return r;
    }

    /** Außenbreite des Hauses ohne Dachüberstand: 7, 9 oder 11. */
    public int breite() {
        return 2 * haupt() + 1;
    }

    /** Zwei Stockwerke außen (ab dem Dachboden). */
    public boolean zweiStockwerke() {
        return ordinal() >= DACHBODEN.ordinal();
    }

    public boolean letzte() {
        return ordinal() == values().length - 1;
    }

    public Hausstufe naechste() {
        return letzte() ? this : values()[ordinal() + 1];
    }

    /** Stufe zu einer Zahl (zu groß oder zu klein wird auf die Grenzen gesetzt). */
    public static Hausstufe von(int n) {
        return values()[Math.max(0, Math.min(values().length - 1, n))];
    }

    /** Preise aus der Konfiguration (eine Liste mit einem Wert je Stufe), sonst die Standardpreise. */
    public static long[] preise(List<Long> konfiguriert) {
        long[] p = new long[values().length];
        for (Hausstufe s : values()) {
            Long wert = konfiguriert != null && s.ordinal() < konfiguriert.size() ? konfiguriert.get(s.ordinal()) : null;
            p[s.ordinal()] = s == HAEUSCHEN ? 0 : wert == null || wert < 0 ? s.standardPreis : wert;
        }
        return p;
    }
}
