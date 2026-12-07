package dev.pfotenhain.zeit;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/** Momentaufnahme der Spielzeit eines Spielers: Uhrzeit, Spieltag, Jahreszeit, Wetter. */
public record Moment(ZonedDateTime time, LocalDate gameDay, Season season, WeatherForecast.Weather weather,
                     boolean cherryBlossom) {

    public int hour() {
        return time.getHour();
    }

    public int minute() {
        return time.getMinute();
    }

    public DayOfWeek dayOfWeek() {
        return time.getDayOfWeek();
    }

    public DayPhase phase() {
        return DayPhase.of(hour());
    }

    public boolean night() {
        return hour() >= 20 || hour() < 6;
    }
}
