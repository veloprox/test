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
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Natur-Ambiente unter der Musik: Vögel am Morgen und Tag, Abendstimmung, Grillen und Frösche in der
 * Nacht, Regen, Winterwind, Meer- und Flussrauschen in Wassernähe, Kaminknistern an Orten.
 * Jede Schicht ist eine nahtlose Schleife; sie blendet sich weich ein und aus ({@link Ambienteablauf}).
 * Meer und Fluss kommen auf Java aus der Richtung des Wassers und werden zum Ufer hin lauter
 * ({@link Klanganker}); Bedrock hört sie als weiche Schicht. Läuft alle zwei Ticks.
 */
public final class AmbienceDirector implements Runnable {

    /** So oft (in Durchläufen zu zwei Ticks) schaut der Director, welche Schichten passen: jede Sekunde. */
    private static final int UMSCHAUEN = 10;

    private static final class Zustand {
        final Ambienteablauf ablauf;
        final boolean bedrock;
        Map<String, Float> soll = Map.of();
        boolean gemessen;
        /** "meer", "fluss" oder null, mit Hysterese. */
        String wasser;
        /** Nur Java: Wasserart → Ziele der beiden Klanganker. */
        Map<String, double[][]> wasserZiele = Map.of();
        final Freiluft freiluft = new Freiluft();

        Zustand(Ambienteablauf ablauf, boolean bedrock) {
            this.ablauf = ablauf;
            this.bedrock = bedrock;
        }
    }

    private final SoundCatalog sounds;
    private final PlaceRegistry places;
    private final PlayerPrefs prefs;
    private final TimeService time;
    private final PfotenhainConfig config;
    private final Predicate<Player> ready;
    private final Ambienteablauf.Katalog katalog;
    private final Map<UUID, Zustand> zustaende = new HashMap<>();
    private Predicate<Player> drinnen = p -> false;
    /** Brennt drinnen in der Nähe ein Feuer (Kaminofen an, Lagerfeuer)? */
    private Predicate<Player> feuer = p -> false;
    private Predicate<Player> bedrock = p -> true;
    private Klanganker anker;
    private long runde;

    public AmbienceDirector(SoundCatalog sounds, PlaceRegistry places, PlayerPrefs prefs, TimeService time,
                            PfotenhainConfig config, Predicate<Player> ready) {
        this.sounds = sounds;
        this.places = places;
        this.prefs = prefs;
        this.time = time;
        this.config = config;
        this.ready = ready;
        this.katalog = new Ambienteablauf.Katalog() {
            @Override
            public long dauerMs(String klang) {
                return sounds.find(klang).map(Klang::durationMs).orElse(0L);
            }

            @Override
            public boolean gibt(String klang) {
                return sounds.has(klang);
            }
        };
    }

    /** Meer und Fluss aus Richtung des Wassers für Java (Bedrock behält die weiche Stereo-Schicht). */
    public void anker(Plugin plugin, Predicate<Player> bedrock) {
        this.anker = new Klanganker(plugin, sounds);
        this.bedrock = bedrock;
    }

    @Override
    public void run() {
        runde++;
        long jetzt = MusicDirector.jetzt();
        for (Player p : Bukkit.getOnlinePlayers()) {
            update(p, jetzt, Math.floorMod(runde + p.getEntityId(), UMSCHAUEN) == 0);
        }
    }

    private void update(Player p, long jetzt, boolean umschauen) {
        Zustand z = zustaende.computeIfAbsent(p.getUniqueId(),
                u -> new Zustand(new Ambienteablauf(katalog, AmbienceDirector::klang), anker == null || bedrock.test(p)));
        if (!(config.ambienceEnabled() && prefs.ambience(p) && ready.test(p)
                && config.isTownWorld(p.getWorld().getName()))) {
            ausfuehren(p, z.ablauf.anhalten());
            if (anker != null) anker.entfernen(p);
            z.soll = Map.of();
            z.gemessen = false;
            z.wasser = null;
            z.wasserZiele = Map.of();
            z.freiluft.vergessen();
            return;
        }
        if (umschauen || !z.gemessen) {
            Map<String, Float> soll = new LinkedHashMap<>();
            for (String layer : desired(p, z, jetzt)) soll.put(layer, volume(layer));
            z.soll = soll;
            z.gemessen = true;
        }
        ausfuehren(p, z.ablauf.weiter(jetzt, z.soll));
        if (anker != null && !z.bedrock) anker.weiter(p, jetzt, z.wasserZiele, this::volume);
    }

    private void ausfuehren(Player p, List<Ambienteablauf.Schritt> schritte) {
        for (Ambienteablauf.Schritt s : schritte) {
            Optional<Klang> k = sounds.find(s.klang());
            if (k.isEmpty()) continue;
            if (s.spielen()) {
                p.playSound(k.get().sound(Sound.Source.AMBIENT, s.lautstaerke(), 1f), Sound.Emitter.self());
            } else {
                p.stopSound(SoundStop.named(k.get().key()));
            }
        }
    }

    /** Leise Varianten drinnen ("regen_drinnen") spielen denselben Klang wie draußen. */
    public static String klang(String layer) {
        return layer.endsWith(DRINNEN) ? layer.substring(0, layer.length() - DRINNEN.length()) : layer;
    }

    private static final String DRINNEN = "_drinnen";
    /** Ambiente eines Orts, an dem nichts von draußen zu hören ist, nur seine Musik (der Club). */
    public static final String STILL = "still";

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

    /** Gewünschte Schichten für den Spieler (höchstens drei); misst nebenbei das Wasser. */
    private Set<String> desired(Player p, Zustand z, long jetzt) {
        Set<String> out = new LinkedHashSet<>();
        Moment m = time.moment(p);
        if (drinnen.test(p)) {
            keinWasser(z);
            z.freiluft.vergessen(); // durch die Tür hinaus: gleich wieder draußen
            if (feuer.test(p)) add(out, "kamin");
            if (m.weather() == WeatherForecast.Weather.REGEN && sounds.has("ambiente.regen")) out.add("regen_drinnen");
            return out;
        }
        Location l = p.getLocation();
        Optional<Place> place = places.at(p.getWorld().getName(), l.getX(), l.getY(), l.getZ(), m.dayOfWeek(), m.hour());
        if (place.isPresent() && place.get().ambience().equals(STILL)) {
            keinWasser(z);
            return out;
        }
        if (place.isPresent() && !place.get().ambience().isBlank()) {
            add(out, place.get().ambience());
            if (!place.get().music().isBlank()) {
                keinWasser(z);
                return out; // Innenräume: nur das Orts-Ambiente
            }
        }
        // auf Augenhöhe: Die Füße stecken beim Sitzen schnell im Block darunter, und dort ist es immer dunkel
        boolean outdoors = z.freiluft.messen(p.getEyeLocation().getBlock().getLightFromSky(), jetzt);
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
        wasser(p, z, out);
        return out;
    }

    private void wasser(Player p, Zustand z, Set<String> out) {
        if (!config.waterDetection()) {
            keinWasser(z);
            return;
        }
        Location l = p.getLocation();
        World w = p.getWorld();
        Wasserlage.Messung m = Wasserlage.messen(l.getX(), l.getY(), l.getZ(), (x, zz) -> wasserOben(w, x, zz));
        z.wasser = Wasserlage.art(m, z.wasser);
        if (z.wasser == null) {
            z.wasserZiele = Map.of();
        } else if (z.bedrock) {
            add(out, z.wasser); // Stereo-Schicht, weich ein und aus
            z.wasserZiele = Map.of();
        } else {
            double[][] ziele = Wasserlage.ankerZiele(Klanganker.ohr(p), m, Klanganker.BREITE.getOrDefault(z.wasser, 2.0),
                    Klanganker.MINDESTENS);
            z.wasserZiele = ziele == null ? Map.of() : Map.of(z.wasser, ziele);
        }
    }

    private static void keinWasser(Zustand z) {
        z.wasser = null;
        z.wasserZiele = Map.of();
    }

    /** Höhe der Wasseroberfläche einer Spalte, oder null (trocken oder nicht geladen; lädt nichts nach). */
    static Integer wasserOben(World w, int x, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return null;
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return nass(w.getBlockAt(x, y, z)) ? y : null;
    }

    /** Wasser, Seegras, Tang oder ein Block im Wasser. */
    static boolean nass(Block b) {
        return switch (b.getType()) {
            case WATER, BUBBLE_COLUMN, KELP, KELP_PLANT, SEAGRASS, TALL_SEAGRASS -> true;
            default -> b.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged();
        };
    }

    private void add(Set<String> out, String layer) {
        if (out.size() < 3 && sounds.has("ambiente." + layer)) {
            out.add(layer);
        }
    }

    /** Nach einem Weltwechsel hat der Client alles gestoppt: Die Schichten blenden sich neu ein. */
    public void weltwechsel(Player p) {
        Zustand z = zustaende.get(p.getUniqueId());
        if (z != null) {
            ausfuehren(p, z.ablauf.anhalten());
            z.gemessen = false;
            z.freiluft.vergessen();
            keinWasser(z);
        }
        if (anker != null) anker.entfernen(p);
    }

    public void forget(Player p) {
        zustaende.remove(p.getUniqueId());
        if (anker != null) anker.vergessen(p.getUniqueId());
    }

    public void stopAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            Zustand z = zustaende.get(p.getUniqueId());
            if (z != null) ausfuehren(p, z.ablauf.anhalten());
        }
        if (anker != null) anker.alleEntfernen();
        zustaende.clear();
    }
}
