package dev.pfotenhain.musik;

import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.ort.Place;
import dev.pfotenhain.ort.PlaceRegistry;
import dev.pfotenhain.spieler.PlayerPrefs;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.TimeService;
import dev.pfotenhain.zeit.WeatherForecast;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.sound.SoundStop;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Natur-Ambiente unter der Musik: Vögel am Morgen und Tag, Abendstimmung, Grillen und Frösche in der
 * Nacht, Regen, Winterwind, Meer- und Flussrauschen in Wassernähe, Kaminknistern an Orten.
 * Jede Schicht ist eine nahtlose Schleife und wird kurz vor ihrem Ende neu gestartet.
 */
public final class AmbienceDirector implements Runnable {

    /** Wie viele Ticks vor dem Ende die nächste Schleife startet (verhindert hörbare Lücken). */
    private static final int OVERLAP_TICKS = 3;

    private final SoundCatalog sounds;
    private final PlaceRegistry places;
    private final PlayerPrefs prefs;
    private final TimeService time;
    private final PfotenhainConfig config;
    private final Predicate<Player> ready;
    private final Map<UUID, Map<String, Long>> layers = new HashMap<>();
    private final Map<UUID, String> water = new HashMap<>();
    private Predicate<Player> drinnen = p -> false;
    /** Brennt drinnen in der Nähe ein Feuer (Kaminofen an, Lagerfeuer)? */
    private Predicate<Player> feuer = p -> false;
    private long tick;

    public AmbienceDirector(SoundCatalog sounds, PlaceRegistry places, PlayerPrefs prefs, TimeService time,
                            PfotenhainConfig config, Predicate<Player> ready) {
        this.sounds = sounds;
        this.places = places;
        this.prefs = prefs;
        this.time = time;
        this.config = config;
        this.ready = ready;
    }

    @Override
    public void run() {
        tick++;
        long now = Bukkit.getCurrentTick();
        for (Player p : Bukkit.getOnlinePlayers()) {
            update(p, now);
        }
    }

    private void update(Player p, long now) {
        Map<String, Long> active = layers.computeIfAbsent(p.getUniqueId(), u -> new HashMap<>());
        Set<String> want = (config.ambienceEnabled() && prefs.ambience(p) && ready.test(p)
                && config.isTownWorld(p.getWorld().getName())) ? desired(p) : Set.of();
        // nicht mehr gewünschte Schichten stoppen
        active.entrySet().removeIf(e -> {
            if (!want.contains(e.getKey())) {
                p.stopSound(SoundStop.named(sounds.get("ambiente." + klang(e.getKey())).key()));
                return true;
            }
            return false;
        });
        for (String layer : want) {
            Long endsAt = active.get(layer);
            if (endsAt == null || now >= endsAt - OVERLAP_TICKS) {
                Klang k = sounds.get("ambiente." + klang(layer));
                p.playSound(k.sound(Sound.Source.AMBIENT, volume(layer), 1f), Sound.Emitter.self());
                active.put(layer, now + k.durationTicks());
            }
        }
    }

    /** Leise Varianten drinnen ("regen_drinnen") spielen denselben Klang wie draußen. */
    public static String klang(String layer) {
        return layer.endsWith(DRINNEN) ? layer.substring(0, layer.length() - DRINNEN.length()) : layer;
    }

    private static final String DRINNEN = "_drinnen";

    private float volume(String layer) {
        float base = config.ambienceVolume();
        return switch (layer) {
            case "regen_drinnen" -> base * 0.35f;
            case "regen" -> base * 1.1f;
            case "wind", "meer" -> base * 0.9f;
            case "kamin" -> base * 1.2f;
            default -> base;
        };
    }

    /**
     * Wer gerade in seinem Haus ist, hört drinnen nur, was dort ist: das Knistern, wenn ein Kaminofen
     * brennt, und leise den Regen auf dem Dach.
     */
    public void drinnen(Predicate<Player> drinnen, Predicate<Player> feuer) {
        this.drinnen = drinnen;
        this.feuer = feuer;
    }

    /** Gewünschte Schichten für den Spieler (höchstens drei). */
    public Set<String> desired(Player p) {
        Set<String> out = new LinkedHashSet<>();
        Moment m = time.moment(p);
        if (drinnen.test(p)) {
            if (feuer.test(p)) add(out, "kamin");
            if (m.weather() == WeatherForecast.Weather.REGEN && sounds.has("ambiente.regen")) out.add("regen_drinnen");
            return out;
        }
        Location l = p.getLocation();
        Optional<Place> place = places.at(p.getWorld().getName(), l.getX(), l.getY(), l.getZ(), m.dayOfWeek(), m.hour());
        if (place.isPresent() && !place.get().ambience().isBlank()) {
            add(out, place.get().ambience());
            if (!place.get().music().isBlank()) {
                return out; // Innenräume: nur das Orts-Ambiente
            }
        }
        boolean outdoors = l.getBlock().getLightFromSky() > 10;
        WeatherForecast.Weather w = m.weather();
        if (w == WeatherForecast.Weather.REGEN) {
            add(out, "regen");
        } else if (w == WeatherForecast.Weather.SCHNEE || (m.season() == Season.WINTER && outdoors && m.hour() % 3 == 0)) {
            add(out, "wind");
        }
        if (outdoors && w != WeatherForecast.Weather.REGEN) {
            int h = m.hour();
            if (m.season() == Season.WINTER) {
                if (h >= 7 && h < 16 && w == WeatherForecast.Weather.KLAR) add(out, "voegel_tag");
            } else if (h >= 5 && h < 9) {
                add(out, "voegel_morgen");
            } else if (h >= 9 && h < 17) {
                add(out, "voegel_tag");
            } else if (h >= 17 && h < 21) {
                add(out, "abend");
            } else {
                add(out, "grillen");
            }
        }
        if (config.waterDetection()) {
            if (tick % 4 == 0 || !water.containsKey(p.getUniqueId())) {
                water.put(p.getUniqueId(), detectWater(l));
            }
            String wl = water.get(p.getUniqueId());
            if (wl != null) add(out, wl);
        }
        return out;
    }

    private void add(Set<String> out, String layer) {
        if (out.size() < 3 && sounds.has("ambiente." + layer)) {
            out.add(layer);
        }
    }

    /** Grobe Wassererkennung: viel Wasser rundherum = Meer, etwas Wasser = Fluss/Teich. */
    static String detectWater(Location l) {
        World w = l.getWorld();
        int bx = l.getBlockX(), by = l.getBlockY(), bz = l.getBlockZ();
        int samples = 0, wet = 0;
        for (int dx = -16; dx <= 16; dx += 4) {
            for (int dz = -16; dz <= 16; dz += 4) {
                samples++;
                for (int dy = 1; dy >= -6; dy--) {
                    int y = by + dy;
                    if (y < w.getMinHeight() || y >= w.getMaxHeight()) continue;
                    if (!w.isChunkLoaded((bx + dx) >> 4, (bz + dz) >> 4)) break;
                    Block b = w.getBlockAt(bx + dx, y, bz + dz);
                    if (b.getType() == Material.WATER) {
                        wet++;
                        break;
                    }
                    if (b.getType().isSolid()) break;
                }
            }
        }
        double share = samples == 0 ? 0 : (double) wet / samples;
        if (share >= 0.45) return "meer";
        if (share >= 0.06) return "fluss";
        return null;
    }

    public void forget(Player p) {
        layers.remove(p.getUniqueId());
        water.remove(p.getUniqueId());
    }

    public void stopAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Map<String, Long> active = layers.get(p.getUniqueId());
            if (active == null) continue;
            for (String layer : active.keySet()) {
                p.stopSound(SoundStop.named(sounds.get("ambiente." + layer).key()));
            }
        }
        layers.clear();
    }
}
