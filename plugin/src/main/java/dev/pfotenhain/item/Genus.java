package dev.pfotenhain.item;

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

    public static Genus of(String s) {
        if (s == null) return M;
        return switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "f", "w", "die" -> F;
            case "n", "s", "das" -> N;
            default -> M;
        };
    }
}
