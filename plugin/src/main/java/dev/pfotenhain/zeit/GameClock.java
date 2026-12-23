package dev.pfotenhain.zeit;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Echtzeit-Uhr von Pfotenhain. Wie im Vorbild-Genre läuft die Spielzeit synchron zur echten Uhrzeit
 * (pro Spieler in seiner Zeitzone). Der Spieltag wechselt um 5 Uhr morgens.
 */
public final class GameClock {

    /** Stunde, zu der ein neuer Spieltag beginnt (Läden, Wetter, Tagesaufgaben). */
    public static final int DAY_START_HOUR = 5;

    private final Clock clock;
    private final ZoneId defaultZone;

    public GameClock(Clock clock, ZoneId defaultZone) {
        this.clock = clock;
        this.defaultZone = defaultZone;
    }

    public ZoneId defaultZone() {
        return defaultZone;
    }

    public ZonedDateTime now() {
        return now(defaultZone);
    }

    public ZonedDateTime now(ZoneId zone) {
        return ZonedDateTime.now(clock).withZoneSameInstant(zone == null ? defaultZone : zone);
    }

    /** Um so viele Minuten geht die Uhr in dieser Zeitzone der Uhr von {@code jetzt} voraus (negativ: nach). */
    public static int versatz(ZonedDateTime jetzt, ZoneId zone) {
        return (zone.getRules().getOffset(jetzt.toInstant()).getTotalSeconds() - jetzt.getOffset().getTotalSeconds()) / 60;
    }

    /** Spieltag: vor 5 Uhr zählt noch zum Vortag. */
    public static LocalDate gameDay(ZonedDateTime time) {
        return time.minusHours(DAY_START_HOUR).toLocalDate();
    }

    /**
     * Minecraft-Tageszeit in Ticks: 0 = 06:00, 6000 = 12:00, 12000 = 18:00, 18000 = 00:00.
     * 1000 Ticks entsprechen einer Stunde.
     */
    public static long minecraftTicks(LocalTime time) {
        double hours = time.getHour() + time.getMinute() / 60.0 + time.getSecond() / 3600.0;
        long ticks = Math.round(((hours - 6.0 + 24.0) % 24.0) * 1000.0);
        return ticks % 24000;
    }

    public static DayPhase phase(int hour) {
        return DayPhase.of(hour);
    }
}
