package dev.pfotenhain.zeit;

import dev.pfotenhain.PfotenhainConfig;
import org.bukkit.Bukkit;
import org.bukkit.WeatherType;
import org.bukkit.entity.Player;

/** Stellt für jeden Spieler in der Stadt Sonnenstand und Wetter nach seiner echten Uhrzeit ein. */
public final class PlayerClockService implements Runnable {

    private final TimeService time;
    private final PfotenhainConfig config;

    public PlayerClockService(TimeService time, PfotenhainConfig config) {
        this.time = time;
        this.config = config;
    }

    @Override
    public void run() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            apply(p);
        }
    }

    public void apply(Player p) {
        if (!config.realTime() || !config.isTownWorld(p.getWorld().getName())) {
            if (p.getPlayerTimeOffset() != 0 || !p.isPlayerTimeRelative()) {
                p.resetPlayerTime();
            }
            if (p.getPlayerWeather() != null) {
                p.resetPlayerWeather();
            }
            return;
        }
        Moment m = time.moment(p);
        p.setPlayerTime(GameClock.minecraftTicks(m.time().toLocalTime()), false);
        WeatherType want = m.weather().precipitation() ? WeatherType.DOWNFALL : WeatherType.CLEAR;
        if (p.getPlayerWeather() != want) {
            p.setPlayerWeather(want);
        }
    }
}
