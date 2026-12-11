package dev.pfotenhain.zeit;

import dev.pfotenhain.sprache.T;
import java.time.LocalDate;
import java.util.SplittableRandom;

/**
 * Deterministische Wettervorhersage: Für denselben Seed und Tag sehen alle Spieler dasselbe Wetter,
 * und man kann vorhersagen, wann es regnet (z. B. für Dialoge oder Insektenfang).
 */
public final class WeatherForecast {

    public enum Weather {
        KLAR(T.k("klar")), REGEN(T.k("Regen")), SCHNEE(T.k("Schnee"));

        private final String displayName;

        Weather(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return T.t(displayName);
        }

        public boolean precipitation() {
            return this != KLAR;
        }
    }

    /** Ein Niederschlagsfenster [start, start+length) in Stunden ab 0 Uhr des Kalendertags. */
    public record Window(int start, int length) {
        /** Nur der Anteil am eigenen Kalendertag; Überhang nach Mitternacht prüft {@link #at}. */
        public boolean contains(int hour) {
            return hour >= start && hour < start + length;
        }
    }

    private final long seed;
    private final double chanceFactor;

    public WeatherForecast(long seed, double chanceFactor) {
        this.seed = seed;
        this.chanceFactor = chanceFactor;
    }

    public static double baseChance(Season season) {
        return switch (season) {
            case FRUEHLING -> 0.26;
            case SOMMER -> 0.16;
            case HERBST -> 0.30;
            case WINTER -> 0.34;
        };
    }

    /** Niederschlagsfenster eines Kalendertags (leer = trockener Tag). */
    public Window[] windows(LocalDate day, Season season) {
        SplittableRandom rng = new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ day.toEpochDay() * 0xC2B2AE3D27D4EB4FL);
        double chance = Math.min(0.95, baseChance(season) * chanceFactor);
        if (rng.nextDouble() >= chance) {
            return new Window[0];
        }
        Window first = new Window(rng.nextInt(24), 3 + rng.nextInt(8));
        if (rng.nextDouble() < 0.18) {
            return new Window[]{first, new Window(rng.nextInt(24), 2 + rng.nextInt(4))};
        }
        return new Window[]{first};
    }

    public Weather at(LocalDate day, int hour, Season season) {
        for (Window w : windows(day, season)) {
            if (w.contains(hour)) {
                return season == Season.WINTER ? Weather.SCHNEE : Weather.REGEN;
            }
        }
        // Fenster vom Vortag, die über Mitternacht reichen
        for (Window w : windows(day.minusDays(1), season)) {
            if (w.start() + w.length() > 24 && hour < w.start() + w.length() - 24) {
                return season == Season.WINTER ? Weather.SCHNEE : Weather.REGEN;
            }
        }
        return Weather.KLAR;
    }

    /** Nächste Stunde (0–23 Stunden voraus), in der sich das Wetter ändert; -1 wenn keine Änderung. */
    public int nextChange(LocalDate day, int hour, Season season) {
        Weather now = at(day, hour, season);
        for (int i = 1; i < 24; i++) {
            int h = hour + i;
            LocalDate d = day.plusDays(h / 24);
            if (at(d, h % 24, season) != now) {
                return h % 24;
            }
        }
        return -1;
    }
}
