package dev.pfotenhain.insel;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.natur.Kreatur;

/**
 * Die gemeinsame Aufgabe eines Ausflugs zur Wolkeninsel. Wie viel zu tun ist, richtet sich nach der
 * Gruppe: Zu viert gibt es mehr zu suchen als allein (reine Rechnung, ohne Server).
 *
 * @param art  was zu tun ist
 * @param ziel wie oft
 */
public record Aufgabe(Art art, int ziel) {

    public enum Art {
        /** Gretas Federn einsammeln, die beim Landen davongeweht sind. */
        FEDERN("federn", T.k("Gretas Federn")),
        /** Zusammen Fische der Insel fangen, für Gretas Logbuch. */
        FISCHE("fische", T.k("Fische fürs Logbuch")),
        /** Zusammen Insekten der Insel fangen und zählen. */
        INSEKTEN("insekten", T.k("Insektenzählung"));

        private final String id;
        private final String titel;

        Art(String id, String titel) {
            this.id = id;
            this.titel = titel;
        }

        public String id() {
            return id;
        }

        public String titel() {
            return T.t(titel);
        }
    }

    /** Höchstens so viele Spieler fliegen mit. */
    public static final int GRUPPE_MAX = 4;

    /** Die Aufgabe eines Ausflugs: aus dem Zufall der Fahrt, die Menge aus der Gruppengröße. */
    public static Aufgabe waehlen(long zufall, int gruppe) {
        Art art = Art.values()[(int) Math.floorMod(zufall, Art.values().length)];
        return new Aufgabe(art, ziel(art, gruppe));
    }

    static int ziel(Art art, int gruppe) {
        int n = Math.max(1, Math.min(GRUPPE_MAX, gruppe));
        return switch (art) {
            case FEDERN -> 6 + 2 * n;
            case FISCHE, INSEKTEN -> 3 + 2 * n;
        };
    }

    /** Zählt dieser Fang für die Aufgabe? Nur Tiere der Insel, und nur die passende Art. */
    public boolean zaehlt(Kreatur k) {
        if (!k.insel()) return false;
        return switch (art) {
            case FISCHE -> k.art() == Kreatur.Art.FISCH;
            case INSEKTEN -> k.art() == Kreatur.Art.INSEKT;
            case FEDERN -> false;
        };
    }

    /** "Gretas Federn: 3 von 8" */
    public String stand(int geschafft) {
        return T.t("{0}: {1} von {2}", art.titel(), Math.min(geschafft, ziel), ziel);
    }

    /** "8 Federn", "5 Fische", "5 Insekten" (für Gretas Erklärung). */
    public String menge() {
        return switch (art) {
            case FEDERN -> T.t("{0} Federn", ziel);
            case FISCHE -> ziel + (ziel == 1 ? T.t(" Fisch") : T.t(" Fische"));
            case INSEKTEN -> ziel + (ziel == 1 ? T.t(" Insekt") : T.t(" Insekten"));
        };
    }
}
