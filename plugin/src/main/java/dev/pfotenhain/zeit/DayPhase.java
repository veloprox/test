package dev.pfotenhain.zeit;

/** Grobe Tageszeit für Begrüßungen, Ambiente und Dialogvarianten. */
public enum DayPhase {
    MORGEN("morgen", "Guten Morgen", "Einen schönen Tag noch"),
    TAG("tag", "Hallo", "Bis später"),
    ABEND("abend", "Guten Abend", "Schönen Abend noch"),
    NACHT("nacht", "Hallo", "Schlaf gut");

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
        return greeting;
    }

    /** Begrüßung zur genauen Stunde (nach 21 Uhr noch „Guten Abend“, danach „Hallo“). */
    public static String greetingAt(int hour) {
        return hour >= 21 ? "Guten Abend" : of(hour).greeting;
    }

    public String farewell() {
        return farewell;
    }

    public static DayPhase of(int hour) {
        if (hour >= 5 && hour < 10) return MORGEN;
        if (hour >= 10 && hour < 17) return TAG;
        if (hour >= 17 && hour < 21) return ABEND;
        return NACHT;
    }
}
