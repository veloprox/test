package dev.pfotenhain.melden;

import dev.pfotenhain.sprache.T;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Eine Meldung an das Team, über eine Person oder ein Muster. Bei einem Muster ist {@link #ziel()} die
 * Person, der es gehört. Offen, bis jemand aus dem Team sie erledigt.
 */
public final class Meldung {

    public enum Art { SPIELER, MUSTER }

    /** Gründe zum Anklicken (Truhen-Menü, geht auch auf Bedrock); der Text steht so in der Übersicht. */
    public enum Grund {
        BELEIDIGT(Art.SPIELER, "grund_beleidigt", T.k("Beleidigt oder bedrängt andere")),
        STOERT(Art.SPIELER, "grund_kaputt", T.k("Stört oder macht etwas kaputt")),
        NAME(Art.SPIELER, "grund_name", T.k("Unpassender Name oder Skin")),
        UNPASSEND(Art.MUSTER, "grund_unpassend", T.k("Passt nicht hierher")),
        GEMEIN(Art.MUSTER, "grund_beleidigt", T.k("Beleidigend oder gemein")),
        ABGEMALT(Art.MUSTER, "grund_abgemalt", T.k("Von jemand anderem abgemalt")),
        ANDERES(null, "grund_anderes", T.k("Etwas anderes"));

        private final Art art;
        private final String symbol;
        private final String text;

        Grund(Art art, String symbol, String text) {
            this.art = art;
            this.symbol = symbol;
            this.text = text;
        }

        /** Das Bild im Menü (aus items.yml). */
        public String symbol() {
            return symbol;
        }

        public String text() {
            return T.t(text);
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean passt(Art a) {
            return art == null || art == a;
        }

        public static List<Grund> fuer(Art a) {
            return Arrays.stream(values()).filter(g -> g.passt(a)).toList();
        }

        public static Optional<Grund> lesen(String id) {
            return Arrays.stream(values()).filter(g -> g.id().equals(id)).findFirst();
        }
    }

    private final int id;
    private final Instant zeit;
    private final UUID von;
    private final String vonName;
    private final Art art;
    private final UUID ziel;
    private final String zielName;
    private final int muster;
    private final String musterName;
    private final Grund grund;
    private final String text;
    private final String ort;
    Instant erledigt;
    String erledigtVon = "";

    /**
     * @param muster     Nummer des Musters, bei Personen -1
     * @param musterName Name des Musters, bei Personen leer
     * @param text       eigene Worte (aus dem Befehl), sonst leer
     * @param ort        wo gemeldet wurde: „welt x y z“, sonst leer
     */
    public Meldung(int id, Instant zeit, UUID von, String vonName, Art art, UUID ziel, String zielName, int muster,
                   String musterName, Grund grund, String text, String ort) {
        this.id = id;
        this.zeit = zeit;
        this.von = von;
        this.vonName = vonName;
        this.art = art;
        this.ziel = ziel;
        this.zielName = zielName;
        this.muster = art == Art.MUSTER ? muster : -1;
        this.musterName = art == Art.MUSTER ? musterName : "";
        this.grund = grund;
        this.text = text;
        this.ort = ort;
    }

    public int id() {
        return id;
    }

    public Instant zeit() {
        return zeit;
    }

    public UUID von() {
        return von;
    }

    public String vonName() {
        return vonName;
    }

    public Art art() {
        return art;
    }

    public UUID ziel() {
        return ziel;
    }

    public String zielName() {
        return zielName;
    }

    public int muster() {
        return muster;
    }

    public String musterName() {
        return musterName;
    }

    public Grund grund() {
        return grund;
    }

    public String text() {
        return text;
    }

    public String ort() {
        return ort;
    }

    public boolean offen() {
        return erledigt == null;
    }

    public Optional<Instant> erledigt() {
        return Optional.ofNullable(erledigt);
    }

    public String erledigtVon() {
        return erledigtVon;
    }

    /** Kurz, für Chat und Übersicht: „Max“ oder „„Sterne“ von Max“. */
    public String worum() {
        return art == Art.MUSTER ? T.t("„{0}“ von {1}", musterName, zielName) : zielName;
    }
}
