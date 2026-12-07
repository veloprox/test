package dev.pfotenhain.zeit;

import java.time.LocalDate;
import java.time.Month;

/** Jahreszeiten nach echtem Datum (meteorologisch), wahlweise für die Südhalbkugel gespiegelt. */
public enum Season {
    FRUEHLING("Frühling", "stadt_fruehling"),
    SOMMER("Sommer", "stadt_sommer"),
    HERBST("Herbst", "stadt_herbst"),
    WINTER("Winter", "stadt_winter");

    private final String displayName;
    private final String biome;

    Season(String displayName, String biome) {
        this.displayName = displayName;
        this.biome = biome;
    }

    public String displayName() {
        return displayName;
    }

    public static Season of(LocalDate date, boolean southernHemisphere) {
        Month m = southernHemisphere ? date.getMonth().plus(6) : date.getMonth();
        return switch (m) {
            case MARCH, APRIL, MAY -> FRUEHLING;
            case JUNE, JULY, AUGUST -> SOMMER;
            case SEPTEMBER, OCTOBER, NOVEMBER -> HERBST;
            default -> WINTER;
        };
    }

    /** Kirschblüte: die ersten zehn Apriltage (Süden: Oktober). */
    public static boolean cherryBlossom(LocalDate date, boolean southernHemisphere) {
        Month m = southernHemisphere ? Month.OCTOBER : Month.APRIL;
        return date.getMonth() == m && date.getDayOfMonth() <= 10;
    }

    /** Name des Datapack-Bioms (Namespace pfotenhain) für diesen Tag. */
    public static String biomeFor(LocalDate date, boolean southernHemisphere) {
        if (cherryBlossom(date, southernHemisphere)) return "stadt_kirschbluete";
        return of(date, southernHemisphere).biome;
    }
}
