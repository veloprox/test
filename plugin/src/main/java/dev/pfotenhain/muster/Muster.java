package dev.pfotenhain.muster;

import dev.pfotenhain.sprache.T;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;

/**
 * Ein Muster aus Sashas Atelier: 32 × 32 Punkte in Kartenfarben (0 = durchsichtig), gezeichnet im
 * Browser. Gedruckt wird es als Karte für einen Rahmen, jeder Punkt wird dabei 4 × 4 Kartenpunkte groß.
 *
 * <p>Neben der eigenen Fassung kann ein Muster eine Fassung zur Prüfung haben (geteilt, wartet auf
 * die Admins) und eine Fassung im Musterbuch (freigegeben). Bearbeiten ändert nur die eigene Fassung,
 * damit im Musterbuch nie etwas Ungeprüftes landet.</p>
 */
public final class Muster {

    /** Punkte je Seite. */
    public static final int N = 32;
    public static final int PUNKTE = N * N;
    /** Kartenpunkte je Musterpunkt (128 / 32). */
    public static final int SKALA = 128 / N;
    public static final int NAME_MAX = 24;
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N} .,!?'&()+:-]+");
    private static final HexFormat HEX = HexFormat.of();

    /** Name und Punkte zu einem Zeitpunkt. */
    public record Fassung(String name, byte[] punkte, Instant zeit) {
        public Fassung {
            punkte = punkte.clone();
        }

        @Override
        public byte[] punkte() {
            return punkte.clone();
        }

        /** Gleicher Name und gleiche Punkte (die Zeit zählt nicht). */
        public boolean gleich(Fassung o) {
            return o != null && name.equals(o.name) && Arrays.equals(punkte, o.punkte);
        }

        /** Der Punkt an (x, y). */
        public byte punkt(int x, int y) {
            return punkte[y * N + x];
        }
    }

    /** Die freigegebene Fassung im Musterbuch, mit eigener Karte. */
    public static final class Buch {
        Fassung fassung;
        int karte = -1;
        boolean sichtbar = true;
        int drucke;
        String von = "";

        public Fassung fassung() {
            return fassung;
        }

        public int karte() {
            return karte;
        }

        public boolean sichtbar() {
            return sichtbar;
        }

        public int drucke() {
            return drucke;
        }

        public String von() {
            return von;
        }
    }

    private final int id;
    private final UUID besitzer;
    String besitzerName;
    final Instant erstellt;
    Fassung aktuell;
    int karte = -1;
    Fassung pruefung;
    Buch buch;

    public Muster(int id, UUID besitzer, String besitzerName, Fassung aktuell, Instant erstellt) {
        this.id = id;
        this.besitzer = besitzer;
        this.besitzerName = besitzerName;
        this.aktuell = aktuell;
        this.erstellt = erstellt;
    }

    public int id() {
        return id;
    }

    public UUID besitzer() {
        return besitzer;
    }

    public String besitzerName() {
        return besitzerName;
    }

    public Instant erstellt() {
        return erstellt;
    }

    public Fassung aktuell() {
        return aktuell;
    }

    public String name() {
        return aktuell.name();
    }

    public int karte() {
        return karte;
    }

    public Optional<Fassung> pruefung() {
        return Optional.ofNullable(pruefung);
    }

    public Optional<Buch> buch() {
        return Optional.ofNullable(buch);
    }

    // ---- Zustände --------------------------------------------------------------------------------

    /** Steht das Muster gerade für andere sichtbar im Musterbuch? */
    public boolean imBuch() {
        return buch != null && buch.sichtbar;
    }

    /** Wartet eine Fassung auf die Prüfung? */
    public boolean wartet() {
        return pruefung != null;
    }

    /** Geteilt heißt: wartet auf Prüfung oder steht im Musterbuch. */
    public boolean geteilt() {
        return wartet() || imBuch();
    }

    /** Kann man (diese Fassung) teilen? Nicht, solange etwas wartet oder genau diese Fassung im Buch steht. */
    public boolean kannTeilen() {
        return !wartet() && !(imBuch() && buch.fassung.gleich(aktuell));
    }

    /** Steht eine ältere Fassung im Buch als die eigene? */
    public boolean buchAelter() {
        return imBuch() && !buch.fassung.gleich(aktuell);
    }

    /** Kurz für Menüs: privat, wartet, im Musterbuch. */
    public String status() {
        if (wartet()) return T.t("Wartet auf Prüfung");
        if (buchAelter()) return T.t("Im Musterbuch (ältere Fassung)");
        if (imBuch()) return T.t("Im Musterbuch");
        return T.t("Nur für dich");
    }

    // ---- Übergänge -------------------------------------------------------------------------------

    /** Eigene Fassung ändern (Buch und Prüfung bleiben, wie sie sind). */
    public void bearbeiten(String name, byte[] punkte, Instant jetzt) {
        aktuell = new Fassung(name, punkte, jetzt);
    }

    /** Die eigene Fassung zur Prüfung geben. Gibt false zurück, wenn es nichts Neues zu teilen gibt. */
    public boolean teilen(Instant jetzt) {
        if (!kannTeilen()) return false;
        pruefung = new Fassung(aktuell.name(), aktuell.punkte, jetzt);
        return true;
    }

    /** Nicht mehr teilen: Die Prüfung entfällt, im Buch steht es nicht mehr (Gedrucktes bleibt). */
    public boolean nichtMehrTeilen() {
        if (!geteilt()) return false;
        pruefung = null;
        if (buch != null) buch.sichtbar = false;
        return true;
    }

    /**
     * Die wartende Fassung ins Musterbuch übernehmen (ersetzt eine ältere). Gibt false zurück, wenn
     * nichts wartet.
     */
    public boolean freigeben(String von, Instant jetzt) {
        if (pruefung == null) return false;
        if (buch == null) buch = new Buch();
        buch.fassung = new Fassung(pruefung.name(), pruefung.punkte, jetzt);
        buch.sichtbar = true;
        buch.von = von == null ? "" : von;
        pruefung = null;
        return true;
    }

    /** Die wartende Fassung ablehnen. Gibt false zurück, wenn nichts wartet. */
    public boolean ablehnen() {
        if (pruefung == null) return false;
        pruefung = null;
        return true;
    }

    // ---- Regeln ----------------------------------------------------------------------------------

    /**
     * Ein Name aus dem Browser: Leerraum wird zusammengefasst, 1 bis {@value #NAME_MAX} Zeichen aus
     * Buchstaben, Ziffern, Leerzeichen und {@code . , ! ? ' & ( ) + : -}.
     */
    public static Optional<String> name(String roh) {
        if (roh == null) return Optional.empty();
        String n = roh.strip().replaceAll("\\s+", " ");
        int laenge = n.codePointCount(0, n.length());
        if (laenge < 1 || laenge > NAME_MAX || !NAME.matcher(n).matches()) return Optional.empty();
        return Optional.of(n);
    }

    /** Punkte aus Hex (2 Zeichen je Punkt, zeilenweise); jeder Punkt muss {@code erlaubt} sein. */
    public static Optional<byte[]> punkte(String hex, IntPredicate erlaubt) {
        if (hex == null || hex.length() != 2 * PUNKTE) return Optional.empty();
        byte[] p;
        try {
            p = HEX.parseHex(hex);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        for (byte b : p) {
            if (!erlaubt.test(b & 0xFF)) return Optional.empty();
        }
        return Optional.of(p);
    }

    public static String hex(byte[] punkte) {
        return HEX.formatHex(punkte);
    }

    /** Nur durchsichtige Punkte? */
    public static boolean leer(byte[] punkte) {
        for (byte b : punkte) if (b != 0) return false;
        return true;
    }

    /** Welcher Musterpunkt (Index in den Punkten) an einem Kartenpunkt (0–127, 0–127) liegt. */
    public static int musterpunkt(int kartenX, int kartenY) {
        return (kartenY / SKALA) * N + kartenX / SKALA;
    }
}
