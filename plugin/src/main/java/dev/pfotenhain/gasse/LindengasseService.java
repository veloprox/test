package dev.pfotenhain.gasse;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.sprache.Uebersetzung;
import dev.pfotenhain.PfotenhainConfig;
import dev.pfotenhain.inhalt.Inhalte;
import dev.pfotenhain.npc.NpcDefinition;
import dev.pfotenhain.musik.AmbienceDirector;
import dev.pfotenhain.ort.Place;
import dev.pfotenhain.stadt.Baumfaeller;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.stadt.StadtBiome;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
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
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.Wall;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.configuration.ConfigurationSection;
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
import java.time.DayOfWeek;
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
    static final int BAU_FASSUNG = 2;
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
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
    /** Nach dem Neuladen baut die neue Fassung weiter, diese hier hört auf. */
    private volatile boolean gestoppt;
    /** Der Dampfzug, mit dem man an den Bahnsteig fährt (null: direkt vor den Bahnhof). */
    private dev.pfotenhain.reise.Zugfahrt zug;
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
        YamlConfiguration y = plaene.isFile() ? Inhalte.laden(plaene) : new YamlConfiguration();
        if (y.getKeys(false).isEmpty()) {
            if (plaene.isFile()) log.warning(T.t("{0} ist leer oder kaputt, nehme die eingebaute Fassung.", plaene.getName()));
            try (InputStream in = plugin.getResource("lindengasse.yml")) {
                if (in != null) y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                log.warning(T.t("lindengasse.yml: {0}", e.getMessage()));
            }
        }
        List<String> probleme = new ArrayList<>();
        plan = Gassenplan.laden(Uebersetzung.anwenden(plugin, "lindengasse.yml", y), probleme);
        for (String p : probleme) log.warning(T.t("lindengasse.yml: {0}", p));
        stand = Standdatei.lesen(standDatei, log);
        wanderFigur = plan.haus(Anwesenheit.WAGEN).map(Gassenplan.Haus::figur).orElse("");
        schlafFigur = plan.haus(Anwesenheit.CAFE).map(Gassenplan.Haus::figur).orElse("");
        aushang(Anwesenheit.WAGEN, '1', () -> Anwesenheit.wagenSchild(spieltag()));
        aushang("brett", '2', () -> Anwesenheit.brettZara(spieltag()));
        aushang(Anwesenheit.CAFE, '1', () -> schlaeft ? List.of(T.t("Pssst!"), T.t("Mittagsschlaf"), T.t("bis halb drei"), "") : tageskarte.get());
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

    /** Die festen Plätze der Figuren: an ihrem Zeichen im Plan (@, &, …), Blick zur Gasse. */
    public Map<String, NpcDefinition.NpcPosition> figuren() {
        Map<String, NpcDefinition.NpcPosition> out = new LinkedHashMap<>();
        if (!aktiv) return out;
        for (Gassenplan.Haus h : plan.alle()) {
            for (Map.Entry<Character, String> f : h.figuren().entrySet()) {
                for (Gassenplan.Stelle s : Gassenplan.finde(h, f.getKey())) {
                    out.put(f.getValue(), new NpcDefinition.NpcPosition(WELT, s.x() + 0.5, s.y(), s.z() + 0.5, Gassenplan.blick(h)));
                }
            }
        }
        return out;
    }

    /** Die Ausstellungswände aus den Plänen (das Museum der Lindengasse), in Weltkoordinaten. */
    public Map<String, Gassenplan.WeltWand> museumWaende() {
        Map<String, Gassenplan.WeltWand> out = new LinkedHashMap<>();
        if (!aktiv) return out;
        for (Gassenplan.Haus h : plan.alle()) {
            h.waende().forEach((art, w) -> out.putIfAbsent(art, Gassenplan.inWelt(h, w)));
        }
        return out;
    }

    /** Ein Platz vor einer Figur der Gasse, mit Blick zu ihr (ohne Platz für sie: die Ankunft am Bahnhof). */
    public Location vorFigur(String npcId, double abstand) {
        World w = welt;
        NpcDefinition.NpcPosition f = figuren().get(npcId);
        if (f == null || w == null) return ankunft(w);
        double[] v = vor(f, abstand);
        return new Location(w, v[0], v[1], v[2], (float) v[3], 0f);
    }

    /** x, y, z und Blick eines Platzes {@code abstand} Blöcke vor der Figur, zu ihr gewandt. */
    static double[] vor(NpcDefinition.NpcPosition f, double abstand) {
        double r = Math.toRadians(f.yaw());
        return new double[]{f.x() - Math.sin(r) * abstand, f.y(), f.z() + Math.cos(r) * abstand, f.yaw() + 180f};
    }

    /** Wo eine Figur in der Gasse steht (leer, wenn sie dort keinen Platz hat). */
    public Optional<NpcDefinition.NpcPosition> platzVon(String npcId) {
        return Optional.ofNullable(figuren().get(npcId));
    }

    /**
     * Orte mit eigener Musik und eigenem Ambiente: tagsüber das Stück „Lindengasse“ auf der Gasse, im
     * Café knistert der Kamin (und es läuft das Stundenstück), im Museum und im Laden laufen ihre
     * eigenen Stücke, und samstags abends spielt Rowan in seiner Laube am Lagerfeuer.
     */
    public static List<Place> orte() {
        List<Place> out = new ArrayList<>();
        int boden = LindengasseLayout.BODEN;
        int y1 = boden - 8;
        int y2 = boden + 40;
        out.add(new Place("lindengasse", WELT, LindengasseLayout.GLEIS - 6, y1, -LindengasseLayout.KERN_Z,
                LindengasseLayout.WIESE_X + 30, y2, LindengasseLayout.KERN_Z, "lindengasse", "", null, 7, 21));
        LindengasseLayout.platz("cafe").ifPresent(p -> {
            int[] f = p.flaeche();
            // das Haus ist der hintere Teil des Platzes, vorn liegt die Terrasse
            out.add(new Place("lindengasse_cafe", WELT, f[0] + 1, boden, f[1] + 1, f[2] - 1,
                    boden + 9, f[1] + 9, "", "kamin", null, 0, 24));
        });
        LindengasseLayout.platz("museum").ifPresent(p -> {
            int[] f = p.flaeche();
            // die Halle ohne den Vorbau (die hinteren 12 Reihen)
            out.add(new Place("lindengasse_museum", WELT, f[0] + 1, boden, f[1] + 1, f[2] - 1, boden + 18, f[1] + 11,
                    "museum", "", null, 0, 24));
        });
        LindengasseLayout.platz("laden").ifPresent(p -> {
            int[] f = p.flaeche();
            out.add(new Place("lindengasse_laden", WELT, f[0] + 1, boden, f[1] + 1, f[2] - 1, boden + 9, f[3] - 2,
                    "laden", "", null, 0, 24));
        });
        LindengasseLayout.platz("laube").ifPresent(p -> {
            int[] f = p.flaeche();
            out.add(new Place("lindengasse_lagerfeuer", WELT, f[0] - 2, boden, f[1] - 2, f[2] + 2, boden + 12, f[3] + 2,
                    "lagerfeuer", "kamin", DayOfWeek.SATURDAY, 18, 24));
        });
        // der Club unter dem Sternenkeller: nur Disco, kein Vogelgezwitscher und kein Regen von draußen
        LindengasseLayout.platz("keller").ifPresent(p -> {
            int[] f = p.flaeche();
            out.add(new Place("lindengasse_club", WELT, f[0], p.y(), f[1], f[2], p.y() + 12, f[3],
                    "club", AmbienceDirector.STILL, null, 0, 24));
        });
        return out;
    }

    // ---- Welt -------------------------------------------------------------------------------------

    /** Legt die Welt an oder lädt sie und baut, was sich geändert hat. */
    public void start(String biomHeute) {
        if (!aktiv) {
            log.info(T.t("Die Lindengasse ist ausgeschaltet (lindengasse.aktiv: false)."));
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
                log.warning(T.t("Die Welt {0} wurde ohne den Pfotenhain-Generator geladen (z. B. von Multiverse). Neue Chunks entstehen dann falsch. Bitte die Welt nur vom Plugin laden lassen.", WELT));
            }
        }
        welt = w;
        if (w == null) {
            log.severe(T.t("Die Welt der Lindengasse ({0}) konnte nicht angelegt werden.", WELT));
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
        if (automatisch) beimStartBauen();
    }

    /**
     * Baut beim Start alles, was sich geändert hat. Vorher ein Blick in die Welt: Ist von dem ersten Haus, das
     * laut Stand schon da ist, nichts zu sehen, dann ist die Welt neu (gelöscht oder ersetzt). In dem Fall
     * gilt der ganze Stand nicht mehr.
     */
    private void beimStartBauen() {
        World w = welt;
        Gassenplan.Haus probe = plan.alle().stream()
                .filter(h -> fingerabdruck(h).equals(stand.getString("haeuser." + h.id(), ""))).findFirst().orElse(null);
        if (probe == null) {
            geaendertesBauen();
            return;
        }
        CompletableFuture<Integer> alles = new CompletableFuture<>();
        bau = alles;
        chunksLaden(w, Gassenplan.platz(probe).flaeche()).thenAccept(geladen -> {
            try {
                if (gestoppt) return;
                Gassenplan.Stelle e = Gassenplan.ecke(probe);
                if (Wiederaufbau.weg(w, Wiederaufbau.stellen(Gassenplan.gedreht(probe), e.x(), e.y(), e.z(), probe.werte()))) {
                    log.info(T.t("Lindengasse: Die Welt ist neu, alle Häuser entstehen noch einmal."));
                    stand = new YamlConfiguration();
                }
                bau = CompletableFuture.completedFuture(0);
                geaendertesBauen();
                bau.whenComplete((n, fehler) -> alles.complete(0));
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
        }).whenComplete((v, fehler) -> {
            if (fehler == null) return;
            log.severe(T.t("Lindengasse: Bauen fehlgeschlagen: {0}", fehler));
            alles.complete(0);
        });
    }

    private void geaendertesBauen() {
        if (stand.getInt("aufgeraeumt") < 1 && plan.haus("museum").isPresent() && plan.haus("tafel").isPresent()) bau = aufraeumen();
        if (stand.getInt("gelaende") < 1) bau = bau.handle((n, fehler) -> 0).thenCompose(n -> gelaendeNachziehen());
        bauen(null, false);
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
        if (!kaputt.isEmpty()) log.severe(T.t("lindengasse.yml: Diese Blöcke kennt Minecraft nicht (werden Luft): {0}", kaputt));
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
        // Häuser, die es nicht mehr gibt (ihr Platz gehört jetzt einem anderen Haus), vergessen
        ConfigurationSection alt = stand.getConfigurationSection("haeuser");
        if (alt != null) {
            for (String id : alt.getKeys(false)) {
                if (plan.haus(id).isEmpty()) {
                    stand.set("haeuser." + id, null);
                    stand.set("schilder." + id, null);
                }
            }
        }
        List<Gassenplan.Haus> liste = new ArrayList<>();
        List<Gassenplan.Haus> nurSchilder = new ArrayList<>();
        for (Gassenplan.Haus h : plan.alle()) {
            if (nur != null && !nur.equals(h.id())) continue;
            if (erzwingen || !fingerabdruck(h).equals(stand.getString("haeuser." + h.id(), ""))) liste.add(h);
            else if (!schilderAbdruck(h).equals(stand.getString("schilder." + h.id(), ""))) nurSchilder.add(h);
        }
        if (!nurSchilder.isEmpty()) bau = bau.handle((n, fehler) -> 0).thenCompose(n -> beschriften(nurSchilder));
        if (liste.isEmpty()) {
            if (!nurSchilder.isEmpty()) {
                bau = bau.whenComplete((n, fehler) -> {
                    if (!gestoppt) sichern();
                });
            }
            return CompletableFuture.completedFuture(0);
        }
        log.info(T.t("Lindengasse: baue {0}{1} …", liste.size(), (liste.size() == 1 ? T.t(" Haus") : T.t(" Häuser"))));
        CompletableFuture<Integer> kette = bau.handle((n, fehler) -> 0);
        for (Gassenplan.Haus h : liste) kette = kette.thenCompose(n -> hausBauen(h).thenApply(v -> n + 1));
        CompletableFuture<Integer> neu = kette.whenComplete((n, fehler) -> {
            if (gestoppt) return;
            if (fehler != null) log.severe(T.t("Lindengasse: Bauen fehlgeschlagen: {0}", fehler));
            else log.info(T.t("Lindengasse: {0}{1} gebaut.", n, (n == 1 ? T.t(" Haus") : T.t(" Häuser"))));
            sichern();
        });
        bau = neu;
        return neu;
    }

    /**
     * Räumt einmal weg, was von 1.0 noch im Weg steht: die Bäume, wo jetzt das Museum ist (samt Laub, das
     * ohne Stamm in der Luft hinge), und die Linde vor den Stiftertafeln. In einer neuen Welt ist davon
     * nichts da.
     */
    private CompletableFuture<Integer> aufraeumen() {
        World w = welt;
        LindengasseLayout l = LindengasseLayout.get();
        LindengasseLayout.Bauplatz museum = LindengasseLayout.platz("museum").orElseThrow();
        boolean steht = stand.contains("haeuser.museum"); // dann gehört Holz auf dem Platz zum Museum
        int[] m = museum.flaeche();
        int[] linde = LindengasseLayout.FRUEHERE_LINDE;
        int kronen = 8;
        int weit = 16; // so weit reichen Äste und das Laub daran höchstens über die Kronen hinaus
        return chunksLaden(w, new int[]{m[0] - kronen - weit, m[1] - kronen - weit, m[2] + kronen + weit, 0}).thenApply(geladen -> {
            try {
                Baumfaeller.Sicht sicht = Baumfaeller.sicht(w);
                List<Baumfaeller.Pos> fuesse = LindengasseLayout.FRUEHERE_BAEUME.stream()
                        .filter(b -> !steht || !museum.enthaelt(b[0], b[1], 0))
                        .map(b -> new Baumfaeller.Pos(b[0], l.hoehe(b[0], b[1]) + 1, b[1])).toList();
                // Holz gehört zu dem Baum, dessen Stamm am nächsten steht
                Baumfaeller.ausfuehren(w, Baumfaeller.baeume(sicht, fuesse, (f, p) -> (!steht || !museum.enthaelt(p.x(), p.z(), 0))
                        && l.baeume().stream().noneMatch(b -> abstand2(b.x(), b.z(), p) < abstand2(f.x(), f.z(), p))));
                Baumfaeller.ausfuehren(w, new Baumfaeller.Faellung(Set.of(), Baumfaeller.losesLaub(sicht,
                        new Baumfaeller.Pos(m[0] - kronen, LindengasseLayout.BODEN + 1, m[1] - kronen),
                        new Baumfaeller.Pos(m[2] + kronen, LindengasseLayout.BODEN + Gassenplan.MAX_HOEHE, m[3]))));
                for (Baumfaeller.Pos f : fuesse) {
                    // unter einem Baum wird aus Gras Erde
                    Block boden = w.getBlockAt(f.x(), f.y() - 1, f.z());
                    if (boden.getType() == Material.DIRT) boden.setBlockData(daten(l.oben(f.x(), f.z())), false);
                }
                raeumen(w, linde);
                stand.set("aufgeraeumt", 1);
                sichern();
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
            return 0;
        }).whenComplete((n, fehler) -> {
            if (fehler != null) log.severe(T.t("Lindengasse: Bauen fehlgeschlagen: {0}", fehler));
        });
    }

    /**
     * Zieht einmal nach, was sich seit 1.1.0 am Gelände geändert hat: Das Schilf am Bach stand ohne Wasser und
     * brach ab, am Ufer schwebten Blumen, und Wiesenzaun und Brückengeländer waren einzelne Pfosten. Angefasst
     * wird nur, was keinen Halt hat oder genau so aus dem Lageplan stammt. In einer neuen Welt ist nichts zu tun.
     */
    private CompletableFuture<Integer> gelaendeNachziehen() {
        World w = welt;
        LindengasseLayout l = LindengasseLayout.get();
        int r = LindengasseLayout.R;
        return chunksLaden(w, new int[]{-r, -r, r - 1, r - 1}).thenApply(geladen -> {
            try {
                Halt.Sicht sicht = Halt.welt(w);
                for (int x = -r; x < r; x++) {
                    for (int z = -r; z < r; z++) spalteNachziehen(w, l, sicht, x, z);
                }
                stand.set("gelaende", 1);
                sichern();
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
            return 0;
        }).whenComplete((n, fehler) -> {
            if (fehler != null) log.severe(T.t("Lindengasse: Bauen fehlgeschlagen: {0}", fehler));
        });
    }

    private void spalteNachziehen(World w, LindengasseLayout l, Halt.Sicht sicht, int x, int z) {
        Block busch = w.getBlockAt(x, LindengasseLayout.BODEN + 1, z);
        if (busch.getType() == Material.AZALEA_LEAVES && l.stuecke(x, z).stream().noneMatch(s -> s.y() == busch.getY())) {
            // Büsche standen überall gleich hoch: am Ufer in der Luft und am Bahnhof mitten auf dem Weg
            Material unten = busch.getRelative(0, -1, 0).getType();
            if (unten.isAir() || unten == Material.DIRT_PATH) busch.setType(Material.AIR, false);
        }
        for (int y = LindengasseLayout.WASSER + 1; y <= LindengasseLayout.BODEN + 3; y++) {
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m.isAir() || m.isOccluding()) continue;
            boolean pfad = m == Material.DIRT_PATH;
            if ((pfad || Halt.pflanze(b.getBlockData().getAsString())) && !Halt.haelt(sicht, x, y, z)) {
                b.setType(pfad ? Material.DIRT : Material.AIR, false);
            }
        }
        for (LindengasseLayout.Stueck s : l.stuecke(x, z)) {
            BlockData soll = daten(s.block());
            Block b = w.getBlockAt(x, s.y(), z);
            if (soll.getMaterial() == b.getType()) {
                if (!soll.equals(b.getBlockData()) && (soll instanceof Fence || soll instanceof Wall)) b.setBlockData(soll, false);
            } else if (soll.getMaterial() == Material.SUGAR_CANE && (b.getType().isAir() || ufer(b.getType()))
                    && (s.y() > l.hoehe(x, z) + 1 || ufer(b.getRelative(0, -1, 0).getType()))) {
                // die Uferkante liegt für das Schilf jetzt einen Block tiefer, direkt neben dem Wasser
                if (s.y() == l.hoehe(x, z) + 1) b.getRelative(0, -1, 0).setBlockData(daten(l.oben(x, z)), false);
                else if (b.getRelative(0, -1, 0).getType() != Material.SUGAR_CANE) continue;
                b.setBlockData(soll, false);
            }
        }
    }

    private static boolean ufer(Material m) {
        return m == Material.SAND || m == Material.GRAVEL;
    }

    private static long abstand2(int x, int z, Baumfaeller.Pos p) {
        long dx = x - p.x();
        long dz = z - p.z();
        return dx * dx + dz * dz;
    }

    private CompletableFuture<Void> hausBauen(Gassenplan.Haus h) {
        if (gestoppt) return CompletableFuture.completedFuture(null);
        World w = welt;
        int[] f = Gassenplan.platz(h).flaeche();
        return chunksLaden(w, f).thenAccept(geladen -> {
            try {
                if (gestoppt) return;
                // Immer räumen: Auf dem Platz kann noch ein anderes Haus stehen (aus einer älteren Fassung)
                LindengasseLayout.Bauplatz platz = Gassenplan.platz(h);
                if (platz.keller()) raeumenUnten(w, f, platz.y());
                else raeumen(w, f);
                setzen(w, h);
                schilder(w, h);
                stand.set("haeuser." + h.id(), fingerabdruck(h));
                stand.set("schilder." + h.id(), schilderAbdruck(h));
            } finally {
                geladen.forEach(c -> c.removePluginChunkTicket(plugin));
            }
        });
    }

    /** Beschriftet die Schilder einiger Häuser neu, ohne sie neu zu bauen (z. B. nach dem Sprachwechsel). */
    private CompletableFuture<Integer> beschriften(List<Gassenplan.Haus> haeuser) {
        World w = welt;
        CompletableFuture<Integer> kette = CompletableFuture.completedFuture(0);
        for (Gassenplan.Haus h : haeuser) {
            kette = kette.thenCompose(n -> chunksLaden(w, Gassenplan.platz(h).flaeche()).thenApply(geladen -> {
                try {
                    schilder(w, h);
                    stand.set("schilder." + h.id(), schilderAbdruck(h));
                } finally {
                    geladen.forEach(c -> c.removePluginChunkTicket(plugin));
                }
                return n + 1;
            }));
        }
        return kette;
    }

    /** Lädt die Chunks unter einer Fläche [x1, z1, x2, z2]; weiter geht es im Hauptthread, die Chunks mit Ticket. */
    private CompletableFuture<List<Chunk>> chunksLaden(World w, int[] f) {
        Set<Long> chunks = new HashSet<>();
        for (int x = f[0]; x <= f[2] + 15; x += 16) {
            for (int z = f[1]; z <= f[3] + 15; z += 16) chunks.add(chunkKey(Math.min(x, f[2]), Math.min(z, f[3])));
        }
        List<CompletableFuture<Chunk>> laden = new ArrayList<>();
        for (long k : chunks) laden.add(w.getChunkAtAsync((int) (k >> 32), (int) k, true));
        return CompletableFuture.allOf(laden.toArray(CompletableFuture[]::new)).thenApplyAsync(v -> {
            List<Chunk> geladen = laden.stream().map(CompletableFuture::join).toList();
            geladen.forEach(c -> c.addPluginChunkTicket(plugin));
            return geladen;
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

    /**
     * Räumt einen Keller-Platz: Vom Boden des Kellers bis kurz unter die Erde der Gasse wird alles wieder
     * Stein, so wie es der Generator angelegt hat. Der Plan höhlt den Raum danach aus.
     */
    private void raeumenUnten(World w, int[] f, int y0) {
        LindengasseLayout l = LindengasseLayout.get();
        BlockData stein = Material.STONE.createBlockData();
        for (int x = f[0]; x <= f[2]; x++) {
            for (int z = f[1]; z <= f[3]; z++) {
                int bis = Math.min(y0 + Gassenplan.MAX_HOEHE, l.hoehe(x, z) - 4);
                for (int y = y0 - 1; y <= bis; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.getType() != Material.STONE) b.setBlockData(stein, false);
                }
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
            log.warning(T.t("Lindengasse: Aushang {0}/{1}: {2}", haus, zeichen, ex));
            return Optional.empty();
        }
    }

    /** Schreibt bis zu vier Zeilen auf beide Seiten, gewachst (Spieler können es nicht ändern). */
    private static void beschriften(Block b, List<String> zeilen) {
        if (!(b.getState() instanceof Sign sign)) return;
        dev.pfotenhain.stadt.Schild.schreiben(sign, zeilen);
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

    /**
     * Fingerabdruck eines Hauses: Platz und gedrehter Plan mit eingesetzten Werten. Die Texte der Schilder
     * stehen in einem eigenen Abdruck ({@link #schilderAbdruck}): Ändern sie sich (etwa mit der Sprache),
     * werden nur die Schilder neu beschriftet.
     */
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
        return hash(sb);
    }

    /** Abdruck der Schildtexte eines Hauses. */
    static String schilderAbdruck(Gassenplan.Haus h) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Character, List<String>> e : new TreeMap<>(h.schilder()).entrySet()) {
            sb.append(e.getKey()).append('=').append(String.join("\n", e.getValue())).append(';');
        }
        return hash(sb);
    }

    private static String hash(CharSequence text) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(text.toString().hashCode());
        }
    }

    /** Erst die Welt, dann der Stand: Nach einem Absturz dazwischen baut der nächste Start einfach noch mal. */
    private void sichern() {
        if (welt.isAutoSave()) welt.save(true);
        speichern();
    }

    private void speichern() {
        try {
            stand.options().setHeader(List.of(T.t("Welches Haus der Lindengasse mit welchem Plan gebaut ist (vom Plugin verwaltet)."),
                    T.t("Einen Eintrag löschen = das Haus beim nächsten Start neu bauen.")));
            Standdatei.schreiben(standDatei, stand);
        } catch (IOException e) {
            log.warning(T.t("Lindengasse: {0} nicht gespeichert: {1}", standDatei.getName(), e.getMessage()));
        }
    }

    /** Für den Admin-Befehl: alle Häuser mit Stand. */
    public List<String> uebersicht() {
        List<String> out = new ArrayList<>();
        for (Gassenplan.Haus h : plan.alle()) {
            boolean aktuell = fingerabdruck(h).equals(stand.getString("haeuser." + h.id(), ""));
            out.add(h.id() + " – " + h.name() + (h.figuren().isEmpty() ? "" : " (" + String.join(", ", h.figuren().values()) + ")")
                    + (aktuell ? "" : stand.contains("haeuser." + h.id()) ? T.t(" – Plan geändert") : T.t(" – noch nicht gebaut")));
        }
        return out;
    }

    public Collection<String> hausIds() {
        return plan.alle().stream().map(Gassenplan.Haus::id).toList();
    }

    // ---- Reisen -----------------------------------------------------------------------------------

    /** Ab jetzt fährt man mit diesem Zug an den Bahnsteig der Lindengasse. */
    public void zug(dev.pfotenhain.reise.Zugfahrt zug) {
        this.zug = zug;
    }

    /**
     * Bringt einen Spieler mit dem Zug an den Bahnsteig, ohne Zug direkt vor den Bahnhof (wartet, falls die
     * Häuser gerade entstehen).
     */
    public void reisen(Player p) {
        if (!aktiv()) {
            p.sendMessage(Component.text(T.t("Die Lindengasse ist auf diesem Server geschlossen."), TextColor.color(0xD0605A)));
            return;
        }
        if (!bau.isDone()) p.sendActionBar(Component.text(T.t("Die Lindengasse wird gerade aufgebaut …"), SANFT));
        bau.handle((n, fehler) -> null).thenRunAsync(() -> {
            World w = welt;
            dev.pfotenhain.reise.Zugfahrt z = zug;
            if (!p.isOnline() || w == null) return;
            if (z != null) {
                z.fahren(p, w, dev.pfotenhain.reise.Strecke.lindengasse(), T.t("Lindengasse"), ankunft(), () -> willkommen(p));
            } else {
                p.teleportAsync(ankunft()).thenAccept(ok -> {
                    if (ok) willkommen(p);
                });
            }
        }, Bukkit.getScheduler().getMainThreadExecutor(plugin));
    }

    private void willkommen(Player p) {
        Titel.zeigen(p, Title.title(Component.text(T.t("Lindengasse"), AKZENT), Component.text(T.t("Die Einkaufsstraße für alle"), SANFT),
                Title.Times.times(Duration.ofMillis(400), Duration.ofSeconds(2), Duration.ofMillis(800))));
    }

    /** Das Haus auf einem Keller-Platz, in dem dieser Ort liegt (der Club unter dem Sternenkeller). */
    public Optional<Gassenplan.Haus> keller(Location l) {
        if (l == null || !istGasse(l.getWorld())) return Optional.empty();
        for (Gassenplan.Haus h : plan.alle()) {
            if (!Gassenplan.platz(h).keller()) continue;
            int[] f = Gassenplan.flaeche(h);
            int y = Gassenplan.ecke(h).y();
            if (l.getBlockX() >= f[0] && l.getBlockX() <= f[2] && l.getBlockZ() >= f[1] && l.getBlockZ() <= f[3]
                    && l.getBlockY() >= y && l.getBlockY() < y + h.plan().hoehe()) return Optional.of(h);
        }
        return Optional.empty();
    }

    public boolean imKeller(Location l) {
        return keller(l).isPresent();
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
            if ((l.getY() < LindengasseLayout.BODEN - 24 && !imKeller(l)) || weg) p.teleportAsync(ankunft());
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
        gestoppt = true;
        if (bau.isDone()) speichern();
    }
}
