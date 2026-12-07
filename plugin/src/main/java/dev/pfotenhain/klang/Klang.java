package dev.pfotenhain.klang;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;

/** Ein Eintrag aus klang-manifest.json (erzeugt von tools/music/build.py). */
public record Klang(String id, String file, String category, boolean stream, long durationMs, String title) {

    public static final String NAMESPACE = "pfotenhain";

    public Key key() {
        return Key.key(NAMESPACE, id);
    }

    /** Länge in Server-Ticks (aufgerundet). */
    public long durationTicks() {
        return (durationMs + 49) / 50;
    }

    public Sound.Source defaultSource() {
        return switch (category) {
            case "music" -> Sound.Source.MUSIC;
            case "record" -> Sound.Source.RECORD;
            case "ambient" -> Sound.Source.AMBIENT;
            case "neutral" -> Sound.Source.NEUTRAL;
            case "voice" -> Sound.Source.VOICE;
            default -> Sound.Source.MASTER;
        };
    }

    public Sound sound(Sound.Source source, float volume, float pitch) {
        return Sound.sound(key(), source, volume, pitch);
    }
}
