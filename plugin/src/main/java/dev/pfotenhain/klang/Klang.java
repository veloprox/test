package dev.pfotenhain.klang;

import dev.pfotenhain.sprache.T;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;

/**
 * Ein Eintrag aus klang-manifest.json (erzeugt von tools/music/build.py).
 *
 * @param takteMs  Anfang jedes Takts in Millisekunden (nur bei Musikstücken, sonst leer); damit
 *                 wechselt der Musik-Director auf einer Taktgrenze
 * @param weiterMs bei einem Ausklang: ab hier ist der Schlussakkord so leise, dass das nächste Stück
 *                 beginnen kann (0 = unbekannt)
 */
public record Klang(String id, String file, String category, boolean stream, long durationMs, String title,
                    int[] takteMs, long weiterMs) {

    public static final String NAMESPACE = "pfotenhain";

    public Klang(String id, String file, String category, boolean stream, long durationMs, String title) {
        this(id, file, category, stream, durationMs, title, new int[0], 0L);
    }

    public Key key() {
        return Key.key(NAMESPACE, id);
    }

    /** Titel in der eingestellten Sprache (die englischen Musiktitel stehen in sprache/en.yml). */
    public String titel() {
        return T.t(title);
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
