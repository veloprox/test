package dev.pfotenhain;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.logging.Logger;

/** Typisierte Sicht auf config.yml. */
public record PfotenhainConfig(
        String townName,
        List<String> townWorlds,
        List<String> islandWorlds,
        ZoneId zone,
        boolean realTime,
        boolean southernHemisphere,
        long weatherSeed,
        double weatherFactor,
        boolean musicEnabled,
        double musicGapSeconds,
        boolean hourChime,
        int arrivalMinutes,
        boolean ambienceEnabled,
        float ambienceVolume,
        boolean waterDetection,
        double charsPerTick,
        boolean babble,
        float voiceVolume,
        boolean freezeInDialog,
        String welcomeDialog,
        String welcomeNpc,
        Pack pack,
        Seasons seasons) {

    /** Name der Welt mit den Städten der Spieler (siehe StadtService). */
    public static final String STAEDTE_WELT = "pfotenhain_staedte";
    /** Die Welt der Lindengasse, der gemeinsamen Einkaufsstraße (legt das Plugin selbst an). */
    public static final String GASSE_WELT = "pfotenhain_lindengasse";
    /** Die Welt der Wolkeninseln, zu denen Greta fliegt (legt das Plugin selbst an). */
    public static final String INSEL_WELT = "pfotenhain_wolkeninsel";

    public record Pack(boolean enabled, String file, boolean required, String url, String host, int port,
                       String publicAddress, String prompt) {
    }

    /** Jahreszeiten-Farben: Bereich [minX, minZ, maxX, maxZ] in einer Welt; area == null heißt aus. */
    public record Seasons(String world, int[] area, int chunksPerTick) {

        public boolean active() {
            return area != null;
        }

        public boolean contains(String worldName, int x, int z) {
            return area != null && world.equals(worldName) && x >= area[0] && z >= area[1] && x <= area[2] && z <= area[3];
        }

        /** Überschneidet sich der Chunk (cx, cz) mit dem Bereich? */
        public boolean touchesChunk(String worldName, int cx, int cz) {
            return area != null && world.equals(worldName) && (cx << 4) + 15 >= area[0] && (cz << 4) + 15 >= area[1]
                    && (cx << 4) <= area[2] && (cz << 4) <= area[3];
        }
    }

    /** So stand der Satz bis Version 1.0 in config.yml. Wer ihn nie geändert hat, bekommt den in der eigenen Sprache. */
    private static final String HINWEIS_BIS_1_0 = "Pfotenhain braucht sein Ressourcenpaket für Musik, Stimmen und die Dialogbox.";

    /** Der Satz in der Abfrage zum Ressourcenpaket: der eigene, sonst einer in der Sprache des Servers. */
    private static String hinweis(String eigener, String name) {
        return eigener.isBlank() || eigener.equals(HINWEIS_BIS_1_0)
                ? T.t("{0} braucht sein Ressourcenpaket für Musik, Stimmen und die Dialogbox.", name) : eigener;
    }

    public static PfotenhainConfig from(FileConfiguration c, Logger log) {
        String name = c.getString("stadt.name", "Pfotenhain");
        ZoneId zone;
        try {
            zone = ZoneId.of(c.getString("zeit.zeitzone", "Europe/Berlin"));
        } catch (DateTimeException e) {
            log.warning(T.t("Unbekannte Zeitzone in config.yml, nutze Europe/Berlin: {0}", e.getMessage()));
            zone = ZoneId.of("Europe/Berlin");
        }
        ConfigurationSection p = c.getConfigurationSection("ressourcenpaket");
        Pack pack = p == null
                ? new Pack(false, "Pfotenhain-Java.zip", false, "", "0.0.0.0", 8163, "", hinweis("", name))
                : new Pack(p.getBoolean("aktiv", true), p.getString("datei", "Pfotenhain-Java.zip"),
                p.getBoolean("pflicht", true), p.getString("url", ""),
                p.getString("webserver.host", "0.0.0.0"), p.getInt("webserver.port", 8163),
                p.getString("webserver.oeffentliche-adresse", ""), hinweis(p.getString("hinweis", ""), name));
        List<Integer> area = c.getIntegerList("jahreszeiten.bereich");
        int[] box = null;
        if (area.size() == 4) {
            box = new int[]{Math.min(area.get(0), area.get(2)), Math.min(area.get(1), area.get(3)),
                    Math.max(area.get(0), area.get(2)), Math.max(area.get(1), area.get(3))};
        } else if (!area.isEmpty()) {
            log.warning(T.t("jahreszeiten.bereich braucht vier Zahlen [minX, minZ, maxX, maxZ]"));
        }
        Seasons seasons = new Seasons(c.getString("jahreszeiten.welt", "world"), box,
                Math.max(1, c.getInt("jahreszeiten.chunks-pro-tick", 2)));
        return new PfotenhainConfig(
                name,
                c.getStringList("stadt.welten"),
                c.getStringList("stadt.inselwelten"),
                zone,
                c.getBoolean("zeit.echtzeit", true),
                c.getBoolean("zeit.suedhalbkugel", false),
                c.getLong("wetter.seed", 20261207L),
                c.getDouble("wetter.haeufigkeit", 1.0),
                c.getBoolean("musik.aktiv", true),
                c.getDouble("musik.pause", 2.5),
                c.getBoolean("musik.stundenglocke", true),
                c.getInt("musik.ankunft-minuten", 8),
                c.getBoolean("ambiente.aktiv", true),
                (float) c.getDouble("ambiente.lautstaerke", 0.55),
                c.getBoolean("ambiente.wasser-erkennung", true),
                c.getDouble("dialog.zeichen-pro-tick", 1.0),
                c.getBoolean("dialog.brabbeln", true),
                (float) c.getDouble("dialog.stimme-lautstaerke", 0.85),
                c.getBoolean("dialog.festhalten", true),
                c.getString("willkommen.dialog", ""),
                c.getString("willkommen.npc", ""),
                pack,
                seasons);
    }

    /**
     * Gelten hier Uhrzeit, Wetter, Musik und Ambiente von Pfotenhain? Stadtwelt, Lindengasse und
     * Wolkeninsel immer.
     */
    public boolean isTownWorld(String world) {
        return townWorlds.isEmpty() || townWorlds.contains(world) || STAEDTE_WELT.equals(world) || GASSE_WELT.equals(world)
                || INSEL_WELT.equals(world);
    }

    /** Läuft hier das Stück „Wolkeninsel“ (und scheint immer die Sonne)? */
    public boolean isIslandWorld(String world) {
        return islandWorlds.contains(world) || INSEL_WELT.equals(world);
    }
}
