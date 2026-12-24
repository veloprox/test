package dev.pfotenhain.stadt;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.reise.Strecke;
import dev.pfotenhain.reise.Zugfahrt;
import dev.pfotenhain.gui.Liste;
import dev.pfotenhain.gui.Menue;
import dev.pfotenhain.haus.Fassade;
import dev.pfotenhain.haus.Fensterlicht;
import dev.pfotenhain.haus.Hausrundgang;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.haus.Innenausbau;
import dev.pfotenhain.haus.Raumplan;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.natur.Kreatur;
import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.structure.Structure;
import org.bukkit.util.BlockVector;

import java.io.File;
import java.io.IOException;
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
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import static dev.pfotenhain.gui.Feldart.SYMBOL;
import static dev.pfotenhain.gui.Feldart.WAHL;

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
    /** Nach dem Neuladen gilt nur noch der Stand der neuen Fassung: Diese hier schreibt nichts mehr. */
    private volatile boolean gestoppt;
    private final Map<UUID, Long> grenze = new HashMap<>();
    /** Admins, die gerade im Baumodus sind: Nur sie dürfen überall alles verändern. */
    private final Set<UUID> baumodus = ConcurrentHashMap.newKeySet();
    private int naechste = 1;
    /**
     * Seed der Stadtwelt (null, solange es keine gab). Aus ihm entsteht jede Landschaft: Geht der Weltordner
     * verloren, sieht die neue Welt damit aus wie die alte, und der {@link Wiederaufbau} trifft die alten Plätze.
     */
    private Long weltSeed;
    /** staedte.yml ließ sich nicht lesen: Dann bleiben die Städte aus, und nichts überschreibt die Datei. */
    private boolean unlesbar;
    /** Einzelne Einträge aus staedte.yml, die sich nicht lesen ließen: Sie bleiben beim Speichern, wie sie sind. */
    private final Map<String, Object> unlesbare = new java.util.LinkedHashMap<>();
    private volatile World welt;
    private StadtGenerator generator;
    private StadtBiome biome;
    private boolean aktiv;
    private boolean heimBeimBeitreten;
    /** Darf man draußen in der Stadt alles abbauen (wie in Minecraft) oder nur Selbstgesetztes? */
    private boolean freiesBauen;
    private Stadt.Tor standardTor;
    private int vorlageVersatz;
    private BiFunction<Player, Stadt, Runnable> nachGruendung = (p, s) -> () -> { };
    private BiConsumer<Player, Stadt> nachAnkunft = (p, s) -> { };
    /** Städte, deren Bahnhofsschild seit dem Serverstart schon neu beschriftet ist. */
    private final Set<UUID> beschriftet = new HashSet<>();
    /** Die Lindengasse: Reise dorthin und ihre Bahnhofsglocke (oder null, wenn sie aus ist). */
    private java.util.function.Consumer<Player> zurGasse;
    private java.util.function.Predicate<Location> gassenGlocke = l -> false;
    /** Ankunft am Bahnhof der Lindengasse: Dort beginnt, wer noch keine eigene Stadt hat (oder null). */
    private Supplier<Location> gassenAnkunft = () -> null;
    /** Der Dampfzug, mit dem man an den Bahnhof einer Stadt reist (null: direkt dorthin). */
    private Zugfahrt zug;

    public StadtService(Plugin plugin, ItemFactory items, Supplier<LocalDate> heute) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.items = items;
        this.heute = heute;
        this.datei = new File(plugin.getDataFolder(), "staedte.yml");
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("staedte");
        aktiv = c == null || c.getBoolean("aktiv", true);
        heimBeimBeitreten = c == null || c.getBoolean("heim-beim-beitreten", true);
        freiesBauen = c != null && c.getBoolean("freies-bauen", false);
        standardTor = Stadt.Tor.of(c == null ? "freunde" : c.getString("tor", "freunde"));
        vorlageVersatz = c == null ? 0 : c.getInt("vorlage-versatz", 0);
        laden();
    }

    // ---- Welt ---------------------------------------------------------------------------------------

    /** Legt die Stadtwelt an oder lädt sie. Generator und Biome überstehen /pfote neuladen. */
    public void start(String biomHeute) {
        if (!aktiv) {
            if (!unlesbar) log.info(T.t("Eigene Städte sind ausgeschaltet (staedte.aktiv: false)."));
            return;
        }
        World w = Bukkit.getWorld(WELT);
        if (w != null && w.getGenerator() instanceof StadtGenerator g) {
            generator = g;
            biome = g.biome();
        } else {
            biome = new StadtBiome(biom(biomHeute), alleBiome());
            generator = new StadtGenerator(biome, log);
            // vor dem Anlegen der Welt: Schon die ersten Chunks müssen zur gewählten Gegend passen
            for (Stadt s : staedte.values()) generator.eintragen(s.zelle(), s.variante(), s.fassung());
            if (w == null) {
                WorldCreator neu = new WorldCreator(WELT).environment(World.Environment.NORMAL).generator(generator).biomeProvider(biome)
                        .generateStructures(false);
                if (weltSeed != null) neu.seed(weltSeed); // zählt nur, wenn der Weltordner fehlt
                w = neu.createWorld();
            } else {
                log.warning(T.t("Die Welt {0} wurde ohne den Pfotenhain-Generator geladen (z. B. von Multiverse). Neue Chunks entstehen dann falsch. Bitte die Welt nur vom Plugin laden lassen.", WELT));
            }
        }
        welt = w;
        if (w == null) {
            log.severe(T.t("Die Stadtwelt {0} konnte nicht angelegt werden.", WELT));
            return;
        }
        for (Stadt s : staedte.values()) generator.eintragen(s.zelle(), s.variante(), s.fassung());
        if (weltSeed == null || staedte.isEmpty() && unlesbare.isEmpty()) {
            if (weltSeed == null || weltSeed != w.getSeed()) {
                weltSeed = w.getSeed();
                speichern();
            }
        } else if (weltSeed != w.getSeed()) {
            // Der gemerkte Seed bleibt: Nur mit ihm entsteht die Landschaft noch einmal, zu der die Städte gehören
            log.warning(T.t("Die Welt {0} ist nicht die, in der die Städte entstanden sind: Häuser und Bauwerke passen nicht in diese Landschaft. Bitte bei gestopptem Server die alte Welt aus einer Sicherung zurückholen. Gibt es keine, den Ordner dieser Welt entfernen: Dann entsteht die alte Landschaft neu, und die Häuser stehen wieder an ihrem Platz.", WELT));
        }
        biome.setzen(biom(biomHeute));
        regeln(w);
        List<String> kaputt = new ArrayList<>(Bauplan.vorbereiten());
        kaputt.addAll(Innenausbau.vorbereiten(Bauplan.WAENDE));
        if (!kaputt.isEmpty()) log.severe(T.t("Diese Blöcke in den Bauplänen kennt Minecraft nicht: {0}", kaputt));
        log.info(T.t("Stadtwelt bereit. Städte: {0}.", staedte.size()));
    }

    /** Neue Jahreszeit: neue Chunks entstehen gleich im richtigen Biom. */
    public void jahreszeit(String biomId) {
        if (biome != null) biome.setzen(biom(biomId));
    }

    /** Die gemütlichen Regeln einer Pfotenhain-Welt: kein Schaden, keine Monster, Zeit und Wetter pro Spieler. */
    public static void regeln(World w) {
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

    public static Biome biom(String id) {
        Biome b = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(Key.key("pfotenhain", id));
        return b != null ? b : Biome.PLAINS;
    }

    public static List<Biome> alleBiome() {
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

    /** Ließ sich jede Stadt aus staedte.yml lesen? Wenn nicht, darf niemand aufräumen, was zu keiner bekannten gehört. */
    public boolean vollstaendig() {
        return !unlesbar && unlesbare.isEmpty();
    }

    /** Warum jemand gerade keine eigene Stadt gründen oder bereisen kann (leer: nichts steht im Weg). */
    public Optional<String> hindernis(Player p) {
        if (unlesbar || unlesbare.containsKey(p.getUniqueId().toString())) {
            return Optional.of(T.t("Die Städte lassen sich gerade nicht laden. Sag bitte dem Team Bescheid."));
        }
        return aktiv() ? Optional.empty() : Optional.of(T.t("Eigene Städte sind auf diesem Server ausgeschaltet."));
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
        YamlConfiguration y = Standdatei.versuchen(datei, log).orElse(null);
        if (y == null) {
            // Ohne die alten Städte entstünden neue auf denselben Plätzen
            log.severe(T.t("Die eigenen Städte bleiben aus, damit nichts überschrieben wird. Bitte staedte.yml berichtigen oder aus einer Sicherung holen, dann /pfote neuladen."));
            unlesbar = true;
            aktiv = false;
            return;
        }
        if (y.get("seed") instanceof Number n) weltSeed = n.longValue();
        naechste = Math.max(1, y.getInt("naechste", 1));
        ConfigurationSection s = y.getConfigurationSection("staedte");
        if (s == null) return;
        for (String key : s.getKeys(false)) {
            try {
                ConfigurationSection c = s.getConfigurationSection(key);
                UUID id = UUID.fromString(key);
                List<Integer> z = c.getIntegerList("zelle");
                Stadt st = new Stadt(id, c.getString("besitzer", "?"), c.getString("name", "Pfotenhain"),
                        new Parzellen.Zelle(z.get(0), z.get(1)), c.getInt("variante", 0),
                        c.getInt("fassung", StadtLayout.ALTE_FASSUNG), LocalDate.parse(c.getString("gegruendet", "2026-01-01")),
                        Stadt.Tor.of(c.getString("tor")), c.getString("dach", "spruce"), c.getString("wand", "birch"));
                for (String f : c.getStringList("freunde")) st.freundHinzu(UUID.fromString(f));
                st.gebaut(c.getBoolean("gebaut"));
                st.hausLaden(hausAusYaml(c.getConfigurationSection("haus")));
                String tag = c.getString("gegraben.tag");
                if (tag != null) st.grabStand(LocalDate.parse(tag), new HashSet<>(c.getIntegerList("gegraben.stellen")));
                st.nachbarnLaden(Stadt.nachbarnAusListe(c.getMapList("nachbarn"), st.gegruendet()),
                        Stadt.datum(c.getString("einzug")));
                st.umzuegeLaden(alsMap(c.getConfigurationSection("umzuege")));
                if (c.isConfigurationSection("baum")) {
                    st.baumLaden(c.getInt("baum.stufe", -1), c.getInt("baum.pflege", 0), Stadt.datum(c.getString("baum.gegossen")));
                }
                List<String> probleme = new ArrayList<>();
                st.gemeinde().laden(alsMap(c.getConfigurationSection("gemeinde")), probleme);
                st.einrichtung().laden(c.getMapList("einrichtung"), probleme);
                st.obstgarten().laden(alsMap(c.getConfigurationSection("obst")), probleme);
                for (String pr : probleme) log.warning(T.t("staedte.yml: {0}: {1}", key, pr));
                if (!probleme.isEmpty()) Standdatei.aufheben(datei, log);
                staedte.put(id, st);
                nachZelle.put(st.zelle().key(), st);
            } catch (RuntimeException e) {
                log.warning(T.t("staedte.yml: Eintrag {0} ist kaputt: {1}", key, e.getMessage()));
                log.warning(T.t("Diese Stadt bleibt aus, ihr Eintrag bleibt in der Datei stehen. Bitte bei gestopptem Server berichtigen."));
                unlesbare.put(key, s.isConfigurationSection(key) ? alsMap(s.getConfigurationSection(key)) : s.get(key));
            }
        }
    }

    /** Der Abschnitt "haus" als Map wie {@link Stadt#hausAlsMap()} (null, wenn es ihn nicht gibt). */
    static Map<String, Object> hausAusYaml(ConfigurationSection h) {
        if (h == null) return null;
        Map<String, Object> m = new HashMap<>(h.getValues(false));
        ConfigurationSection a = h.getConfigurationSection("ausstattung");
        Map<String, Object> flach = new HashMap<>();
        if (a != null) {
            a.getValues(true).forEach((k, v) -> {
                if (v instanceof String) flach.put(k, v);
            });
        }
        m.put("ausstattung", flach);
        return m;
    }

    /** Ein Abschnitt als verschachtelte Map (Unterabschnitte werden zu Maps); null ohne Abschnitt. */
    static Map<String, Object> alsMap(ConfigurationSection c) {
        if (c == null) return null;
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        c.getValues(false).forEach((k, v) -> m.put(k, v instanceof ConfigurationSection u ? alsMap(u) : v));
        return m;
    }

    public synchronized void speichern() {
        if (gestoppt || unlesbar) return;
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Pfotenhain – die Städte der Spieler."), T.t("Nur bei gestopptem Server von Hand bearbeiten.")));
        if (weltSeed != null) y.set("seed", weltSeed);
        y.set("naechste", naechste);
        for (Stadt s : staedte.values()) {
            String b = "staedte." + s.besitzer() + ".";
            y.set(b + "besitzer", s.besitzerName());
            y.set(b + "name", s.name());
            y.set(b + "zelle", List.of(s.zelle().x(), s.zelle().z()));
            y.set(b + "variante", s.variante());
            y.set(b + "fassung", s.fassung());
            y.set(b + "gegruendet", s.gegruendet().toString());
            y.set(b + "tor", s.tor().id());
            y.set(b + "freunde", s.freunde().stream().map(UUID::toString).toList());
            y.set(b + "dach", s.dach());
            y.set(b + "wand", s.wand());
            y.set(b + "gebaut", s.gebaut());
            if (s.hatGruendungsbaum()) {
                y.set(b + "baum.stufe", s.baumStufe());
                y.set(b + "baum.pflege", s.baumPflege());
                if (s.baumGegossen() != null) y.set(b + "baum.gegossen", s.baumGegossen().toString());
            }
            y.set(b + "nachbarn", s.nachbarnAlsListe());
            s.hausAlsMap().forEach((k, v) -> {
                if (v instanceof Map<?, ?> a) a.forEach((ak, av) -> y.set(b + "haus." + k + "." + ak, av));
                else y.set(b + "haus." + k, v);
            });
            if (s.letzterEinzug() != null) y.set(b + "einzug", s.letzterEinzug().toString());
            Map<String, Object> umzuege = s.umzuegeAlsMap();
            if (!umzuege.isEmpty()) y.createSection(b + "umzuege", umzuege);
            LocalDate tag = s.grabTag();
            if (tag != null) {
                y.set(b + "gegraben.tag", tag.toString());
                y.set(b + "gegraben.stellen", new ArrayList<>(s.gegraben(tag)));
            }
            Map<String, Object> gemeinde = s.gemeinde().alsMap();
            if (!gemeinde.isEmpty()) y.createSection(b + "gemeinde", gemeinde);
            List<Map<String, Object>> einrichtung = s.einrichtung().alsListe();
            if (!einrichtung.isEmpty()) y.set(b + "einrichtung", einrichtung);
            Map<String, Object> obst = s.obstgarten().alsMap();
            if (!obst.isEmpty()) y.createSection(b + "obst", obst);
        }
        unlesbare.forEach((id, eintrag) -> y.set("staedte." + id, eintrag));
        try {
            Standdatei.schreiben(datei, y);
        } catch (IOException e) {
            log.severe(T.t("Konnte staedte.yml nicht speichern: {0}", e.getMessage()));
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
        if (baumodus(p)) return true;
        Optional<Lage> g = lage(l);
        if (g.isEmpty() || g.get().stadt() == null) return false;
        if (imInnenraum(g.get(), l.getBlockY())) return g.get().stadt().darfBauen(p.getUniqueId());
        if (!StadtLayout.inStadt(g.get().x(), g.get().z())) return false;
        if (g.get().layout().grundstueckBei(g.get().x(), g.get().z()) >= 0) return false;
        return g.get().stadt().darfBauen(p.getUniqueId());
    }

    /**
     * Ist der Admin im Baumodus? Nur dann darf er überall alles verändern, auch Nachbarhäuser und die
     * Lindengasse. Ohne Baumodus gelten für Admins dieselben Regeln wie für alle.
     */
    public boolean baumodus(Player p) {
        return baumodus.contains(p.getUniqueId()) && p.hasPermission(ADMIN);
    }

    /** Schaltet den Baumodus um und sagt, ob er jetzt an ist. */
    public boolean baumodusUmschalten(Player p) {
        if (baumodus.remove(p.getUniqueId())) return false;
        baumodus.add(p.getUniqueId());
        return true;
    }

    /** Darf man draußen alles abbauen (config.yml: staedte.freies-bauen)? Sonst nur Selbstgesetztes. */
    public boolean freiesBauen() {
        return freiesBauen;
    }

    /** Liegt der Ort im Bereich der Innenräume unter einem Haus? */
    public boolean imInnenraum(Location l) {
        return lage(l).filter(g -> g.stadt() != null).map(g -> imInnenraum(g, l.getBlockY())).orElse(false);
    }

    /** Liegt der Ort im Bereich der Innenräume unter dem Haus? */
    static boolean imInnenraum(Lage g, int y) {
        StadtLayout.Punkt h = g.layout().haus();
        return Raumplan.BEREICH.enthaelt(g.x() - h.x(), y - Raumplan.Y, g.z() - h.z());
    }

    /** Liegt der Ort auf einem Grundstück für Nachbarn? (Dort baut niemand, auch der Besitzer nicht.) */
    public boolean aufGrundstueck(Location l) {
        if (!istStadtwelt(l.getWorld())) return false;
        if (lage(l).map(g -> imInnenraum(g, l.getBlockY())).orElse(false)) return false;
        return lage(l).filter(Lage::imBereich).map(g -> g.layout().grundstueckBei(g.x(), g.z()) >= 0).orElse(false);
    }

    /** Welt-Ort vor der Tür eines Nachbarhäuschens (Blick nach Norden zur Tür). */
    public Location nachbarTuer(Stadt s, int grundstueck) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt t = l.grundstueckTuer(grundstueck);
        return new Location(welt, s.zelle().mitteX() + t.x() + 0.5, l.gehY(t.x(), t.z()),
                s.zelle().mitteZ() + t.z() + 0.5, 180f, 0f);
    }

    /** Die Mitte eines Grundstücks in der Welt (x, z); darunter liegt die Mitte des Zimmers. */
    public int[] grundstueckMitte(Stadt s, int grundstueck) {
        StadtLayout.Punkt g = layout(s).grundstuecke().get(grundstueck);
        return new int[]{s.zelle().mitteX() + g.x(), s.zelle().mitteZ() + g.z()};
    }

    /**
     * Ein Ort im Zimmer eines Nachbarn, (x, y, z) relativ zur Zimmermitte wie in {@link Nachbarzimmer}:
     * Mit y = 1 steht man auf dem Boden. Für die Mitte eines Felds 0.5 zu x und z dazuzählen.
     */
    public Location imNachbarzimmer(Stadt s, int grundstueck, double x, double y, double z, float yaw) {
        int[] m = grundstueckMitte(s, grundstueck);
        return new Location(welt, m[0] + x, Nachbarzimmer.Y + y, m[1] + z, yaw, 0f);
    }

    /** Ein Feld im Zimmer eines Nachbarn, mittig, mit Blick in Richtung {@code yaw}. */
    public Location imNachbarzimmer(Stadt s, int grundstueck, Nachbarzimmer.Pos p, float yaw) {
        return imNachbarzimmer(s, grundstueck, p.x() + 0.5, p.y(), p.z() + 0.5, yaw);
    }

    /** Mitten im Rahmen der Haustür eines Nachbarhäuschens (für das Hinaus- und Hineingehen der Figuren). */
    public Location nachbarTuerRahmen(Stadt s, int grundstueck) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int[] m = grundstueckMitte(s, grundstueck);
        return new Location(welt, m[0] + HAUS_TUER[0] - 3 + 0.5, l.hoehe(g.x(), g.z()) + HAUS_TUER[1],
                m[1] + HAUS_TUER[2] - 3 + 0.5, 0f, 0f);
    }

    /**
     * Öffnet oder schließt die Haustür eines Nachbarhäuschens, mit Geräusch. Das ist nur fürs Auge:
     * Hinein geht es per Klick ins Zimmer. Nur in geladenen Chunks.
     */
    public void nachbarHaustuer(Stadt s, int grundstueck, boolean auf) {
        if (welt != null) tuerBewegen(nachbarTuerRahmen(s, grundstueck), auf);
    }

    /** Öffnet oder schließt die Tür im Zimmer eines Nachbarn, mit Geräusch (nur fürs Auge, wie die Haustür). */
    public void nachbarZimmertuer(Stadt s, int grundstueck, boolean auf) {
        if (welt != null) tuerBewegen(imNachbarzimmer(s, grundstueck, Nachbarzimmer.TUER, 0f), auf);
    }

    /** Eine Tür, deren untere Hälfte bei {@code unten} steht, auf oder zu (nur in geladenen Chunks). */
    private void tuerBewegen(Location unten, boolean auf) {
        if (!welt.isChunkLoaded(unten.getBlockX() >> 4, unten.getBlockZ() >> 4)) return;
        boolean geaendert = false;
        for (int dy = 0; dy <= 1; dy++) {
            Block b = welt.getBlockAt(unten.getBlockX(), unten.getBlockY() + dy, unten.getBlockZ());
            if (!(b.getBlockData() instanceof org.bukkit.block.data.type.Door d) || d.isOpen() == auf) continue;
            d.setOpen(auf);
            b.setBlockData(d, false);
            geaendert = true;
        }
        if (geaendert) {
            welt.playSound(unten.clone().add(0, 1, 0), auf ? org.bukkit.Sound.BLOCK_WOODEN_DOOR_OPEN
                    : org.bukkit.Sound.BLOCK_WOODEN_DOOR_CLOSE, org.bukkit.SoundCategory.BLOCKS, 0.8f, 1f);
        }
    }

    /** Wo man im Zimmer eines Nachbarn ankommt: an der Tür, Blick ins Zimmer. */
    public Location nachbarEingang(Stadt s, int grundstueck) {
        return imNachbarzimmer(s, grundstueck, Nachbarzimmer.EINGANG, 180f);
    }

    /** Haustür (untere Hälfte), Klingel und Lichtnischen im Plan des Nachbarhäuschens, [x, y, z] ab der Ecke. */
    private static final int[] HAUS_TUER = Bauplan.bewohnerHaus().finde('D').getFirst();
    private static final int[] HAUS_KLINGEL = Bauplan.bewohnerHaus().finde('K').getFirst();
    private static final List<int[]> HAUS_NISCHEN = Bauplan.bewohnerHaus().finde('N');
    private static final List<int[]> HAUS_SCHILD = Bauplan.bewohnerHaus().finde('Y');

    /** Eine Tür (oder Klingel) an einem Nachbarhaus: welche Stadt, welches Grundstück und was genau. */
    public record Nachbartuer(Stadt stadt, int grundstueck, Art art) {
        public enum Art { HAUSTUER, ZIMMERTUER, KLINGEL }
    }

    /**
     * Gehört dieser Block zu einem Nachbarhaus: die Haustür (untere oder obere Hälfte), die Tür im
     * Zimmer oder die Klingel daneben? Ob dort gerade jemand wohnt, prüft das nicht.
     */
    public Optional<Nachbartuer> nachbartuer(Block b) {
        if (!istStadtwelt(b.getWorld())) return Optional.empty();
        Optional<Lage> lage = lage(b.getLocation());
        if (lage.isEmpty() || lage.get().stadt() == null) return Optional.empty();
        Lage g = lage.get();
        int i = g.layout().grundstueckBei(g.x(), g.z());
        if (i < 0) return Optional.empty();
        StadtLayout.Punkt p = g.layout().grundstuecke().get(i);
        int dx = g.x() - p.x();
        int dz = g.z() - p.z();
        int y = b.getY();
        int boden = g.layout().hoehe(p.x(), p.z());
        int[] tuer = HAUS_TUER;
        int[] klingel = HAUS_KLINGEL;
        if (dx == tuer[0] - 3 && dz == tuer[2] - 3 && (y == boden + tuer[1] || y == boden + tuer[1] + 1)) {
            return Optional.of(new Nachbartuer(g.stadt(), i, Nachbartuer.Art.HAUSTUER));
        }
        if (dx == klingel[0] - 3 && dz == klingel[2] - 3 && y == boden + klingel[1]) {
            return Optional.of(new Nachbartuer(g.stadt(), i, Nachbartuer.Art.KLINGEL));
        }
        Nachbarzimmer.Pos t = Nachbarzimmer.TUER;
        int zy = y - Nachbarzimmer.Y;
        if (dx == t.x() && dz == t.z() && (zy == t.y() || zy == t.y() + 1)) {
            return Optional.of(new Nachbartuer(g.stadt(), i, Nachbartuer.Art.ZIMMERTUER));
        }
        return Optional.empty();
    }

    /**
     * Ist dieser Ort im Zimmer eines Nachbarn? Leer, wenn nicht; sonst die Stadt und das Grundstück
     * (ob dort gerade jemand wohnt, prüft das nicht).
     */
    public Optional<Nachbartuer> nachbarzimmerBei(Location l) {
        if (!istStadtwelt(l.getWorld()) || !Nachbarzimmer.inZimmerHoehe(l.getBlockY())) return Optional.empty();
        Optional<Lage> lage = lage(l);
        if (lage.isEmpty() || lage.get().stadt() == null) return Optional.empty();
        Lage g = lage.get();
        int i = g.layout().grundstueckBei(g.x(), g.z());
        if (i < 0) return Optional.empty();
        StadtLayout.Punkt p = g.layout().grundstuecke().get(i);
        if (!Nachbarzimmer.imBereich(g.x() - p.x(), l.getBlockY() - Nachbarzimmer.Y, g.z() - p.z())) return Optional.empty();
        return Optional.of(new Nachbartuer(g.stadt(), i, Nachbartuer.Art.ZIMMERTUER));
    }

    /** Reißt das Häuschen eines Nachbarn ab und füllt sein Zimmer wieder mit Stein; das Grundstück wird Wiese. */
    public void nachbarHausAbreissen(Stadt s, int grundstueck) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int[] m = grundstueckMitte(s, grundstueck);
        int y0 = l.hoehe(g.x(), g.z());
        // Wer gerade im Zimmer ist, steht danach vor der Tür
        Location tuer = nachbarTuer(s, grundstueck);
        tuer.setYaw(0f);
        for (Player p : welt.getPlayers()) {
            Optional<Nachbartuer> drin = nachbarzimmerBei(p.getLocation());
            if (drin.isPresent() && drin.get().stadt().besitzer().equals(s.besitzer()) && drin.get().grundstueck() == grundstueck) {
                p.teleportAsync(tuer);
            }
        }
        grundstueckLaden(s, grundstueck).thenRunAsync(() -> {
            Bauplan.bewohnerHaus().abreissen(welt, m[0] - 3, y0, m[1] - 3, Material.GRASS_BLOCK.createBlockData());
            Bauplan.nachbarZimmer().fuellen(welt, m[0] + Nachbarzimmer.ecke(), Nachbarzimmer.Y, m[1] + Nachbarzimmer.ecke(),
                    Material.STONE.createBlockData());
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /**
     * Baut das Häuschen eines Nachbarn samt Zimmer darunter und schreibt den Namen aufs Schild. Lädt
     * die Chunks selbst; das Ergebnis ist fertig, wenn alles steht (im Hauptthread).
     */
    public CompletableFuture<Void> nachbarHausBauen(Stadt s, int grundstueck, Map<String, String> werte, String name) {
        return grundstueckLaden(s, grundstueck).thenRunAsync(() -> nachbarHausSetzen(s, grundstueck, werte, name),
                Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /** Lädt die Chunks unter einem Grundstück (Häuschen und Zimmer); fertig im Hauptthread. */
    public CompletableFuture<Void> grundstueckLaden(Stadt s, int grundstueck) {
        int[] m = grundstueckMitte(s, grundstueck);
        Set<Long> chunks = new HashSet<>();
        for (int dx = -Nachbarzimmer.RAND; dx <= Nachbarzimmer.RAND; dx += Nachbarzimmer.RAND) {
            for (int dz = -Nachbarzimmer.RAND; dz <= Nachbarzimmer.RAND; dz += Nachbarzimmer.RAND) chunks.add(chunkKey(m[0] + dx, m[1] + dz));
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(welt.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new))
                .thenRunAsync(() -> { }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /**
     * Setzt Häuschen, Zimmer und Schild eines Nachbarn (Chunks müssen geladen sein, nur im Hauptthread).
     * Baut auch über ein altes Häuschen: Möbel darin vorher wegräumen.
     */
    public void nachbarHausSetzen(Stadt s, int grundstueck, Map<String, String> werte, String name) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int[] m = grundstueckMitte(s, grundstueck);
        int y0 = l.hoehe(g.x(), g.z());
        Bauplan haus = Bauplan.bewohnerHaus();
        haus.bauen(welt, m[0] - 3, y0, m[1] - 3, werte);
        Bauplan.nachbarZimmer().bauen(welt, m[0] + Nachbarzimmer.ecke(), Nachbarzimmer.Y, m[1] + Nachbarzimmer.ecke(), werte);
        nachbarLicht(s, grundstueck, Nachbarzimmer.LICHT_WACH, 0);
        nachbarSchild(s, grundstueck, name, "");
        weltSichern();
    }

    /**
     * Das Schild am Häuschen eines Nachbarn: Name, „wohnt hier“ und darunter, ob er daheim ist, schläft
     * oder unterwegs ist (leer: nichts davon). Nur in geladenen Chunks.
     *
     * @return ob es geklappt hat (false: Chunk nicht geladen, später noch mal)
     */
    public boolean nachbarSchild(Stadt s, int grundstueck, String name, String status) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int[] m = grundstueckMitte(s, grundstueck);
        int y0 = l.hoehe(g.x(), g.z());
        boolean fertig = true;
        for (int[] pos : HAUS_SCHILD) {
            int x = m[0] - 3 + pos[0];
            int z = m[1] - 3 + pos[2];
            if (!welt.isChunkLoaded(x >> 4, z >> 4)) {
                fertig = false;
                continue;
            }
            Block b = welt.getBlockAt(x, y0 + pos[1], z);
            if (!(b.getState() instanceof Sign sign)) continue;
            Schild.schreiben(sign, Component.empty(), Component.text(name, Schild.TITEL),
                    Component.text(T.t("wohnt hier"), Schild.LEISE),
                    status.isEmpty() ? Component.empty() : Component.text(status, Schild.TEXT));
        }
        return fertig;
    }

    /**
     * Das Licht im Zimmer eines Nachbarn: das Grundlicht unter der Decke und das Licht hinter den
     * Fenstern des Häuschens, das man von draußen sieht (0 = aus). Nur in geladenen Chunks.
     *
     * @return ob es geklappt hat (false: Chunk nicht geladen, später noch mal)
     */
    public boolean nachbarLicht(Stadt s, int grundstueck, int zimmer, int fenster) {
        int[] m = grundstueckMitte(s, grundstueck);
        if (!welt.isChunkLoaded(m[0] >> 4, m[1] >> 4)) return false;
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int y0 = l.hoehe(g.x(), g.z());
        Nachbarzimmer.Pos p = Nachbarzimmer.LICHT;
        licht(welt.getBlockAt(m[0] + p.x(), Nachbarzimmer.Y + p.y(), m[1] + p.z()), zimmer);
        for (int[] n : HAUS_NISCHEN) licht(welt.getBlockAt(m[0] - 3 + n[0], y0 + n[1], m[1] - 3 + n[2]), fenster);
        return true;
    }

    /** Ein Lichtblock (oder Luft bei 0), aber nur, wo gerade Luft oder Licht ist. */
    private static void licht(Block b, int stufe) {
        if (b.getType() != Material.AIR && b.getType() != Material.LIGHT) return;
        if (stufe <= 0) {
            if (b.getType() != Material.AIR) b.setType(Material.AIR, false);
            return;
        }
        if (b.getBlockData() instanceof org.bukkit.block.data.Levelled lv && b.getType() == Material.LIGHT && lv.getLevel() == stufe) return;
        org.bukkit.block.data.Levelled neu = (org.bukkit.block.data.Levelled) Material.LIGHT.createBlockData();
        neu.setLevel(Math.min(15, stufe));
        b.setBlockData(neu, false);
    }

    /** Wo man vor der eigenen Haustür ankommt (Blick zum Haus). */
    public Location tuer(Stadt s) {
        StadtLayout.Punkt t = hausTuer(s);
        return new Location(welt, s.zelle().mitteX() + t.x() + 0.5, StadtLayout.BODEN + 1, s.zelle().mitteZ() + t.z() + 0.5, 180f, 0f);
    }

    /** Zwei Schritte vor der Haustür, relativ zur Stadtmitte (wächst mit dem Haus). */
    public StadtLayout.Punkt hausTuer(Stadt s) {
        StadtLayout.Punkt h = layout(s).haus();
        return new StadtLayout.Punkt(h.x(), h.z() + Fassade.tuerZ(s.hausStufe()) + 2);
    }

    /** Mitte des Hauses in der Welt (x, z). */
    public int[] hausMitte(Stadt s) {
        StadtLayout.Punkt h = layout(s).haus();
        return new int[]{s.zelle().mitteX() + h.x(), s.zelle().mitteZ() + h.z()};
    }

    /** Anker der Innenräume in der Welt: Mitte des Hauptzimmers auf Bodenhöhe. */
    public Location anker(Stadt s) {
        int[] m = hausMitte(s);
        return new Location(welt, m[0], Raumplan.Y, m[1]);
    }

    /** Lädt alle Chunks von Haus und Innenräumen (fertig im Hauptthread). */
    public CompletableFuture<List<Chunk>> hausChunks(Stadt s) {
        int[] m = hausMitte(s);
        Set<Long> chunks = new HashSet<>();
        for (int x = Raumplan.BEREICH.x1(); x <= Raumplan.BEREICH.x2() + 3; x += 4) {
            for (int z = Raumplan.BEREICH.z1(); z <= Raumplan.BEREICH.z2() + 3; z += 4) {
                chunks.add(chunkKey(m[0] + Math.min(x, Raumplan.BEREICH.x2()), m[1] + Math.min(z, Raumplan.BEREICH.z2())));
            }
        }
        for (int x = -7; x <= 7; x += 7) {
            for (int z = -7; z <= 7; z += 7) chunks.add(chunkKey(m[0] + x, m[1] + z));
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(welt.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new))
                .thenApplyAsync(v -> laden.stream().map(CompletableFuture::join).toList(),
                        Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /**
     * Die erste Truhe (oder das erste Fass) im Haus einer Stadt, für das Umzugsgeschenk. Sucht im
     * ganzen Grundstück, damit es auch mit einer eigenen Vorlage (vorlagen/haus.nbt) klappt.
     * Nur aufrufen, während die Chunks am Haus geladen sind (z. B. direkt nach der Ankunft).
     */
    public Optional<Inventory> truhe(Stadt s) {
        if (s.innenStufe() != null) {
            int[] m = hausMitte(s);
            List<Inventory> lager = Innenausbau.lager(welt, m[0], m[1], s.innenStufe());
            if (!lager.isEmpty()) return Optional.of(lager.getFirst());
        }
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

    /**
     * Was nach dem Bau einer neuen Stadt geschieht, sofort und noch vor dem Umzug. Zurück kommt der
     * Empfang, der folgt, sobald die Gründer:in in der Stadt angekommen ist.
     */
    public void nachGruendung(BiFunction<Player, Stadt, Runnable> handler) {
        this.nachGruendung = handler;
    }

    /** Bindet die Lindengasse ins Reisemenü ein; ihre Bahnhofsglocke öffnet es ebenfalls. */
    public void lindengasse(java.util.function.Consumer<Player> reise, java.util.function.Predicate<Location> glocke,
                            Supplier<Location> ankunft) {
        this.zurGasse = reise;
        this.gassenGlocke = glocke == null ? l -> false : glocke;
        this.gassenAnkunft = ankunft == null ? () -> null : ankunft;
    }

    /** Wird nach jeder Ankunft in einer Stadt aufgerufen (Reise, Heimweg, Gründung, Aufwachen beim Betreten). */
    public void nachAnkunft(BiConsumer<Player, Stadt> handler) {
        this.nachAnkunft = handler;
    }

    /** Ab jetzt fährt man mit diesem Zug an den Bahnhof einer Stadt. */
    public void zug(Zugfahrt zug) {
        this.zug = zug;
    }

    /** Das Gleis am Bahnhof einer Stadt. */
    public Strecke strecke(Stadt s) {
        return Strecke.stadt(s.zelle().mitteX(), s.zelle().mitteZ());
    }

    // ---- Gründen und Bauen --------------------------------------------------------------------------

    /**
     * Die nächste Zelle für eine neue Stadt. Übersprungen werden Zellen mit Stadt, Zellen, die gerade
     * jemand bei der Stadtwahl anschaut ({@code vorgemerkt}), und Zellen, in denen es schon Chunks gibt
     * (etwa von einer gelöschten Stadt): Zu denen passte eine andere Gegend nicht mehr.
     */
    public Parzellen.Zelle freieZelle(Set<Long> vorgemerkt) {
        for (int i = naechste; ; i++) {
            Parzellen.Zelle z = Parzellen.spirale(i);
            if (nachZelle.containsKey(z.key()) || vorgemerkt.contains(z.key())) continue;
            if (welt != null && welt.isChunkGenerated(z.mitteX() >> 4, z.mitteZ() >> 4)) continue;
            return z;
        }
    }

    /** Plan einer Gegend, die bei der Stadtwahl zur Auswahl steht (nur gerechnet, es entstehen keine Chunks). */
    public StadtLayout vorschau(Parzellen.Zelle z, int variante) {
        return generator.layout(welt.getSeed(), z, new StadtGenerator.Plan(variante, StadtLayout.FASSUNG));
    }

    /** Ist die Zelle noch frei (keine Stadt, keine Chunks)? */
    public boolean frei(Parzellen.Zelle z) {
        return !nachZelle.containsKey(z.key()) && (welt == null || !welt.isChunkGenerated(z.mitteX() >> 4, z.mitteZ() >> 4));
    }

    /**
     * Gründet die Stadt des Spielers in der gewählten Gegend (oder schickt ihn nach Hause, wenn es sie
     * schon gibt). Die Stadtwahl sucht Zelle, Gegend und Namen aus.
     */
    public void gruenden(Player p, Parzellen.Zelle z, int variante, String name) {
        Optional<String> hindernis = hindernis(p);
        if (hindernis.isPresent()) {
            fehler(p, hindernis.get());
            return;
        }
        Stadt vorhanden = staedte.get(p.getUniqueId());
        if (vorhanden != null) {
            reisen(p, vorhanden, true);
            return;
        }
        if (!frei(z)) {
            fehler(p, T.t("Diese Gegend ist leider schon vergeben. Mira sucht dir eine andere."));
            return;
        }
        if (!imBau.add(p.getUniqueId())) return;
        SplittableRandom r = new SplittableRandom(p.getUniqueId().getLeastSignificantBits() ^ z.key());
        Stadt s = new Stadt(p.getUniqueId(), p.getName(), name, z, variante, StadtLayout.FASSUNG, heute.get(), standardTor,
                Bauplan.DAECHER.get(r.nextInt(Bauplan.DAECHER.size())), Bauplan.WAENDE.get(r.nextInt(Bauplan.WAENDE.size())));
        // zuerst eintragen: Ab jetzt entstehen die Chunks der Zelle nach der gewählten Gegend
        generator.eintragen(z, variante, StadtLayout.FASSUNG);
        staedte.put(s.besitzer(), s);
        nachZelle.put(z.key(), s);
        while (nachZelle.containsKey(Parzellen.spirale(naechste).key())) naechste++;
        speichern();
        bauenUndEinziehen(p, s);
    }

    /**
     * Baut die eben gegründete Stadt und lässt die Gründer:in einziehen. Bricht der Bau ab (Fehler oder
     * Serverstopp mittendrin), geht es beim nächsten Heimweg hier weiter, siehe {@link #reisen}.
     */
    private void bauenUndEinziehen(Player p, Stadt s) {
        p.sendActionBar(Component.text(T.t("Deine Stadt wird vorbereitet …"), SANFT));
        bauen(s).whenComplete((v, fehler) -> {
            imBau.remove(p.getUniqueId());
            if (fehler != null) {
                log.log(Level.SEVERE, T.t("Die Stadt von {0} konnte nicht gebaut werden", p.getName()), fehler);
                if (p.isOnline()) fehler(p, T.t("Beim Bau deiner Stadt ist etwas schiefgegangen. Versuch es gleich nochmal."));
                return;
            }
            if (p.isOnline()) einziehen(p, s, nachGruendung.apply(p, s));
        }).exceptionally(fehler -> {
            log.log(Level.SEVERE, T.t("Der Einzug von {0} ist fehlgeschlagen", p.getName()), fehler);
            return null;
        });
    }

    /**
     * Der Umzug in die eben gegründete Stadt: mit dem Zug an den neuen Bahnhof, ohne Zug gleich vor die
     * Haustür. Bei der Ankunft folgt der {@code empfang}. Wer unterwegs geht, verpasst nur ihn, denn
     * Geschenk, Nachbarn und Post sind dann schon da.
     */
    private void einziehen(Player p, Stadt s, Runnable empfang) {
        Runnable da = () -> {
            // der Titel gehört zum Empfang: Er steht über dem Rundflug
            grenzeSetzen(p, s.zelle());
            angekommen(p, s);
            empfang.run();
        };
        Zugfahrt z = zug;
        if (z != null && z.moeglich(p)) {
            z.fahren(p, welt, strecke(s), s.name(), tuer(s), da);
            return;
        }
        p.teleportAsync(tuer(s)).thenAccept(ok -> {
            if (ok) da.run();
        });
    }

    private CompletableFuture<Void> bauen(Stadt s) {
        StadtLayout l = layout(s);
        int mx = s.zelle().mitteX();
        int mz = s.zelle().mitteZ();
        Set<Long> chunks = new HashSet<>();
        StadtLayout.Punkt h = l.haus();
        for (int x = Raumplan.BEREICH.x1(); x <= Raumplan.BEREICH.x2(); x += 4) {
            for (int z = Raumplan.BEREICH.z1(); z <= Raumplan.BEREICH.z2(); z += 4) {
                chunks.add(chunkKey(mx + h.x() + x, mz + h.z() + z));
            }
        }
        for (int x = -5; x <= 5; x += 2) {
            for (int z = StadtLayout.GLEIS; z <= StadtLayout.GLEIS + 8; z += 2) chunks.add(chunkKey(mx + x, mz + z));
        }
        StadtLayout.Punkt baum = l.gruendungsbaum();
        if (baum != null) {
            for (int x = -Gruendungsbaum.RADIUS; x <= Gruendungsbaum.RADIUS; x += 4) {
                for (int z = -Gruendungsbaum.RADIUS; z <= Gruendungsbaum.RADIUS; z += 4) {
                    chunks.add(chunkKey(mx + baum.x() + x, mz + baum.z() + z));
                }
            }
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(welt.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenRunAsync(() -> {
            List<Chunk> geladen = laden.stream().map(CompletableFuture::join).toList();
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                hausBauen(s, l);
                bahnhofBauen(s);
                baumPflanzen(s);
                s.gebaut(true);
                speichern();
                weltSichern();
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    /**
     * Wo der Gründungsbaum steht: x, y, z des untersten Stammblocks (der erste Block über dem Boden);
     * null für Städte ohne Gründungsbaum.
     */
    public int[] baumFuss(Stadt s) {
        if (!s.hatGruendungsbaum() || welt == null) return null;
        StadtLayout l = layout(s);
        StadtLayout.Punkt b = l.gruendungsbaum();
        if (b == null) return null;
        return new int[]{s.zelle().mitteX() + b.x(), l.hoehe(b.x(), b.z()) + 1, s.zelle().mitteZ() + b.z()};
    }

    /** Mira pflanzt den Setzling (nur einmal; danach wächst er beim Gießen). Chunk muss geladen sein. */
    public void baumPflanzen(Stadt s) {
        int[] f = baumFuss(s);
        if (f == null || s.baumStufe() >= 0) return;
        Gruendungsbaum.setzen(welt, f[0], f[1], f[2], -1, 0, layout(s).seed());
        s.baumStufe(0);
    }

    private static long chunkKey(int blockX, int blockZ) {
        return ((long) (blockX >> 4) << 32) | ((blockZ >> 4) & 0xFFFFFFFFL);
    }

    /** So bald nach einem Bau wird die Stadtwelt gespeichert (in Ticks). */
    private static final long SICHERN_NACH = 40L;
    private boolean sichertGleich;

    /**
     * Speichert die Stadtwelt kurz nach einem Bau. Was in staedte.yml steht, ist sofort auf der Platte; die
     * Blöcke kämen sonst erst beim nächsten automatischen Speichern dran, also Minuten später. Stürzt der
     * Server dazwischen ab, wäre die Stadt eingetragen, aber ihr Haus nicht in der Welt. Nur im Hauptthread.
     */
    public void weltSichern() {
        World w = welt;
        if (w == null || sichertGleich || !w.isAutoSave()) return;
        sichertGleich = true;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            sichertGleich = false;
            w.save();
        }, SICHERN_NACH);
    }

    private void hausBauen(Stadt s, StadtLayout l) {
        int x = s.zelle().mitteX() + l.haus().x();
        int z = s.zelle().mitteZ() + l.haus().z();
        fassadeBauen(s, s.hausStufe(), x, z);
        if (s.innenStufe() == null) {
            Innenausbau.bauen(welt, x, z, null, s.hausStufe(), s.ausstattung(), s.wand(), List.of());
            s.innenStufe(s.hausStufe());
        }
    }

    /**
     * Eigene Vorlage für eine Stufe: vorlagen/haus-&lt;n&gt;.nbt mit n = 1 (Häuschen) bis 8 (Haus mit Keller),
     * für das Häuschen auch vorlagen/haus.nbt; sonst null.
     */
    private File vorlage(Hausstufe stufe) {
        File f = new File(plugin.getDataFolder(), "vorlagen/haus-" + (stufe.nummer() + 1) + ".nbt");
        if (f.isFile()) return f;
        File alt = new File(plugin.getDataFolder(), "vorlagen/haus.nbt");
        return stufe == Hausstufe.HAEUSCHEN && alt.isFile() ? alt : null;
    }

    /** Wird die Fassade dieser Stufe aus einer eigenen Vorlage gebaut? (Dann ist jede Tür auf dem Grundstück die Haustür.) */
    public boolean eigeneVorlage(Hausstufe stufe) {
        return vorlage(stufe) != null;
    }

    private Location vorlageOrt(Structure st, int x, int z) {
        BlockVector g = st.getSize();
        return new Location(welt, x - g.getBlockX() / 2, StadtLayout.BODEN + vorlageVersatz, z - g.getBlockZ() / 2);
    }

    /** Setzt die Fassade einer Stufe: eigene Vorlage oder eingebauter Plan. Nur im Hauptthread. */
    private void fassadeBauen(Stadt s, Hausstufe stufe, int x, int z) {
        File vorlage = vorlage(stufe);
        if (vorlage != null) {
            try {
                Structure st = Bukkit.getStructureManager().loadStructure(vorlage);
                BlockVector g = st.getSize();
                if (g.getBlockX() > 13 || g.getBlockZ() > 13) {
                    log.warning(T.t("{0} ist {1} × {2} groß, das Grundstück nur 13 × 13.", vorlage.getName(), g.getBlockX(), g.getBlockZ()));
                }
                st.place(vorlageOrt(st, x, z), true, StructureRotation.NONE, Mirror.NONE, 0, 1f, new Random());
                return;
            } catch (IOException | RuntimeException e) {
                log.warning(T.t("{0} ließ sich nicht setzen, nehme das eingebaute Haus: {1}", vorlage.getName(), e.getMessage()));
            }
        }
        Bauplan plan = Fassade.plan(stufe);
        int c = plan.breite() / 2;
        plan.bauen(welt, x - c, StadtLayout.BODEN, z - c, Map.of("dach", s.dach(), "wand", s.wand()));
    }

    /** Bett, Regal, Truhe, Werkbank, Teppich, Topfpflanze und Laterne im Häuschen aus 0.2/0.3. */
    private static final String ALTE_MOEBEL = "HhSKCcoT";

    /** Ein Block einer Fassade: Weltposition und welches Material dort stehen sollte. */
    private record FassadenBlock(int x, int y, int z, Material material) {
    }

    /** Alle Blöcke, die eine Fassade belegt (eingebauter Plan oder Vorlage). */
    private List<FassadenBlock> fassadenBloecke(Stadt s, Hausstufe stufe, boolean altesHaus, int x, int z) {
        List<FassadenBlock> out = new ArrayList<>();
        File vorlage = vorlage(stufe);
        if (vorlage != null) {
            try {
                Structure st = Bukkit.getStructureManager().loadStructure(vorlage);
                Location o = vorlageOrt(st, x, z);
                if (!st.getPalettes().isEmpty()) {
                    for (org.bukkit.block.BlockState b : st.getPalettes().getFirst().getBlocks()) {
                        out.add(new FassadenBlock(o.getBlockX() + b.getX(), o.getBlockY() + b.getY(), o.getBlockZ() + b.getZ(), b.getType()));
                    }
                }
                return out;
            } catch (IOException | RuntimeException e) {
                log.warning(T.t("{0} ließ sich nicht lesen: {1}", vorlage.getName(), e.getMessage()));
            }
        }
        Bauplan plan = altesHaus ? Bauplan.haus() : Fassade.plan(stufe);
        Map<String, String> werte = Map.of("dach", s.dach(), "wand", s.wand());
        int c = plan.breite() / 2;
        for (int[] pos : plan.zellen()) {
            // Möbel im alten Häuschen gehören dem Spieler: nicht "erwartet", also wandern sie ins Lager
            if (altesHaus && ALTE_MOEBEL.indexOf(plan.zeichen(pos)) >= 0) continue;
            Material m = Bukkit.createBlockData(plan.block(plan.zeichen(pos), werte)).getMaterial();
            out.add(new FassadenBlock(x - c + pos[0], StadtLayout.BODEN + pos[1], z - c + pos[2], m));
        }
        return out;
    }

    /** Die Stellen, an denen in einer Stadt ihr Haus und das Bahnhofshäuschen stehen (für diese Fassade). */
    private record Eigenbau(Hausstufe stufe, boolean altesHaus, Set<Long> stellen) {
    }

    /** Je Stadt (Besitzer) einmal berechnet, bis sich die Fassade ändert. */
    private final Map<UUID, Eigenbau> eigenbau = new HashMap<>();

    /** Gehört der Block zum eigenen Haus von außen (auch zu Brunos Gerüst) oder zum Bahnhofshäuschen? */
    public boolean hausOderBahnhof(Stadt s, Block b) {
        int[] m = hausMitte(s);
        if (b.getType() == Material.SCAFFOLDING && Math.abs(b.getX() - m[0]) <= 7 && Math.abs(b.getZ() - m[1]) <= 7) return true;
        Eigenbau e = eigenbau.get(s.besitzer());
        if (e == null || e.stufe() != s.hausStufe() || e.altesHaus() != s.altesHaus()) {
            Set<Long> stellen = new HashSet<>();
            for (FassadenBlock f : fassadenBloecke(s, s.hausStufe(), s.altesHaus(), m[0], m[1])) {
                if (!f.material().isAir()) stellen.add(blockKey(f.x(), f.y(), f.z()));
            }
            Bauplan bahnhof = Bauplan.bahnhof();
            for (int[] c : bahnhof.zellen()) {
                if (bahnhof.zeichen(c) != '.') {
                    stellen.add(blockKey(s.zelle().mitteX() - 3 + c[0], StadtLayout.OBEN + c[1], s.zelle().mitteZ() + StadtLayout.GLEIS + 1 + c[2]));
                }
            }
            e = new Eigenbau(s.hausStufe(), s.altesHaus(), stellen);
            eigenbau.put(s.besitzer(), e);
        }
        return e.stellen().contains(blockKey(b.getX(), b.getY(), b.getZ()));
    }

    /**
     * Baut das Haus außen von einer Stufe zur nächsten um. Was der Spieler im Weg gebaut hat (auch
     * Möbel im alten Häuschen), kommt samt Kisteninhalt in {@code fund}. Nur im Hauptthread mit
     * geladenen Chunks ({@link #hausChunks(Stadt)}).
     */
    public void fassadeUmbauen(Stadt s, Hausstufe von, Hausstufe nach, List<ItemStack> fund) {
        int[] m = hausMitte(s);
        hauslichtAus(s, von, s.altesHaus());
        List<FassadenBlock> alt = fassadenBloecke(s, von, s.altesHaus(), m[0], m[1]);
        List<FassadenBlock> neu = fassadenBloecke(s, nach, false, m[0], m[1]);
        Map<Long, Material> erwartet = new HashMap<>();
        for (FassadenBlock b : alt) erwartet.put(blockKey(b.x(), b.y(), b.z()), b.material());
        Set<Long> gesehen = new HashSet<>();
        for (List<FassadenBlock> liste : List.of(alt, neu)) {
            for (FassadenBlock f : liste) {
                if (!gesehen.add(blockKey(f.x(), f.y(), f.z()))) continue;
                Block b = welt.getBlockAt(f.x(), f.y(), f.z());
                if (b.getType().isAir()) continue;
                if (b.getType() == Material.SCAFFOLDING || b.getType() == Material.LIGHT) {
                    b.setType(Material.AIR, false); // Brunos Gerüst oder Fensterlicht, kein Fundstück
                    continue;
                }
                Material soll = erwartet.get(blockKey(f.x(), f.y(), f.z()));
                if (f.y() <= StadtLayout.BODEN) {
                    if (b.getState(false) instanceof Container c && soll != b.getType()) Innenausbau.wegraeumen(b, fund);
                    continue;
                }
                if (soll != b.getType()) Innenausbau.wegraeumen(b, fund);
            }
        }
        for (FassadenBlock f : alt) {
            if (f.y() <= StadtLayout.BODEN) continue;
            Block b = welt.getBlockAt(f.x(), f.y(), f.z());
            if (b.getState(false) instanceof Container c) {
                // Kisten, die zum alten Haus gehörten (z. B. aus einer Vorlage): Inhalt retten
                for (ItemStack st : c.getInventory().getContents()) {
                    if (st != null && !st.isEmpty()) fund.add(st.clone());
                }
                c.getInventory().clear();
            }
            b.setType(Material.AIR, false);
        }
        fassadeBauen(s, nach, m[0], m[1]);
        // Baugerüst weg
        for (int y = StadtLayout.BODEN + 1; y <= StadtLayout.BODEN + 8; y++) {
            for (int x = m[0] - 7; x <= m[0] + 7; x++) {
                for (int z = m[1] - 7; z <= m[1] + 7; z++) {
                    Block b = welt.getBlockAt(x, y, z);
                    if (b.getType() == Material.SCAFFOLDING) b.setType(Material.AIR, false);
                }
            }
        }
    }

    /** Baugerüst an den vier Ecken des Hauses (nur wo Luft ist), solange Bruno baut. */
    public void geruestAufstellen(Stadt s) {
        int[] m = hausMitte(s);
        int r = s.hausStufe().breite() / 2 + 1;
        welt.getChunkAtAsync(m[0] >> 4, m[1] >> 4, true).thenRun(() -> hausChunks(s).thenAccept(c -> {
            int hoehe = s.hausStufe().zweiStockwerke() ? 7 : 4;
            for (int[] e : new int[][]{{-r, -r}, {r, -r}, {-r, r}, {r, r}}) {
                for (int y = 1; y <= hoehe; y++) {
                    Block b = welt.getBlockAt(m[0] + e[0], StadtLayout.BODEN + y, m[1] + e[1]);
                    if (!b.getType().isAir()) break;
                    b.setBlockData(Bukkit.createBlockData("minecraft:scaffolding[bottom=false,distance=0]"), false);
                }
            }
        }));
    }

    /** Baut die Innenräume (neu oder größer). Nur im Hauptthread mit geladenen Chunks. @return Stapel vor der Tür */
    public int innenraumBauen(Stadt s, Hausstufe nach, List<ItemStack> fund) {
        int[] m = hausMitte(s);
        int liegt = Innenausbau.bauen(welt, m[0], m[1], s.innenStufe(), nach, s.ausstattung(), s.wand(), fund);
        s.innenStufe(nach);
        return liegt;
    }

    private static long blockKey(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    // ---- Fensterlicht am eigenen Haus -------------------------------------------------------------

    /** Die Lichtstärken der Lampen, die im Haus gerade brennen (kommt von den Möbeln). */
    private Function<Stadt, List<Integer>> hauslampen = s -> List.of();
    /** Was zuletzt vor den Fenstern des eigenen Hauses gesetzt wurde, je Stadt (Besitzer). */
    private final Map<UUID, Fensterstand> fensterstand = new HashMap<>();
    /** Lichtquellen aus Minecraft in den Zimmern, je Stadt (alle 20 Sekunden neu gezählt). */
    private final Map<UUID, List<Integer>> minecraftLichter = new HashMap<>();

    private record Fensterstand(Hausstufe stufe, boolean altesHaus, List<int[]> stellen, int licht) {
    }

    public void hauslampen(Function<Stadt, List<Integer>> lampen) {
        this.hauslampen = lampen;
    }

    /**
     * Das Licht vor den Fenstern des eigenen Hauses: so hell, wie drinnen die Lampen brennen (siehe
     * {@link Fensterlicht}). Nach dem Schalten einer Lampe und regelmäßig, solange jemand in der Stadt
     * ist. Nur, wenn alle Chunks geladen sind (sonst beim nächsten Mal).
     */
    public void hauslichtPruefen(Stadt s) {
        if (welt == null || !s.gebaut()) return;
        Hausstufe stufe = s.hausStufe();
        boolean alt = s.altesHaus();
        List<Integer> lampen = new ArrayList<>(hauslampen.apply(s));
        lampen.addAll(minecraftLichter.getOrDefault(s.besitzer(), List.of()));
        int licht = Fensterlicht.stufe(lampen);
        Fensterstand vorher = fensterstand.get(s.besitzer());
        boolean gleicheFassade = vorher != null && vorher.stufe() == stufe && vorher.altesHaus() == alt;
        if (gleicheFassade && vorher.licht() == licht) return;
        List<int[]> stellen = gleicheFassade ? vorher.stellen() : fensterStellen(s, stufe, alt);
        for (int[] p : stellen) {
            if (!welt.isChunkLoaded(p[0] >> 4, p[2] >> 4)) return;
        }
        for (int[] p : stellen) licht(welt.getBlockAt(p[0], p[1], p[2]), licht);
        fensterstand.put(s.besitzer(), new Fensterstand(stufe, alt, stellen, licht));
    }

    /** Zählt Laternen, Kerzen und andere Lichter aus Minecraft in den Zimmern (nur mit geladenen Chunks). */
    private void minecraftLichterZaehlen(Stadt s) {
        Hausstufe innen = s.innenStufe();
        if (innen == null) {
            minecraftLichter.remove(s.besitzer());
            return;
        }
        int[] m = hausMitte(s);
        Raumplan.Box b = Raumplan.BEREICH;
        for (int cx = (m[0] + b.x1()) >> 4; cx <= (m[0] + b.x2()) >> 4; cx++) {
            for (int cz = (m[1] + b.z1()) >> 4; cz <= (m[1] + b.z2()) >> 4; cz++) {
                if (!welt.isChunkLoaded(cx, cz)) return;
            }
        }
        minecraftLichter.put(s.besitzer(), Hausrundgang.minecraftLichter(welt, m, Raumplan.fuer(innen)));
    }

    /** Vor dem Umbau der Fassade: kein Licht mehr vor den alten Fenstern. */
    private void hauslichtAus(Stadt s, Hausstufe stufe, boolean alt) {
        fensterstand.remove(s.besitzer());
        for (int[] p : fensterStellen(s, stufe, alt)) {
            Block b = welt.getBlockAt(p[0], p[1], p[2]);
            if (b.getType() == Material.LIGHT) b.setType(Material.AIR, false);
        }
    }

    /** Die Stellen vor den Fenstern einer Fassade (eingebauter Plan oder Vorlage), in der Welt. */
    private List<int[]> fensterStellen(Stadt s, Hausstufe stufe, boolean altesHaus) {
        int[] m = hausMitte(s);
        List<int[]> glas = new ArrayList<>();
        Set<Long> belegt = new HashSet<>();
        for (FassadenBlock b : fassadenBloecke(s, stufe, altesHaus, m[0], m[1])) {
            if (b.material().isAir()) continue;
            belegt.add(blockKey(b.x(), b.y(), b.z()));
            if (b.material().name().contains("GLASS")) glas.add(new int[]{b.x(), b.y(), b.z()});
        }
        return Fensterlicht.vorDenFenstern(glas, (x, y, z) -> belegt.contains(blockKey(x, y, z)), m[0], m[1]);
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
            Schild.schreiben(sign, Component.text(T.t("✿ Bahnhof ✿"), Schild.TITEL), Component.text(s.name(), Schild.TEXT),
                    Component.empty(), Component.text(T.t("Glocke = Abfahrt"), Schild.LEISE));
        }
    }

    /** Haus, Innenräume und Bahnhof, wie sie stehen sollen (für den {@link Wiederaufbau}). */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        List<Wiederaufbau.Bau> out = new ArrayList<>();
        int[] m = hausMitte(s);
        if (!s.altesHaus()) { // das Häuschen aus 0.2 zieht beim nächsten Besuch ohnehin um
            List<Wiederaufbau.Stelle> haus = new ArrayList<>();
            for (FassadenBlock f : fassadenBloecke(s, s.hausStufe(), false, m[0], m[1])) {
                if (Wiederaufbau.zaehlt(f.material())) haus.add(new Wiederaufbau.Stelle(f.x(), f.y(), f.z(), f.material()));
            }
            out.add(new Wiederaufbau.Bau(T.t("Haus"), haus, fehlt -> {
                fassadeBauen(s, s.hausStufe(), m[0], m[1]);
                fensterstand.remove(s.besitzer());
            }));
        }
        Hausstufe innen = s.innenStufe();
        if (innen != null) {
            out.add(new Wiederaufbau.Bau(T.t("Zimmer im Haus"), Innenausbau.huelle(m[0], m[1], innen, s.ausstattung(), s.wand()),
                    fehlt -> Innenausbau.flicken(welt, m[0], m[1], innen, s.ausstattung(), s.wand(), fehlt)));
        }
        out.add(new Wiederaufbau.Bau(T.t("Bahnhof"), Wiederaufbau.stellen(Bauplan.bahnhof(), s.zelle().mitteX() - 3, StadtLayout.OBEN,
                s.zelle().mitteZ() + StadtLayout.GLEIS + 1, Map.of()), fehlt -> bahnhofBauen(s)));
        return out;
    }

    /** Häuschen und Zimmer auf einem Grundstück, wie {@link #nachbarHausSetzen} sie baut. */
    public List<Wiederaufbau.Stelle> nachbarHausStellen(Stadt s, int grundstueck, Map<String, String> werte) {
        StadtLayout l = layout(s);
        StadtLayout.Punkt g = l.grundstuecke().get(grundstueck);
        int[] m = grundstueckMitte(s, grundstueck);
        List<Wiederaufbau.Stelle> out = Wiederaufbau.stellen(Bauplan.bewohnerHaus(), m[0] - 3, l.hoehe(g.x(), g.z()), m[1] - 3, werte);
        out.addAll(Wiederaufbau.stellen(Bauplan.nachbarZimmer(), m[0] + Nachbarzimmer.ecke(), Nachbarzimmer.Y,
                m[1] + Nachbarzimmer.ecke(), werte));
        return out;
    }

    /** Lädt den Bahnhof und beschriftet sein Schild neu. */
    private void schildErneuern(Stadt s) {
        welt.getChunkAtAsync((s.zelle().mitteX()) >> 4, (s.zelle().mitteZ() + StadtLayout.GLEIS + 5) >> 4, true)
                .thenAccept(c -> schild(s));
    }

    public boolean umbenennen(Stadt s, String name) {
        if (!Stadt.gueltigerName(name)) return false;
        s.name(name.trim().replaceAll("\\s+", " "));
        speichern();
        if (s.gebaut() && welt != null) schildErneuern(s);
        return true;
    }

    // ---- Reisen -------------------------------------------------------------------------------------

    /**
     * Bringt eine Spielerin oder einen Spieler in eine Stadt: vor die Haustür ({@code zurTuer}) oder mit dem
     * Zug an den Bahnhof. Bei der Ankunft erscheint der Titel, und die Weltgrenze passt sich an.
     */
    public CompletableFuture<Boolean> reisen(Player p, Stadt s, boolean zurTuer) {
        if (!aktiv()) return CompletableFuture.completedFuture(false);
        if (!s.gebaut()) {
            // Die Gründung ist noch nicht fertig: Gäste warten, die Gründer:in zieht jetzt richtig ein
            if (!s.besitzer().equals(p.getUniqueId())) p.sendActionBar(Component.text(T.t("Die Stadt wird vorbereitet …"), SANFT));
            else if (imBau.add(p.getUniqueId())) bauenUndEinziehen(p, s);
            return CompletableFuture.completedFuture(false);
        }
        Zugfahrt z = zug;
        if (!zurTuer && z != null) return z.fahren(p, welt, strecke(s), s.name(), bahnhof(s), () -> ankommen(p, s));
        return p.teleportAsync(zurTuer ? tuer(s) : bahnhof(s)).thenApply(ok -> {
            if (ok) ankommen(p, s);
            return ok;
        });
    }

    public void heim(Player p) {
        Stadt s = staedte.get(p.getUniqueId());
        if (s == null) {
            fehler(p, hindernis(p).orElseGet(() -> T.t("Du hast noch keine eigene Stadt. Mira am Bahnhof der Lindengasse hilft dir dabei!")));
            return;
        }
        // mit dem Zug an den eigenen Bahnhof (vor die Haustür geht es nur beim Beitreten und Hinauswerfen)
        reisen(p, s, false);
    }

    public void besuchen(Player p, Stadt s) {
        if (s.besitzer().equals(p.getUniqueId())) {
            reisen(p, s, false);
            return;
        }
        if (!s.darfBesuchen(p.getUniqueId()) && !p.hasPermission(ADMIN)) {
            fehler(p, T.t("{0} lässt gerade {1} nach {2}.", s.besitzerName(), s.tor() == Stadt.Tor.ZU ? T.t("niemanden") : T.t("nur Freunde"), s.name()));
            return;
        }
        reisen(p, s, false);
    }

    /** In die Lindengasse, die Mitte für alle (ist sie ausgeschaltet: zum Spawn der Hauptwelt). */
    public void inDieGasse(Player p) {
        java.util.function.Consumer<Player> gasse = zurGasse;
        if (gasse != null) gasse.accept(p);
        else p.teleportAsync(Bukkit.getWorlds().getFirst().getSpawnLocation());
    }

    /** Gibt es diese Stadt erst seit heute? Dann ist alles darin neu und keine eigene Nachricht wert. */
    public boolean heuteGegruendet(Stadt s) {
        return s.gegruendet().equals(heute.get());
    }

    /** Ist die Spielerin oder der Spieler gerade in dieser Stadt? */
    public boolean istDort(Player p, Stadt s) {
        Location l = p.getLocation();
        World w = welt;
        return w != null && w.equals(l.getWorld()) && Parzellen.zelleBei(l.getBlockX(), l.getBlockZ()).key() == s.zelle().key();
    }

    private void ankommen(Player p, Stadt s) {
        grenzeSetzen(p, s.zelle());
        boolean eigene = s.besitzer().equals(p.getUniqueId());
        Titel.zeigen(p, Title.title(Component.text(s.name(), AKZENT),
                Component.text(eigene ? T.t("Willkommen zu Hause!") : T.t("Die Stadt von {0}", s.besitzerName()), SANFT),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(2), Duration.ofMillis(800))));
        if (!eigene) {
            Player besitzer = Bukkit.getPlayer(s.besitzer());
            if (besitzer != null) {
                besitzer.sendMessage(Component.text(T.t("✿ {0} ist in {1} zu Besuch!", p.getName(), s.name()), AKZENT));
            }
        }
        angekommen(p, s);
    }

    /** Was in der Stadt geschieht, sobald jemand da ist (nach einer Reise oder beim Aufwachen). */
    private void angekommen(Player p, Stadt s) {
        // Einmal je Serverstart: Vielleicht ist seit dem Bau die Sprache eine andere
        if (beschriftet.add(s.besitzer())) schildErneuern(s);
        nachAnkunft.accept(p, s);
    }

    /** Das Reisemenü an der Bahnhofsglocke. */
    public void reiseMenue(Player p) {
        List<Stadt> ziele = staedte.values().stream()
                .filter(s -> !s.besitzer().equals(p.getUniqueId()) && s.darfBesuchen(p.getUniqueId()))
                .sorted(Comparator.comparing((Stadt s) -> Bukkit.getPlayer(s.besitzer()) == null)
                        .thenComparing(s -> s.name().toLowerCase(Locale.ROOT)))
                .limit(27).toList();
        // Die beiden großen Kacheln oben brauchen Platz: Darunter bleibt eine Reihe frei
        Liste l = Liste.von(ziele.size());
        Menue m = new Menue(l.reihen() + 1, T.t("Wohin soll die Reise gehen?"), "rowan");
        Stadt eigene = staedte.get(p.getUniqueId());
        boolean hatStadt = eigene != null;
        boolean daheim = hatStadt && istDort(p, eigene);
        java.util.function.Consumer<Player> gasse = zurGasse;
        // oben zwei Ziele: nach Hause und in die Lindengasse; darunter die Städte der anderen
        String heimText = !hatStadt ? hindernis(p).orElseGet(() -> T.t("Mira am Bahnhof der Lindengasse hilft dir, eine Stadt zu gründen"))
                : daheim ? T.t("Du bist schon da.") : T.t("Mit dem Zug zu deinem Bahnhof");
        m.set(WAHL, gasse == null ? 4 : 2, items.icon("haus", Component.text(T.t("Nach Hause"), AKZENT), List.of(Component.text(heimText, SANFT))), e -> {
            p.closeInventory();
            if (!daheim) heim(p); // ohne Stadt sagt heim, woran es liegt
        });
        m.set(gasse == null ? 1 : 4, items.icon("fahrkarte", Component.text(T.t("Reiseziele"), AKZENT), List.of(
                Component.text(T.t("Darunter alle Städte,"), SANFT),
                Component.text(T.t("deren Tor für dich offen steht."), SANFT))));
        if (gasse != null) {
            boolean schonDa = p.getWorld().getName().equals(dev.pfotenhain.PfotenhainConfig.GASSE_WELT);
            m.set(WAHL, 6, items.icon("lindengasse", Component.text(T.t("In die Lindengasse"), AKZENT), List.of(
                    Component.text(T.t("Die Mitte für alle:"), SANFT),
                    Component.text(T.t("Laden, Museum, Post, Café und mehr"), SANFT),
                    Component.text(schonDa ? T.t("Du bist schon da.") : T.t("Abfahrt sofort"), SANFT))), e -> {
                p.closeInventory();
                if (!schonDa) gasse.accept(p);
            });
        }
        for (int i = 0; i < ziele.size(); i++) {
            Stadt s = ziele.get(i);
            boolean online = Bukkit.getPlayer(s.besitzer()) != null;
            m.set(9 + l.feld(i), items.icon("haus", Component.text(s.name(), AKZENT), List.of(
                    Component.text(T.t("Stadt von {0}", s.besitzerName()), SANFT),
                    Component.text(online ? T.t("● gerade da") : T.t("○ nicht da"), online ? TextColor.color(0x6FB04A) : SANFT),
                    Component.text(s.istFreund(p.getUniqueId()) ? T.t("Ihr seid befreundet") : T.t("Tor offen"), SANFT))), e -> {
                p.closeInventory();
                besuchen(p, s);
            });
        }
        if (ziele.isEmpty()) {
            m.set(SYMBOL, 9 + Liste.HINWEIS, items.icon("unbekannt", Component.text(T.t("Noch keine Reiseziele"), SANFT), List.of(
                    Component.text(T.t("Freunde trägst du im Rathaus ein,"), SANFT),
                    Component.text(T.t("dort öffnest du auch dein Stadttor."), SANFT))));
        }
        m.set(9 + l.unten() + 4, items.icon("knopf_nein", Component.text(T.t("Hierbleiben"), SANFT), List.of()), e -> p.closeInventory());
        m.oeffnen(p);
    }

    // ---- Ereignisse ---------------------------------------------------------------------------------

    /**
     * Wer eine Stadt hat, wacht vor der eigenen Haustür auf. Wer noch keine hat, beginnt am Bahnhof der
     * Lindengasse, wo Mira wartet: ganz neue Spieler immer, alle anderen wie bei heim-beim-beitreten.
     */
    @EventHandler
    public void onSpawn(AsyncPlayerSpawnLocationEvent e) {
        UUID id = e.getConnection().getProfile().getId();
        Stadt s = id == null ? null : staedte.get(id);
        if (s != null && s.gebaut()) {
            if (heimBeimBeitreten && welt != null && generator != null) e.setSpawnLocation(tuer(s));
            return;
        }
        if (!heimBeimBeitreten && !e.isNewPlayer()) return;
        Location a = gassenAnkunft.get();
        if (a != null && a.getWorld() != null) e.setSpawnLocation(a);
    }

    /**
     * Wer in einer Stadt aufwacht, ist dort auch angekommen, nur ohne Zug und Titel: So bekommen Städte von
     * vor 1.1 gleich ihr Rathaus und ihre Obstwiese, und Bruno sagt, was über Nacht fertig geworden ist.
     */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Stadt s = staedte.get(p.getUniqueId());
        if (s != null && !s.besitzerName().equals(p.getName())) {
            s.besitzerName(p.getName());
            speichern();
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) stadtBei(p.getLocation()).filter(Stadt::gebaut).ifPresent(hier -> angekommen(p, hier));
        }, 60L);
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
        baumodus.remove(e.getPlayer().getUniqueId());
    }

    /** Die Abfahrtsglocke am Bahnhof (jeder Stadt und der Lindengasse) öffnet das Reisemenü. */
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
        if (gassenGlocke.test(l)) return true;
        if (istStadtwelt(l.getWorld())) {
            Parzellen.Zelle z = Parzellen.zelleBei(l.getBlockX(), l.getBlockZ());
            double dx = l.getX() - z.mitteX();
            double dz = l.getZ() - (z.mitteZ() + StadtLayout.GLEIS + 3);
            return Math.abs(dx) <= 8 && Math.abs(dz) <= 6;
        }
        return false;
    }

    /** Alle halbe Sekunde: Weltgrenze pro Spieler und kein Herumstreunen außerhalb der Städte. */
    @Override
    public void run() {
        World w = welt;
        if (w == null || generator == null) return;
        Set<Stadt> besucht = ++laeufe % LICHT_ALLE == 0 ? new HashSet<>() : null;
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            Parzellen.Zelle z = Parzellen.zelleBei(l.getBlockX(), l.getBlockZ());
            Long gesetzt = grenze.get(p.getUniqueId());
            if (gesetzt == null || gesetzt != z.key()) grenzeSetzen(p, z);
            if (besucht != null && nachZelle.get(z.key()) != null) besucht.add(nachZelle.get(z.key()));
            if (p.hasPermission(ADMIN) || imBau.contains(p.getUniqueId())) continue;
            Stadt s = nachZelle.get(z.key());
            if (s == null || !s.darfBesuchen(p.getUniqueId())) {
                if (s != null) fehler(p, T.t("Das Tor von {0} ist jetzt zu.", s.name()));
                rauswerfen(p);
                continue;
            }
            double lx = l.getX() - z.mitteX() - 0.5;
            double lz = l.getZ() - z.mitteZ() - 0.5;
            if (Math.abs(lx) > StadtLayout.GRENZE + 2 || Math.abs(lz) > StadtLayout.GRENZE + 2 || l.getY() < -10) {
                p.teleportAsync(bahnhof(s));
            }
        }
        if (besucht != null) {
            boolean zaehlen = laeufe % (2L * LICHT_ALLE) == 0;
            for (Stadt s : besucht) {
                if (zaehlen || !minecraftLichter.containsKey(s.besitzer())) minecraftLichterZaehlen(s);
                hauslichtPruefen(s);
            }
        }
    }

    /** Wie oft {@link #run()} lief; alle {@link #LICHT_ALLE} Läufe (zehn Sekunden) wird das Fensterlicht abgeglichen. */
    private long laeufe;
    private static final int LICHT_ALLE = 20;

    private void rauswerfen(Player p) {
        Stadt eigene = staedte.get(p.getUniqueId());
        if (eigene != null && eigene.gebaut()) reisen(p, eigene, true);
        else inDieGasse(p);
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
        gestoppt = true;
    }

    /** Wird gerade eine Stadt gegründet? */
    public boolean arbeitet() {
        return !imBau.isEmpty();
    }

    private static void fehler(Player p, String text) {
        p.sendMessage(Component.text(text, TextColor.color(0xD0605A)));
    }
}
