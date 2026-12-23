package dev.pfotenhain.zeit;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameClockTest {

    @Test
    void minecraftTicksFollowTheRealClock() {
        assertEquals(0, GameClock.minecraftTicks(LocalTime.of(6, 0)));
        assertEquals(6000, GameClock.minecraftTicks(LocalTime.of(12, 0)));
        assertEquals(12000, GameClock.minecraftTicks(LocalTime.of(18, 0)));
        assertEquals(18000, GameClock.minecraftTicks(LocalTime.of(0, 0)));
        assertEquals(23500, GameClock.minecraftTicks(LocalTime.of(5, 30)));
        assertEquals(13500, GameClock.minecraftTicks(LocalTime.of(19, 30)));
    }

    @Test
    void gameDayStartsAtFive() {
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        assertEquals(LocalDate.of(2026, 12, 6), GameClock.gameDay(ZonedDateTime.of(2026, 12, 7, 4, 59, 0, 0, berlin)));
        assertEquals(LocalDate.of(2026, 12, 7), GameClock.gameDay(ZonedDateTime.of(2026, 12, 7, 5, 0, 0, 0, berlin)));
    }

    /** So viel geht die Uhr woanders vor oder nach, auch über die Sommerzeit hinweg und in halben Stunden. */
    @Test
    void offsetToAnotherZone() {
        ZonedDateTime winter = ZonedDateTime.of(2026, 12, 7, 12, 0, 0, 0, ZoneId.of("Europe/Berlin"));
        ZonedDateTime sommer = winter.withMonth(7);
        assertEquals(0, GameClock.versatz(winter, ZoneId.of("Europe/Vienna")));
        assertEquals(8 * 60, GameClock.versatz(winter, ZoneId.of("Asia/Tokyo")));
        assertEquals(7 * 60, GameClock.versatz(sommer, ZoneId.of("Asia/Tokyo")));
        assertEquals(-9 * 60, GameClock.versatz(winter, ZoneId.of("America/Los_Angeles")));
        assertEquals(4 * 60 + 30, GameClock.versatz(winter, ZoneId.of("Asia/Kolkata")));
    }

    @Test
    void phasesAndGreetings() {
        assertEquals(DayPhase.NACHT, DayPhase.of(4));
        assertEquals(DayPhase.MORGEN, DayPhase.of(5));
        assertEquals(DayPhase.TAG, DayPhase.of(10));
        assertEquals(DayPhase.ABEND, DayPhase.of(17));
        assertEquals(DayPhase.NACHT, DayPhase.of(21));
        assertEquals("Guten Abend", DayPhase.greetingAt(22));
        assertEquals("Hallo", DayPhase.greetingAt(2));
        assertEquals("Guten Morgen", DayPhase.greetingAt(7));
    }
}
