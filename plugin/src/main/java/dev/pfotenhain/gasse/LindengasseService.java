package dev.pfotenhain.gasse;

import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.ort.Place;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtBiome;
import dev.pfotenhain.stadt.StadtService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Die Lindengasse, die gemeinsame Einkaufsstraße aller Spieler: eine eigene Welt, die der
 * {@link LindengasseGenerator} erzeugt. Dieser Dienst baut die Häuser aus {@code lindengasse.yml},
 * beschriftet die Schilder, stellt die Figuren an ihre Plätze und bringt Spieler hin.
 *
 * <p>Gebaut wird beim Start, aber nur, was sich geändert hat: Zu jedem Haus steht in
 * {@code lindengasse-stand.yml}, mit welchem Plan es gebaut wurde. Ändert sich der Plan, wird der
 * Bauplatz geräumt und das Haus neu gebaut.</p>
 */
public final class LindengasseService implements Listener, Runnable {

    public static final String WELT = PfotenhainConfig.GASSE_WELT;
    /** Wird erhöht, wenn sich das Bauen selbst ändert; dann entstehen alle Häuser neu. */
    static final int BAU_FASSUNG = 1;
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor SCHRIFT_DUNKEL = TextColor.color(0x3B2A1A);
    private static final TextColor SCHRIFT_HELL = TextColor.color(0xF3E6CC);
    private static final PlainTextComponentSerializer TEXT = PlainTextComponentSerializer.plainText();

    private final Plugin plugin;
    private final Logger log;
    private final File plaene;
    private final File standDatei;
    private final boolean aktiv;
    private final boolean automatisch;
    private Gassenplan plan = Gassenplan.leer();
    private YamlConfiguration stand = new YamlConfiguration();
    private volatile World welt;
    private StadtBiome biome;
    private final Map<String, BlockData> daten = new HashMap<>();
    private CompletableFuture<Integer> bau = CompletableFuture.completedFuture(0);
    /** Schilder, deren Text ein anderer Dienst liefert (Schwarzes Brett, Karte im Café …): "haus/zeichen". */
    private final Map<String, Supplier<List<String>>> aushaenge = new LinkedHashMap<>();
    private long takt;
    /** Uhr des Servers (Zeitzone aus zeit.zeitzone); Zaras Tage und Elios Mittagsschlaf richten sich danach. */
    private Supplier<ZonedDateTime> jetzt = ZonedDateTime::now;
    private String wanderFigur = "";
    private String schlafFigur = "";
    private volatile boolean wanderDa = true;
    private volatile boolean schlaeft;
    private Supplier<List<String>> tageskarte = () -> null;

    public LindengasseService(Plugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.plaene = new File(plugin.getDataFolder(), "lindengasse.yml");
        this.standDatei = new File(plugin.getDataFolder(), "lindengasse-stand.yml");
        aktiv = plugin.getConfig().getBoolean("lindengasse.aktiv", true);
        automatisch = plugin.getConfig().getBoolean("lindengasse.automatisch-bauen", true);
        laden();
    }

    // ---- Pläne ------------------------------------------------------------------------------------

    /** Liest die Pläne (aus dem Datenordner, sonst die mitgelieferten). */
    private void laden() {
        YamlConfiguration y;
        if (plaene.isFile()) {
            y = YamlConfiguration.loadConfiguration(plaene);
        } else {
            y = new YamlConfiguration();
            try (InputStream in = plugin.getResource("lindengasse.yml")) {
                if (in != null) y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                log.warning("lindengasse.yml: " + e.getMessage());
            }
        }
        List<String> probleme = new ArrayList<>();
        plan = Gassenplan.laden(y, probleme);
        for (String p : probleme) log.warning("lindengasse.yml: " + p);
        stand = YamlConfiguration.loadConfiguration(standDatei);
        wanderFigur = plan.haus(Anwesenheit.WAGEN).map(Gassenplan.Haus::figur).orElse("");
        schlafFigur = plan.haus(Anwesenheit.CAFE).map(Gassenplan.Haus::figur).orElse("");
        aushang(Anwesenheit.WAGEN, '1', () -> Anwesenheit.wagenSchild(spieltag()));
        aushang("brett", '2', () -> Anwesenheit.brettZara(spieltag()));
        aushang(Anwesenheit.CAFE, '1', () -> schlaeft ? List.of("Pssst!", "Mittagsschlaf", "bis halb drei", "") : tageskarte.get());
    }

    /** Was auf der Tafel vor dem Café steht, solange dort niemand döst (leer: der Text aus dem Bauplan). */
    public void tageskarte(Supplier<List<String>> text) {
        this.tageskarte = text == null ? () -> null : text;
    }

    // ---- Wer ist da? ------------------------------------------------------------------------------

    /** Setzt die Uhr des Servers (für alle gleich). */
    public void uhr(Supplier<ZonedDateTime> uhr) {
        this.jetzt = uhr;
        zeitPruefen();
    }

    /** Der heutige Spieltag nach der Uhr des Servers (beginnt um 5 Uhr). */
    public LocalDate spieltag() {
        return dev.pfotenhain.zeit.GameClock.gameDay(jetzt.get());
    }

    private void zeitPruefen() {
        ZonedDateTime t = jetzt.get();
        wanderDa = Anwesenheit.zaraDa(dev.pfotenhain.zeit.GameClock.gameDay(t));
        schlaeft = Anwesenheit.elioDoest(t.toLocalTime());
    }

    /** Ist die Figur heute in der Gasse? (Die Händlerin am Wagen nur an ihren zwei Tagen.) */
    public boolean da(String npcId) {
        return !aktiv() || !npcId.equals(wanderFigur) || wanderDa;
    }

    /** Döst die Figur gerade? (Die Figur im Café beim Mittagsschlaf.) */
    public boolean doest(String npcId) {
        return aktiv() && npcId.equals(schlafFigur) && schlaeft;
    }

    public Gassenplan plan() {
        return plan;
    }

    /** Die festen Plätze der Figuren: am @ ihres Hauses, Blick zur Gasse. */
    public Map<String, NpcDefinition.NpcPosition> figuren() {
        Map<String, NpcDefinition.NpcPosition> out = new LinkedHashMap<>();
        if (!aktiv) return out;
        for (Gassenplan.Haus h : plan.alle()) {
            if (h.figur().isEmpty()) continue;
            for (Gassenplan.Stelle s : Gassenplan.finde(h, Gassenplan.FIGUR)) {
                out.put(h.figur(), new NpcDefinition.NpcPosition(WELT, s.x() + 0.5, s.y(), s.z() + 0.5, Gassenplan.blick(h)));
            }
        }
        return out;
    }

    /**
     * Orte mit eigener Musik und eigenem Ambiente: tagsüber das Stück „Lindengasse“ auf der Gasse, im
     * Café knistert der Kamin (und es läuft das Stundenstück).
     */
    public static List<Place> orte() {
        List<Place> out = new ArrayList<>();
        int y1 = LindengasseLayout.BODEN - 8;
        int y2 = LindengasseLayout.BODEN + 40;
        out.add(new Place("lindengasse", WELT, LindengasseLayout.GLEIS - 6, y1, -LindengasseLayout.KERN_Z,
                LindengasseLayout.WIESE_X + 30, y2, LindengasseLayout.KERN_Z, "lindengasse", "", null, 7, 21));
        LindengasseLayout.platz("cafe").ifPresent(p -> {
            int[] f = p.flaeche();
            // das Haus ist der hintere Teil des Platzes, vorn liegt die Terrasse
            out.add(new Place("lindengasse_cafe", WELT, f[0] + 1, LindengasseLayout.BODEN, f[1] + 1, f[2] - 1,
                    LindengasseLayout.BODEN + 9, f[1] + 9, "", "kamin", null, 0, 24));
        });
        return out;
    }

    // ---- Welt -------------------------------------------------------------------------------------

    /** Legt die Welt an oder lädt sie und baut, was sich geändert hat. */
    public void start(String biomHeute) {
        if (!aktiv) {
            log.info("Die Lindengasse ist ausgeschaltet (lindengasse.aktiv: false).");
            return;
        }
        World w = Bukkit.getWorld(WELT);
        if (w != null && w.getGenerator() instanceof LindengasseGenerator g) {
            biome = g.biome();
        } else {
            biome = new StadtBiome(StadtService.biom(biomHeute), StadtService.alleBiome());
            LindengasseGenerator generator = new LindengasseGenerator(biome, log);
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
            log.severe("Die Welt der Lindengasse (" + WELT + ") konnte nicht angelegt werden.");
            return;
        }
        biome.setzen(StadtService.biom(biomHeute));
        StadtService.regeln(w);
        WorldBorder b = w.getWorldBorder();
        b.setCenter(0.5, 0.5);
        b.setSize(2 * LindengasseLayout.GRENZE + 1);
        b.setWarningDistance(0);
        b.setDamageAmount(0);
        w.setSpawnLocation(ankunft(w));
        vorbereiten();
        if (automatisch) bau = bauen(null, false);
    }

    /** Erzeugt alle BlockData der Pläne vorab (Hauptthread); Unbekanntes wird zu Luft. */
    private void vorbereiten() {
        List<String> kaputt = new ArrayList<>();
        for (String id : plan.alleBloecke()) {
            try {
                daten.put(id, Bukkit.createBlockData(id));
            } catch (IllegalArgumentException e) {
                kaputt.add(id);
                daten.put(id, Material.AIR.createBlockData());
            }
        }
        if (!kaputt.isEmpty()) log.severe("lindengasse.yml: Diese Blöcke kennt Minecraft nicht (werden Luft): " + kaputt);
    }

    /** Neue Jahreszeit: neue Chunks entstehen gleich im richtigen Biom. */
    public void jahreszeit(String biomId) {
        if (biome != null) biome.setzen(StadtService.biom(biomId));
    }

    public boolean aktiv() {
        return aktiv && welt != null;
    }

    public World welt() {
        return welt;
    }

    public boolean istGasse(World w) {
        World g = welt;
        return w != null && g != null && w.getUID().equals(g.getUID());
    }

    /** Ankunft vor dem Bahnhof, Blick die Gasse entlang. */
    public Location ankunft() {
        return ankunft(welt);
    }

    private static Location ankunft(World w) {
        double[] a = LindengasseLayout.ankunft();
        return new Location(w, a[0], a[1], a[2], (float) a[3], 0f);
    }

    // ---- Bauen ------------------------------------------------------------------------------------

    /** Ist der Bau beim Start (oder der letzte Neubau) fertig? */
    public boolean fertig() {
        return bau.isDone();
    }

    /**
     * Baut Häuser: alle mit geändertem Plan, mit {@code erzwingen} auch die übrigen. {@code nur}
     * beschränkt auf ein Haus (oder null für alle). Ergebnis: Zahl der gebauten Häuser (Hauptthread).
     */
    public CompletableFuture<Integer> bauen(String nur, boolean erzwingen) {
        if (welt == null) return CompletableFuture.completedFuture(0);
        List<Gassenplan.Haus> liste = new ArrayList<>();
        for (Gassenplan.Haus h : plan.alle()) {
            if (nur != null && !nur.equals(h.id())) continue;
            if (erzwingen || !fingerabdruck(h).equals(stand.getString("haeuser." + h.id(), ""))) liste.add(h);
        }
        if (liste.isEmpty()) return CompletableFuture.completedFuture(0);
        log.info("Lindengasse: baue " + liste.size() + (liste.size() == 1 ? " Haus" : " Häuser") + " …");
        CompletableFuture<Integer> kette = bau.handle((n, fehler) -> 0);
        for (Gassenplan.Haus h : liste) kette = kette.thenCompose(n -> hausBauen(h).thenApply(v -> n + 1));
        CompletableFuture<Integer> neu = kette.whenComplete((n, fehler) -> {
            if (fehler != null) log.severe("Lindengasse: Bauen fehlgeschlagen: " + fehler);
            else log.info("Lindengasse: " + n + (n == 1 ? " Haus" : " Häuser") + " gebaut.");
            speichern();
        });
        bau = neu;
        return neu;
    }

    private CompletableFuture<Void> hausBauen(Gassenplan.Haus h) {
        World w = welt;
        int[] f = Gassenplan.platz(h).flaeche();
        Set<Long> chunks = new HashSet<>();
        for (int x = f[0]; x <= f[2] + 15; x += 16) {
            for (int z = f[1]; z <= f[3] + 15; z += 16) chunks.add(chunkKey(Math.min(x, f[2]), Math.min(z, f[3])));
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(w.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenRunAsync(() -> {
            List<Chunk> geladen = laden.stream().map(CompletableFuture::join).toList();
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            try {
                if (stand.contains("haeuser." + h.id())) raeumen(w, f);
                setzen(w, h);
                schilder(w, h);
                stand.set("haeuser." + h.id(), fingerabdruck(h));
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    private static long chunkKey(int blockX, int blockZ) {
        return ((long) (blockX >> 4) << 32) | ((blockZ >> 4) & 0xFFFFFFFFL);
    }

    /** Räumt einen Bauplatz: alles über dem Boden weg, Boden und Deko wie im Lageplan. */
    private void raeumen(World w, int[] f) {
        LindengasseLayout l = LindengasseLayout.get();
        BlockData luft = Material.AIR.createBlockData();
        int oben = LindengasseLayout.BODEN + Gassenplan.MAX_HOEHE + 2;
        for (int x = f[0]; x <= f[2]; x++) {
            for (int z = f[1]; z <= f[3]; z++) {
                int h = l.hoehe(x, z);
                for (int y = oben; y > h; y--) {
                    Block b = w.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) b.setBlockData(luft, false);
                }
                for (int y = h - 3; y < h; y++) w.getBlockAt(x, y, z).setBlockData(daten(l.unter(x, z)), false);
                w.getBlockAt(x, h, z).setBlockData(daten(l.oben(x, z)), false);
                int wasser = l.wasser(x, z);
                for (int y = h + 1; y <= wasser; y++) w.getBlockAt(x, y, z).setBlockData(daten("minecraft:water"), true);
                for (LindengasseLayout.Stueck s : l.stuecke(x, z)) w.getBlockAt(x, s.y(), z).setBlockData(daten(s.block()), false);
            }
        }
    }

    /** Setzt den gedrehten Plan; Wasser zuletzt und mit Physik, damit es fließt. */
    private void setzen(World w, Gassenplan.Haus h) {
        Bauplan g = Gassenplan.gedreht(h);
        Gassenplan.Stelle e = Gassenplan.ecke(h);
        BlockData luft = Material.AIR.createBlockData();
        List<Block> wasser = new ArrayList<>();
        List<BlockData> wasserDaten = new ArrayList<>();
        for (int[] pos : g.zellen()) {
            BlockData d = daten(g.block(g.zeichen(pos), h.werte()));
            Block b = w.getBlockAt(e.x() + pos[0], e.y() + pos[1], e.z() + pos[2]);
            if (d.getMaterial() == Material.WATER) {
                b.setBlockData(luft, false);
                wasser.add(b);
                wasserDaten.add(d);
            } else {
                b.setBlockData(d, false);
            }
        }
        for (int i = 0; i < wasser.size(); i++) wasser.get(i).setBlockData(wasserDaten.get(i), true);
    }

    private BlockData daten(String id) {
        return daten.computeIfAbsent(id, k -> {
            try {
                return Bukkit.createBlockData(k);
            } catch (IllegalArgumentException e) {
                return Material.AIR.createBlockData();
            }
        });
    }

    /** Beschriftet alle Schilder eines Hauses (Aushänge mit ihrem aktuellen Text). */
    private void schilder(World w, Gassenplan.Haus h) {
        Bauplan g = Gassenplan.gedreht(h);
        Gassenplan.Stelle e = Gassenplan.ecke(h);
        for (Map.Entry<Character, List<String>> s : h.schilder().entrySet()) {
            List<String> zeilen = text(h.id(), s.getKey()).orElse(s.getValue());
            for (int[] pos : g.finde(s.getKey())) {
                Block b = w.getBlockAt(e.x() + pos[0], e.y() + pos[1], e.z() + pos[2]);
                if (b.getState(false) instanceof Sign) beschriften(b, zeilen);
            }
        }
    }

    private Optional<List<String>> text(String haus, char zeichen) {
        Supplier<List<String>> s = aushaenge.get(haus + "/" + zeichen);
        if (s == null) return Optional.empty();
        try {
            return Optional.ofNullable(s.get());
        } catch (RuntimeException ex) {
            log.warning("Lindengasse: Aushang " + haus + "/" + zeichen + ": " + ex);
            return Optional.empty();
        }
    }

    /** Schreibt bis zu vier Zeilen auf beide Seiten, gewachst (Spieler können es nicht ändern). */
    private static void beschriften(Block b, List<String> zeilen) {
        if (!(b.getState() instanceof Sign sign)) return;
        boolean dunkel = dunklesHolz(b.getType());
        TextColor farbe = dunkel ? SCHRIFT_HELL : SCHRIFT_DUNKEL;
        for (Side seite : Side.values()) {
            SignSide ss = sign.getSide(seite);
            for (int i = 0; i < 4; i++) {
                String z = i < zeilen.size() ? zeilen.get(i) : "";
                ss.line(i, z.isEmpty() ? Component.empty() : Component.text(z, farbe));
            }
            ss.setGlowingText(dunkel);
        }
        sign.setWaxed(true);
        sign.update(true, false);
    }

    /** Auf dunklem Holz ist helle Schrift besser zu lesen. */
    static boolean dunklesHolz(Material m) {
        String n = m.name();
        return n.startsWith("DARK_OAK_") || n.startsWith("CRIMSON_") || n.startsWith("SPRUCE_");
    }

    /** Steht auf dem Schild schon genau dieser Text? */
    private static boolean gleich(Sign sign, List<String> zeilen) {
        SignSide ss = sign.getSide(Side.FRONT);
        for (int i = 0; i < 4; i++) {
            String soll = i < zeilen.size() ? zeilen.get(i) : "";
            if (!TEXT.serialize(ss.line(i)).equals(soll)) return false;
        }
        return true;
    }

    /**
     * Ein Schild, dessen Text ein anderer Dienst liefert. Das Zeichen muss im Plan des Hauses ein
     * Schild sein; der Text wird alle paar Sekunden aufgefrischt (nur in geladenen Chunks).
     */
    public void aushang(String haus, char zeichen, Supplier<List<String>> text) {
        aushaenge.put(haus + "/" + zeichen, text);
    }

    /** Fingerabdruck eines Hauses: Platz, gedrehter Plan mit eingesetzten Werten und die Schilder. */
    static String fingerabdruck(Gassenplan.Haus h) {
        StringBuilder sb = new StringBuilder();
        sb.append(BAU_FASSUNG).append('|').append(Gassenplan.platz(h)).append('|');
        Bauplan g = Gassenplan.gedreht(h);
        for (Map.Entry<Character, String> e : new TreeMap<>(g.palette()).entrySet()) {
            sb.append(e.getKey()).append('=').append(g.block(e.getKey(), h.werte())).append(';');
        }
        sb.append('|');
        for (int y = 0; y < g.hoehe(); y++) {
            for (int z = 0; z < g.tiefe(); z++) {
                for (int x = 0; x < g.breite(); x++) sb.append(g.zeichen(x, y, z));
                sb.append('/');
            }
        }
        sb.append('|');
        for (Map.Entry<Character, List<String>> e : new TreeMap<>(h.schilder()).entrySet()) {
            sb.append(e.getKey()).append('=').append(String.join("\n", e.getValue())).append(';');
        }
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(sb.toString().hashCode());
        }
    }

    private void speichern() {
        try {
            stand.options().setHeader(List.of("Welches Haus der Lindengasse mit welchem Plan gebaut ist (vom Plugin verwaltet).",
                    "Einen Eintrag löschen = das Haus beim nächsten Start neu bauen."));
            stand.save(standDatei);
        } catch (IOException e) {
            log.warning("Lindengasse: " + standDatei.getName() + " nicht gespeichert: " + e.getMessage());
        }
    }

    /** Für den Admin-Befehl: alle Häuser mit Stand. */
    public List<String> uebersicht() {
        List<String> out = new ArrayList<>();
        for (Gassenplan.Haus h : plan.alle()) {
            boolean aktuell = fingerabdruck(h).equals(stand.getString("haeuser." + h.id(), ""));
            out.add(h.id() + " – " + h.name() + (h.figur().isEmpty() ? "" : " (" + h.figur() + ")")
                    + (aktuell ? "" : stand.contains("haeuser." + h.id()) ? " – Plan geändert" : " – noch nicht gebaut"));
        }
        return out;
    }

    public Collection<String> hausIds() {
        return plan.alle().stream().map(Gassenplan.Haus::id).toList();
    }

    // ---- Reisen -----------------------------------------------------------------------------------

    /** Bringt einen Spieler vor den Bahnhof (wartet, falls die Häuser gerade entstehen). */
    public void reisen(Player p) {
        if (!aktiv()) {
            p.sendMessage(Component.text("Die Lindengasse ist auf diesem Server geschlossen.", TextColor.color(0xD0605A)));
            return;
        }
        if (!bau.isDone()) p.sendActionBar(Component.text("Die Lindengasse wird gerade aufgebaut …", SANFT));
        bau.handle((n, fehler) -> null).thenCompose(v -> p.teleportAsync(ankunft())).thenAccept(ok -> {
            if (ok) p.showTitle(Title.title(Component.text("Lindengasse", AKZENT), Component.text("Die Einkaufsstraße für alle", SANFT),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(2), Duration.ofMillis(800))));
        });
    }

    /** Ist das die Abfahrtsglocke am Bahnhof der Lindengasse? */
    public boolean istGlocke(Location l) {
        if (l == null || !istGasse(l.getWorld())) return false;
        return plan.haus("bahnhof").map(h -> Gassenplan.bloecke(h, "minecraft:bell").stream()
                .anyMatch(s -> s.x() == l.getBlockX() && s.y() == l.getBlockY() && s.z() == l.getBlockZ())).orElse(false);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        if (istGasse(e.getPlayer().getWorld()) && !e.isBedSpawn() && !e.isAnchorSpawn()) e.setRespawnLocation(ankunft());
    }

    /** Jede Sekunde: Wer aus der Welt fällt, steht wieder am Bahnhof; alle fünf Sekunden die Aushänge. */
    @Override
    public void run() {
        World w = welt;
        if (w == null) return;
        zeitPruefen();
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            boolean weg = Math.abs(l.getX() - 0.5) > LindengasseLayout.GRENZE + 4 || Math.abs(l.getZ() - 0.5) > LindengasseLayout.GRENZE + 4;
            if (l.getY() < LindengasseLayout.BODEN - 24 || weg) p.teleportAsync(ankunft());
        }
        if (++takt % 5 != 0 || !bau.isDone()) return;
        for (Map.Entry<String, Supplier<List<String>>> a : aushaenge.entrySet()) {
            String[] teil = a.getKey().split("/", 2);
            Optional<Gassenplan.Haus> h = plan.haus(teil[0]);
            if (h.isEmpty()) continue;
            char zeichen = teil[1].charAt(0);
            List<String> zeilen = text(teil[0], zeichen).orElse(h.get().schilder().getOrDefault(zeichen, List.of()));
            for (Gassenplan.Stelle s : Gassenplan.finde(h.get(), zeichen)) {
                if (!w.isChunkLoaded(s.x() >> 4, s.z() >> 4)) continue;
                Block b = w.getBlockAt(s.x(), s.y(), s.z());
                if (b.getState(false) instanceof Sign sign && !gleich(sign, zeilen)) beschriften(b, zeilen);
            }
        }
    }

    public void stop() {
        if (bau.isDone()) speichern();
    }
}
