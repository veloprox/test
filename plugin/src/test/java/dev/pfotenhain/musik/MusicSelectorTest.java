package dev.pfotenhain.musik;

import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast.Weather;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MusicSelectorTest {

    private static Moment at(int hour, Weather w) {
        ZonedDateTime t = ZonedDateTime.of(2026, 12, 7, hour, 15, 0, 0, ZoneId.of("Europe/Berlin"));
        return new Moment(t, t.toLocalDate(), Season.WINTER, w, false);
    }

    @Test
    void priorities() {
        assertEquals("laden", MusicSelector.select(new MusicSelector.Context(at(3, Weather.SCHNEE), "laden", true, true)));
        assertEquals("wolkeninsel", MusicSelector.select(new MusicSelector.Context(at(3, Weather.SCHNEE), null, true, true)));
        assertEquals("ankunft", MusicSelector.select(new MusicSelector.Context(at(3, Weather.SCHNEE), "", false, true)));
        assertEquals("schnee", MusicSelector.select(new MusicSelector.Context(at(3, Weather.SCHNEE), null, false, false)));
        assertEquals("regen_tag", MusicSelector.select(new MusicSelector.Context(at(12, Weather.REGEN), null, false, false)));
        assertEquals("regen_nacht", MusicSelector.select(new MusicSelector.Context(at(22, Weather.REGEN), null, false, false)));
        assertEquals("stunde_07", MusicSelector.select(new MusicSelector.Context(at(7, Weather.KLAR), null, false, false)));
        assertEquals("stunde_23", MusicSelector.select(new MusicSelector.Context(at(23, Weather.KLAR), null, false, false)));
    }

    @Test
    void hourlyNames() {
        assertEquals("stunde_00", MusicSelector.hourly(24));
        assertEquals("stunde_23", MusicSelector.hourly(-1));
        assertTrue(MusicSelector.isHourly("stunde_05"));
        assertFalse(MusicSelector.isHourly("lagerfeuer"));
        assertFalse(MusicSelector.isHourly(null));
    }
}
