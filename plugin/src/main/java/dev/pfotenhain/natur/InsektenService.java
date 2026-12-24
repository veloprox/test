package dev.pfotenhain.natur;

import dev.pfotenhain.cafe.Wirkung;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.stadt.Halt;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import io.papermc.paper.event.player.PlayerArmSwingEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Insekten erscheinen in der Nähe der Spieler: Falter gaukeln über die Wiese oder um Blumen und setzen
 * sich darauf, Hummeln brummen um die Blüten, Käfer klettern an Baumstämmen, Ameisen und Schnecken
 * krabbeln über den Boden, Grashüpfer springen, Libellen stehen über dem Wasser, Wasserläufer flitzen
 * darauf, Nachtfalter umkreisen Laternen. Auf Java sind sie 3D-Modelle aus dem Ressourcenpaket in ihrer
 * echten Größe (mit Flügelschlag), auf Bedrock schwebende Bilder ({@link TierAnzeigen}); wie sie sich
 * bewegen, rechnet {@link Insektenbahn}. Gefangen werden sie mit dem Kescher: anvisieren und klicken. Wer
 * rennt, verscheucht sie.
 */
public final class InsektenService implements Runnable, Listener {

    private static final int MAX_IN_DER_NAEHE = 4;
    /** So viele davon dürfen von derselben Art sein, sonst krabbelten auf der Wiese fast nur Ameisen. */
    private static final int MAX_GLEICHE = 2;
    /** So viele Stellen ringsum schaut sich ein Versuch an, nach Lampen nur bei den ersten (das Suchen kostet). */
    private static final int STELLEN = 40;
    private static final int STELLEN_LAMPEN = 6;
    private static final double REICHWEITE = 4.5;
    private static final double WINKEL = Math.toRadians(24);
    /** Ohne 3D-Modelle im Ressourcenpaket: Kantenlänge des flachen Bilds in Blöcken. */
    private static final float FLACH = 0.32f;
    /** Von der Seite gezeichnete Tiere am Stamm stehen so weit (mal ihrer Skalierung) von der Rinde ab. */
    private static final float SEITE_ABSTAND = 0.11f;
    /** So weit sieht man ein Insekt (mal 64 Blöcke). */
    private static final float SICHTWEITE = 0.4f;
    /** Oberfläche einer Wasserquelle über der Unterkante ihres Blocks. */
    static final double WASSER_HOEHE = 0.89;
    /** So hoch darf Bewuchs sein, über den ein Käfer noch läuft (Schnee, Blütenteppich, Laub). */
    static final double DECKE = 0.2;
    private static final Set<Material> LICHTER = EnumSet.of(Material.LANTERN, Material.SOUL_LANTERN, Material.TORCH,
            Material.WALL_TORCH, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.GLOWSTONE, Material.SEA_LANTERN,
            Material.SHROOMLIGHT, Material.REDSTONE_LAMP, Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT,
            Material.VERDANT_FROGLIGHT, Material.JACK_O_LANTERN);
    private static final List<BlockFace> SEITEN = List.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST);

    private static final class Insekt {
        final Kreatur art;
        final TierAnzeige anzeige;
        final Insektenbahn bahn;
        final Insektenbahn.Gelaende gelaende;
        final Location anker;
        final double nx, nz;
        final int vorne;
        final boolean seite;
        final float skala;
        final long bis;
        long naechster;
        boolean erster = true;
        boolean flucht;
        int fluchtSchritte;

        Insekt(Kreatur art, TierAnzeige anzeige, Insektenbahn bahn, Insektenbahn.Gelaende gelaende, Location anker,
               double nx, double nz, int vorne, boolean seite, float skala, long bis) {
            this.art = art;
            this.anzeige = anzeige;
            this.bahn = bahn;
            this.gelaende = gelaende;
            this.anker = anker;
            this.nx = nx;
            this.nz = nz;
            this.vorne = vorne;
            this.seite = seite;
            this.skala = skala;
            this.bis = bis;
        }
    }

    /** Der Platz eines Insekts; am Stamm ist (nx, nz) die Außenseite der Rinde. */
    private record Platz(Kreatur.Ort ort, World welt, double x, double y, double z, double nx, double nz) {
    }

    private final Plugin plugin;
    private final ItemCatalog catalog;
    private final ItemFactory items;
    private final TierAnzeigen anzeigen;
    private final TimeService time;
    private final Fang fang;
    private final Predicate<World> pfotenhainWelt;
    /** Die Welt der Wolkeninsel: Dort leben nur ihre eigenen Insekten (und anderswo nie). */
    private Predicate<World> inselWelt = w -> false;
    private final Predicate<Player> imDialog;
    private final boolean sued;
    private final NamespacedKey tag;
    private final List<Insekt> aktiv = new ArrayList<>();
    /** Gerade gefangen: fliegen noch in den Kescher. */
    private final Set<TierAnzeige> imNetz = new HashSet<>();
    private final Map<UUID, Long> letzterSchwung = new HashMap<>();
    /** Wer gerade Insekten anlockt (Honigmilch aus dem Café): mehr und öfter. */
    private Predicate<Player> lockt = p -> false;
    private long tick;

    public InsektenService(Plugin plugin, ItemCatalog catalog, ItemFactory items, TierAnzeigen anzeigen, TimeService time,
                           Fang fang, Predicate<World> pfotenhainWelt, Predicate<Player> imDialog, boolean sued) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.items = items;
        this.anzeigen = anzeigen;
        this.time = time;
        this.fang = fang;
        this.pfotenhainWelt = pfotenhainWelt;
        this.imDialog = imDialog;
        this.sued = sued;
        this.tag = new NamespacedKey(plugin, "insekt");
    }

    /** Welche Welt die Wolkeninsel ist (dort gibt es nur deren Insekten). */
    public void wolkeninsel(Predicate<World> insel) {
        this.inselWelt = insel == null ? w -> false : insel;
    }

    /** Wer gerade Insekten anlockt, z. B. nach einer Honigmilch aus dem Café. */
    public void lockt(Predicate<Player> lockt) {
        this.lockt = lockt == null ? p -> false : lockt;
    }

    /** Läuft jeden Tick: Jedes Insekt zieht weiter, sobald sein letzter Wegpunkt erreicht ist. */
    @Override
    public void run() {
        tick++;
        long now = Bukkit.getCurrentTick();
        var r = ThreadLocalRandom.current();
        boolean umsehen = tick % 20 == 0;
        boolean scheuchen = tick % 4 == 0;
        for (Iterator<Insekt> it = aktiv.iterator(); it.hasNext(); ) {
            Insekt i = it.next();
            boolean fort = i.bahn.fertig() && now >= i.naechster;   // davongeflogen, das letzte Stück ist geschafft
            if (fort || !i.anzeige.gueltig() || (umsehen && !spielerInDerNaehe(i.anzeige.ort(), 40))) {
                i.anzeige.entfernen();
                it.remove();
                continue;
            }
            if (umsehen) anzeigen.ersatzPruefen(i.anzeige);
            if (!i.flucht) {
                Player renner = scheuchen ? verscheucht(i.anzeige.ort()) : null;
                if (renner != null) {
                    aufscheuchen(i, renner.getLocation().getX(), renner.getLocation().getZ(), true);
                } else if (now > i.bis) {
                    // Zeit zu gehen: still davon, in irgendeine Richtung
                    aufscheuchen(i, i.anker.getX() + r.nextDouble(-1, 1), i.anker.getZ() + r.nextDouble(-1, 1), false);
                }
            }
            if (now >= i.naechster) schritt(i, now, r);
        }
        if (tick % 40 == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!pfotenhainWelt.test(p.getWorld()) || imDialog.test(p) || p.isFlying()) continue;
                boolean duft = lockt.test(p);
                int hoechstens = MAX_IN_DER_NAEHE + (duft ? Wirkung.LOCKEN_MEHR : 0);
                double chance = duft ? Wirkung.LOCKEN_CHANCE : 0.55;
                if (inDerNaehe(p.getLocation(), 32) < hoechstens && r.nextDouble() < chance) versuche(p);
            }
        }
    }

    private void schritt(Insekt i, long now, RandomGenerator r) {
        Insektenbahn.Schritt s = i.bahn.weiter(i.gelaende, r);
        if (i.flucht) {
            // beim Davonfliegen oder Verkriechen kleiner werden, bis es weg ist
            i.fluchtSchritte++;
            double schritte = i.bahn.fliegt() ? 5.0 : 3.0;
            i.anzeige.naechsteGroesse(i.skala * (float) Math.max(0.05, 1 - i.fluchtSchritte / schritte));
        } else if (i.erster) {
            // es erscheint winzig und wächst auf dem ersten Stück Weg zu seiner Größe
            i.anzeige.naechsteGroesse(i.skala);
            i.erster = false;
        }
        double ab = abstand(i);
        i.anzeige.bewegen(s.x() + i.nx * ab, s.y(), s.z() + i.nz * ab, lage(i, s), s.fassung(), s.ticks());
        i.naechster = now + s.ticks();
    }

    private static Quaternionf lage(Insekt i, Insektenbahn.Schritt s) {
        if (i.bahn.halt() == Insektenbahn.Halt.STAMM) return Kreaturlage.stamm(i.nx, i.nz, s.kopf(), i.vorne, i.seite);
        return Kreaturlage.frei(s.gier(), s.nick(), s.roll(), i.vorne);
    }

    /** Von der Seite gezeichnete Tiere stehen am Stamm um ihre halbe Dicke von der Rinde ab. */
    private static double abstand(Insekt i) {
        return i.seite && i.bahn.halt() == Insektenbahn.Halt.STAMM ? i.skala * SEITE_ABSTAND : 0;
    }

    private void aufscheuchen(Insekt i, double vonX, double vonZ, boolean laut) {
        i.flucht = true;
        i.bahn.aufscheuchen(vonX, vonZ);
        i.naechster = 0;
        if (laut && i.bahn.fliegt()) {
            Location l = i.anzeige.ort();
            l.getWorld().playSound(l, Sound.ENTITY_BAT_TAKEOFF, SoundCategory.NEUTRAL, 0.2f, 1.9f);
        }
    }

    private boolean spielerInDerNaehe(Location l, double radius) {
        for (Player p : l.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(l) < radius * radius) return true;
        }
        return false;
    }

    /** Wer in der Nähe rennt, verscheucht die Insekten. */
    private Player verscheucht(Location l) {
        for (Player p : l.getWorld().getPlayers()) {
            if (p.isSprinting() && p.getLocation().distanceSquared(l) < 25) return p;
        }
        return null;
    }

    private int inDerNaehe(Location l, double radius) {
        return inDerNaehe(l, radius, null);
    }

    /** Wie viele Insekten (dieser Art, null: aller Arten) gerade in der Nähe leben. */
    private int inDerNaehe(Location l, double radius, Kreatur art) {
        int n = 0;
        for (Insekt i : aktiv) {
            if (art != null && !i.art.id().equals(art.id())) continue;
            if (i.anker.getWorld() == l.getWorld() && i.anker.distanceSquared(l) < radius * radius) n++;
        }
        return n;
    }

    // ---- Erscheinen ---------------------------------------------------------------------------

    /**
     * Erst umsehen, was es ringsum gibt (Blüten, Stämme, Wasser, Wiese, Lampen), dann nach Seltenheit auslosen, wer
     * davon kommt. Wiese gibt es fast überall: Entschiede die erstbeste Stelle, käme meist nur, was am Boden krabbelt.
     */
    private void versuche(Player p) {
        Moment m = time.moment(p);
        var r = ThreadLocalRandom.current();
        World w = p.getWorld();
        boolean insel = inselWelt.test(w);
        List<Kreatur> jetzt = new ArrayList<>();
        Set<Kreatur.Ort> gesucht = EnumSet.noneOf(Kreatur.Ort.class);
        for (Kreatur k : catalog.kreaturen(Kreatur.Art.INSEKT)) {
            if (k.insel() != insel || !Verfuegbarkeit.jetzt(k, m, sued)) continue;
            if (inDerNaehe(p.getLocation(), 32, k) >= MAX_GLEICHE) continue;
            jetzt.add(k);
            gesucht.add(k.ort());
            if (gaukelt(k)) gesucht.add(Kreatur.Ort.LUFT);
        }
        Map<Kreatur.Ort, Platz> plaetze = new EnumMap<>(Kreatur.Ort.class);
        for (int i = 0; i < STELLEN && !gesucht.isEmpty(); i++) {
            if (i == STELLEN_LAMPEN) gesucht.remove(Kreatur.Ort.LICHT);
            double winkel = r.nextDouble(Math.PI * 2);
            double abstand = r.nextDouble(7, 19);
            int x = (int) Math.floor(p.getLocation().getX() + Math.cos(winkel) * abstand);
            int z = (int) Math.floor(p.getLocation().getZ() + Math.sin(winkel) * abstand);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Platz platz = platz(w.getHighestBlockAt(x, z), gesucht, r);
            if (platz == null) continue;
            plaetze.put(platz.ort(), platz);
            gesucht.remove(platz.ort());
        }
        List<Kreatur> hier = jetzt.stream().filter(k -> ortFuer(k, gaukelt(k), plaetze.keySet()) != null).toList();
        Kreatur k = Verfuegbarkeit.gewichtet(hier, Kreatur::seltenheit, r);
        if (k != null) erscheinen(k, plaetze.get(ortFuer(k, gaukelt(k), plaetze.keySet())), r);
    }

    /** Wo eine Art jetzt erscheint: an ihrem Ort, ein Falter auch über der Wiese, wenn keine Blüte da ist; sonst null. */
    static Kreatur.Ort ortFuer(Kreatur k, boolean gaukelt, Set<Kreatur.Ort> da) {
        if (da.contains(k.ort())) return k.ort();
        return gaukelt && da.contains(Kreatur.Ort.LUFT) ? Kreatur.Ort.LUFT : null;
    }

    /** Ein Falter, der sonst um Blüten gaukelt? */
    private boolean gaukelt(Kreatur k) {
        return k.ort() == Kreatur.Ort.BLUMEN && "flattern".equals(bewegung(k));
    }

    private String bewegung(Kreatur k) {
        Kreaturmodell m = anzeigen.modell(k.id());
        return m != null ? m.bewegung() : ersatzBewegung(k);
    }

    private Platz platz(Block oben, Set<Kreatur.Ort> orte, ThreadLocalRandom r) {
        Block luft = oben.getRelative(BlockFace.UP);
        Material t = oben.getType();
        World w = oben.getWorld();
        // Nachtfalter an Lampen, aber nicht immer: Nachts sind auch andere unterwegs
        if (orte.contains(Kreatur.Ort.LICHT) && (orte.size() == 1 || r.nextBoolean())) {
            Block licht = lichtInDerNaehe(oben);
            if (licht != null) {
                return new Platz(Kreatur.Ort.LICHT, w, licht.getX() + 0.5, licht.getY() + 0.5, licht.getZ() + 0.5, 0, 0);
            }
        }
        if (Tag.FLOWERS.isTagged(luft.getType()) && orte.contains(Kreatur.Ort.BLUMEN)) {
            return bluete(luft);
        }
        if (Tag.LEAVES.isTagged(t) && orte.contains(Kreatur.Ort.BAUM)) {
            Platz stamm = stammUnter(oben, r);
            if (stamm != null) return stamm;
        }
        if (t == Material.WATER && luft.getType().isAir()) {
            if (!orte.contains(Kreatur.Ort.WASSER)) return null;
            return new Platz(Kreatur.Ort.WASSER, w, oben.getX() + 0.5, oben.getY() + WASSER_HOEHE, oben.getZ() + 0.5, 0, 0);
        }
        if (!t.isSolid() || !luft.isPassable() || luft.isLiquid()) return null;
        boolean boden = Halt.erde(t) || Tag.SAND.isTagged(t) || t == Material.SNOW_BLOCK || t == Material.GRAVEL
                || t == Material.DIRT_PATH;
        if (!boden) return null;
        double decke = decke(luft);
        if (orte.contains(Kreatur.Ort.BODEN) && !Double.isNaN(decke) && (!orte.contains(Kreatur.Ort.LUFT) || r.nextBoolean())) {
            double oberkante = decke > 0 ? decke : oben.getBoundingBox().getMaxY();
            return new Platz(Kreatur.Ort.BODEN, w, oben.getX() + r.nextDouble(0.25, 0.75), oberkante,
                    oben.getZ() + r.nextDouble(0.25, 0.75), 0, 0);
        }
        if (orte.contains(Kreatur.Ort.LUFT)) {
            return new Platz(Kreatur.Ort.LUFT, w, luft.getX() + 0.5, luft.getY() + 1.2 + r.nextDouble(1.4), luft.getZ() + 0.5, 0, 0);
        }
        return null;
    }

    /**
     * Über dem Boden: 0 bei Luft, die Oberkante eines niedrigen Bewuchses (Schnee, Blütenteppich, Laub), NaN bei
     * allem, das ein Käfer nicht überquert (Gras, Blumen, Wasser, Festes).
     */
    static double decke(Block b) {
        if (b.isEmpty()) return 0;
        if (!b.isPassable() || b.isLiquid()) return Double.NaN;
        BoundingBox bb = b.getBoundingBox();
        double hoch = bb.getMaxY() - b.getY();
        return hoch > 0 && hoch <= DECKE ? bb.getMaxY() : Double.NaN;
    }

    /** Auf der Blüte: genau auf dem Blütenkopf, bei hohen Blumen oben auf der oberen Hälfte. */
    private Platz bluete(Block b) {
        Block kopf = b.getRelative(BlockFace.UP).getType() == b.getType() ? b.getRelative(BlockFace.UP) : b;
        BoundingBox bb = kopf.getBoundingBox();
        if (bb.getVolume() <= 0) {
            return new Platz(Kreatur.Ort.BLUMEN, b.getWorld(), kopf.getX() + 0.5, kopf.getY() + 0.62, kopf.getZ() + 0.5, 0, 0);
        }
        return new Platz(Kreatur.Ort.BLUMEN, b.getWorld(), bb.getCenterX(), bb.getMaxY() + 0.01, bb.getCenterZ(), 0, 0);
    }

    private Block lichtInDerNaehe(Block b) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -1; dy <= 4; dy++) {
                    Block l = b.getRelative(dx, dy, dz);
                    if (LICHTER.contains(l.getType())) return l;
                }
            }
        }
        return null;
    }

    /** Ein Stamm unter dem Laub: eine freie Seite in Augenhöhe, knapp über dem Stammfuß. */
    private Platz stammUnter(Block blatt, ThreadLocalRandom r) {
        for (int dy = 1; dy <= 8; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Block b = blatt.getRelative(dx, -dy, dz);
                    if (!Tag.LOGS.isTagged(b.getType())) continue;
                    Block fuss = b;
                    for (int i = 0; i < 16 && Tag.LOGS.isTagged(fuss.getRelative(BlockFace.DOWN).getType()); i++) {
                        fuss = fuss.getRelative(BlockFace.DOWN);
                    }
                    Block hoehe = fuss.getRelative(0, r.nextInt(0, 3), 0);
                    for (Block stamm : List.of(hoehe, fuss, b)) {
                        if (!Tag.LOGS.isTagged(stamm.getType())) continue;
                        List<BlockFace> seiten = new ArrayList<>(SEITEN);
                        Collections.shuffle(seiten, r);
                        for (BlockFace f : seiten) {
                            if (!stamm.getRelative(f).isEmpty()) continue;
                            return new Platz(Kreatur.Ort.BAUM, stamm.getWorld(), stamm.getX() + 0.5 + f.getModX() * 0.52,
                                    stamm.getY() + 0.5, stamm.getZ() + 0.5 + f.getModZ() * 0.52, f.getModX(), f.getModZ());
                        }
                    }
                    return null;
                }
            }
        }
        return null;
    }

    /** Wo das Insekt mit dieser Bewegung lebt. */
    static Insektenbahn.Halt halt(Kreatur.Ort ort, String bewegung) {
        return switch (ort) {
            case BAUM -> "klettern".equals(bewegung) ? Insektenbahn.Halt.STAMM : Insektenbahn.Halt.LUFT;
            case BLUMEN -> Insektenbahn.Halt.BLUETE;
            case BODEN -> Insektenbahn.Halt.BODEN;
            case WASSER -> "flitzen".equals(bewegung) ? Insektenbahn.Halt.WASSER : Insektenbahn.Halt.LUFT;
            default -> Insektenbahn.Halt.LUFT;
        };
    }

    /** Ohne 3D-Modell: eine Bewegung, die zum Ort passt. */
    static String ersatzBewegung(Kreatur k) {
        if (k.fliegt()) return "flattern";
        return switch (k.ort()) {
            case BAUM -> "klettern";
            case WASSER -> "flitzen";
            case BLUMEN -> "lauern";
            default -> "krabbeln";
        };
    }

    private void erscheinen(Kreatur k, Platz platz, RandomGenerator r) {
        Kreaturmodell m = anzeigen.modell(k.id());
        String bewegung = bewegung(k);
        Insektenbahn.Halt halt = halt(platz.ort(), bewegung);
        double ay = platz.y();
        // Libellen stehen ein Stück über dem Wasser
        if (platz.ort() == Kreatur.Ort.WASSER && halt == Insektenbahn.Halt.LUFT) ay += 0.6;
        Welt gelaende = new Welt(platz.welt(), halt == Insektenbahn.Halt.WASSER);
        Insektenbahn bahn = null;
        for (int versuch = 0; versuch < 3 && bahn == null; versuch++) {
            Insektenbahn b = new Insektenbahn(bewegung, halt, platz.x(), ay, platz.z(), platz.nx(), platz.nz(),
                    platz.ort() == Kreatur.Ort.LICHT, m != null ? m.groesse() : 0.2, r);
            if (!b.fliegt() || gelaende.frei(b.x(), b.y(), b.z())) bahn = b;
        }
        if (bahn == null) return;
        float skala = m != null ? m.skalierung() : FLACH;
        boolean seite = m != null && "seite".equals(m.ansicht());
        int vorne = m != null ? m.vorne() : 0;
        boolean leuchtet = platz.ort() == Kreatur.Ort.LICHT || "glimmen".equals(bewegung);
        long bis = Bukkit.getCurrentTick() + 20L * r.nextInt(60, 120);
        Insektenbahn.Schritt s = bahn.jetzt();
        Quaternionf lage = halt == Insektenbahn.Halt.STAMM ? Kreaturlage.stamm(platz.nx(), platz.nz(), s.kopf(), vorne, seite)
                : Kreaturlage.frei(s.gier(), s.nick(), s.roll(), vorne);
        double ab = seite && halt == Insektenbahn.Halt.STAMM ? skala * SEITE_ABSTAND : 0;
        TierAnzeige a = anzeigen.zeigen(k.id(), platz.welt(), s.x() + platz.nx() * ab, s.y(), s.z() + platz.nz() * ab,
                lage, skala * 0.05f, s.fassung(), e -> {
                    e.setViewRange(SICHTWEITE);
                    if (leuchtet) e.setBrightness(new Display.Brightness(15, 15));
                    e.getPersistentDataContainer().set(tag, PersistentDataType.STRING, k.id());
                });
        aktiv.add(new Insekt(k, a, bahn, gelaende, new Location(platz.welt(), platz.x(), ay, platz.z()), platz.nx(),
                platz.nz(), vorne, seite, skala, bis));
    }

    /** Was die Welt einem Insekt erlaubt (für {@link Insektenbahn}). */
    static final class Welt implements Insektenbahn.Gelaende {
        private final World w;
        private final boolean wasser;

        /** @param wasser es läuft auf dem Wasser (Wasserläufer), nicht an Land */
        Welt(World w, boolean wasser) {
            this.w = w;
            this.wasser = wasser;
        }

        private Block block(double x, double y, double z) {
            int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
            if (by < w.getMinHeight() || by >= w.getMaxHeight() || !w.isChunkLoaded(bx >> 4, bz >> 4)) return null;
            return w.getBlockAt(bx, by, bz);
        }

        @Override
        public boolean frei(double x, double y, double z) {
            Block b = block(x, y, z);
            return b != null && b.isPassable() && !b.isLiquid();
        }

        @Override
        public double boden(double x, double y, double z) {
            int von = (int) Math.floor(y + 0.5), bis = (int) Math.floor(y - 1);
            for (int by = von; by >= bis; by--) {
                Block b = block(x, by, z);
                if (b == null) return Double.NaN;
                if (b.isLiquid()) {
                    Block ueber = b.getRelative(BlockFace.UP);
                    return wasser && b.getType() == Material.WATER && ueber.isEmpty() ? by + WASSER_HOEHE : Double.NaN;
                }
                if (wasser) {
                    if (!b.isEmpty()) return Double.NaN;
                    continue;
                }
                if (b.isEmpty()) continue;
                if (b.isPassable()) return decke(b);   // Schnee oder Blütenteppich: darauf; Gras, Blumen: nicht hindurch
                double oben = decke(b.getRelative(BlockFace.UP));
                if (Double.isNaN(oben)) return Double.NaN;
                return oben > 0 ? oben : b.getBoundingBox().getMaxY();
            }
            return Double.NaN;
        }

        @Override
        public boolean rinde(double x, double y, double z) {
            Block b = block(x, y, z);
            return b != null && Tag.LOGS.isTagged(b.getType());
        }
    }

    // ---- Fangen -------------------------------------------------------------------------------

    @EventHandler
    public void onSwing(PlayerArmSwingEvent e) {
        if (e.getHand() == EquipmentSlot.HAND) fangen(e.getPlayer());
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (items.is(e.getItem(), "netz")) fangen(e.getPlayer());
    }

    private void fangen(Player p) {
        if (!items.is(p.getInventory().getItemInMainHand(), "netz") || imDialog.test(p)) return;
        long now = Bukkit.getCurrentTick();
        Long last = letzterSchwung.get(p.getUniqueId());
        if (last != null && now - last < 6) return;
        letzterSchwung.put(p.getUniqueId(), now);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS, 0.35f, 1.6f);
        Location auge = p.getEyeLocation();
        Vector blick = auge.getDirection();
        Insekt bestes = null;
        double wertung = Double.MAX_VALUE;
        for (Insekt i : aktiv) {
            if (i.anzeige.welt() != p.getWorld() || !i.anzeige.gueltig()) continue;
            Vector zu = i.anzeige.ort().toVector().subtract(auge.toVector());
            double abstand = zu.length();
            if (abstand > REICHWEITE || abstand < 0.01) continue;
            double winkel = zu.angle(blick);
            if (winkel > WINKEL && abstand > 1.2) continue;
            double w = abstand + winkel * 4;
            if (w < wertung) {
                wertung = w;
                bestes = i;
            }
        }
        if (bestes == null) return;
        aktiv.remove(bestes);
        insNetz(bestes, auge, blick);
        var rest = p.getInventory().addItem(items.create(bestes.art.id(), 1));
        rest.values().forEach(st -> p.getWorld().dropItemNaturally(p.getLocation(), st));
        fang.gefangen(p, bestes.art, 0);
    }

    /** Das gefangene Insekt fliegt in den Kescher und wird dabei kleiner, dann ist es weg. */
    private void insNetz(Insekt i, Location auge, Vector blick) {
        TierAnzeige a = i.anzeige;
        Location l = a.ort();
        l.getWorld().spawnParticle(Particle.POOF, l, 2, 0.04, 0.04, 0.04, 0.004);
        Vector netz = auge.toVector().add(blick.clone().multiply(0.9)).add(new Vector(0, -0.3, 0));
        a.naechsteGroesse(i.skala * 0.3f);
        a.bewegen(netz.getX(), netz.getY(), netz.getZ(), null, null, 3);
        imNetz.add(a);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (imNetz.remove(a)) a.entfernen();
        }, 4L);
    }

    public void entfernenAlle() {
        aktiv.forEach(i -> i.anzeige.entfernen());
        aktiv.clear();
        imNetz.forEach(TierAnzeige::entfernen);
        imNetz.clear();
    }

    /** Ein Insekt (die Anzeige; den Bedrock-Ersatz erkennt {@link TierAnzeigen#istErsatz}). */
    public boolean istInsekt(Entity e) {
        return e.getPersistentDataContainer().has(tag, PersistentDataType.STRING);
    }

    public Plugin plugin() {
        return plugin;
    }
}
