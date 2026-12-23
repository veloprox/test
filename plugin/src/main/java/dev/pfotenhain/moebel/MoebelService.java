package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.haus.Innenausbau;
import dev.pfotenhain.haus.Raumplan;
import dev.pfotenhain.haus.SitzService;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.plattform.Platform;
import dev.pfotenhain.spieler.SpielstandService;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtService;
import dev.pfotenhain.stadt.Wiederaufbau;
import dev.pfotenhain.wirtschaft.Geldbeutel;
import dev.pfotenhain.wirtschaft.Laden;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import io.papermc.paper.math.Position;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Eigene Möbel in den Städten: aufstellen (Rechtsklick mit dem Möbel), einpacken (Linksklick), drehen
 * (Schleichen + Rechtsklick), Lampen schalten, sitzen, Uhr, Globus und Bücher.
 *
 * <p>Java sieht ein ItemDisplay mit dem Modell, angeklickt wird eine Interaction je Block; feste Blöcke
 * bekommen Barrieren, Lampen echtes Licht. Bedrock kennt keine ItemDisplays: Bedrock-Spieler bekommen
 * stattdessen Notenblock-Zustände geschickt, die Geyser in eigene Bedrock-Blöcke mit dem Modell
 * übersetzt (siehe tools/pack/moebel.py). Die Entities sind nicht dauerhaft; sie entstehen, wenn ein
 * Chunk geladen wird, aus der Einrichtung der Stadt.
 */
public final class MoebelService implements Listener, Runnable {

    /** So viele Möbel darf eine Stadt haben, wenn config.yml nichts anderes sagt. */
    public static final int HOECHSTENS = 400;
    /** Momos Möbelecke in der Lindengasse: so viele Möbel gibt es jeden Tag. */
    public static final int ANGEBOT_PRO_TAG = 8;
    public static final String LADEN = "moebelecke";

    private static final TextColor AKZENT = TextColor.color(0xE07B39);
    private static final TextColor SANFT = TextColor.color(0xC9A27E);
    private static final double REICHWEITE = 5.0;
    private static final int RAUMLICHT = 15;

    private final Plugin plugin;
    private final Logger log;
    private final StadtService staedte;
    private final MoebelKatalog katalog;
    private final ItemFactory items;
    private final Geldbeutel beutel;
    private final Platform platform;
    private final SpielstandService staende;
    private final SitzService sitze;
    private final Function<Player, ZonedDateTime> uhr;
    private final Predicate<Player> imDialog;
    private final int hoechstens;
    private final NamespacedKey key;
    private final Belegung belegung = new Belegung();
    private final Map<String, Ansicht> ansichten = new HashMap<>();
    private final Map<Long, Set<String>> nachChunk = new HashMap<>();
    private final Map<String, BlockData> bloecke = new HashMap<>();
    private final Set<String> unbekannt = new HashSet<>();
    private final Map<UUID, Map<Long, Integer>> bedrockOffen = new HashMap<>();
    private final Map<UUID, Long> letzterHinweis = new HashMap<>();
    private final Set<UUID> globusDreht = new HashSet<>();
    /** Stücke, die gerade Musik machen ("besitzer/nr"): Ein Grammophon spielt nicht zweimal gleichzeitig. */
    private final Set<String> spielt = new HashSet<>();
    private final Vorschau vorschau;
    private Predicate<Block> baustelle = b -> false;
    /** Name eines Nachbarn zu seiner ID (für Hinweise an Lieblingsmöbeln). */
    private Function<String, String> nachbarName = id -> id;
    /** Lieblingsmöbel, bei denen schon gemeldet ist, dass sie keinen Platz finden ("stadt/nachbar"). */
    private final Set<String> ohnePlatz = new HashSet<>();
    private World welt;
    private int takt;
    private boolean ungespeichert;
    private long gespeichert;

    /** Die Entities eines aufgestellten Stücks (null = gerade nicht da, z. B. Chunk nicht geladen). */
    private static final class Ansicht {
        ItemDisplay modell;
        final Interaction[] klick;

        Ansicht(int zellen) {
            klick = new Interaction[zellen];
        }
    }

    /** Ein angeklicktes Möbelstück. */
    private record Treffer(Stadt stadt, Einrichtung.Stueck stueck, Moebel moebel, int zelle) {
    }

    /** Was ein Möbel mit eigener Aktion beim Rechtsklick macht (z. B. der Bienenkasten). */
    @FunctionalInterface
    public interface Handgriff {
        /** @param darf gehört zur Stadt der Gründer:in oder ihrer Freunde (oder Admin) */
        void klick(Player p, Stadt stadt, Einrichtung.Stueck stueck, Moebel moebel, boolean darf);
    }

    /** Wird gerufen, kurz bevor jemand ein Stück einpackt (z. B. damit der Honig nicht verloren geht). */
    @FunctionalInterface
    public interface BeimEinpacken {
        void einpacken(Player p, Stadt stadt, Einrichtung.Stueck stueck, Moebel moebel);
    }

    private final Map<Moebel.Aktion, Handgriff> handgriffe = new java.util.EnumMap<>(Moebel.Aktion.class);
    private final List<BeimEinpacken> beimEinpacken = new ArrayList<>();

    /**
     * @param sitze      null, wenn Sitzen ausgeschaltet ist (config.yml: sitzen.aktiv)
     * @param uhr        Ortszeit eines Spielers (für Stand- und Wanduhr)
     * @param hoechstens Möbel pro Stadt
     */
    public MoebelService(Plugin plugin, StadtService staedte, MoebelKatalog katalog, ItemFactory items, Geldbeutel beutel,
                         Platform platform, SpielstandService staende, SitzService sitze,
                         Function<Player, ZonedDateTime> uhr, Predicate<Player> imDialog, int hoechstens) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.staedte = staedte;
        this.katalog = katalog;
        this.items = items;
        this.beutel = beutel;
        this.platform = platform;
        this.staende = staende;
        this.sitze = sitze;
        this.uhr = uhr;
        this.imDialog = imDialog;
        this.hoechstens = Math.max(1, hoechstens);
        this.key = new NamespacedKey(plugin, "moebel");
        this.vorschau = new Vorschau(plugin, platform, this::modellItem);
    }

    public MoebelKatalog katalog() {
        return katalog;
    }

    /** Blöcke, auf die kein Möbel darf (Baustellen und Bauwerke der Stadtprojekte). */
    public void baustelle(Predicate<Block> p) {
        this.baustelle = p;
    }

    /** Woher die Namen der Nachbarn kommen (ID → Name). */
    public void nachbarNamen(Function<String, String> f) {
        this.nachbarName = f;
    }

    /** Eigene Aktion für alle Möbel mit dieser {@code aktion} aus moebel.yml. */
    public void handgriff(Moebel.Aktion a, Handgriff h) {
        handgriffe.put(a, h);
    }

    public void beimEinpacken(BeimEinpacken b) {
        beimEinpacken.add(b);
    }

    // ---- Start und Ende -----------------------------------------------------------------------------

    /** Liest die Einrichtung aller Städte ein und zeigt die Möbel in den geladenen Chunks. */
    public void start() {
        welt = staedte.welt();
        if (welt == null) return;
        int n = 0;
        Map<String, Integer> unbekannt = new LinkedHashMap<>();
        for (Stadt s : staedte.alle()) {
            for (Einrichtung.Stueck st : s.einrichtung().alle()) {
                if (katalog.moebel(st.moebel()).isEmpty()) {
                    unbekannt.merge(st.moebel(), 1, Integer::sum);
                    continue;
                }
                eintragen(s, st);
                n++;
            }
        }
        if (!unbekannt.isEmpty()) {
            log.warning(T.t("Möbel ohne Eintrag in moebel.yml bleiben unsichtbar stehen (Barrieren bleiben): {0}", unbekannt));
        }
        for (Chunk c : welt.getLoadedChunks()) {
            for (Entity e : c.getEntities()) {
                if (istMoebel(e)) e.remove();
            }
            if (c.isEntitiesLoaded()) zeigenIn(c.getX(), c.getZ());
        }
        if (n > 0) log.info(T.t("Möbel aufgestellt: {0}, Städte mit Möbeln: {1}.", n, staedte.alle().stream().filter(s -> s.einrichtung().anzahl() > 0).count()));
    }

    /** Entfernt alle Modelle und Vorschauen (Abschalten, Neuladen). Die Blöcke bleiben. */
    public void stop() {
        vorschau.alleWeg();
        for (Ansicht a : ansichten.values()) {
            if (a.modell != null) a.modell.remove();
            for (Interaction i : a.klick) {
                if (i != null) i.remove();
            }
        }
        ansichten.clear();
        if (ungespeichert) staedte.speichern();
        ungespeichert = false;
    }

    /** Gehört diese Entity zu einem Möbel? (Modell, Klickfläche oder Vorschau) */
    public boolean istMoebel(Entity e) {
        return e.getPersistentDataContainer().has(key, PersistentDataType.STRING) || vorschau.istGeist(e);
    }

    // ---- Verzeichnis --------------------------------------------------------------------------------

    private static String schluessel(UUID stadt, int nr) {
        return stadt + "/" + nr;
    }

    private Optional<Moebel> moebel(Einrichtung.Stueck st) {
        return katalog.moebel(st.moebel());
    }

    /** Die Chunks, die ein Stück berührt (Anker und alle Zellen). */
    private static Set<Long> chunks(Moebel m, Einrichtung.Stueck st) {
        Set<Long> out = new HashSet<>();
        out.add(Chunk.getChunkKey(st.x() >> 4, st.z() >> 4));
        for (Moebel.Zelle z : m.zellen()) {
            Raster.Pos w = st.welt(z.pos());
            out.add(Chunk.getChunkKey(w.x() >> 4, w.z() >> 4));
        }
        return out;
    }

    private void eintragen(Stadt s, Einrichtung.Stueck st) {
        Moebel m = moebel(st).orElseThrow();
        belegung.eintragen(s.besitzer(), m, st);
        String k = schluessel(s.besitzer(), st.nr());
        for (long c : chunks(m, st)) nachChunk.computeIfAbsent(c, x -> new HashSet<>()).add(k);
    }

    private void austragen(Stadt s, Einrichtung.Stueck st) {
        Moebel m = moebel(st).orElseThrow();
        belegung.austragen(s.besitzer(), m, st);
        String k = schluessel(s.besitzer(), st.nr());
        for (long c : chunks(m, st)) {
            Set<String> l = nachChunk.get(c);
            if (l == null) continue;
            l.remove(k);
            if (l.isEmpty()) nachChunk.remove(c);
        }
    }

    /** Stadt und Stück zu einem Schlüssel "uuid/nr". */
    private Optional<Map.Entry<Stadt, Einrichtung.Stueck>> aufloesen(String k) {
        int t = k.indexOf('/');
        if (t < 0) return Optional.empty();
        try {
            UUID id = UUID.fromString(k.substring(0, t));
            int nr = Integer.parseInt(k.substring(t + 1));
            return staedte.stadt(id).flatMap(s -> s.einrichtung().stueck(nr).map(st -> Map.entry(s, st)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private Optional<Treffer> treffer(Entity e) {
        if (!(e instanceof Interaction)) return Optional.empty();
        String wert = e.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (wert == null) return Optional.empty();
        int t = wert.lastIndexOf('/');
        if (t < 0) return Optional.empty();
        int zelle;
        try {
            zelle = Integer.parseInt(wert.substring(t + 1));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        return aufloesen(wert.substring(0, t)).flatMap(eintrag -> moebel(eintrag.getValue())
                .filter(m -> zelle >= 0 && zelle < m.zellen().size())
                .map(m -> new Treffer(eintrag.getKey(), eintrag.getValue(), m, zelle)));
    }

    // ---- Welt ---------------------------------------------------------------------------------------

    private Block block(Raster.Pos p) {
        return welt.getBlockAt(p.x(), p.y(), p.z());
    }

    private static Raster.Pos pos(Block b) {
        return new Raster.Pos(b.getX(), b.getY(), b.getZ());
    }

    /** Der Bedrock-Träger als BlockData, oder null, wenn dieser Server den Zustand nicht kennt. */
    private BlockData daten(String id) {
        if (unbekannt.contains(id)) return null;
        BlockData d = bloecke.get(id);
        if (d != null) return d;
        try {
            d = Bukkit.createBlockData(id);
        } catch (IllegalArgumentException e) {
            unbekannt.add(id);
            log.warning(T.t("Möbel: Diesen Block kennt der Server nicht: {0}. Bedrock-Spieler sehen das Möbel dort nicht.", id));
            return null;
        }
        bloecke.put(id, d);
        return d;
    }

    /** Darf beim Aufstellen weichen: Luft, Licht, Gras, Schneedecke … (kein Wasser). */
    static boolean frei(Block b) {
        Material t = b.getType();
        if (t.isAir() || t == Material.LIGHT) return true;
        return b.isReplaceable() && !b.isLiquid() && t != Material.WATER && t != Material.LAVA
                && t != Material.BUBBLE_COLUMN && t != Material.FIRE && t != Material.SOUL_FIRE;
    }

    /** Die Welt für {@link Platzierung}; Barrieren dieser Zellen gelten als frei (beim Drehen und Prüfen). */
    private Platzierung.Welt weltFuer(Set<Long> eigene) {
        return new Platzierung.Welt() {
            @Override
            public boolean frei(int x, int y, int z) {
                Block b = welt.getBlockAt(x, y, z);
                if (eigene.contains(new Raster.Pos(x, y, z).schluessel()) && b.getType() == Material.BARRIER) return true;
                return MoebelService.frei(b);
            }

            @Override
            public boolean traegt(int x, int y, int z, int dx, int dy, int dz) {
                Block b = welt.getBlockAt(x, y, z);
                if (b.getType() == Material.BARRIER) return false;
                BlockFace f = dy > 0 ? BlockFace.UP : dy < 0 ? BlockFace.DOWN
                        : dx > 0 ? BlockFace.EAST : dx < 0 ? BlockFace.WEST : dz > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
                return b.getBlockData().isFaceSturdy(f, dy < 0 ? BlockSupport.CENTER : BlockSupport.FULL);
            }
        };
    }

    /** Liegt hier eines der Lichter unter der Decke der Innenräume? (Die kommen beim Wegräumen zurück.) */
    private boolean raumlicht(Stadt s, Raster.Pos p) {
        Hausstufe innen = s.innenStufe();
        if (innen == null) return false;
        int[] m = staedte.hausMitte(s);
        return Raumplan.fuer(innen).lichter().contains(new Raumplan.Pos(p.x() - m[0], p.y() - Raumplan.Y, p.z() - m[1]));
    }

    private BlockData licht(int stufe) {
        return daten("minecraft:light[level=" + Math.max(1, Math.min(15, stufe)) + "]");
    }

    /** Setzt Barrieren und Licht eines Stücks. */
    private void bloeckeSetzen(Stadt s, Moebel m, Einrichtung.Stueck st) {
        for (Moebel.Zelle z : m.zellen()) {
            Raster.Pos p = st.welt(z.pos());
            Block b = block(p);
            if (z.fest()) {
                b.setBlockData(daten("minecraft:barrier"), false);
            } else if (z.licht() > 0) {
                if (st.an()) b.setBlockData(licht(z.licht()), false);
                else b.setBlockData(raumlicht(s, p) ? licht(RAUMLICHT) : daten("minecraft:air"), false);
            } else if (b.getType() != Material.LIGHT && b.getType() != Material.BARRIER && !b.getType().isAir()) {
                // Gras oder Schneedecke weicht. Eine Barriere gehört dem Möbel, das auf diesem Teppich steht
                b.setBlockData(daten("minecraft:air"), false);
            }
        }
    }

    /**
     * Barrieren und Licht der eigenen Möbel, wie sie in der Welt stehen sollen (für den Wiederaufbau). Jeder
     * Block zählt für sich, denn ein Sofa kann über eine Chunkgrenze ragen. Die Möbel der Nachbarn kommen mit
     * deren Häuschen wieder.
     */
    public List<Wiederaufbau.Bau> bauten(Stadt s) {
        List<Wiederaufbau.Bau> out = new ArrayList<>();
        for (Einrichtung.Stueck st : s.einrichtung().alle()) {
            Moebel m = moebel(st).orElse(null);
            if (m == null || st.vonNachbar()) continue;
            for (Moebel.Zelle z : m.zellen()) {
                if (!z.fest() && (z.licht() <= 0 || !st.an())) continue;
                Raster.Pos p = st.welt(z.pos());
                out.add(new Wiederaufbau.Bau(T.t("Möbel"), List.of(new Wiederaufbau.Stelle(p.x(), p.y(), p.z(),
                        z.fest() ? Material.BARRIER : Material.LIGHT)), fehlt -> bloeckeSetzen(s, m, st)));
            }
        }
        return out;
    }

    /** Nimmt Barrieren und Licht eines Stücks weg (nur was von uns ist). */
    private void bloeckeEntfernen(Stadt s, Moebel m, Einrichtung.Stueck st) {
        for (Moebel.Zelle z : m.zellen()) {
            Raster.Pos p = st.welt(z.pos());
            Block b = block(p);
            boolean unser = z.fest() ? b.getType() == Material.BARRIER : z.licht() > 0 && b.getType() == Material.LIGHT;
            if (unser) b.setBlockData(raumlicht(s, p) ? licht(RAUMLICHT) : daten("minecraft:air"), false);
        }
    }

    // ---- Ansicht (Java) -----------------------------------------------------------------------------

    private boolean entitiesGeladen(int x, int z) {
        return welt.isChunkLoaded(x >> 4, z >> 4) && welt.getChunkAt(x >> 4, z >> 4).isEntitiesLoaded();
    }

    /** Das Modell als Gegenstand (für ItemDisplays). */
    ItemStack modellItem(Moebel m, boolean an) {
        ItemStack st = ItemStack.of(ItemFactory.BASIS);
        NamespacedKey modell = NamespacedKey.fromString(an ? m.modell() : m.modellAus());
        st.editMeta(meta -> {
            if (modell != null) meta.setItemModel(modell);
            meta.setMaxStackSize(1);
        });
        return st;
    }

    /** Drehung eines Modells um die Mitte des Ankerblocks (die halbe Drehung des Clients ist ausgeglichen). */
    static Transformation transformation(int drehung, float groesse) {
        return new Transformation(new Vector3f(), new Quaternionf().rotateY((float) (-Math.PI / 2 * drehung)),
                new Vector3f(groesse, groesse, groesse), ItemFactory.wieGezeichnet());
    }

    private void zeigen(Stadt s, Einrichtung.Stueck st) {
        Optional<Moebel> om = moebel(st);
        if (om.isEmpty() || welt == null) return;
        Moebel m = om.get();
        String k = schluessel(s.besitzer(), st.nr());
        Ansicht a = ansichten.computeIfAbsent(k, x -> new Ansicht(m.zellen().size()));
        if ((a.modell == null || !a.modell.isValid()) && entitiesGeladen(st.x(), st.z())) {
            a.modell = welt.spawn(new Location(welt, st.x() + 0.5, st.y() + 0.5, st.z() + 0.5), ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setItemStack(modellItem(m, st.an()));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setTransformation(transformation(st.drehung(), 1f));
                d.setViewRange(0.75f);
                d.getPersistentDataContainer().set(key, PersistentDataType.STRING, k);
            });
        }
        for (int i = 0; i < m.zellen().size(); i++) {
            Moebel.Zelle z = m.zellen().get(i);
            Raster.Pos w = st.welt(z.pos());
            if ((a.klick[i] != null && a.klick[i].isValid()) || !entitiesGeladen(w.x(), w.z())) continue;
            a.klick[i] = klickflaeche(w, z, st.drehung(), k + "/" + i);
        }
    }

    /**
     * Eine Interaction für einen Block. Bei festen Blöcken etwas größer als die Barriere (sonst gewinnt
     * beim Anklicken der Block), sonst so groß wie der sichtbare Teil (quadratisch, das geht nicht anders).
     */
    private Interaction klickflaeche(Raster.Pos w, Moebel.Zelle z, int drehung, String wert) {
        double breite;
        double hoehe;
        double cx = 0.5;
        double cz = 0.5;
        double y0;
        if (z.fest()) {
            breite = 1.02;
            hoehe = 1.02;
            y0 = -0.01;
        } else {
            Moebel.Box b = Raster.box(z.box(), drehung);
            breite = Math.max(0.25, Math.max(b.x2() - b.x1(), b.z2() - b.z1()) / 16.0) + 0.02;
            hoehe = Math.max(0.1, (b.y2() - b.y1()) / 16.0) + 0.02;
            cx = (b.x1() + b.x2()) / 32.0;
            cz = (b.z1() + b.z2()) / 32.0;
            y0 = b.y1() / 16.0 - 0.01;
        }
        float fb = (float) breite;
        float fh = (float) hoehe;
        return welt.spawn(new Location(welt, w.x() + cx, w.y() + y0, w.z() + cz), Interaction.class, it -> {
            it.setPersistent(false);
            it.setInteractionWidth(fb);
            it.setInteractionHeight(fh);
            it.setResponsive(true);
            it.getPersistentDataContainer().set(key, PersistentDataType.STRING, wert);
        });
    }

    private void verstecken(String k) {
        Ansicht a = ansichten.remove(k);
        if (a == null) return;
        if (a.modell != null) a.modell.remove();
        for (Interaction i : a.klick) {
            if (i != null) i.remove();
        }
    }

    private void zeigenIn(int cx, int cz) {
        Set<String> l = nachChunk.get(Chunk.getChunkKey(cx, cz));
        if (l == null) return;
        for (String k : List.copyOf(l)) aufloesen(k).ifPresent(e -> zeigen(e.getKey(), e.getValue()));
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        if (welt == null || !e.getWorld().equals(welt)) return;
        for (Entity x : e.getEntities()) {
            if (istMoebel(x)) x.remove(); // nur zur Sicherheit, die Entities sind nicht dauerhaft
        }
        Chunk c = e.getChunk();
        zeigenIn(c.getX(), c.getZ());
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent e) {
        if (welt == null || !e.getWorld().equals(welt)) return;
        Chunk c = e.getChunk();
        Set<String> l = nachChunk.get(c.getChunkKey());
        if (l == null) return;
        for (String k : List.copyOf(l)) {
            Ansicht a = ansichten.get(k);
            if (a == null) continue;
            if (a.modell != null && imChunk(a.modell, c)) {
                a.modell.remove();
                a.modell = null;
            }
            for (int i = 0; i < a.klick.length; i++) {
                if (a.klick[i] != null && imChunk(a.klick[i], c)) {
                    a.klick[i].remove();
                    a.klick[i] = null;
                }
            }
            boolean leer = a.modell == null;
            for (Interaction i : a.klick) leer &= i == null;
            if (leer) ansichten.remove(k);
        }
    }

    private static boolean imChunk(Entity e, Chunk c) {
        Location l = e.getLocation();
        return l.getBlockX() >> 4 == c.getX() && l.getBlockZ() >> 4 == c.getZ();
    }

    // ---- Ansicht (Bedrock) --------------------------------------------------------------------------

    /** Was ein Bedrock-Spieler an dieser Stelle sehen soll: Möbel (vor Teppich) oder der echte Block. */
    private BlockData bedrockBlock(Raster.Pos p) {
        Optional<Belegung.Platz> platz = belegung.platz(p);
        if (platz.isPresent()) {
            Belegung.Platz pl = platz.get();
            Optional<Einrichtung.Stueck> st = staedte.stadt(pl.stadt()).flatMap(s -> s.einrichtung().stueck(pl.nr()));
            Optional<Moebel.Zelle> zelle = pl.moebel().zellen().stream().filter(z -> z.pos().equals(pl.zelle())).findFirst();
            if (st.isPresent() && zelle.isPresent()) {
                BlockData d = daten(zelle.get().traeger(st.get().drehung(), st.get().an()));
                if (d != null) return d;
            }
        }
        return block(p).getBlockData();
    }

    /** Schickt allen Bedrock-Spielern, die diese Blöcke sehen, die Möbelblöcke (oder die echten Blöcke). */
    private void bedrockAktualisieren(Collection<Raster.Pos> positionen) {
        if (welt == null || positionen.isEmpty() || !platform.hasFloodgate()) return;
        Map<Long, List<Raster.Pos>> nachChunks = new HashMap<>();
        for (Raster.Pos p : positionen) nachChunks.computeIfAbsent(Chunk.getChunkKey(p.x() >> 4, p.z() >> 4), x -> new ArrayList<>()).add(p);
        Map<Player, Map<Position, BlockData>> senden = new HashMap<>();
        for (List<Raster.Pos> liste : nachChunks.values()) {
            Raster.Pos erste = liste.getFirst();
            for (Player p : welt.getPlayersSeeingChunk(erste.x() >> 4, erste.z() >> 4)) {
                if (!platform.isBedrock(p)) continue;
                Map<Position, BlockData> m = senden.computeIfAbsent(p, x -> new HashMap<>());
                for (Raster.Pos pos : liste) m.put(Position.block(pos.x(), pos.y(), pos.z()), bedrockBlock(pos));
            }
        }
        senden.forEach((p, m) -> p.sendMultiBlockChange(m));
    }

    /** Alle Möbelblöcke in einem Chunk für einen Bedrock-Spieler. */
    private void bedrockChunk(Player p, long chunk) {
        Set<String> l = nachChunk.get(chunk);
        if (l == null) return;
        Map<Position, BlockData> m = new HashMap<>();
        for (String k : l) {
            aufloesen(k).ifPresent(e -> moebel(e.getValue()).ifPresent(mo -> {
                for (Moebel.Zelle z : mo.zellen()) {
                    Raster.Pos w = e.getValue().welt(z.pos());
                    if (Chunk.getChunkKey(w.x() >> 4, w.z() >> 4) != chunk) continue;
                    m.put(Position.block(w.x(), w.y(), w.z()), bedrockBlock(w));
                }
            }));
        }
        if (!m.isEmpty()) p.sendMultiBlockChange(m);
    }

    @EventHandler
    public void onChunkGesendet(PlayerChunkLoadEvent e) {
        if (welt == null || !e.getWorld().equals(welt) || !platform.isBedrock(e.getPlayer())) return;
        long c = e.getChunk().getChunkKey();
        if (!nachChunk.containsKey(c)) return;
        // erst senden, wenn der Chunk sicher beim Spieler ist
        bedrockOffen.computeIfAbsent(e.getPlayer().getUniqueId(), x -> new HashMap<>()).put(c, takt);
    }

    /**
     * Nach einem Klick schickt der Server die angeklickten Blöcke neu (mit dem echten Zustand). Für
     * Bedrock-Spieler die Möbel in der Nähe gleich wieder darüberlegen.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onKlickBedrock(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || welt == null || !b.getWorld().equals(welt) || !platform.isBedrock(e.getPlayer())) return;
        List<Raster.Pos> nah = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Raster.Pos p = new Raster.Pos(b.getX() + dx, b.getY() + dy, b.getZ() + dz);
                    if (belegung.belegt(p)) nah.add(p);
                }
            }
        }
        if (nah.isEmpty()) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            Map<Position, BlockData> m = new HashMap<>();
            for (Raster.Pos pos : nah) m.put(Position.block(pos.x(), pos.y(), pos.z()), bedrockBlock(pos));
            p.sendMultiBlockChange(m);
        });
    }

    // ---- Aufstellen ---------------------------------------------------------------------------------

    /** Wohin ein Möbel käme, wenn der Spieler jetzt klickt. */
    record Ziel(Moebel moebel, int x, int y, int z, int drehung, Platzierung.Ergebnis ergebnis) {
        Einrichtung.Stueck probe() {
            return new Einrichtung.Stueck(0, moebel.id(), x, y, z, drehung, true);
        }
    }

    /** Ziel bei einem Klick auf einen Block (Seite = angeklickte Fläche). */
    private Ziel zielBlock(Player p, Moebel m, Block geklickt, BlockFace seite) {
        Block zelle = frei(geklickt) && !belegung.belegt(pos(geklickt)) && geklickt.getType() != Material.LIGHT
                && !geklickt.getType().isAir() ? geklickt : geklickt.getRelative(seite);
        int d = Raster.drehung(p.getLocation().getYaw());
        if (m.typ() == Moebel.Typ.WAND && seite.getModY() == 0) {
            int w = Raster.drehungZu(seite.getModX(), seite.getModZ());
            if (w >= 0) d = w;
        }
        return new Ziel(m, zelle.getX(), zelle.getY(), zelle.getZ(), d, pruefen(p, m, zelle.getX(), zelle.getY(), zelle.getZ(), d));
    }

    /** Ziel bei einem Klick auf ein Möbel: Kleines kommt auf die Ablage. */
    private Optional<Ziel> zielMoebel(Player p, Moebel m, Treffer t) {
        if (m.typ() != Moebel.Typ.KLEIN) return Optional.empty();
        Raster.Pos zelle = t.stueck().welt(t.moebel().zellen().get(t.zelle()).pos());
        if (!t.moebel().istAblage(t.moebel().zellen().get(t.zelle()).pos())) {
            return Optional.of(new Ziel(m, zelle.x(), zelle.y() + 1, zelle.z(), 0, Platzierung.Ergebnis.KEINE_ABLAGE));
        }
        Raster.Pos oben = zelle.oben();
        int d = Raster.drehung(p.getLocation().getYaw());
        return Optional.of(new Ziel(m, oben.x(), oben.y(), oben.z(), d, pruefen(p, m, oben.x(), oben.y(), oben.z(), d)));
    }

    /** Alle Regeln: Stadt, Erlaubnis, Anzahl, Platz, Halt und niemand im Weg. */
    private Platzierung.Ergebnis pruefen(Player p, Moebel m, int x, int y, int z, int d) {
        if (welt == null || !p.getWorld().equals(welt)) return Platzierung.Ergebnis.NICHT_HIER;
        Optional<Stadt> s = staedte.stadtBei(new Location(welt, x, y, z));
        if (s.isEmpty()) return Platzierung.Ergebnis.NICHT_HIER;
        Einrichtung.Stueck probe = new Einrichtung.Stueck(0, m.id(), x, y, z, d, true);
        for (Moebel.Zelle zelle : m.zellen()) {
            Raster.Pos w = probe.welt(zelle.pos());
            if (w.y() < welt.getMinHeight() || w.y() >= welt.getMaxHeight()) return Platzierung.Ergebnis.KEIN_PLATZ;
            Location l = new Location(welt, w.x(), w.y(), w.z());
            if (!staedte.stadtBei(l).map(o -> o.besitzer().equals(s.get().besitzer())).orElse(false)) {
                return Platzierung.Ergebnis.GRENZE;
            }
            if (!staedte.darfBauen(p, l)) return Platzierung.Ergebnis.NICHT_HIER;
            if (baustelle.test(l.getBlock())) return Platzierung.Ergebnis.BAUSTELLE;
        }
        if (s.get().einrichtung().anzahlOhneNachbarn() >= hoechstens) return Platzierung.Ergebnis.ZU_VIELE;
        Platzierung.Ergebnis e = Platzierung.pruefen(m, x, y, z, d, weltFuer(Set.of()), belegung);
        if (!e.ok()) return e;
        return jemandImWeg(m, probe) ? Platzierung.Ergebnis.JEMAND : Platzierung.Ergebnis.OK;
    }

    /** Steht jemand (Spieler, Tier, Nachbar) in einem festen Block des Stücks? */
    private boolean jemandImWeg(Moebel m, Einrichtung.Stueck probe) {
        for (Moebel.Zelle zelle : m.zellen()) {
            if (!zelle.fest()) continue;
            Raster.Pos w = probe.welt(zelle.pos());
            BoundingBox box = new BoundingBox(w.x(), w.y(), w.z(), w.x() + 1, w.y() + 1, w.z() + 1);
            boolean jemand = !welt.getNearbyEntities(box, en -> en instanceof LivingEntity
                    && !(en instanceof ArmorStand a && a.isMarker())).isEmpty();
            if (jemand) return true;
        }
        return false;
    }

    /** Stellt auf (Prüfung vorher bestanden). @param nachbar wem es gehört (null = der Stadt) */
    private Einrichtung.Stueck aufstellen(Stadt s, Moebel m, int x, int y, int z, int d, String nachbar) {
        Einrichtung.Stueck st = s.einrichtung().aufstellen(m.id(), x, y, z, d, true, nachbar);
        eintragen(s, st);
        bloeckeSetzen(s, m, st);
        zeigen(s, st);
        bedrockAktualisieren(zellen(m, st));
        geaendert();
        if (nachbar == null && m.lampe()) hauslicht.accept(s);
        return st;
    }

    private static List<Raster.Pos> zellen(Moebel m, Einrichtung.Stueck st) {
        return m.zellen().stream().map(z -> st.welt(z.pos())).toList();
    }

    /** Ein Spieler stellt das Möbel aus seiner Hand auf. */
    private void aufstellenAusHand(Player p, Ziel ziel) {
        if (!ziel.ergebnis().ok()) {
            hinweis(p, ziel.ergebnis().text());
            beutel.klang(p, "ui.fehler");
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!items.is(hand, ziel.moebel().id())) return;
        Stadt s = staedte.stadtBei(new Location(welt, ziel.x(), ziel.y(), ziel.z())).orElse(null);
        if (s == null) return;
        if (p.getGameMode() != GameMode.CREATIVE) hand.setAmount(hand.getAmount() - 1);
        Einrichtung.Stueck st = aufstellen(s, ziel.moebel(), ziel.x(), ziel.y(), ziel.z(), ziel.drehung(), null);
        klang(st, ziel.moebel(), true);
        welt.spawnParticle(Particle.CLOUD, st.x() + 0.5, st.y() + 0.3, st.z() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
        entdecken(p, ziel.moebel());
        if (s.einrichtung().anzahlOhneNachbarn() <= 2) {
            hinweis(p, T.t("{0} steht! Linksklick packt es wieder ein, Schleichen + Rechtsklick dreht es.", ziel.moebel().name()));
        }
    }

    /** Trägt ein Möbel in den Katalog des Spielers ein (einmal besessen = nachbestellbar). */
    public void entdecken(Player p, Moebel m) {
        entdecken(p, m, null);
    }

    /**
     * Trägt ein Möbel in den Katalog ein, falls es neu ist, und sagt es mit einem Link zum Katalog.
     * Preise wie die Pokale vom Naturtag lassen sich nicht abgucken, nur gewinnen.
     *
     * @param bei bei wem es abgeguckt wurde (null = selbst gehabt)
     */
    public void entdecken(Player p, Moebel m, String bei) {
        if (bei != null && !katalog.nachbestellbar(m)) {
            hinweis(p, T.t("{0}: nur zu gewinnen, nicht zum Nachbestellen.", m.name()));
            return;
        }
        var stand = staende.get(p);
        if (!stand.moebelEntdecken(m.id())) return;
        long n = katalog.alle().stream().filter(x -> stand.kenntMoebel(x.id())).count();
        p.sendMessage(Component.text("✿ " + (bei == null ? T.t("Neu in deinem Möbelkatalog: ") : T.t("Bei {0} abgeguckt: ", bei)), AKZENT)
                .append(Component.text(m.name(), SANFT))
                .append(Component.text(T.t(" ({0} von {1})", n, katalog.groesse()), SANFT))
                .hoverEvent(HoverEvent.showText(Component.text(T.t("Momo baut alles nach, was im Katalog steht. Klick öffnet ihn."))))
                .clickEvent(ClickEvent.runCommand(T.t("/pfote katalog"))));
        if (bei != null) beutel.klang(p, "ui.seite");
    }

    @SuppressWarnings("deprecation") // isInteractable: eine bessere Abfrage gibt es in der API noch nicht
    @EventHandler(priority = EventPriority.HIGH)
    public void onAufstellen(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        Optional<Moebel> m = items.id(e.getItem()).flatMap(katalog::moebel);
        Block b = e.getClickedBlock();
        if (m.isEmpty() || b == null) return;
        if (e.useItemInHand() == Event.Result.DENY) return;
        // Türen, Truhen und Schalter gehen vor (außer beim Schleichen), wie bei normalen Blöcken
        if (!p.isSneaking() && b.getType().isInteractable() && b.getType() != Material.BARRIER) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);
        if (welt == null || !b.getWorld().equals(welt)) {
            hinweis(p, T.t("Möbel kannst du in deiner Stadt aufstellen, drinnen und draußen."));
            return;
        }
        aufstellenAusHand(p, zielBlock(p, m.get(), b, e.getBlockFace()));
    }

    // ---- Klicks auf Möbel ---------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRechtsklick(PlayerInteractEntityEvent e) {
        Optional<Treffer> t = treffer(e.getRightClicked());
        if (t.isEmpty()) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (imDialog.test(p)) return;
        Treffer tr = t.get();
        Optional<Moebel> inHand = items.id(p.getInventory().getItemInMainHand()).flatMap(katalog::moebel);
        if (inHand.isPresent()) {
            Optional<Ziel> ziel = zielMoebel(p, inHand.get(), tr);
            if (ziel.isPresent()) aufstellenAusHand(p, ziel.get());
            else hinweis(p, T.t("Stell {0} daneben auf den Boden.", inHand.get().mitArtikelAkk()));
            return;
        }
        // Möbel aus anderen Städten und von Nachbarn zeichnet Momo ab: Sie kommen in den eigenen Katalog
        String nachbar = tr.stueck().nachbar();
        if (!staende.get(p).kenntMoebel(tr.moebel().id())) {
            entdecken(p, tr.moebel(), nachbar != null ? nachbarName.apply(nachbar)
                    : tr.stadt().besitzer().equals(p.getUniqueId()) ? null : tr.stadt().besitzerName());
        }
        boolean darf = nachbar == null && (tr.stadt().darfBauen(p.getUniqueId()) || staedte.baumodus(p));
        if (p.isSneaking()) {
            if (darf) drehen(p, tr);
            else if (nachbar != null) hinweis(p, T.t("{0} mag es genau so, wie es steht.", nachbarName.apply(nachbar)));
            else hinweis(p, T.t("Drehen dürfen hier nur {0} und Freunde.", tr.stadt().besitzerName()));
            return;
        }
        if (!tr.moebel().sitze().isEmpty() && sitze != null) {
            if (p.getInventory().getItemInMainHand().isEmpty()) sitzen(p, tr);
            else hinweis(p, T.t("Zum Hinsetzen brauchst du eine freie Hand."));
            return;
        }
        if (tr.moebel().lampe()) {
            if (darf) schalten(tr.stadt(), tr.stueck(), tr.moebel(), !tr.stueck().an());
            else if (nachbar != null) hinweis(p, T.t("{0} lässt das Licht gern an, bis Schlafenszeit ist.", nachbarName.apply(nachbar)));
            else hinweis(p, T.t("Das Licht schalten hier nur {0} und Freunde.", tr.stadt().besitzerName()));
            return;
        }
        Handgriff h = handgriffe.get(tr.moebel().aktion());
        if (h != null) {
            h.klick(p, tr.stadt(), tr.stueck(), tr.moebel(), darf);
            return;
        }
        switch (tr.moebel().aktion()) {
            case UHR -> uhrZeigen(p, tr);
            case GLOBUS -> globus(p, tr);
            case BUCH -> buch(p, tr);
            case WALZER -> musik(p, tr, Moebelmusik.WALZER, T.t("Es knistert, dann spielt ein Walzer. Eins, zwei, drei …"));
            case TROMMELN -> musik(p, tr, Moebelmusik.WIRBEL, T.t("Bumm, bumm, ba-dumm!"));
            case MIKROSKOP -> mikroskop(p);
            case WERKBANK -> werkbank(p);
            case KEINE, BIENEN -> hinweis(p, tr.moebel().name() + " · " + tr.moebel().text());
        }
    }

    /** Kommt bei Interactions schon abgebrochen an (sie lassen sich nicht wirklich angreifen). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onLinksklick(PrePlayerAttackEntityEvent e) {
        Optional<Treffer> t = treffer(e.getAttacked());
        if (t.isEmpty()) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Treffer tr = t.get();
        if (tr.stueck().vonNachbar()) {
            String wem = nachbarName.apply(tr.stueck().nachbar());
            hinweis(p, staende.get(p).kenntMoebel(tr.moebel().id()) ? T.t("Das gehört {0} und bleibt hier stehen.", wem)
                    : T.t("Das gehört {0}. Mit Rechtsklick guckst du es dir ab.", wem));
            return;
        }
        if (!tr.stadt().darfBauen(p.getUniqueId()) && !staedte.baumodus(p)) {
            hinweis(p, T.t("Das gehört zur Einrichtung von {0}.", tr.stadt().besitzerName()));
            return;
        }
        einpacken(p, tr.stadt(), tr.stueck());
    }

    /** Was auf den Ablagen eines Stücks steht. */
    private List<Einrichtung.Stueck> obendrauf(Stadt s, Moebel m, Einrichtung.Stueck st) {
        List<Einrichtung.Stueck> out = new ArrayList<>();
        for (Raster.Pos a : m.ablage()) {
            belegung.platz(Belegung.Ebene.RAUM, st.welt(a).oben())
                    .filter(pl -> pl.moebel().typ() == Moebel.Typ.KLEIN)
                    .flatMap(pl -> staedte.stadt(pl.stadt()).flatMap(o -> o.einrichtung().stueck(pl.nr())))
                    .ifPresent(out::add);
        }
        return out;
    }

    /** Nimmt ein Stück weg (ohne es jemandem zu geben). @return das Möbel als Gegenstand */
    private Optional<ItemStack> wegraeumen(Stadt s, Einrichtung.Stueck st) {
        Optional<Moebel> om = moebel(st);
        if (om.isEmpty()) return Optional.empty();
        Moebel m = om.get();
        String k = schluessel(s.besitzer(), st.nr());
        if (sitze != null) sitze.aufstehen(platz -> platz instanceof String ps && ps.startsWith(k + "/"));
        verstecken(k);
        austragen(s, st);
        bloeckeEntfernen(s, m, st);
        s.einrichtung().wegnehmen(st.nr());
        bedrockAktualisieren(zellen(m, st));
        geaendert();
        if (!st.vonNachbar() && m.lampe()) hauslicht.accept(s);
        return Optional.of(items.create(m.id(), 1));
    }

    /** Packt ein Stück ein (und was darauf steht) und gibt es dem Spieler. */
    public void einpacken(Player p, Stadt s, Einrichtung.Stueck st) {
        Optional<Moebel> om = moebel(st);
        if (om.isEmpty()) return;
        for (BeimEinpacken b : beimEinpacken) b.einpacken(p, s, st, om.get());
        List<Einrichtung.Stueck> mit = obendrauf(s, om.get(), st);
        int dazu = 0;
        for (Einrichtung.Stueck oben : mit) {
            Optional<Moebel> mo = moebel(oben);
            Optional<ItemStack> it = wegraeumen(s, oben);
            if (it.isPresent()) {
                geben(p, it.get());
                mo.ifPresent(x -> entdecken(p, x));
                dazu++;
            }
        }
        Optional<ItemStack> it = wegraeumen(s, st);
        if (it.isEmpty()) return;
        geben(p, it.get());
        entdecken(p, om.get());
        klang(st, om.get(), false);
        hinweis(p, T.t("{0} eingepackt{1}", om.get().name(), (dazu == 0 ? "." : dazu == 1 ? T.t(", dazu eine Sache darauf.")
                : T.t(", dazu {0} Sachen darauf.", dazu))));
    }

    private void geben(Player p, ItemStack st) {
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    private void drehen(Player p, Treffer tr) {
        Stadt s = tr.stadt();
        Einrichtung.Stueck st = tr.stueck();
        Moebel m = tr.moebel();
        if (!obendrauf(s, m, st).isEmpty()) {
            hinweis(p, T.t("Räum erst ab, was auf {0} steht.", m.mitArtikelDat()));
            return;
        }
        Set<Long> eigene = new HashSet<>();
        for (Raster.Pos w : zellen(m, st)) eigene.add(w.schluessel());
        austragen(s, st);
        Platzierung.Welt w = weltFuer(eigene);
        int neu = -1;
        for (int k = 1; k <= 3 && neu < 0; k++) {
            int d = (st.drehung() + k) % 4;
            if (m.typ() == Moebel.Typ.WAND) break; // Wandbilder hängen an ihrer Wand
            Einrichtung.Stueck probe = st.gedreht(d);
            boolean innen = true;
            for (Raster.Pos z : zellen(m, probe)) {
                Location l = new Location(welt, z.x(), z.y(), z.z());
                innen &= staedte.darfBauen(p, l) && staedte.stadtBei(l).map(o -> o.besitzer().equals(s.besitzer())).orElse(false);
            }
            if (innen && Platzierung.pruefen(m, st.x(), st.y(), st.z(), d, w, belegung).ok()) neu = d;
        }
        if (neu < 0) {
            eintragen(s, st);
            hinweis(p, m.typ() == Moebel.Typ.WAND ? T.t("{0} hängt an seiner Wand fest. Zum Umhängen einpacken.", m.name())
                    : T.t("Zum Drehen ist hier nicht genug Platz."));
            beutel.klang(p, "ui.fehler");
            return;
        }
        String k = schluessel(s.besitzer(), st.nr());
        if (sitze != null) sitze.aufstehen(platz -> platz instanceof String ps && ps.startsWith(k + "/"));
        List<Raster.Pos> vorher = zellen(m, st);
        bloeckeEntfernen(s, m, st);
        Einrichtung.Stueck gedreht = st.gedreht(neu);
        s.einrichtung().ersetzen(gedreht);
        eintragen(s, gedreht);
        bloeckeSetzen(s, m, gedreht);
        Ansicht a = ansichten.get(k);
        if (a != null) {
            for (int i = 0; i < a.klick.length; i++) {
                if (a.klick[i] != null) a.klick[i].remove();
                a.klick[i] = null;
            }
            if (a.modell != null && a.modell.isValid()) {
                a.modell.setInterpolationDelay(0);
                a.modell.setInterpolationDuration(4);
                a.modell.setTransformation(transformation(neu, 1f));
            }
        }
        zeigen(s, gedreht);
        List<Raster.Pos> alle = new ArrayList<>(vorher);
        alle.addAll(zellen(m, gedreht));
        bedrockAktualisieren(alle);
        welt.playSound(new Location(welt, st.x() + 0.5, st.y() + 0.5, st.z() + 0.5), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.7f, 1.2f);
        geaendert();
    }

    private void schalten(Stadt s, Einrichtung.Stueck st, Moebel m, boolean an) {
        Einrichtung.Stueck neu = st.geschaltet(an);
        s.einrichtung().ersetzen(neu);
        bloeckeSetzen(s, m, neu);
        Ansicht a = ansichten.get(schluessel(s.besitzer(), neu.nr()));
        if (a != null && a.modell != null && a.modell.isValid()) a.modell.setItemStack(modellItem(m, neu.an()));
        bedrockAktualisieren(zellen(m, neu));
        welt.playSound(new Location(welt, neu.x() + 0.5, neu.y() + 0.5, neu.z() + 0.5), Sound.BLOCK_LEVER_CLICK,
                SoundCategory.BLOCKS, 0.5f, neu.an() ? 1.4f : 0.9f);
        geaendert();
        if (!neu.vonNachbar()) hauslicht.accept(s);
    }

    private void sitzen(Player p, Treffer tr) {
        Moebel m = tr.moebel();
        Einrichtung.Stueck st = tr.stueck();
        // der Sitz, der der angeklickten Zelle am nächsten ist
        Raster.Pos zelle = Raster.zelle(m.zellen().get(tr.zelle()).pos(), st.drehung());
        double zx = zelle.x() * 16 + 8;
        double zz = zelle.z() * 16 + 8;
        int beste = -1;
        double abstand = Double.MAX_VALUE;
        for (int i = 0; i < m.sitze().size(); i++) {
            String platz = schluessel(tr.stadt().besitzer(), st.nr()) + "/" + i;
            if (sitze.besetzt(platz)) continue;
            Moebel.Punkt s = Raster.punkt(m.sitze().get(i), st.drehung());
            double a = (s.x() - zx) * (s.x() - zx) + (s.z() - zz) * (s.z() - zz);
            if (a < abstand) {
                abstand = a;
                beste = i;
            }
        }
        if (beste < 0) {
            hinweis(p, T.t("Da sitzt schon jemand."));
            return;
        }
        Moebel.Punkt s = Raster.punkt(m.sitze().get(beste), st.drehung());
        Location ort = new Location(welt, st.x() + s.x() / 16.0, st.y() + s.y() / 16.0, st.z() + s.z() / 16.0);
        if (p.getEyeLocation().distanceSquared(ort) > REICHWEITE * REICHWEITE) return;
        Stadt stadt = tr.stadt();
        int nr = st.nr();
        sitze.sitzen(p, ort, Raster.sitzBlick(st.drehung()), schluessel(stadt.besitzer(), nr) + "/" + beste,
                () -> stadt.einrichtung().stueck(nr).isPresent());
    }

    private void uhrZeigen(Player p, Treffer tr) {
        ZonedDateTime t = uhr.apply(p);
        hinweis(p, T.t("{0}: {1}. Tick, tack.", tr.moebel().name(), Formate.uhr(t.getHour(), t.getMinute())));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, SoundCategory.BLOCKS, 0.4f, 0.5f + t.getHour() / 24f);
    }

    private void buch(Player p, Treffer tr) {
        List<String> b = katalog.buecher();
        if (b.isEmpty()) return;
        String titel = b.get(ThreadLocalRandom.current().nextInt(b.size()));
        hinweis(p, T.t("Du blätterst in „{0}“.", titel));
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.8f, 1f);
    }

    /** Grammophon und Schlagzeug: ein kleines Stück am Möbel, für alle in der Nähe zu hören. */
    private void musik(Player p, Treffer tr, List<Moebelmusik.Ton> stueck, String text) {
        String k = schluessel(tr.stadt().besitzer(), tr.stueck().nr());
        if (stueck.isEmpty() || !spielt.add(k)) return;
        Einrichtung.Stueck st = tr.stueck();
        Location ort = new Location(welt, st.x() + 0.5, st.y() + 0.6, st.z() + 0.5);
        hinweis(p, text);
        if (stueck == Moebelmusik.WALZER) {
            welt.playSound(ort, Sound.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.RECORDS, 0.6f, 1.2f);
        }
        new BukkitRunnable() {
            int tick;
            int naechster;

            @Override
            public void run() {
                while (naechster < stueck.size() && stueck.get(naechster).tick() <= tick) {
                    Moebelmusik.Ton ton = stueck.get(naechster++);
                    welt.playSound(ort, klang(ton.klang()), SoundCategory.RECORDS, ton.laut(), ton.tonhoehe());
                }
                tick++;
                if (naechster < stueck.size() && stadtHatNoch(tr.stadt(), st.nr())) return;
                spielt.remove(k);
                cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static Sound klang(Moebelmusik.Instrument i) {
        return switch (i) {
            case HARFE -> Sound.BLOCK_NOTE_BLOCK_HARP;
            case BASS -> Sound.BLOCK_NOTE_BLOCK_BASS;
            case GROSSE_TROMMEL -> Sound.BLOCK_NOTE_BLOCK_BASEDRUM;
            case KLEINE_TROMMEL -> Sound.BLOCK_NOTE_BLOCK_SNARE;
            case KLICK -> Sound.BLOCK_NOTE_BLOCK_HAT;
            case GLOCKENSPIEL -> Sound.BLOCK_NOTE_BLOCK_CHIME;
        };
    }

    private static boolean stadtHatNoch(Stadt s, int nr) {
        return s.einrichtung().stueck(nr).isPresent();
    }

    private void mikroskop(Player p) {
        List<String> funde = katalog.mikroskop();
        if (funde.isEmpty()) return;
        hinweis(p, T.t("Unter dem Mikroskop: {0}", funde.get(ThreadLocalRandom.current().nextInt(funde.size()))));
        p.playSound(p.getLocation(), Sound.ITEM_SPYGLASS_USE, SoundCategory.BLOCKS, 0.8f, 1.2f);
    }

    /** An der Werkbank wird gebastelt: Sie öffnet das Handwerksfeld von Minecraft (3 × 3). */
    private void werkbank(Player p) {
        p.playSound(p.getLocation(), Sound.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 0.5f, 1.3f);
        MenuType.CRAFTING.builder().checkReachable(false).build(p).open();
    }

    /** Der Globus dreht sich und zeigt auf eine Stadt, die man besuchen kann. */
    private void globus(Player p, Treffer tr) {
        if (!globusDreht.add(p.getUniqueId())) return;
        Ansicht a = ansichten.get(schluessel(tr.stadt().besitzer(), tr.stueck().nr()));
        ItemDisplay d = a == null ? null : a.modell;
        int start = tr.stueck().drehung();
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.BLOCKS, 0.6f, 0.6f);
        new BukkitRunnable() {
            int schritt;

            @Override
            public void run() {
                schritt++;
                if (d != null && d.isValid()) {
                    d.setInterpolationDelay(0);
                    d.setInterpolationDuration(5);
                    // in Dritteln weiter, zwei Runden, dann wieder wie aufgestellt
                    float winkel = schritt >= 7 ? 0 : (float) (-Math.PI * 2 / 3 * schritt);
                    d.setTransformation(new Transformation(new Vector3f(),
                            new Quaternionf().rotateY((float) (-Math.PI / 2 * start) + winkel), new Vector3f(1, 1, 1),
                            ItemFactory.wieGezeichnet()));
                }
                if (schritt < 7) return;
                cancel();
                globusDreht.remove(p.getUniqueId());
                if (p.isOnline()) globusZiel(p, tr.stadt());
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    private void globusZiel(Player p, Stadt hier) {
        List<Stadt> ziele = staedte.alle().stream()
                .filter(s -> !s.besitzer().equals(hier.besitzer()) && !s.besitzer().equals(p.getUniqueId()))
                .filter(s -> s.darfBesuchen(p.getUniqueId()))
                .toList();
        if (ziele.isEmpty()) {
            hinweis(p, T.t("Der Globus bleibt stehen. Dein Finger zeigt … auf die Lindengasse! Dort warst du bestimmt schon."));
            return;
        }
        Stadt ziel = ziele.get(ThreadLocalRandom.current().nextInt(ziele.size()));
        p.sendMessage(Component.text(T.t("✿ Der Globus bleibt stehen. Dein Finger zeigt auf "), AKZENT)
                .append(Component.text(ziel.name(), SANFT))
                .append(Component.text("! ", AKZENT))
                .append(Component.text(T.t("[Hinreisen]"), TextColor.color(0x7DA4D8))
                        .clickEvent(ClickEvent.runCommand(T.t("/pfote besuchen {0}", ziel.besitzerName())))
                        .hoverEvent(HoverEvent.showText(Component.text(T.t("Mit dem Zug nach {0}", ziel.name()))))));
    }

    private void klang(Einrichtung.Stueck st, Moebel m, boolean aufstellen) {
        Sound s = switch (m.set()) {
            case "teppiche" -> aufstellen ? Sound.BLOCK_WOOL_PLACE : Sound.BLOCK_WOOL_BREAK;
            case "gruenzeug" -> aufstellen ? Sound.BLOCK_AZALEA_PLACE : Sound.BLOCK_AZALEA_BREAK;
            default -> aufstellen ? Sound.BLOCK_WOOD_PLACE : Sound.BLOCK_WOOD_BREAK;
        };
        welt.playSound(new Location(welt, st.x() + 0.5, st.y() + 0.5, st.z() + 0.5), s, SoundCategory.BLOCKS, 0.9f, 1f);
    }

    private void hinweis(Player p, String text) {
        long jetzt = System.currentTimeMillis();
        Long vorher = letzterHinweis.put(p.getUniqueId(), jetzt);
        if (vorher != null && jetzt - vorher < 150) return;
        beutel.toast(p, text);
        vorschau.still(p, takt + 60);
    }

    // ---- Vorschau -----------------------------------------------------------------------------------

    /** Alle zwei Ticks: Vorschau für alle, die ein Möbel halten; Bedrock-Chunks nachreichen; speichern. */
    @Override
    public void run() {
        takt += 2;
        if (welt == null) return;
        for (Player p : welt.getPlayers()) {
            Optional<Moebel> m = items.id(p.getInventory().getItemInMainHand()).flatMap(katalog::moebel);
            if (m.isEmpty() || imDialog.test(p) || p.isInsideVehicle()) {
                vorschau.weg(p);
                continue;
            }
            Optional<Ziel> ziel = zielBlick(p, m.get());
            if (ziel.isEmpty()) vorschau.weg(p);
            else vorschau.zeigen(p, ziel.get(), takt);
        }
        if (!bedrockOffen.isEmpty()) {
            for (Map.Entry<UUID, Map<Long, Integer>> e : List.copyOf(bedrockOffen.entrySet())) {
                Player p = Bukkit.getPlayer(e.getKey());
                if (p == null || !p.getWorld().equals(welt)) {
                    bedrockOffen.remove(e.getKey());
                    continue;
                }
                e.getValue().entrySet().removeIf(c -> {
                    if (takt - c.getValue() < 2) return false;
                    if (p.isChunkSent(c.getKey())) bedrockChunk(p, c.getKey());
                    return true;
                });
                if (e.getValue().isEmpty()) bedrockOffen.remove(e.getKey());
            }
        }
        // ab und zu alles in der Nähe neu schicken, falls der Server einen Block überschrieben hat
        if (takt % 200 == 0 && platform.hasFloodgate()) {
            for (Player p : welt.getPlayers()) {
                if (!platform.isBedrock(p)) continue;
                int cx = p.getLocation().getBlockX() >> 4;
                int cz = p.getLocation().getBlockZ() >> 4;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        long c = Chunk.getChunkKey(cx + dx, cz + dz);
                        if (nachChunk.containsKey(c) && p.isChunkSent(c)) bedrockChunk(p, c);
                    }
                }
            }
        }
        if (ungespeichert && System.currentTimeMillis() - gespeichert > 10_000) {
            staedte.speichern();
            ungespeichert = false;
            gespeichert = System.currentTimeMillis();
        }
    }

    /** Wohin das Möbel in der Hand käme (Blick des Spielers, höchstens fünf Blöcke weit). */
    private Optional<Ziel> zielBlick(Player p, Moebel m) {
        RayTraceResult r = welt.rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), REICHWEITE,
                org.bukkit.FluidCollisionMode.NEVER, true, 0.0,
                e -> e instanceof Interaction && e.getPersistentDataContainer().has(key, PersistentDataType.STRING));
        if (r == null) return Optional.empty();
        if (r.getHitEntity() != null) return treffer(r.getHitEntity()).flatMap(t -> zielMoebel(p, m, t));
        Block b = r.getHitBlock();
        BlockFace f = r.getHitBlockFace();
        if (b == null || f == null) return Optional.empty();
        return Optional.of(zielBlock(p, m, b, f));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        vorschau.weg(e.getPlayer());
        bedrockOffen.remove(e.getPlayer().getUniqueId());
        letzterHinweis.remove(e.getPlayer().getUniqueId());
    }

    // ---- Schutz -------------------------------------------------------------------------------------

    private boolean inWelt(Block b) {
        return welt != null && b.getWorld().equals(welt);
    }

    /** Möbelblock oder Block, auf/an dem ein Möbel steht oder hängt. */
    public boolean geschuetzt(Block b) {
        if (!inWelt(b)) return false;
        Raster.Pos p = pos(b);
        return belegung.belegt(p) || !belegung.traegt(p).isEmpty();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAbbauen(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!inWelt(b)) return;
        Raster.Pos p = pos(b);
        if (belegung.belegt(p)) {
            e.setCancelled(true);
            hinweis(e.getPlayer(), T.t("Möbel packt man mit Linksklick ein."));
        } else if (!belegung.traegt(p).isEmpty()) {
            e.setCancelled(true);
            Moebel m = belegung.traegt(p).getFirst().moebel();
            hinweis(e.getPlayer(), T.t("Hier {0}{1}. Pack es zuerst ein.", (m.typ() == Moebel.Typ.WAND ? T.t("hängt ") : T.t("steht ")), m.mitArtikel()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBauen(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (inWelt(b) && belegung.belegt(pos(b))) {
            e.setCancelled(true);
            hinweis(e.getPlayer(), T.t("Da steht schon ein Möbelstück."));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEimer(PlayerBucketEmptyEvent e) {
        Block b = e.getBlock();
        if (inWelt(b) && belegung.belegt(pos(b))) {
            e.setCancelled(true);
            hinweis(e.getPlayer(), T.t("Da steht ein Möbelstück."));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFliessen(BlockFromToEvent e) {
        if (inWelt(e.getToBlock()) && belegung.belegt(pos(e.getToBlock()))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKolben(BlockPistonExtendEvent e) {
        if (kolben(e.getBlocks(), e.getDirection()) || geschuetzt(e.getBlock().getRelative(e.getDirection()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKolben(BlockPistonRetractEvent e) {
        if (kolben(e.getBlocks(), e.getDirection())) e.setCancelled(true);
    }

    private boolean kolben(List<Block> bewegt, BlockFace richtung) {
        for (Block b : bewegt) {
            if (geschuetzt(b) || geschuetzt(b.getRelative(richtung))) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent e) {
        e.blockList().removeIf(this::geschuetzt);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent e) {
        e.blockList().removeIf(this::geschuetzt);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockAendern(EntityChangeBlockEvent e) {
        if (geschuetzt(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSchnee(BlockFormEvent e) {
        if (inWelt(e.getBlock()) && belegung.belegt(pos(e.getBlock()))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWachsen(BlockSpreadEvent e) {
        if (inWelt(e.getBlock()) && belegung.belegt(pos(e.getBlock()))) e.setCancelled(true);
    }

    // ---- Lieblingsmöbel der Nachbarn -----------------------------------------------------------------

    /** Ein Stück aus dem Zimmer eines Nachbarn, in Weltkoordinaten. */
    public record NachbarStueck(String moebel, int x, int y, int z, int drehung) {
        static NachbarStueck von(Einrichtung.Stueck st) {
            return new NachbarStueck(st.moebel(), st.x(), st.y(), st.z(), st.drehung());
        }
    }

    /**
     * Richtet das Zimmer eines Nachbarn ein. Was ihm gehört, aber nicht (mehr) dazugehört, wird
     * weggeräumt, samt allem, was darauf steht (Fremdes kommt vor die Haustür der Stadt). Was fehlt,
     * wird in der angegebenen Reihenfolge aufgestellt, Kleines also nach dem, worauf es steht. Darf oft
     * aufgerufen werden: Steht schon alles, passiert nichts. Nur, wenn alle Chunks geladen sind.
     *
     * @return ob jetzt alles steht
     */
    public boolean nachbarEinrichten(Stadt s, String nachbar, List<NachbarStueck> soll) {
        if (welt == null) return false;
        List<Einrichtung.Stueck> da = new ArrayList<>(s.einrichtung().vonNachbar(nachbar));
        for (NachbarStueck st : soll) {
            if (!welt.isChunkLoaded(st.x() >> 4, st.z() >> 4)) return false;
        }
        for (Einrichtung.Stueck st : da) {
            if (!welt.isChunkLoaded(st.x() >> 4, st.z() >> 4)) return false;
        }
        Set<NachbarStueck> gewollt = new HashSet<>(soll);
        da.sort(Comparator.comparingInt(Einrichtung.Stueck::y).reversed()); // erst was oben steht
        for (Einrichtung.Stueck st : da) {
            if (s.einrichtung().stueck(st.nr()).isEmpty()) continue; // schon mit weggeräumt
            if (gewollt.contains(NachbarStueck.von(st)) && moebel(st).isPresent()) continue;
            nachbarWegraeumen(s, st);
        }
        Set<NachbarStueck> steht = new HashSet<>();
        for (Einrichtung.Stueck st : s.einrichtung().vonNachbar(nachbar)) steht.add(NachbarStueck.von(st));
        boolean alles = true;
        for (NachbarStueck st : soll) {
            if (steht.contains(st)) continue;
            Optional<Moebel> om = katalog.moebel(st.moebel());
            Platzierung.Ergebnis e = om.isEmpty() ? Platzierung.Ergebnis.NICHT_HIER
                    : nachbarPlatz(om.get(), st.x(), st.y(), st.z(), st.drehung());
            if (!e.ok()) {
                if (alles) keinPlatz(s, nachbar, st.moebel(), e); // nur das erste: der Rest hängt oft daran
                alles = false;
                continue;
            }
            aufstellen(s, om.get(), st.x(), st.y(), st.z(), st.drehung(), nachbar);
            steht.add(st);
        }
        if (alles) ohnePlatz.remove(s.besitzer() + "/" + nachbar);
        return alles;
    }

    /**
     * Stellt Möbel der Stadt auf, ohne dass jemand sie in der Hand hält (die ersten Möbel im neuen Haus).
     * Kleines also nach dem, worauf es steht. Was keinen Platz findet, bleibt weg.
     *
     * @return so viele Stücke stehen jetzt
     */
    public int ausstatten(Stadt s, List<NachbarStueck> stuecke) {
        if (welt == null) return 0;
        int n = 0;
        for (NachbarStueck st : stuecke) {
            Optional<Moebel> om = katalog.moebel(st.moebel());
            if (om.isEmpty() || !nachbarPlatz(om.get(), st.x(), st.y(), st.z(), st.drehung()).ok()) continue;
            aufstellen(s, om.get(), st.x(), st.y(), st.z(), st.drehung(), null);
            n++;
        }
        return n;
    }

    /** Räumt ein Stück eines Nachbarn weg und was darauf steht (Fremdes vor die Haustür der Stadt). */
    private void nachbarWegraeumen(Stadt s, Einrichtung.Stueck st) {
        Optional<Moebel> om = moebel(st);
        if (om.isEmpty()) { // das Möbel gibt es nicht mehr: nur den Eintrag löschen
            s.einrichtung().wegnehmen(st.nr());
            geaendert();
            return;
        }
        for (Einrichtung.Stueck oben : obendrauf(s, om.get(), st)) {
            if (oben.vonNachbar()) nachbarWegraeumen(s, oben);
            else wegraeumen(s, oben).ifPresent(it -> welt.dropItem(staedte.tuer(s), it, i -> i.setUnlimitedLifetime(true)));
        }
        wegraeumen(s, st);
    }

    /** Platz, Halt und niemand im Weg (Stadtgrenze und Erlaubnis zählen nicht: Das Zimmer gehört dem Nachbarn). */
    private Platzierung.Ergebnis nachbarPlatz(Moebel m, int x, int y, int z, int d) {
        Platzierung.Ergebnis e = Platzierung.pruefen(m, x, y, z, d, weltFuer(Set.of()), belegung);
        if (!e.ok()) return e;
        return jemandImWeg(m, new Einrichtung.Stueck(0, m.id(), x, y, z, d, true)) ? Platzierung.Ergebnis.JEMAND
                : Platzierung.Ergebnis.OK;
    }

    /** Meldet einmal (pro Stadt, Nachbar und Serverstart), dass ein Möbel im Zimmer keinen Platz findet. */
    private void keinPlatz(Stadt s, String nachbar, String moebelId, Platzierung.Ergebnis e) {
        if (e != Platzierung.Ergebnis.JEMAND && ohnePlatz.add(s.besitzer() + "/" + nachbar)) {
            String name = katalog.moebel(moebelId).map(Moebel::name).orElse(moebelId);
            log.info(T.t("Im Zimmer von {0} in {1} findet {2} gerade keinen Platz ({3}) Es wird später noch mal versucht.",
                    nachbarName.apply(nachbar), s.name(), name, e.text()));
        }
    }

    /** Räumt die Möbel eines Nachbarn weg (Auszug, Umbau). Was jemand darauf abgestellt hat, kommt vor die Haustür. */
    public void nachbarMoebelAbbauen(Stadt s, String nachbar) {
        ohnePlatz.remove(s.besitzer() + "/" + nachbar);
        if (welt == null) return;
        List<Einrichtung.Stueck> da = new ArrayList<>(s.einrichtung().vonNachbar(nachbar));
        da.sort(Comparator.comparingInt(Einrichtung.Stueck::y).reversed()); // erst was oben steht
        for (Einrichtung.Stueck st : da) {
            if (s.einrichtung().stueck(st.nr()).isPresent()) nachbarWegraeumen(s, st);
        }
    }

    /** Steht an dieser Stelle (Weltblock) ein Möbel, an dem man nicht vorbeikommt? Teppiche zählen nicht. */
    /** Wird gerufen, wenn im Haus eine Lampe an- oder ausgeht, dazukommt oder wegkommt (fürs Fensterlicht). */
    private Consumer<Stadt> hauslicht = s -> { };

    public void hauslicht(Consumer<Stadt> wennLichtWechselt) {
        this.hauslicht = wennLichtWechselt;
    }

    /** Die Lichtstärken der Lampen, die in den Innenräumen des Hauses gerade brennen (ohne Garten, ohne Nachbarn). */
    public List<Integer> hauslampen(Stadt s) {
        Hausstufe innen = s.innenStufe();
        if (innen == null) return List.of();
        Raumplan plan = Raumplan.fuer(innen);
        int[] m = staedte.hausMitte(s);
        List<Integer> out = new ArrayList<>();
        for (Einrichtung.Stueck st : s.einrichtung().alle()) {
            if (st.vonNachbar() || !st.an()) continue;
            Optional<Moebel> om = moebel(st);
            if (om.isEmpty() || !om.get().lampe()) continue;
            if (!plan.imHaus(st.x() - m[0], st.y() - Raumplan.Y, st.z() - m[1])) continue;
            out.add(om.get().licht());
        }
        return out;
    }

    /** Die Lichtstärken aller Lampen in einer Liste von Möbeln (z. B. im Zimmer eines Nachbarn). */
    public List<Integer> lampen(List<String> moebelIds) {
        List<Integer> out = new ArrayList<>();
        for (String id : moebelIds) katalog.moebel(id).filter(Moebel::lampe).ifPresent(m -> out.add(m.licht()));
        return out;
    }

    public boolean imWeg(int x, int y, int z) {
        return belegung.platz(Belegung.Ebene.RAUM, new Raster.Pos(x, y, z)).isPresent();
    }

    /** Möbel, die knistern, wenn sie an sind (für das Ambiente drinnen). */
    private static final Set<String> FEUER = Set.of("kaminofen");

    /**
     * Brennt in der Nähe ein Kaminofen (oder ein anderes knisterndes Möbel), das angeschaltet ist?
     * Dann gibt es drinnen das Kaminknistern; sonst ist es still.
     */
    public boolean feuerNah(Player p, double radius) {
        Location l = p.getLocation();
        Optional<Stadt> s = staedte.stadtBei(l);
        if (s.isEmpty()) return false;
        double r2 = radius * radius;
        for (Einrichtung.Stueck st : s.get().einrichtung().alle()) {
            if (!st.an() || !FEUER.contains(st.moebel())) continue;
            double dx = st.x() + 0.5 - l.getX(), dy = st.y() + 0.5 - l.getY(), dz = st.z() + 0.5 - l.getZ();
            if (dx * dx + dy * dy + dz * dz <= r2) return true;
        }
        return false;
    }

    /**
     * Schaltet die Lampen eines Nachbarn (aus, solange er schläft). Nur in geladenen Chunks.
     *
     * @return ob jetzt alles so ist, wie es sein soll (false: Chunk nicht geladen, später noch mal)
     */
    public boolean nachbarLicht(Stadt s, String nachbar, boolean an) {
        if (welt == null) return true;
        boolean fertig = true;
        for (Einrichtung.Stueck st : s.einrichtung().vonNachbar(nachbar)) {
            Optional<Moebel> om = moebel(st);
            if (om.isEmpty() || !om.get().lampe() || st.an() == an) continue;
            if (!welt.isChunkLoaded(st.x() >> 4, st.z() >> 4)) {
                fertig = false;
                continue;
            }
            schalten(s, st, om.get(), an);
        }
        return fertig;
    }

    // ---- Nach Umbauten ------------------------------------------------------------------------------

    /**
     * Nach einem Umbau des Hauses (oder auf Befehl): Was nicht mehr stehen kann (eine neue Wand im Weg,
     * kein Boden mehr), kommt in die Lagerfässer neben der Haustür. Nur Stücke in geladenen Chunks.
     *
     * @return wie viele Stücke weggeräumt wurden
     */
    public int pruefen(Stadt s) {
        if (welt == null) return 0;
        List<ItemStack> weg = new ArrayList<>();
        for (Einrichtung.Stueck st : s.einrichtung().alle()) {
            Optional<Moebel> om = moebel(st);
            if (om.isEmpty()) continue;
            Moebel m = om.get();
            boolean geladen = zellen(m, st).stream().allMatch(w -> welt.isChunkLoaded(w.x() >> 4, w.z() >> 4));
            if (!geladen || intakt(s, m, st)) continue;
            Optional<ItemStack> it = wegraeumen(s, st);
            // Lieblingsmöbel gehören den Nachbarn: Sie kommen später von selbst wieder an ihren Platz
            if (!st.vonNachbar()) it.ifPresent(weg::add);
        }
        if (weg.isEmpty()) return 0;
        int[] m = staedte.hausMitte(s);
        List<ItemStack> rest = s.innenStufe() == null ? weg : Innenausbau.einlagern(welt, m[0], m[1], s.innenStufe(), weg);
        Player besitzer = Bukkit.getPlayer(s.besitzer());
        for (ItemStack st : rest) {
            if (besitzer != null) geben(besitzer, st);
            else welt.dropItem(staedte.tuer(s), st, it -> it.setUnlimitedLifetime(true));
        }
        if (besitzer != null) {
            besitzer.sendMessage(Component.text(T.t("✿ {0}{1} beim Umbau im Weg. Bruno hat {2} in die Fässer neben der Haustür gelegt.", weg.size(), (weg.size() == 1 ? T.t(" Möbelstück stand") : T.t(" Möbelstücke standen")), T.de(weg.size() == 1 ? "es" : "sie", weg.size() == 1 ? "it" : "them")), AKZENT));
        }
        return weg.size();
    }

    /** Steht das Stück noch richtig (Barrieren da, Platz frei, Boden/Wand/Decke trägt)? */
    private boolean intakt(Stadt s, Moebel m, Einrichtung.Stueck st) {
        for (Moebel.Zelle z : m.zellen()) {
            Block b = block(st.welt(z.pos()));
            if (z.fest() ? b.getType() != Material.BARRIER : !frei(b)) return false;
        }
        Set<Long> eigene = new HashSet<>();
        for (Raster.Pos w : zellen(m, st)) eigene.add(w.schluessel());
        austragen(s, st);
        try {
            return Platzierung.pruefen(m, st.x(), st.y(), st.z(), st.drehung(), weltFuer(eigene), belegung).ok();
        } finally {
            eintragen(s, st);
        }
    }

    // ---- Für Befehle und Menüs ----------------------------------------------------------------------

    private void geaendert() {
        ungespeichert = true;
    }

    /**
     * Momos Möbelecke: jeden Tag {@link #ANGEBOT_PRO_TAG} Möbel aus dem Katalog, außer den Sets, die es
     * nur in einem anderen Laden gibt (z. B. die Imkerei bei Wilma).
     */
    public static Laden moebelecke(MoebelKatalog k) {
        List<Laden.Angebot> alle = k.alle().stream().filter(k::beiMomo)
                .map(m -> new Laden.Angebot(m.id(), null, 1, m.preis())).toList();
        return new Laden(LADEN, T.t("Momos Möbelecke"), List.of(), ANGEBOT_PRO_TAG, alle);
    }

    /** Wie viele Möbel in einer Stadt stehen, nach Möbel (ohne die Lieblingsmöbel der Nachbarn). */
    public Map<String, Long> zaehlen(Stadt s) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (Einrichtung.Stueck st : s.einrichtung().alle()) {
            if (!st.vonNachbar()) out.merge(st.moebel(), 1L, Long::sum);
        }
        return out;
    }

    public int hoechstens() {
        return hoechstens;
    }

    /** Wie man ein Möbel aufstellt (für die Vorschau und Hilfetexte). */
    public static String typHinweis(Moebel m) {
        return switch (m.typ()) {
            case BODEN -> T.t("Rechtsklick auf den Boden stellt es auf.");
            case TEPPICH -> T.t("Rechtsklick auf den Boden legt ihn hin. Möbel passen obendrauf.");
            case WAND -> T.t("Rechtsklick auf eine Wand hängt es auf.");
            case KLEIN -> T.t("Auf den Boden oder auf einen Tisch, eine Kommode oder ein Regal.");
            case DECKE -> T.t("Rechtsklick an die Decke hängt es auf.");
        };
    }

    /** Für die Partikel der Bedrock-Vorschau: die Blöcke eines Ziels. */
    static List<Raster.Pos> zielZellen(Ziel z) {
        return zellen(z.moebel(), z.probe());
    }
}
