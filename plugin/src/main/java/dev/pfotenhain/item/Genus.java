package dev.pfotenhain.item;

import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;

import java.util.Locale;

/** Grammatisches Geschlecht, damit Texte "einen Hecht", "eine Qualle" und "ein Seepferdchen" sagen können. */
public enum Genus {
    M("ein", "einen", "der", "den", "dem"),
    F("eine", "eine", "die", "die", "der"),
    N("ein", "ein", "das", "das", "dem");

    private final String nominativ;
    private final String akkusativ;
    private final String bestimmt;
    private final String bestimmtAkk;
    private final String bestimmtDat;

    Genus(String nominativ, String akkusativ, String bestimmt, String bestimmtAkk, String bestimmtDat) {
        this.nominativ = nominativ;
        this.akkusativ = akkusativ;
        this.bestimmt = bestimmt;
        this.bestimmtAkk = bestimmtAkk;
        this.bestimmtDat = bestimmtDat;
    }

    /** "ein" / "eine" (Nominativ, unbestimmt) */
    public String ein() {
        return nominativ;
    }

    /** "einen" / "eine" / "ein" (Akkusativ, unbestimmt) */
    public String einen() {
        return akkusativ;
    }

    /** "der" / "die" / "das" */
    public String der() {
        return bestimmt;
    }

    /** "den" / "die" / "das" */
    public String den() {
        return bestimmtAkk;
    }

    /** "dem" / "der" / "dem" (Dativ, z. B. "auf dem Tisch") */
    public String dem() {
        return bestimmtDat;
    }

    /** "ein Hecht" / "a pike" */
    public String ein(String name) {
        return Sprache.englisch() ? T.mitA(satz(name)) : nominativ + " " + name;
    }

    /** "einen Hecht" / "a pike" */
    public String einen(String name) {
        return Sprache.englisch() ? T.mitA(satz(name)) : akkusativ + " " + name;
    }

    /** "der Hecht" / "the pike" */
    public String der(String name) {
        return Sprache.englisch() ? "the " + satz(name) : bestimmt + " " + name;
    }

    /** "den Hecht" / "the pike" */
    public String den(String name) {
        return Sprache.englisch() ? "the " + satz(name) : bestimmtAkk + " " + name;
    }

    /** "dem Hecht" / "the pike" */
    public String dem(String name) {
        return Sprache.englisch() ? "the " + satz(name) : bestimmtDat + " " + name;
    }

    /**
     * Ein Name mitten im Satz: Auf Englisch klein ("Sea bass" → "sea bass"), außer Eigennamen
     * ("Otto's lamp", "UFO"). Auf Deutsch bleibt alles, wie es ist.
     */
    public static String satz(String name) {
        if (name == null || name.isEmpty() || !Sprache.englisch()) return name;
        int ende = name.indexOf(' ');
        String erstes = ende < 0 ? name : name.substring(0, ende);
        if (erstes.contains("'") || erstes.length() > 1 && erstes.equals(erstes.toUpperCase(Locale.ROOT))) return name;
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    public static Genus of(String s) {
        if (s == null) return M;
        return switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "f", "w", "die" -> F;
            case "n", "s", "das" -> N;
            default -> M;
        };
    }
}
