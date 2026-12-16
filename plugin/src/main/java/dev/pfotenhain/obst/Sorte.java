package dev.pfotenhain.obst;

import dev.pfotenhain.sprache.T;

import java.util.Locale;
import java.util.Optional;

/**
 * Die Obstsorten von Pfotenhain, wie auf einer alten Streuobstwiese. Jede Stadt hat eine Heimatfrucht:
 * Mit deren Bäumen beginnt sie, alle anderen Sorten kommen von Freunden, aus Junipers Gärtnerei oder
 * als Geschenk dazu. Die ID ist zugleich die ID des Gegenstands in items.yml.
 */
public enum Sorte {
    APFEL("apfel", T.k("Äpfel"), T.k("Apfelbaum"), "oak"),
    BIRNE("birne", T.k("Birnen"), T.k("Birnbaum"), "oak"),
    PFLAUME("pflaume", T.k("Pflaumen"), T.k("Pflaumenbaum"), "dark_oak"),
    APRIKOSE("aprikose", T.k("Aprikosen"), T.k("Aprikosenbaum"), "oak"),
    QUITTE("quitte", T.k("Quitten"), T.k("Quittenbaum"), "oak");

    private final String id;
    private final String mehrzahl;
    private final String baum;
    private final String holz;

    Sorte(String id, String mehrzahl, String baum, String holz) {
        this.id = id;
        this.mehrzahl = mehrzahl;
        this.baum = baum;
        this.holz = holz;
    }

    /** ID des Gegenstands und in staedte.yml. */
    public String id() {
        return id;
    }

    /** „Birnen“ in der eingestellten Sprache. */
    public String mehrzahl() {
        return T.t(mehrzahl);
    }

    /** „Birnbaum“ in der eingestellten Sprache. */
    public String baum() {
        return T.t(baum);
    }

    /** Holz von Stamm und Laub: oak oder dark_oak. */
    String holz() {
        return holz;
    }

    public static Optional<Sorte> von(String id) {
        if (id == null) return Optional.empty();
        String s = id.trim().toLowerCase(Locale.ROOT);
        for (Sorte o : values()) {
            if (o.id.equals(s)) return Optional.of(o);
        }
        return Optional.empty();
    }

    /** Die Heimatfrucht einer Stadt: hängt nur vom Startwert ihres Plans ab. */
    public static Sorte heimat(long seed) {
        long h = seed * 0xD1B54A32D192ED03L + 0x5851F42D4C957F2DL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return values()[(int) Math.floorMod(h, (long) values().length)];
    }
}
