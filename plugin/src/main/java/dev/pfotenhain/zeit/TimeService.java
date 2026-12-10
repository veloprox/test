package dev.pfotenhain.zeit;

import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.spieler.PlayerPrefs;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Liefert für jeden Spieler seine Spielzeit (eigene Zeitzone), Jahreszeit und das Wetter. */
public final class TimeService {

    private final GameClock clock;
    private final WeatherForecast forecast;
    private final PlayerPrefs prefs;
    private final PfotenhainConfig config;

    public TimeService(GameClock clock, WeatherForecast forecast, PlayerPrefs prefs, PfotenhainConfig config) {
        this.clock = clock;
        this.forecast = forecast;
        this.prefs = prefs;
        this.config = config;
    }

    public ZoneId zone(Player p) {
        return prefs.zone(p).orElse(clock.defaultZone());
    }

    public Moment moment(Player p) {
        Moment m = moment(clock.now(zone(p)));
        // Über den Wolken scheint immer die Sonne (oder der Mond)
        if (m.weather() != WeatherForecast.Weather.KLAR && config != null && config.isIslandWorld(p.getWorld().getName())) {
            return new Moment(m.time(), m.gameDay(), m.season(), WeatherForecast.Weather.KLAR, m.cherryBlossom());
        }
        return m;
    }

    public Moment moment(ZonedDateTime t) {
        LocalDate date = t.toLocalDate();
        Season season = Season.of(date, config.southernHemisphere());
        WeatherForecast.Weather weather = forecast.at(date, t.getHour(), season);
        return new Moment(t, GameClock.gameDay(t), season, weather, Season.cherryBlossom(date, config.southernHemisphere()));
    }

    public WeatherForecast forecast() {
        return forecast;
    }

    public GameClock clock() {
        return clock;
    }
}
