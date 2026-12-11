package dev.pfotenhain.zeit;

import dev.pfotenhain.sprache.T;
/** Grobe Tageszeit für Begrüßungen, Ambiente und Dialogvarianten. */
public enum DayPhase {
    MORGEN("morgen", T.k("Guten Morgen"), T.k("Einen schönen Tag noch")),
    TAG("tag", T.k("Hallo"), T.k("Bis später")),
    ABEND("abend", T.k("Guten Abend"), T.k("Schönen Abend noch")),
    NACHT("nacht", T.k("Hallo"), T.k("Schlaf gut"));

    private final String id;
    private final String greeting;
    private final String farewell;

    DayPhase(String id, String greeting, String farewell) {
        this.id = id;
        this.greeting = greeting;
        this.farewell = farewell;
    }

    public String id() {
        return id;
    }

    public String greeting() {
        return T.t(greeting);
    }

    /** Begrüßung zur genauen Stunde (nach 21 Uhr noch „Guten Abend“, danach „Hallo“). */
    public static String greetingAt(int hour) {
        return hour >= 21 ? T.t("Guten Abend") : of(hour).greeting();
    }

    public String farewell() {
        return T.t(farewell);
    }

    public static DayPhase of(int hour) {
        if (hour >= 5 && hour < 10) return MORGEN;
        if (hour >= 10 && hour < 17) return TAG;
        if (hour >= 17 && hour < 21) return ABEND;
        return NACHT;
    }
}
