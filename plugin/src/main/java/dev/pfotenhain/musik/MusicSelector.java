package dev.pfotenhain.musik;

import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.WeatherForecast;

/**
 * Entscheidet, welches Stück gerade laufen soll. Reine Logik ohne Server-Zugriff (testbar).
 *
 * <p>Reihenfolge: Ort (Laden, Museum, Lagerfeuer …) → Wolkeninsel → Ankunft (erster Besuch) →
 * Schnee → Regen (Tag/Nacht) → Stundenstück 00–23.</p>
 */
public final class MusicSelector {

    private MusicSelector() {
    }

    public record Context(Moment moment, String placeMusic, boolean island, boolean newcomer) {
    }

    public static String select(Context c) {
        if (c.placeMusic() != null && !c.placeMusic().isBlank()) {
            return c.placeMusic();
        }
        if (c.island()) {
            return "wolkeninsel";
        }
        if (c.newcomer()) {
            return "ankunft";
        }
        int hour = c.moment().hour();
        if (c.moment().weather() == WeatherForecast.Weather.SCHNEE) {
            return "schnee";
        }
        if (c.moment().weather() == WeatherForecast.Weather.REGEN) {
            return hour >= 6 && hour < 19 ? "regen_tag" : "regen_nacht";
        }
        return hourly(hour);
    }

    public static String hourly(int hour) {
        return String.format("stunde_%02d", Math.floorMod(hour, 24));
    }

    public static boolean isHourly(String track) {
        return track != null && track.startsWith("stunde_");
    }
}
