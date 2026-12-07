package dev.pfotenhain.zeit;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherForecastTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    @Test
    void sameSeedSameWeatherForEveryone() {
        WeatherForecast a = new WeatherForecast(20261207, 1.0);
        WeatherForecast b = new WeatherForecast(20261207, 1.0);
        for (int d = 0; d < 365; d++) {
            LocalDate day = START.plusDays(d);
            Season s = Season.of(day, false);
            for (int h = 0; h < 24; h++) {
                assertEquals(a.at(day, h, s), b.at(day, h, s));
            }
        }
    }

    @Test
    void differentSeedsDiffer() {
        WeatherForecast a = new WeatherForecast(1, 1.0);
        WeatherForecast b = new WeatherForecast(2, 1.0);
        int diff = 0;
        for (int d = 0; d < 365; d++) {
            LocalDate day = START.plusDays(d);
            if (a.at(day, 12, Season.of(day, false)) != b.at(day, 12, Season.of(day, false))) diff++;
        }
        assertTrue(diff > 10, "nur " + diff + " Unterschiede");
    }

    @Test
    void mostlyDryButNotAlways() {
        WeatherForecast f = new WeatherForecast(20261207, 1.0);
        int wet = 0;
        int total = 0;
        for (int d = 0; d < 365; d++) {
            LocalDate day = START.plusDays(d);
            for (int h = 0; h < 24; h++) {
                total++;
                if (f.at(day, h, Season.of(day, false)) != WeatherForecast.Weather.KLAR) wet++;
            }
        }
        double share = wet / (double) total;
        assertTrue(share > 0.02 && share < 0.25, "Niederschlagsanteil " + share);
    }

    @Test
    void winterMeansSnowAndZeroChanceMeansSunshine() {
        WeatherForecast f = new WeatherForecast(7, 1.0);
        WeatherForecast dry = new WeatherForecast(7, 0.0);
        for (int d = 0; d < 365; d++) {
            LocalDate day = START.plusDays(d);
            for (int h = 0; h < 24; h++) {
                WeatherForecast.Weather w = f.at(day, h, Season.WINTER);
                assertNotEquals(WeatherForecast.Weather.REGEN, w);
                assertEquals(WeatherForecast.Weather.KLAR, dry.at(day, h, Season.of(day, false)));
            }
        }
    }

    @Test
    void nextChangeReallyChanges() {
        WeatherForecast f = new WeatherForecast(20261207, 1.0);
        int checked = 0;
        for (int d = 0; d < 120; d++) {
            LocalDate day = START.plusDays(d);
            Season s = Season.of(day, false);
            for (int h = 0; h < 24; h += 3) {
                int c = f.nextChange(day, h, s);
                if (c < 0) continue;
                int ahead = Math.floorMod(c - h, 24);
                LocalDate cd = ahead == 0 || h + ahead >= 24 ? day.plusDays(1) : day;
                assertNotEquals(f.at(day, h, s), f.at(cd, c, s), day + " " + h + " -> " + c);
                checked++;
            }
        }
        assertTrue(checked > 20);
    }
}
