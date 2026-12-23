package dev.pfotenhain.schatz;

import dev.pfotenhain.anzeige.Titel;
import dev.pfotenhain.inhalt.Standdatei;
import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.dialog.DialogEngine;
import dev.pfotenhain.item.Beschriftung;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.moebel.MoebelKatalog;
import dev.pfotenhain.moebel.MoebelService;
import dev.pfotenhain.schatz.Schatz.Beute;
import dev.pfotenhain.schatz.Schatz.Temperatur;
import dev.pfotenhain.schatz.Schatz.Tendenz;
import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Parzellen;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.wirtschaft.Eicheln;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapCursorCollection;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Zaras Schatzkarten im Spiel. An ihren zwei Tagen pro Woche verkauft Zara eine Karte der eigenen
 * Stadt: eine echte Minecraft-Karte mit eigener Zeichnung ({@link KartenBild}) und einem Pfeil für
 * die eigene Position. In der Hand verrät sie „kalt … warm … heiß“; gegraben wird mit der Schaufel.
 * Dann taucht kurz eine Truhe auf, der Fund schwebt heraus und landet im Inventar.
 *
 * <p>Die Karten stehen mit Stadt, Kreuz und Fund in {@code schatzkarten.yml}. Beim Start bekommen
 * alle ihre Zeichnung zurück, auch die im Bilderrahmen. Ist auf dem Kreuz inzwischen gebaut, rückt
 * es zur nächsten freien Stelle (die Zeichnung zieht mit).</p>
 */
public final class SchatzService implements Listener, Runnable {

    /** Merkzettel im Spielstand (beginnen absichtlich nicht mit einer Figuren-ID). */
    static final String TAG = "schatz.tag";
    static final String OHNE = "schatz.ohne";
    static final String FUNDE = "schatz.funde";
    /** Das Möbelset, das es nur in Zaras Truhen gibt. */
    public static final String SET = "fernweh";
    /** Karten, die älter sind, zählen nicht mehr gegen die Obergrenze (falls eine verloren ging). */
    static final int OFFEN_TAGE = 14;
    static final List<String> GESCHICHTEN = List.of("zara.reise.berge", "zara.reise.meer", "zara.reise.wueste",
            "zara.reise.wald");
    private static final String DATEI = "schatzkarten.yml";
    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final TextColor GRAU = TextColor.color(0xA89A86);
    private static final Set<Material> GRABBAR = Set.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
            Material.PODZOL, Material.ROOTED_DIRT, Material.MOSS_BLOCK, Material.SAND, Material.MYCELIUM);

    /** Eine verkaufte Karte: wer sie gekauft hat, welche Stadt sie zeigt, wo das Kreuz ist, was drin war. */
    record Karte(int id, UUID kaeufer, UUID stadt, int x, int z, LocalDate gekauft, LocalDate gefunden, String fund) {
        boolean offen() {
            return gefunden == null;
        }

        Karte verschoben(Punkt p) {
            return new Karte(id, kaeufer, stadt, p.x(), p.z(), gekauft, gefunden, fund);
        }

        Karte gehoben(LocalDate tag, String was) {
            return new Karte(id, kaeufer, stadt, x, z, gekauft, tag, was);
        }
    }

    private record Messung(double abstand, Tendenz tendenz) {
    }

    private final Plugin plugin;
    private final Logger log;
    private final StadtService staedte;
    private final ItemFactory items;
    private final MoebelKatalog katalog;
    private final MoebelService moebel;
    private final Geldbeutel beutel;
    private final SpielstandService staende;
    private final DialogEngine dialogs;
    private final Supplier<LocalDate> spieltag;
    private final File datei;
    private final NamespacedKey kartenKey;
    private final Map<Integer, Karte> karten = new LinkedHashMap<>();
    private final Map<Integer, int[]> bilder = new HashMap<>();
    private final Map<Integer, Integer> fassung = new HashMap<>();
    private final Set<Integer> angebracht = new HashSet<>();
    private final Map<UUID, Messung> messungen = new HashMap<>();
    /** Schwebende Funde und Schein-Truhen, die beim Abschalten weg müssen. */
    private final Set<UUID> schwebend = new HashSet<>();
    private final Map<Location, List<Player>> scheinTruhen = new HashMap<>();
    private boolean ungespeichert;
    private long takt;
    private java.util.function.Predicate<Player> spuernase = p -> false;

    public SchatzService(Plugin plugin, StadtService staedte, ItemFactory items, MoebelKatalog katalog, MoebelService moebel,
                         Geldbeutel beutel, SpielstandService staende, DialogEngine dialogs, Supplier<LocalDate> spieltag) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staedte = staedte;
        this.items = items;
        this.katalog = katalog;
        this.moebel = moebel;
        this.beutel = beutel;
        this.staende = staende;
        this.dialogs = dialogs;
        this.spieltag = spieltag;
        this.datei = new File(plugin.getDataFolder(), DATEI);
        this.kartenKey = new NamespacedKey(plugin, "schatzkarte");
        laden();
    }

    /** Gibt allen bekannten Karten ihre Zeichnung (nach dem Start der Stadtwelt aufrufen). */
    public void start() {
        int n = 0;
        for (int id : List.copyOf(karten.keySet())) {
            if (anbringen(id)) n++;
        }
        if (n > 0) log.info(T.t("Schatzkarten: {0} Karten gezeichnet.", n));
    }

    public void stop() {
        speichern();
        for (int id : angebracht) {
            MapView v = Bukkit.getMap(id);
            if (v == null) continue;
            for (MapRenderer r : new ArrayList<>(v.getRenderers())) {
                if (r instanceof Zeichnung || r instanceof Pfeil) v.removeRenderer(r);
            }
        }
        angebracht.clear();
        for (UUID u : schwebend) {
            Entity e = Bukkit.getEntity(u);
            if (e != null) e.remove();
        }
        schwebend.clear();
        scheinTruhen.forEach((l, zuschauer) -> zuschauer.forEach(q -> {
            if (q.isOnline()) q.sendBlockChange(l, l.getBlock().getBlockData());
        }));
        scheinTruhen.clear();
    }

    // ---- Kartenzeichnung ------------------------------------------------------------------------------

    private boolean anbringen(int id) {
        MapView v = Bukkit.getMap(id);
        if (v == null) return false;
        for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
        v.setTrackingPosition(false);
        v.setUnlimitedTracking(false);
        v.setLocked(true);
        v.addRenderer(new Zeichnung(id));
        v.addRenderer(new Pfeil(id));
        angebracht.add(id);
        return true;
    }

    private void neuZeichnen(int id) {
        bilder.remove(id);
        fassung.merge(id, 1, Integer::sum);
    }

    private Optional<int[]> bild(Karte k) {
        int[] b = bilder.get(k.id());
        if (b != null) return Optional.of(b);
        Optional<Stadt> s = staedte.stadt(k.stadt());
        if (s.isEmpty() || staedte.welt() == null) return Optional.empty();
        Set<Integer> bewohnt = new HashSet<>();
        for (Stadt.Nachbar n : s.get().nachbarn()) bewohnt.add(n.grundstueck());
        b = KartenBild.malen(new KartenBild.Eingabe(staedte.layout(s.get()), bewohnt, s.get().name(), k.x(), k.z(),
                !k.offen()));
        bilder.put(k.id(), b);
        return Optional.of(b);
    }

    /** Die Skizze der Stadt, für alle gleich; gezeichnet wird nur, wenn sich etwas geändert hat. */
    private final class Zeichnung extends MapRenderer {
        private final int id;
        private int gezeichnet = -1;

        Zeichnung(int id) {
            super(false);
            this.id = id;
        }

        @Override
        public void render(MapView view, MapCanvas canvas, Player player) {
            Karte k = karten.get(id);
            int f = fassung.getOrDefault(id, 0);
            if (k == null || f == gezeichnet) return;
            Optional<int[]> b = bild(k);
            if (b.isEmpty()) return;
            Map<Integer, java.awt.Color> farben = new HashMap<>();
            int[] px = b.get();
            for (int y = 0; y < KartenBild.N; y++) {
                for (int x = 0; x < KartenBild.N; x++) {
                    int c = px[y * KartenBild.N + x];
                    canvas.setPixelColor(x, y, (c >>> 24) == 0 ? null : farben.computeIfAbsent(c, v -> new java.awt.Color(v)));
                }
            }
            gezeichnet = f;
        }
    }

    /** Der Pfeil: wo man selbst gerade steht (nur in der Stadt der Karte). */
    private final class Pfeil extends MapRenderer {
        private final int id;

        Pfeil(int id) {
            super(true);
            this.id = id;
        }

        @Override
        public void render(MapView view, MapCanvas canvas, Player player) {
            MapCursorCollection c = new MapCursorCollection();
            Karte k = karten.get(id);
            Optional<Stadt> s = k == null ? Optional.empty() : staedte.stadt(k.stadt());
            Location l = player == null ? null : player.getLocation();
            if (s.isPresent() && l != null && staedte.istStadtwelt(l.getWorld())
                    && Parzellen.zelleBei(l.getBlockX(), l.getBlockZ()).equals(s.get().zelle())) {
                double rx = Schatz.pixel(l.getX() - s.get().zelle().mitteX()) - Schatz.PIXEL / 2.0;
                double rz = Schatz.pixel(l.getZ() - s.get().zelle().mitteZ()) - Schatz.PIXEL / 2.0;
                boolean drauf = Schatz.aufKarte(rx, rz);
                c.addCursor(new MapCursor(Schatz.marke(rx), Schatz.marke(rz), drauf ? Schatz.richtung(l.getYaw()) : 0,
                        drauf ? MapCursor.Type.PLAYER : MapCursor.Type.PLAYER_OFF_MAP, true));
            }
            canvas.setCursors(c);
        }
    }

    // ---- Karte als Gegenstand -------------------------------------------------------------------------

    /** Die Nummer der Schatzkarte oder null, wenn es keine ist. */
    public Integer kartenId(ItemStack st) {
        if (st == null || st.getType() != Material.FILLED_MAP || st.isEmpty()) return null;
        return st.getPersistentDataContainer().get(kartenKey, PersistentDataType.INTEGER);
    }

    private ItemStack kartenItem(MapView view, Karte k) {
        ItemStack st = ItemStack.of(Material.FILLED_MAP);
        st.editMeta(MapMeta.class, meta -> {
            meta.setMapView(view);
            text(k).schreiben(meta);
            meta.setColor(org.bukkit.Color.fromRGB(0xB0452F));
            meta.getPersistentDataContainer().set(kartenKey, PersistentDataType.INTEGER, k.id());
        });
        return st;
    }

    private Beschriftung text(Karte k) {
        return new Beschriftung(Component.text(T.t("Schatzkarte")), lore(k));
    }

    /** Name und Tooltip einer Schatzkarte (leer bei allem anderen). */
    public Optional<Beschriftung> beschriftung(ItemStack st) {
        Integer id = kartenId(st);
        return id == null ? Optional.empty() : Optional.ofNullable(karten.get(id)).map(this::text);
    }

    private List<Component> lore(Karte k) {
        String stadt = staedte.stadt(k.stadt()).map(Stadt::name).orElse(T.t("einer Stadt"));
        if (k.offen()) {
            return List.of(zeile(T.t("Von Zara. Ein Kreuz in {0}.", stadt), GRAU), zeile(T.t("In der Hand: kalt … warm … heiß."), GRAU),
                    zeile(T.t("Gegraben wird mit der Schaufel."), GRAU));
        }
        return List.of(zeile(T.t("Von Zara. Der Schatz ist gehoben."), GRAU),
                zeile(T.t("Gefunden am {0}.", Formate.datum(k.gefunden())), GRAU), zeile(T.t("Ein schönes Andenken."), GRAU));
    }

    private static Component zeile(String text, TextColor farbe) {
        return Component.text(text, farbe).decoration(TextDecoration.ITALIC, false).colorIfAbsent(NamedTextColor.WHITE);
    }

    private void loreErneuern(Player p, int id) {
        Karte k = karten.get(id);
        if (k == null) return;
        for (ItemStack st : p.getInventory().getContents()) {
            if (Objects.equals(kartenId(st), id)) st.editMeta(meta -> meta.lore(lore(k)));
        }
    }

    // ---- Bei Zara: Dialog-Aktionen --------------------------------------------------------------------

    /** Platzhalter für Zaras Dialoge. */
    public Map<String, String> platzhalter(Player p) {
        return Map.of("schatz_preis", Eicheln.format(Schatz.PREIS), "schatz_offen", String.valueOf(offen(p.getUniqueId())),
                "schatz_funde", String.valueOf(staende.get(p).notizZahl(FUNDE)));
    }

    /**
     * Dialog-Aktionen: schatz:angebot (prüft, ob es heute eine Karte gibt), schatz:kaufen (zahlt und
     * gibt die Karte), schatz:geschichte (eine von Zaras Reisegeschichten).
     */
    public void aktion(Player p, String arg) {
        String was = arg.isBlank() ? "" : arg.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
        platzhalter(p).forEach((k, v) -> dialogs.setVar(p, k, v));
        switch (was) {
            case "angebot" -> hindernis(p).ifPresent(ziel -> dialogs.redirect(p, ziel));
            case "kaufen" -> kaufen(p);
            case "geschichte" -> dialogs.redirect(p, GESCHICHTEN.get(ThreadLocalRandom.current().nextInt(GESCHICHTEN.size())));
            default -> log.warning(T.t("Dialog-Aktion schatz: unbekannt: {0}", arg));
        }
    }

    /** Warum es gerade keine Karte gibt (Dialog-ID), oder leer. */
    private Optional<String> hindernis(Player p) {
        Optional<Stadt> s = staedte.stadt(p.getUniqueId());
        if (s.isEmpty() || !s.get().gebaut() || staedte.welt() == null) return Optional.of("zara.karte.keinestadt");
        if (spieltag.get().toString().equals(staende.get(p).notiz(TAG))) return Optional.of("zara.karte.schon");
        if (offen(p.getUniqueId()) >= Schatz.OFFEN_HOECHSTENS) return Optional.of("zara.karte.voll");
        return Optional.empty();
    }

    /** Karten dieses Spielers mit ungehobenem Schatz (der letzten zwei Wochen). */
    int offen(UUID spieler) {
        LocalDate grenze = spieltag.get().minusDays(OFFEN_TAGE);
        int n = 0;
        for (Karte k : karten.values()) {
            if (k.kaeufer().equals(spieler) && k.offen() && k.gekauft().isAfter(grenze)) n++;
        }
        return n;
    }

    private void kaufen(Player p) {
        Optional<String> grund = hindernis(p);
        if (grund.isPresent()) {
            dialogs.redirect(p, grund.get());
            return;
        }
        Stadt s = staedte.stadt(p.getUniqueId()).orElseThrow();
        StadtLayout l = staedte.layout(s);
        LocalDate heute = spieltag.get();
        long seed = Schatz.mischen(s.zelle().key(), heute.toEpochDay(), karten.size(), p.getUniqueId().getMostSignificantBits());
        Optional<Punkt> kreuz = Schatz.stelle(l.schatzstellen(), seed);
        if (kreuz.isEmpty()) {
            log.warning(T.t("Schatzkarten: In {0} gibt es keine Stelle für ein Kreuz.", s.name()));
            dialogs.redirect(p, "zara.karte.keinestadt");
            return;
        }
        if (!beutel.bezahlen(p, Schatz.PREIS)) {
            dialogs.redirect(p, "zara.karte.geld");
            return;
        }
        MapView view = Bukkit.createMap(staedte.welt());
        Karte k = new Karte(view.getId(), p.getUniqueId(), s.besitzer(), kreuz.get().x(), kreuz.get().z(), heute, null, "");
        karten.put(k.id(), k);
        anbringen(k.id());
        geben(p, kartenItem(view, k));
        staende.get(p).notiz(TAG, heute.toString());
        dialogs.setVar(p, "schatz_offen", String.valueOf(offen(p.getUniqueId())));
        ungespeichert = true;
        speichern();
    }

    private static void geben(Player p, ItemStack st) {
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    // ---- kalt … warm … heiß -----------------------------------------------------------------------------

    /** Wer gerade eine Spürnase hat: Die Karte verrät zusätzlich, wie weit es noch ist. */
    public void spuernase(java.util.function.Predicate<Player> p) {
        this.spuernase = p == null ? x -> false : p;
    }

    /** Alle 10 Ticks: Hinweise für alle, die eine Schatzkarte in der Hand halten. */
    @Override
    public void run() {
        takt++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            Integer id = kartenId(p.getInventory().getItemInMainHand());
            if (id == null) id = kartenId(p.getInventory().getItemInOffHand());
            if (id == null) {
                messungen.remove(p.getUniqueId());
                continue;
            }
            if (!angebracht.contains(id)) anbringen(id);
            Karte k = karten.get(id);
            if (k != null && !dialogs.inDialog(p)) hinweisen(p, k);
        }
        if (ungespeichert && takt % 240 == 0) speichern();
    }

    private void hinweisen(Player p, Karte k) {
        Optional<Stadt> s = staedte.stadt(k.stadt());
        if (s.isEmpty()) return;
        if (!k.offen()) {
            if (takt % 4 == 0) leiste(p, T.t("Dieser Schatz ist schon gehoben. Ein schönes Andenken!"), GRAU);
            return;
        }
        Location l = p.getLocation();
        Parzellen.Zelle z = s.get().zelle();
        if (!staedte.istStadtwelt(l.getWorld()) || !Parzellen.zelleBei(l.getBlockX(), l.getBlockZ()).equals(z)) {
            messungen.remove(p.getUniqueId());
            if (takt % 4 == 0) leiste(p, T.t("Die Karte zeigt {0}. Dort liegt der Schatz.", s.get().name()), SANFT);
            return;
        }
        double d = Math.hypot(l.getX() - (z.mitteX() + k.x() + 0.5), l.getZ() - (z.mitteZ() + k.z() + 0.5));
        if (d < 24 && takt % 4 == 0) pruefen(k, s.get());
        Temperatur t = Schatz.temperatur(d);
        Messung m = messungen.get(p.getUniqueId());
        Tendenz td = m == null ? Tendenz.GLEICH : m.tendenz();
        if (m == null || takt % 2 == 0) {
            td = m == null ? Tendenz.GLEICH : Schatz.tendenz(m.abstand(), d);
            messungen.put(p.getUniqueId(), new Messung(d, td));
        }
        String text = Schatz.anzeige(t, td);
        // Spürnase (Pfirsich-Eistee aus dem Café): die Karte zählt die Schritte mit
        if (spuernase.test(p)) text += T.t(" · noch {0} Schritte", Math.max(1, Math.round(d)));
        leiste(p, text, TextColor.color(t.farbe()));
        if (t.ordinal() >= Temperatur.HEISS.ordinal() && takt % 3 == 0) {
            float ton = 0.8f + 0.3f * (t.ordinal() - Temperatur.HEISS.ordinal());
            p.playSound(Sound.sound(Key.key("minecraft:block.amethyst_block.chime"), Sound.Source.PLAYER, 0.6f, ton),
                    Sound.Emitter.self());
        }
    }

    private static void leiste(Player p, String text, TextColor farbe) {
        p.sendActionBar(Component.text("✿ ", AKZENT).append(Component.text(text, farbe)));
    }

    /**
     * Steht auf dem Kreuz inzwischen etwas (ein Haus, ein Weg, ein Beet)? Dann rückt es zur nächsten
     * freien Stelle. Nur bei geladenen Chunks: Das ist der Fall, wenn jemand mit der Karte in der Nähe ist.
     */
    private void pruefen(Karte k, Stadt s) {
        World w = staedte.welt();
        if (w == null) return;
        Parzellen.Zelle z = s.zelle();
        if (!w.isChunkLoaded((z.mitteX() + k.x()) >> 4, (z.mitteZ() + k.z()) >> 4)) return;
        if (boden(w, s, k.x(), k.z()) != null) return;
        StadtLayout l = staedte.layout(s);
        Optional<Punkt> neu = Schatz.ausweichen(l.schatzstellen(), new Punkt(k.x(), k.z()), 14,
                p -> w.isChunkLoaded((z.mitteX() + p.x()) >> 4, (z.mitteZ() + p.z()) >> 4) && boden(w, s, p.x(), p.z()) != null);
        if (neu.isEmpty()) return;
        karten.put(k.id(), k.verschoben(neu.get()));
        neuZeichnen(k.id());
        ungespeichert = true;
    }

    /** Der Boden unter dem Kreuz, wenn man dort graben kann (oben frei, Erde, Gras oder Sand), sonst null. */
    private Block boden(World w, Stadt s, int x, int z) {
        StadtLayout l = staedte.layout(s);
        int wx = s.zelle().mitteX() + x;
        int wz = s.zelle().mitteZ() + z;
        int h = l.hoehe(x, z);
        for (int y = h + 6; y >= h - 6; y--) {
            Block b = w.getBlockAt(wx, y, wz);
            if (b.isPassable()) continue;
            return GRABBAR.contains(b.getType()) && b.getRelative(BlockFace.UP).isPassable() ? b : null;
        }
        return null;
    }

    // ---- Graben -----------------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGraben(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK && e.getAction() != Action.LEFT_CLICK_BLOCK) return;
        if (e.useInteractedBlock() == Event.Result.DENY) return; // z. B. gerade ein Fossil ausgegraben
        Block b = e.getClickedBlock();
        ItemStack hand = e.getItem();
        if (b == null || hand == null || !Tag.ITEMS_SHOVELS.isTagged(hand.getType())) return;
        if (!staedte.istStadtwelt(b.getWorld())) return;
        Optional<StadtService.Lage> lage = staedte.lage(b.getLocation());
        if (lage.isEmpty() || lage.get().stadt() == null) return;
        Stadt s = lage.get().stadt();
        Player p = e.getPlayer();
        Karte treffer = null;
        for (ItemStack st : p.getInventory().getContents()) {
            Integer id = kartenId(st);
            Karte k = id == null ? null : karten.get(id);
            if (k == null || !k.offen() || !k.stadt().equals(s.besitzer())) continue;
            if (Schatz.trifft(lage.get().x(), lage.get().z(), k.x(), k.z())) {
                treffer = k;
                break;
            }
        }
        if (treffer == null) return;
        Block boden = boden(b.getWorld(), s, treffer.x(), treffer.z());
        if (boden == null || Math.abs(b.getY() - boden.getY()) > 1) return;
        e.setCancelled(true);
        if (!s.darfBauen(p.getUniqueId()) && !staedte.baumodus(p)) {
            leiste(p, T.t("Hier dürfen nur {0} und Freunde graben.", s.besitzerName()), SANFT);
            return;
        }
        heben(p, treffer, boden);
    }

    private void heben(Player p, Karte k, Block boden) {
        Spielstand st = staende.get(p);
        int ohne = st.notiz(OHNE) == null ? Schatz.OHNE_MOEBEL_HOECHSTENS : st.notizZahl(OHNE);
        List<String> fernweh = katalog.set(SET).stream().map(Moebel::id).toList();
        List<String> kurios = items.catalog().gruppe(ItemDef.Gruppe.KURIOS).stream().map(ItemDef::id).toList();
        Beute b = Schatz.beute(Schatz.mischen(k.id(), k.gekauft().toEpochDay(), p.getUniqueId().getLeastSignificantBits()),
                fernweh, st::kenntMoebel, kurios, ohne);
        karten.put(k.id(), k.gehoben(spieltag.get(), b.kurz()));
        neuZeichnen(k.id());
        ungespeichert = true;
        speichern();
        st.notiz(OHNE, String.valueOf(b.art() == Schatz.Art.MOEBEL ? 0 : ohne + 1));
        st.notiz(FUNDE, String.valueOf(st.notizZahl(FUNDE) + 1));
        loreErneuern(p, k.id());
        messungen.remove(p.getUniqueId());
        // Der Fund kommt sofort ins Inventar (falls jemand mitten in der Truhe den Server verlässt) …
        String name = fundGeben(p, b);
        // … und dann gibt es die kleine Vorführung
        truhe(p, boden, b, name);
    }

    /** Gibt den Fund und liefert seinen Namen für die Anzeige. */
    private String fundGeben(Player p, Beute b) {
        switch (b.art()) {
            case MOEBEL -> {
                Optional<Moebel> m = katalog.moebel(b.id());
                if (m.isPresent() && items.catalog().item(b.id()).isPresent()) {
                    geben(p, items.create(b.id(), 1));
                    Bukkit.getScheduler().runTaskLater(plugin, () -> moebel.entdecken(p, m.get()), 30L);
                    return m.get().name();
                }
                beutel.geben(p, Schatz.EICHELN_VON);
                return Eicheln.text(Schatz.EICHELN_VON);
            }
            case KURIOS -> {
                Optional<ItemDef> d = items.catalog().item(b.id());
                if (d.isPresent()) {
                    geben(p, items.create(b.id(), 1));
                    return d.get().name();
                }
                beutel.geben(p, Schatz.EICHELN_VON);
                return Eicheln.text(Schatz.EICHELN_VON);
            }
            default -> {
                beutel.geben(p, b.eicheln());
                return Eicheln.text(b.eicheln());
            }
        }
    }

    /** Was aus der Truhe schwebt (nur zum Anschauen, nicht zum Aufheben). */
    private ItemStack symbol(Beute b) {
        String modell = switch (b.art()) {
            case MOEBEL -> katalog.moebel(b.id()).isPresent() ? "moebel/" + b.id() : "eichelbeutel";
            case KURIOS -> items.catalog().item(b.id()).isPresent() ? b.id() : "eichelbeutel";
            case EICHELN -> "eichelbeutel";
        };
        return items.icon(modell, Component.text(T.t("Schatz")), List.of());
    }

    /** Erde fliegt, eine Truhe taucht auf, der Fund schwebt heraus, dann ist alles wieder wie vorher. */
    private void truhe(Player p, Block boden, Beute b, String name) {
        World w = boden.getWorld();
        Location mitte = boden.getLocation().add(0.5, 1.0, 0.5);
        w.spawnParticle(Particle.BLOCK, mitte, 32, 0.35, 0.15, 0.35, 0, boden.getBlockData());
        klang(w, mitte, "minecraft:block.rooted_dirt.break", 1f, 0.8f);
        klang(w, mitte, "minecraft:item.shovel.flatten", 0.8f, 0.9f);
        Block platz = boden.getRelative(BlockFace.UP);
        boolean frei = platz.isPassable() && w.getNearbyEntities(BoundingBox.of(platz), e -> e instanceof Player).isEmpty();
        List<Player> zuschauer = new ArrayList<>();
        for (Player q : w.getPlayers()) {
            if (q.getLocation().distanceSquared(mitte) < 48 * 48) zuschauer.add(q);
        }
        Location truheOrt = platz.getLocation();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (frei) {
                BlockData d = Material.CHEST.createBlockData();
                if (d instanceof Chest c) c.setFacing(blickZu(platz, p));
                zuschauer.forEach(q -> {
                    if (q.isOnline()) q.sendBlockChange(truheOrt, d);
                });
                scheinTruhen.put(truheOrt, zuschauer);
            }
            klang(w, mitte, "minecraft:block.chest.open", 0.9f, 1.1f);
            w.spawnParticle(Particle.END_ROD, mitte.clone().add(0, 0.6, 0), 14, 0.25, 0.3, 0.25, 0.03);
            w.spawnParticle(Particle.HAPPY_VILLAGER, mitte.clone().add(0, 0.5, 0), 10, 0.4, 0.3, 0.4, 0);
            Item it = w.dropItem(mitte.clone().add(0, frei ? 0.95 : 0.3, 0), symbol(b), i -> {
                i.setPickupDelay(Integer.MAX_VALUE);
                i.setCanPlayerPickup(false);
                i.setCanMobPickup(false);
                i.setGravity(false);
                i.setVelocity(new Vector(0, 0.04, 0));
                i.setPersistent(false);
                i.setInvulnerable(true);
                i.setUnlimitedLifetime(true);
            });
            schwebend.add(it.getUniqueId());
            if (p.isOnline()) fundZeigen(p, b, name);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                w.spawnParticle(Particle.CLOUD, it.getLocation(), 6, 0.15, 0.15, 0.15, 0.01);
                it.remove();
                schwebend.remove(it.getUniqueId());
                if (frei && scheinTruhen.remove(truheOrt) != null) {
                    klang(w, mitte, "minecraft:block.chest.close", 0.8f, 1.0f);
                    zuschauer.forEach(q -> {
                        if (q.isOnline()) q.sendBlockChange(truheOrt, truheOrt.getBlock().getBlockData());
                    });
                }
            }, 50L);
        }, 8L);
    }

    private void fundZeigen(Player p, Beute b, String name) {
        String titel = b.art() == Schatz.Art.KURIOS ? T.t("Ein Schatz … fast!") : T.t("Ein Schatz!");
        String unter = switch (b.art()) {
            case MOEBEL -> T.t("{0} · Set „Fernweh“", name);
            case KURIOS -> name;
            case EICHELN -> T.t("Ein Beutel mit {0}", name);
        };
        Titel.zeigen(p, Title.title(Component.text(titel, AKZENT), Component.text(unter, SANFT),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(700))));
        beutel.klang(p, "jingle.gegenstand");
        String text = b.art() == Schatz.Art.KURIOS ? items.catalog().item(b.id()).map(ItemDef::text).orElse("") : "";
        p.sendMessage(Component.text(T.t("✿ In Zaras Truhe: "), AKZENT).append(Component.text(name + (text.isBlank() ? "" : " – " + text), SANFT)));
    }

    private static BlockFace blickZu(Block b, Player p) {
        double dx = p.getLocation().getX() - (b.getX() + 0.5);
        double dz = p.getLocation().getZ() - (b.getZ() + 0.5);
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? BlockFace.EAST : BlockFace.WEST;
        return dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    private static void klang(World w, Location l, String id, float laut, float ton) {
        w.playSound(Sound.sound(Key.key(id), Sound.Source.BLOCK, laut, ton), l.getX(), l.getY(), l.getZ());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        messungen.remove(e.getPlayer().getUniqueId());
    }

    // ---- Speichern --------------------------------------------------------------------------------------

    private void laden() {
        YamlConfiguration y = Standdatei.lesen(datei, log);
        ConfigurationSection ks = y.getConfigurationSection("karten");
        if (ks == null) return;
        int kaputt = 0;
        for (String key : ks.getKeys(false)) {
            ConfigurationSection c = ks.getConfigurationSection(key);
            if (c == null) continue;
            try {
                int id = Integer.parseInt(key);
                String gef = c.getString("gefunden", "");
                karten.put(id, new Karte(id, UUID.fromString(c.getString("kaeufer", "")), UUID.fromString(c.getString("stadt", "")),
                        c.getInt("x"), c.getInt("z"), LocalDate.parse(c.getString("gekauft", "")),
                        gef.isBlank() ? null : LocalDate.parse(gef), c.getString("fund", "")));
            } catch (RuntimeException ex) {
                kaputt++;
            }
        }
        if (kaputt > 0) {
            log.warning(T.t("{0}: {1} Karten konnten nicht gelesen werden.", DATEI, kaputt));
            Standdatei.aufheben(datei, log);
        }
    }

    private void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Zaras Schatzkarten: Stadt, Kreuz (relativ zur Stadtmitte) und Fund je Karte."),
                T.t("Vom Plugin verwaltet. Eine Karte löschen = ihr Schatz ist weg und die Zeichnung auch.")));
        for (Karte k : karten.values()) {
            String p = "karten." + k.id() + ".";
            y.set(p + "kaeufer", k.kaeufer().toString());
            y.set(p + "stadt", k.stadt().toString());
            y.set(p + "x", k.x());
            y.set(p + "z", k.z());
            y.set(p + "gekauft", k.gekauft().toString());
            if (k.gefunden() != null) {
                y.set(p + "gefunden", k.gefunden().toString());
                y.set(p + "fund", k.fund());
            }
        }
        try {
            Standdatei.schreiben(datei, y);
            ungespeichert = false;
        } catch (IOException e) {
            log.warning(T.t("{0} nicht gespeichert: {1}", DATEI, e.getMessage()));
        }
    }
}
