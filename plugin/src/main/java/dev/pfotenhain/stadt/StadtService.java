package dev.pfotenhain.stadt;

import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.natur.Kreatur;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Difficulty;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Die eigenen Städte: Jeder Spieler bekommt eine Parzelle in der Stadtwelt mit Fluss, Strand,
 * Dorfplatz und seinem eigenen Häuschen. Beim Betreten des Servers wacht man zu Hause auf.
 * Dazu Reisen (Bahnhofsglocke, Befehle), Besuche bei Freunden, das Tor und die Weltgrenze.
 */
public final class StadtService implements Listener, Runnable {

    public static final String WELT = dev.pfotenhain.PfotenhainConfig.STAEDTE_WELT;
    public static final String ADMIN = "pfotenhain.admin";
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final List<String> JAHRESZEITEN = List.of("stadt_fruehling", "stadt_sommer", "stadt_herbst",
            "stadt_winter", "stadt_kirschbluete");

    private final Plugin plugin;
    private final Logger log;
    private final ItemFactory items;
    private final Supplier<LocalDate> heute;
    private final File datei;
    private final Map<UUID, Stadt> staedte = new ConcurrentHashMap<>();
    private final Map<Long, Stadt> nachZelle = new ConcurrentHashMap<>();
    private final Set<UUID> imBau = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> grenze = new HashMap<>();
    private int naechste = 1;
    private volatile World welt;
    private StadtGenerator generator;
    private StadtBiome biome;
    private boolean aktiv;
    private boolean heimBeimBeitreten;
    private Stadt.Tor standardTor;
    private int vorlageVersatz;
    private BiConsumer<Player, Stadt> nachGruendung = (p, s) -> { };

    public StadtService(Plugin plugin, ItemFactory items, Supplier<LocalDate> heute) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.items = items;
        this.heute = heute;
        this.datei = new File(plugin.getDataFolder(), "staedte.yml");
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("staedte");
        aktiv = c == null || c.getBoolean("aktiv", true);
        heimBeimBeitreten = c == null || c.getBoolean("heim-beim-beitreten", true);
        standardTor = Stadt.Tor.of(c == null ? "freunde" : c.getString("tor", "freunde"));
        vorlageVersatz = c == null ? 0 : c.getInt("vorlage-versatz", 0);
        laden();
    }

    // ---- Welt ---------------------------------------------------------------------------------------

    /** Legt die Stadtwelt an oder lädt sie. Generator und Biome überstehen /pfote neuladen. */
    public void start(String biomHeute) {
        if (!aktiv) {
            log.info("Eigene Städte sind ausgeschaltet (staedte.aktiv: false).");
            return;
        }
        World w = Bukkit.getWorld(WELT);
        if (w != null && w.getGenerator() instanceof StadtGenerator g) {
            generator = g;
            biome = g.biome();
        } else {
            biome = new StadtBiome(biom(biomHeute), alleBiome());
            generator = new StadtGenerator(biome, log);
            if (w == null) {
                w = new WorldCreator(WELT).environment(World.Environment.NORMAL).generator(generator).biomeProvider(biome)
                        .generateStructures(false).createWorld();
            } else {
                log.warning("Die Welt " + WELT + " wurde ohne den Pfotenhain-Generator geladen (z. B. von Multiverse). "
                        + "Neue Chunks entstehen dann falsch. Bitte die Welt nur vom Plugin laden lassen.");
            }
        }
        welt = w;
        if (w == null) {
            log.severe("Die Stadtwelt " + WELT + " konnte nicht angelegt werden.");
            return;
        }
        biome.setzen(biom(biomHeute));
        regeln(w);
        List<String> kaputt = Bauplan.vorbereiten();
        if (!kaputt.isEmpty()) log.severe("Diese Blöcke in den Bauplänen kennt Minecraft nicht: " + kaputt);
        log.info("Stadtwelt bereit: " + staedte.size() + " Städte.");
    }

    /** Neue Jahreszeit: neue Chunks entstehen gleich im richtigen Biom. */
    public void jahreszeit(String biomId) {
        if (biome != null) biome.setzen(biom(biomId));
    }

    private void regeln(World w) {
        w.setGameRule(GameRules.ADVANCE_TIME, false);
        w.setGameRule(GameRules.ADVANCE_WEATHER, false);
        w.setGameRule(GameRules.SPAWN_MOBS, false);
        w.setGameRule(GameRules.SPAWN_MONSTERS, false);
        w.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        w.setGameRule(GameRules.SPAWN_PATROLS, false);
        w.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        w.setGameRule(GameRules.SPAWN_WARDENS, false);
        w.setGameRule(GameRules.RAIDS, false);
        w.setGameRule(GameRules.KEEP_INVENTORY, true);
        w.setGameRule(GameRules.MOB_GRIEFING, false);
        w.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        w.setGameRule(GameRules.TNT_EXPLODES, false);
        w.setGameRule(GameRules.FALL_DAMAGE, false);
        w.setGameRule(GameRules.PVP, false);
        w.setDifficulty(Difficulty.PEACEFUL);
        w.setStorm(false);
        w.setThundering(false);
        w.setTime(6000);
    }

    static Biome biom(String id) {
        Biome b = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(Key.key("pfotenhain", id));
        return b != null ? b : Biome.PLAINS;
    }

    static List<Biome> alleBiome() {
        List<Biome> alle = new ArrayList<>();
        for (String id : JAHRESZEITEN) {
            Biome b = biom(id);
            if (!alle.contains(b)) alle.add(b);
        }
        if (!alle.contains(Biome.PLAINS)) alle.add(Biome.PLAINS);
        return alle;
    }

    /** Für bukkit.yml/Multiverse: generator: Pfotenhain */
    public static StadtGenerator neuerGenerator(Logger log, String biomHeute) {
        return new StadtGenerator(new StadtBiome(biom(biomHeute), alleBiome()), log);
    }

    public boolean aktiv() {
        return aktiv && welt != null;
    }

    public World welt() {
        return welt;
    }

    public boolean istStadtwelt(World w) {
        World s = welt;
        return w != null && s != null && w.getUID().equals(s.getUID());
    }

    // ---- Speichern ----------------------------------------------------------------------------------

    private void laden() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei);
        naechste = Math.max(1, y.getInt("naechste", 1));
        ConfigurationSection s = y.getConfigurationSection("staedte");
        if (s == null) return;
        for (String key : s.getKeys(false)) {
            try {
                ConfigurationSection c = s.getConfigurationSection(key);
                UUID id = UUID.fromString(key);
                List<Integer> z = c.getIntegerList("zelle");
                Stadt st = new Stadt(id, c.getString("besitzer", "?"), c.getString("name", "Pfotenhain"),
                        new Parzellen.Zelle(z.get(0), z.get(1)), LocalDate.parse(c.getString("gegruendet", "2026-01-01")),
                        Stadt.Tor.of(c.getString("tor")), c.getString("dach", "spruce"), c.getString("wand", "birch"));
                for (String f : c.getStringList("freunde")) st.freundHinzu(UUID.fromString(f));
                st.gebaut(c.getBoolean("gebaut"));
                String tag = c.getString("gegraben.tag");
                if (tag != null) st.grabStand(LocalDate.parse(tag), new HashSet<>(c.getIntegerList("gegraben.stellen")));
                st.nachbarnLaden(Stadt.nachbarnAusListe(c.getMapList("nachbarn"), st.gegruendet()),
                        Stadt.datum(c.getString("einzug")));
                staedte.put(id, st);
                nachZelle.put(st.zelle().key(), st);
            } catch (RuntimeException e) {
                log.warning("staedte.yml: Eintrag " + key + " ist kaputt: " + e.getMessage());
            }
        }
    }

    public synchronized void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of("Pfotenhain – die Städte der Spieler.", "Nur bei gestopptem Server von Hand bearbeiten."));
        y.set("naechste", naechste);
        for (Stadt s : staedte.values()) {
            String b = "staedte." + s.besitzer() + ".";
            y.set(b + "besitzer", s.besitzerName());
            y.set(b + "name", s.name());
            y.set(b + "zelle", List.of(s.zelle().x(), s.zelle().z()));
            y.set(b + "gegruendet", s.gegruendet().toString());
            y.set(b + "tor", s.tor().id());
            y.set(b + "freunde", s.freunde().stream().map(UUID::toString).toList());
            y.set(b + "dach", s.dach());
            y.set(b + "wand", s.wand());
            y.set(b + "gebaut", s.gebaut());
            y.set(b + "nachbarn", s.nachbarnAlsListe());
            if (s.letzterEinzug() != null) y.set(b + "einzug", s.letzterEinzug().toString());
            LocalDate tag = s.grabTag();
            if (tag != null) {
                y.set(b + "gegraben.tag", tag.toString());
                y.set(b + "gegraben.stellen", new ArrayList<>(s.gegraben(tag)));
            }
        }
        try {
            File tmp = new File(datei.getParentFile(), "staedte.yml.tmp");
            y.save(tmp);
            Files.move(tmp.toPath(), datei.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            log.severe("Konnte staedte.yml nicht speichern: " + e.getMessage());
        }
    }

    // ---- Abfragen -----------------------------------------------------------------------------------

    public Optional<Stadt> stadt(UUID besitzer) {
        return Optional.ofNullable(staedte.get(besitzer));
    }

    public Collection<Stadt> alle() {
        return List.copyOf(staedte.values());
    }

    /** Stadt nach Besitzer- oder Stadtname (ohne Groß/Klein). */
    public Optional<Stadt> suchen(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        for (Stadt s : staedte.values()) {
            if (s.besitzerName().toLowerCase(Locale.ROOT).equals(n) || s.name().toLowerCase(Locale.ROOT).equals(n)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    public StadtLayout layout(Stadt s) {
        return layout(s.zelle());
    }

    private StadtLayout layout(Parzellen.Zelle z) {
        return generator.layout(welt.getSeed(), z);
    }

    public Optional<Stadt> stadtBei(Location l) {
        if (l == null || !istStadtwelt(l.getWorld())) return Optional.empty();
        return Optional.ofNullable(nachZelle.get(Parzellen.zelleBei(l.getBlockX(), l.getBlockZ()).key()));
    }

    /** Plan der Parzelle an diesem Ort und die Koordinaten relativ zu ihrer Mitte. */
    public Optional<Lage> lage(Location l) {
        if (l == null || !istStadtwelt(l.getWorld()) || generator == null) return Optional.empty();
        Parzellen.Zelle z = Parzellen.zelleBei(l.getBlockX(), l.getBlockZ());
        return Optional.of(new Lage(z, layout(z), l.getBlockX() - z.mitteX(), l.getBlockZ() - z.mitteZ(),
                nachZelle.get(z.key())));
    }

    public record Lage(Parzellen.Zelle zelle, StadtLayout layout, int x, int z, Stadt stadt) {
        public boolean imBereich() {
            return StadtLayout.imBereich(x, z);
        }
    }

    /** Gewässerart für die Angel, wenn der Ort in einer Stadt liegt. */
    public Optional<Kreatur.Ort> gewaesser(Location l) {
        return lage(l).filter(Lage::imBereich).flatMap(g -> g.layout().gewaesser(g.x(), g.z()));
    }

    /** Darf der Spieler hier bauen, graben, Truhen öffnen? Außerhalb der Stadtwelt immer. */
    public boolean darfBauen(Player p, Location l) {
        if (!istStadtwelt(l.getWorld())) return true;
        if (p.hasPermission(ADMIN)) return true;
        Optional<Lage> g = lage(l);
        if (g.isEmpty() || g.get().stadt() == null) return false;
        if (!StadtLayout.inStadt(g.get().x(), g.get().z())) return false;
        if (g.get().layout().grundstueckBei(g.get().x(), g.get().z()) >= 0) return false;
        return g.get().stadt().darfBauen(p.getUniqueId());
    }

    /** Liegt der Ort auf einem Grundstück für Nachbarn? (Dort baut niemand, auch der Besitzer nicht.) */
    public boolean aufGrundstueck(Location l) {
        if (!istStadtwelt(l.getWorld())) return false;
        return lage(l).filter(Lage::imBereich).map(g -> g.layout().grundstueckBei(g.x(), g.z()) >= 0).orElse(false);
    }

    /** Welt-Ort vor der Tür eines Nachbarhäuschens (Blick nach Norden zur Tür). */
    public Location nachbarTuer(Stadt s, int grundstueck) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt t = l.grundstueckTuer(grundstueck);
        return new Location(welt, s.zelle().mitteX() + t.x() + 0.5, l.gehY(t.x(), t.z()),
                s.zelle().mitteZ() + t.z() + 0.5, 180f, 0f);
    }

    /** Welt-Ort im Nachbarhäuschen, mitten auf dem Teppich (Blick zur Tür). */
    public Location nachbarDrinnen(Stadt s, int grundstueck) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        return new Location(welt, s.zelle().mitteX() + g.x() + 0.5, l.hoehe(g.x(), g.z()) + 1.0625,
                s.zelle().mitteZ() + g.z() + 0.5, 0f, 0f);
    }

    /**
     * Baut das Häuschen eines Nachbarn und schreibt den Namen aufs Schild. Lädt die Chunks selbst;
     * das Ergebnis ist fertig, wenn das Haus steht (im Hauptthread).
     */
    /** Reißt das Häuschen eines Nachbarn ab; das Grundstück wird wieder Wiese. */
    public void nachbarHausAbreissen(Stadt s, int grundstueck) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int x0 = s.zelle().mitteX() + g.x() - 3;
        int z0 = s.zelle().mitteZ() + g.z() - 3;
        int y0 = l.hoehe(g.x(), g.z());
        welt.getChunkAtAsync(x0 >> 4, z0 >> 4, true).thenCombine(welt.getChunkAtAsync((x0 + 6) >> 4, (z0 + 6) >> 4, true), (a, b) -> a)
                .thenRunAsync(() -> Bauplan.bewohnerHaus().abreissen(welt, x0, y0, z0, Material.GRASS_BLOCK.createBlockData()),
                        Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    public CompletableFuture<Void> nachbarHausBauen(Stadt s, int grundstueck, Map<String, String> werte, String name) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int x0 = s.zelle().mitteX() + g.x() - 3;
        int z0 = s.zelle().mitteZ() + g.z() - 3;
        int y0 = l.hoehe(g.x(), g.z());
        Set<Long> chunks = new HashSet<>();
        for (int dx = 0; dx <= 6; dx += 3) {
            for (int dz = 0; dz <= 6; dz += 3) chunks.add(chunkKey(x0 + dx, z0 + dz));
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(welt.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenRunAsync(() -> {
            Bauplan plan = Bauplan.bewohnerHaus();
            plan.bauen(welt, x0, y0, z0, werte);
            for (int[] pos : plan.finde('Y')) {
                Block b = welt.getBlockAt(x0 + pos[0], y0 + pos[1], z0 + pos[2]);
                if (!(b.getState() instanceof Sign sign)) continue;
                for (Side seite : Side.values()) {
                    SignSide ss = sign.getSide(seite);
                    ss.line(0, Component.empty());
                    ss.line(1, Component.text(name, TextColor.color(0x6A3A1A)));
                    ss.line(2, Component.text("wohnt hier", NamedTextColor.GRAY));
                    ss.line(3, Component.empty());
                }
                sign.setWaxed(true);
                sign.update(true, false);
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    public Location tuer(Stadt s) {
        StadtLayout.Punkt t = layout(s).hausTuer();
        return new Location(welt, s.zelle().mitteX() + t.x() + 0.5, StadtLayout.BODEN + 1, s.zelle().mitteZ() + t.z() + 0.5, 180f, 0f);
    }

    /**
     * Die erste Truhe (oder das erste Fass) im Haus einer Stadt, für das Umzugsgeschenk. Sucht im
     * ganzen Grundstück, damit es auch mit einer eigenen Vorlage (vorlagen/haus.nbt) klappt.
     * Nur aufrufen, während die Chunks am Haus geladen sind (z. B. direkt nach der Ankunft).
     */
    public Optional<Inventory> truhe(Stadt s) {
        StadtLayout.Punkt h = layout(s).haus();
        int hx = s.zelle().mitteX() + h.x();
        int hz = s.zelle().mitteZ() + h.z();
        int y0 = StadtLayout.BODEN + Math.min(0, vorlageVersatz);
        int y1 = StadtLayout.BODEN + Math.max(0, vorlageVersatz) + 12;
        for (int y = y0; y <= y1; y++) {
            for (int x = hx - 6; x <= hx + 6; x++) {
                for (int z = hz - 6; z <= hz + 6; z++) {
                    if (!welt.isChunkLoaded(x >> 4, z >> 4)) continue;
                    Block b = welt.getBlockAt(x, y, z);
                    if ((b.getType() == Material.CHEST || b.getType() == Material.BARREL)
                            && b.getState(false) instanceof Container c) {
                        return Optional.of(c.getInventory());
                    }
                }
            }
        }
        return Optional.empty();
    }

    public Location bahnhof(Stadt s) {
        StadtLayout.Punkt a = layout(s).ankunft();
        return new Location(welt, s.zelle().mitteX() + a.x() + 0.5, StadtLayout.OBEN + 1, s.zelle().mitteZ() + a.z() + 0.5, 0f, 0f);
    }

    public Location dorf() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("staedte.dorf");
        if (c != null && c.contains("welt")) {
            World w = Bukkit.getWorld(c.getString("welt", ""));
            if (w != null) {
                return new Location(w, c.getDouble("x"), c.getDouble("y"), c.getDouble("z"), (float) c.getDouble("yaw"), 0f);
            }
        }
        return Bukkit.getWorlds().getFirst().getSpawnLocation();
    }

    public void dorfSetzen(Location l) {
        plugin.getConfig().set("staedte.dorf.welt", l.getWorld().getName());
        plugin.getConfig().set("staedte.dorf.x", Math.floor(l.getX()) + 0.5);
        plugin.getConfig().set("staedte.dorf.y", l.getY());
        plugin.getConfig().set("staedte.dorf.z", Math.floor(l.getZ()) + 0.5);
        plugin.getConfig().set("staedte.dorf.yaw", Math.round(l.getYaw() / 45f) * 45f);
        plugin.saveConfig();
    }

    public void nachGruendung(BiConsumer<Player, Stadt> handler) {
        this.nachGruendung = handler;
    }

    // ---- Gründen und Bauen --------------------------------------------------------------------------

    /** Gründet die Stadt des Spielers (oder schickt ihn nach Hause, wenn es sie schon gibt). */
    public void gruenden(Player p) {
        if (!aktiv()) {
            fehler(p, "Eigene Städte sind auf diesem Server ausgeschaltet.");
            return;
        }
        Stadt vorhanden = staedte.get(p.getUniqueId());
        if (vorhanden != null) {
            reisen(p, vorhanden, true);
            return;
        }
        if (!imBau.add(p.getUniqueId())) return;
        Parzellen.Zelle z;
        do {
            z = Parzellen.spirale(naechste++);
        } while (nachZelle.containsKey(z.key()));
        SplittableRandom r = new SplittableRandom(p.getUniqueId().getLeastSignificantBits() ^ z.key());
        Stadt s = new Stadt(p.getUniqueId(), p.getName(), Stadt.vorschlag(p.getName()), z, heute.get(), standardTor,
                Bauplan.DAECHER.get(r.nextInt(Bauplan.DAECHER.size())), Bauplan.WAENDE.get(r.nextInt(Bauplan.WAENDE.size())));
        staedte.put(s.besitzer(), s);
        nachZelle.put(z.key(), s);
        speichern();
        p.sendActionBar(Component.text("Deine Stadt wird vorbereitet …", SANFT));
        bauen(s).whenComplete((v, fehler) -> {
            imBau.remove(p.getUniqueId());
            if (fehler != null) {
                log.log(Level.SEVERE, "Die Stadt von " + p.getName() + " konnte nicht gebaut werden", fehler);
                if (p.isOnline()) fehler(p, "Beim Bau deiner Stadt ist etwas schiefgegangen. Versuch es gleich nochmal.");
                return;
            }
            if (p.isOnline()) {
                reisen(p, s, true).thenAccept(ok -> {
                    if (ok) nachGruendung.accept(p, s);
                });
            }
        });
    }

    private CompletableFuture<Void> bauen(Stadt s) {
        StadtLayout l = layout(s);
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Set<Long> chunks = new HashSet<>();
        StadtLayout.Punkt h = l.haus();
        for (int x = h.x() - 6; x <= h.x() + 6; x += 3) {
            for (int z = h.z() - 6; z <= h.z() + 6; z += 3) chunks.add(chunkKey(mx + x, mz + z));
        }
        for (int x = -5; x <= 5; x += 2) {
            for (int z = StadtLayout.GLEIS; z <= StadtLayout.GLEIS + 8; z += 2) chunks.add(chunkKey(mx + x, mz + z));
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(welt.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenRunAsync(() -> {
            List<Chunk> geladen = laden.stream().map(CompletableFuture::join).toList();
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                hausBauen(s, l);
                bahnhofBauen(s);
                s.gebaut(true);
                speichern();
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    private static long chunkKey(int blockX, int blockZ) {
        return ((long) (blockX >> 4) << 32) | ((blockZ >> 4) & 0xFFFFFFFFL);
    }

    private void hausBauen(Stadt s, StadtLayout l) {
        int x = s.zelle().mitteX() + l.haus().x();
        int z = s.zelle().mitteZ() + l.haus().z();
        File vorlage = new File(plugin.getDataFolder(), "vorlagen/haus.nbt");
        if (vorlage.isFile()) {
            try {
                Structure st = Bukkit.getStructureManager().loadStructure(vorlage);
                BlockVector g = st.getSize();
                if (g.getBlockX() > 13 || g.getBlockZ() > 13) {
                    log.warning("vorlagen/haus.nbt ist " + g.getBlockX() + " × " + g.getBlockZ() + " groß, das Grundstück nur 13 × 13.");
                }
                st.place(new Location(welt, x - g.getBlockX() / 2, StadtLayout.BODEN + vorlageVersatz, z - g.getBlockZ() / 2),
                        true, StructureRotation.NONE, Mirror.NONE, 0, 1f, new Random());
                return;
            } catch (IOException | RuntimeException e) {
                log.warning("vorlagen/haus.nbt ließ sich nicht setzen, nehme das eingebaute Haus: " + e.getMessage());
            }
        }
        Bauplan.haus().bauen(welt, x - 4, StadtLayout.BODEN, z - 4, Map.of("dach", s.dach(), "wand", s.wand()));
    }

    private void bahnhofBauen(Stadt s) {
        Bauplan.bahnhof().bauen(welt, s.zelle().mitteX() - 3, StadtLayout.OBEN, s.zelle().mitteZ() + StadtLayout.GLEIS + 1, Map.of());
        schild(s);
    }

    /** Schreibt den Stadtnamen auf das Schild am Bahnhof. */
    private void schild(Stadt s) {
        for (int[] pos : Bauplan.bahnhof().finde('Y')) {
            Block b = welt.getBlockAt(s.zelle().mitteX() - 3 + pos[0], StadtLayout.OBEN + pos[1],
                    s.zelle().mitteZ() + StadtLayout.GLEIS + 1 + pos[2]);
            if (!(b.getState() instanceof Sign sign)) continue;
            for (Side seite : Side.values()) {
                SignSide ss = sign.getSide(seite);
                ss.line(0, Component.text("✿ Bahnhof ✿", NamedTextColor.DARK_GRAY));
                ss.line(1, Component.text(s.name(), TextColor.color(0x6A3A1A)));
                ss.line(2, Component.empty());
                ss.line(3, Component.text("Glocke = Abfahrt", NamedTextColor.GRAY));
            }
            sign.setWaxed(true);
            sign.update(true, false);
        }
    }

    public boolean umbenennen(Stadt s, String name) {
        if (!Stadt.gueltigerName(name)) return false;
        s.name(name.trim().replaceAll("\\s+", " "));
        speichern();
        if (s.gebaut() && welt != null) {
            welt.getChunkAtAsync((s.zelle().mitteX()) >> 4, (s.zelle().mitteZ() + StadtLayout.GLEIS + 5) >> 4, true)
                    .thenAccept(c -> schild(s));
        }
        return true;
    }

    // ---- Reisen -------------------------------------------------------------------------------------

    public CompletableFuture<Boolean> reisen(Player p, Stadt s, boolean zurTuer) {
        if (!aktiv()) return CompletableFuture.completedFuture(false);
        if (!s.gebaut()) {
            p.sendActionBar(Component.text("Die Stadt wird vorbereitet …", SANFT));
            return bauen(s).thenCompose(v -> reisen(p, s, zurTuer));
        }
        return p.teleportAsync(zurTuer ? tuer(s) : bahnhof(s)).thenApply(ok -> {
            if (ok) ankommen(p, s);
            return ok;
        });
    }

    public void heim(Player p) {
        Stadt s = staedte.get(p.getUniqueId());
        if (s == null) {
            fehler(p, "Du hast noch keine eigene Stadt. Mira im Rathaus hilft dir dabei!");
            return;
        }
        reisen(p, s, true);
    }

    public void besuchen(Player p, Stadt s) {
        if (s.besitzer().equals(p.getUniqueId())) {
            reisen(p, s, false);
            return;
        }
        if (!s.darfBesuchen(p.getUniqueId()) && !p.hasPermission(ADMIN)) {
            fehler(p, s.besitzerName() + " lässt gerade " + (s.tor() == Stadt.Tor.ZU ? "niemanden" : "nur Freunde") + " nach " + s.name() + ".");
            return;
        }
        reisen(p, s, false);
    }

    public void insDorf(Player p) {
        p.teleportAsync(dorf()).thenAccept(ok -> {
            if (ok) p.showTitle(Title.title(Component.text("Das Dorf", AKZENT), Component.text("Rathaus, Laden und Museum", SANFT),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(2), Duration.ofMillis(800))));
        });
    }

    private void ankommen(Player p, Stadt s) {
        grenzeSetzen(p, s.zelle());
        boolean eigene = s.besitzer().equals(p.getUniqueId());
        p.showTitle(Title.title(Component.text(s.name(), AKZENT),
                Component.text(eigene ? "Willkommen zu Hause!" : "Die Stadt von " + s.besitzerName(), SANFT),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(2), Duration.ofMillis(800))));
        if (!eigene) {
            Player besitzer = Bukkit.getPlayer(s.besitzer());
            if (besitzer != null) {
                besitzer.sendMessage(Component.text("✿ " + p.getName() + " ist in " + s.name() + " zu Besuch!", AKZENT));
            }
        }
    }

    /** Das Reisemenü an der Bahnhofsglocke. */
    public void reiseMenue(Player p) {
        Menue m = new Menue(6, Component.text("Wohin soll die Reise gehen?"));
        boolean hatStadt = staedte.containsKey(p.getUniqueId());
        m.set(2, items.icon("haus", Component.text("Nach Hause", AKZENT), List.of(Component.text(
                hatStadt ? "Zurück vor die eigene Haustür" : "Mira im Rathaus hilft dir, eine Stadt zu gründen", SANFT))), e -> {
            p.closeInventory();
            if (hatStadt) heim(p);
            else fehler(p, "Du hast noch keine eigene Stadt. Mira im Rathaus hilft dir dabei!");
        });
        m.set(4, items.icon("fahrkarte", Component.text("Reiseziele", AKZENT), List.of(
                Component.text("Dein Zuhause, das Dorf und alle Städte,", SANFT),
                Component.text("deren Tor für dich offen steht.", SANFT))));
        m.set(6, items.icon("dorf", Component.text("Ins Dorf", AKZENT), List.of(Component.text("Rathaus, Laden und Museum", SANFT))), e -> {
            p.closeInventory();
            insDorf(p);
        });
        List<Stadt> ziele = staedte.values().stream()
                .filter(s -> !s.besitzer().equals(p.getUniqueId()) && s.darfBesuchen(p.getUniqueId()))
                .sorted(Comparator.comparing((Stadt s) -> Bukkit.getPlayer(s.besitzer()) == null)
                        .thenComparing(s -> s.name().toLowerCase(Locale.ROOT)))
                .limit(27).toList();
        for (int i = 0; i < ziele.size(); i++) {
            Stadt s = ziele.get(i);
            boolean online = Bukkit.getPlayer(s.besitzer()) != null;
            m.set(18 + i, items.icon("haus", Component.text(s.name(), AKZENT), List.of(
                    Component.text("Stadt von " + s.besitzerName(), SANFT),
                    Component.text(online ? "● gerade da" : "○ nicht da", online ? TextColor.color(0x6FB04A) : SANFT),
                    Component.text(s.istFreund(p.getUniqueId()) ? "Ihr seid befreundet" : "Tor offen", SANFT))), e -> {
                p.closeInventory();
                besuchen(p, s);
            });
        }
        if (ziele.isEmpty()) {
            m.set(31, items.icon("unbekannt", Component.text("Noch keine Reiseziele", SANFT), List.of(
                    Component.text("Freunde: /pfote stadt freund <Name>", SANFT),
                    Component.text("Tor öffnen: /pfote stadt tor offen", SANFT))));
        }
        m.set(49, items.icon("knopf_nein", Component.text("Hierbleiben", SANFT), List.of()), e -> p.closeInventory());
        m.oeffnen(p);
    }

    // ---- Ereignisse ---------------------------------------------------------------------------------

    @EventHandler
    public void onSpawn(AsyncPlayerSpawnLocationEvent e) {
        if (!heimBeimBeitreten || welt == null || generator == null) return;
        UUID id = e.getConnection().getProfile().getId();
        Stadt s = id == null ? null : staedte.get(id);
        if (s == null || !s.gebaut()) return;
        e.setSpawnLocation(tuer(s));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Stadt s = staedte.get(e.getPlayer().getUniqueId());
        if (s != null && !s.besitzerName().equals(e.getPlayer().getName())) {
            s.besitzerName(e.getPlayer().getName());
            speichern();
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (!istStadtwelt(e.getPlayer().getWorld())) return;
        Stadt s = staedte.get(e.getPlayer().getUniqueId());
        if (s != null && s.gebaut()) e.setRespawnLocation(tuer(s));
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        if (istStadtwelt(e.getFrom())) {
            e.getPlayer().setWorldBorder(null);
            grenze.remove(e.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        grenze.remove(e.getPlayer().getUniqueId());
    }

    /** Die Abfahrtsglocke am Bahnhof (und eine Glocke am Dorfpunkt) öffnet das Reisemenü. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onGlocke(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null || b.getType() != Material.BELL || !istReiseglocke(b.getLocation())) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) reiseMenue(p);
        });
    }

    private boolean istReiseglocke(Location l) {
        if (istStadtwelt(l.getWorld())) {
            Parzellen.Zelle z = Parzellen.zelleBei(l.getBlockX(), l.getBlockZ());
            double dx = l.getX() - z.mitteX();
            double dz = l.getZ() - (z.mitteZ() + StadtLayout.GLEIS + 3);
            return Math.abs(dx) <= 8 && Math.abs(dz) <= 6;
        }
        Location d = dorf();
        return d.getWorld().equals(l.getWorld()) && d.distanceSquared(l) <= 64;
    }

    /** Alle halbe Sekunde: Weltgrenze pro Spieler und kein Herumstreunen außerhalb der Städte. */
    @Override
    public void run() {
        World w = welt;
        if (w == null || generator == null) return;
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            Parzellen.Zelle z = Parzellen.zelleBei(l.getBlockX(), l.getBlockZ());
            Long gesetzt = grenze.get(p.getUniqueId());
            if (gesetzt == null || gesetzt != z.key()) grenzeSetzen(p, z);
            if (p.hasPermission(ADMIN) || imBau.contains(p.getUniqueId())) continue;
            Stadt s = nachZelle.get(z.key());
            if (s == null || !s.darfBesuchen(p.getUniqueId())) {
                if (s != null) fehler(p, "Das Tor von " + s.name() + " ist jetzt zu.");
                rauswerfen(p);
                continue;
            }
            double lx = l.getX() - z.mitteX() - 0.5;
            double lz = l.getZ() - z.mitteZ() - 0.5;
            if (Math.abs(lx) > StadtLayout.GRENZE + 2 || Math.abs(lz) > StadtLayout.GRENZE + 2 || l.getY() < -10) {
                p.teleportAsync(bahnhof(s));
            }
        }
    }

    private void rauswerfen(Player p) {
        Stadt eigene = staedte.get(p.getUniqueId());
        if (eigene != null && eigene.gebaut()) reisen(p, eigene, true);
        else insDorf(p);
    }

    private void grenzeSetzen(Player p, Parzellen.Zelle z) {
        WorldBorder b = plugin.getServer().createWorldBorder();
        b.setCenter(z.mitteX() + 0.5, z.mitteZ() + 0.5);
        b.setSize(2 * StadtLayout.GRENZE + 1);
        b.setWarningDistance(0);
        b.setDamageAmount(0);
        p.setWorldBorder(b);
        grenze.put(p.getUniqueId(), z.key());
    }

    /** Beim Abschalten: Grenzen zurücksetzen. */
    public void stop() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (grenze.containsKey(p.getUniqueId())) p.setWorldBorder(null);
        }
        grenze.clear();
        speichern();
    }

    private static void fehler(Player p, String text) {
        p.sendMessage(Component.text(text, TextColor.color(0xD0605A)));
    }
}
