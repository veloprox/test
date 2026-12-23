package dev.pfotenhain.natur;

import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.item.ItemFactory;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.TimeService;
import dev.pfotenhain.zeit.WeatherForecast;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.random.RandomGenerator;

/**
 * Angeln in Pfotenhain. Wann etwas anbeißt, bestimmt das Plugin, nicht Minecraft: Nach einer Weile schwimmt
 * ein Fisch, passend zu Gewässer, Monat, Uhrzeit und Wetter, sichtbar heran (auf Java als 3D-Modell in seiner
 * echten Länge), hält kurz vor dem Köder inne und beißt; der Schwimmer taucht weg. Wer jetzt einholt, hat ihn
 * am Haken und drillt ihn ({@link Drill}): einholen, solange er ruht, locker lassen, wenn er zieht. Zum
 * Schluss springt er aus dem Wasser und zeigt sich mit Maßband ({@link Fangschau}). Wer zu früh einholt,
 * verscheucht ihn, wer zu lange wartet, dem schwimmt er davon. Manchmal hängt auch nur Kram am Haken.
 */
public final class AngelService implements Runnable, Listener {

    private static final double KRAM_CHANCE = 0.06;
    /** So lange (Ticks) wartet Minecraft selbst auf einen Biss, also nie: Den Biss bestimmt das Plugin. */
    private static final int NIE = 1_000_000;
    /** So tief schwimmt ein Fisch (seine Mitte) über der Unterkante seines Wasserblocks. */
    private static final double TIEFE = 0.42;
    /** In so vielen Ticks taucht ein Fisch aus der Tiefe auf (wächst von winzig zu seiner Größe). */
    private static final int AUFTAUCHEN = 12;
    /** Aus so vielen Blöcken Umkreis kommt ein Fisch, den man schon im Wasser sieht, zum Köder. */
    private static final double NEUGIER = 7;
    /** Bringt etwas den Spieler weiter weg als so viele Blöcke, ist die Schnur ab (Aufstehen vom Steg zählt nicht). */
    private static final double RUCK = 4;
    private static final TextColor GRUEN = TextColor.color(0x8FD694), GELB = TextColor.color(0xF2C14E),
            ROT = TextColor.color(0xE8775A), GRAU = TextColor.color(0xA89A86), BLAU = TextColor.color(0x7EC8E3);

    private enum Zustand { WARTET, SCHWIMMT, BEISST, DRILL }

    /** Ein ausgeworfener Haken und was an ihm geschieht. */
    private static final class Runde {
        final Player spieler;
        final FishHook haken;
        final EquipmentSlot hand;
        Zustand zustand = Zustand.WARTET;
        int warten = -1;
        int tick;
        Kreatur fisch;
        int cm;
        String kram;
        double laenge;
        float skala;
        /** ein neu aufgetauchter Fisch wächst auf dem ersten Stück Weg; einer aus dem Schwarm ist schon groß */
        boolean waechst;
        TierAnzeige anzeige;
        Fischweg weg;
        int wegTick;
        int wasserY;
        float gier;
        int biss;
        Drill drill;
        Drill.Phase phase;
        Vector bissStelle, ufer;

        Runde(Player spieler, FishHook haken, EquipmentSlot hand) {
            this.spieler = spieler;
            this.haken = haken;
            this.hand = hand == null ? EquipmentSlot.HAND : hand;
        }
    }

    private final Plugin plugin;
    private final ItemCatalog catalog;
    private final ItemFactory items;
    private final TierAnzeigen tiere;
    private final TimeService time;
    private final Fang fang;
    private final Predicate<World> pfotenhainWelt;
    /** Die Welt der Wolkeninsel: Dort beißen nur ihre eigenen Fische an (und anderswo nie). */
    private Predicate<World> inselWelt = w -> false;
    private final Function<Location, Optional<Kreatur.Ort>> gewaesserHinweis;
    private final boolean sued;
    /**
     * Wie lange dieser Spieler an seinem Ort auf einen Biss wartet (1 = normal; mit der Charta
     * „Anglerglück“ oder Elios Geduldstee weniger).
     */
    private final ToDoubleFunction<Player> wartezeit;
    private final BooleanSupplier drillAn;
    private final Predicate<Player> imDialog;
    private final Predicate<Player> bedrock;
    private final NamespacedKey markierung;
    private final Map<UUID, Runde> runden = new HashMap<>();
    private final List<Fangschau> schauen = new ArrayList<>();
    private final List<TierAnzeige> unterwegs = new ArrayList<>();
    /** Die Fische, die man im Wasser sieht: Einer von ihnen kommt vielleicht zum Köder. */
    private WasserFische schwarm;

    /**
     * @param drillAn  config.yml angeln.drill: false = wer beim Biss einholt, hat den Fisch gleich
     * @param bedrock  sieht keine Anzeigen (bekommt die Länge als Titel)
     */
    public AngelService(Plugin plugin, ItemCatalog catalog, ItemFactory items, TierAnzeigen tiere, TimeService time,
                        Fang fang, Predicate<World> pfotenhainWelt,
                        Function<Location, Optional<Kreatur.Ort>> gewaesserHinweis, boolean sued,
                        ToDoubleFunction<Player> wartezeit, BooleanSupplier drillAn, Predicate<Player> imDialog,
                        Predicate<Player> bedrock) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.items = items;
        this.tiere = tiere;
        this.time = time;
        this.fang = fang;
        this.pfotenhainWelt = pfotenhainWelt;
        this.gewaesserHinweis = gewaesserHinweis;
        this.sued = sued;
        this.wartezeit = wartezeit;
        this.drillAn = drillAn;
        this.imDialog = imDialog;
        this.bedrock = bedrock;
        this.markierung = new NamespacedKey(plugin, "angelbild");
    }

    /** Welche Welt die Wolkeninsel ist (dort gibt es nur deren Fische). */
    public void wolkeninsel(Predicate<World> insel) {
        this.inselWelt = insel == null ? w -> false : insel;
    }

    /** Die Fische im Wasser: Schwimmt einer in der Nähe des Köders, kommt er neugierig heran. */
    public void schwarm(WasserFische schwarm) {
        this.schwarm = schwarm;
    }

    // ---- Ereignisse ----------------------------------------------------------------------------

    /** Beim Auswerfen: Minecraft lässt nie von selbst etwas anbeißen, das übernimmt die Runde. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAuswerfen(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.FISHING || !pfotenhainWelt.test(e.getPlayer().getWorld())) return;
        FishHook haken = e.getHook();
        haken.setMaxWaitTime(NIE); // erst die Obergrenze, sonst läge die Untergrenze darüber
        haken.setMinWaitTime(NIE);
        runden.values().removeIf(r -> {
            if (!r.spieler.getUniqueId().equals(e.getPlayer().getUniqueId())) return false;
            schluss(r, false);
            return true;
        });
        runden.put(haken.getUniqueId(), new Runde(e.getPlayer(), haken, e.getHand()));
    }

    /** Einholen: je nach Lage verscheucht, angehauen oder ein Stück herangeholt. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEinholen(PlayerFishEvent e) {
        Runde r = runden.get(e.getHook().getUniqueId());
        if (r == null) return;
        switch (e.getState()) {
            case REEL_IN -> {
                switch (r.zustand) {
                    case BEISST -> {
                        e.setCancelled(true);
                        if (anhauen(r)) runden.remove(r.haken.getUniqueId());
                    }
                    case DRILL -> {
                        e.setCancelled(true);
                        if (einholen(r)) runden.remove(r.haken.getUniqueId());
                    }
                    case SCHWIMMT -> {
                        davonschwimmen(r);
                        meldung(r.spieler, T.t("Zu früh – der Fisch hat sich erschreckt."));
                        runden.remove(r.haken.getUniqueId());
                    }
                    default -> runden.remove(r.haken.getUniqueId());
                }
            }
            case CAUGHT_ENTITY, IN_GROUND, CAUGHT_FISH -> {
                schluss(r, false);
                runden.remove(r.haken.getUniqueId());
            }
            default -> {
            }
        }
    }

    /** Wer verreist, lässt den Fisch ziehen: Mit dem Spieler verschwindet auch der Haken. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReise(PlayerTeleportEvent e) {
        boolean weit = e.getFrom().getWorld() != e.getTo().getWorld() || e.getFrom().distanceSquared(e.getTo()) > RUCK * RUCK;
        if (!weit) return;
        runden.values().removeIf(r -> {
            if (!r.spieler.getUniqueId().equals(e.getPlayer().getUniqueId())) return false;
            schluss(r, r.zustand == Zustand.DRILL);
            r.haken.remove();
            return true;
        });
    }

    /**
     * Falls Minecraft doch einmal selbst einen Fang liefert (etwa bei einem Haken von vor einem Neustart):
     * Statt Kabeljau gibt es einen Fisch aus Pfotenhain.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player p = e.getPlayer();
        if (!pfotenhainWelt.test(p.getWorld()) || !(e.getCaught() instanceof Item beute)) return;
        Location haken = e.getHook().getLocation();
        var r = ThreadLocalRandom.current();
        Auswahl a = auswaehlen(p, haken, r);
        if (a.kram() != null) {
            Optional<ItemDef> kram = catalog.item(a.kram());
            if (kram.isEmpty()) return;
            beute.setItemStack(items.create(a.kram(), 1));
            fang.kram(p, kram.get());
            return;
        }
        beute.setItemStack(items.create(a.fisch().id(), 1));
        fang.gefangen(p, a.fisch(), a.cm());
    }

    // ---- jede Runde, jeden Tick ------------------------------------------------------------------

    @Override
    public void run() {
        var rnd = ThreadLocalRandom.current();
        for (Iterator<Runde> it = runden.values().iterator(); it.hasNext(); ) {
            Runde r = it.next();
            if (!weiter(r, rnd)) it.remove();
        }
        schauen.removeIf(Fangschau::vorbei);
    }

    /** @return false, wenn die Runde vorbei ist */
    private boolean weiter(Runde r, RandomGenerator rnd) {
        r.tick++;
        if (!r.spieler.isOnline() || !r.haken.isValid()) {
            // Angel weggesteckt, zu weit weg gegangen, abgemeldet: Der Fisch schwimmt davon
            schluss(r, r.zustand == Zustand.DRILL);
            return false;
        }
        return switch (r.zustand) {
            case WARTET -> warten(r, rnd);
            case SCHWIMMT -> schwimmen(r);
            case BEISST -> beissen(r, rnd);
            case DRILL -> drillen(r, rnd);
        };
    }

    private boolean warten(Runde r, RandomGenerator rnd) {
        int wy = r.haken.getState() == FishHook.HookState.BOBBING ? wasserUnter(r.haken.getLocation()) : Integer.MIN_VALUE;
        if (wy == Integer.MIN_VALUE) {
            r.warten = -1;
            return true;
        }
        if (r.warten < 0) r.warten = wartezeit(r, rnd);
        if (--r.warten > 0) return true;
        r.wasserY = wy;
        Location h = r.haken.getLocation();
        Auswahl a = auswaehlen(r.spieler, h, rnd);
        r.kram = a.kram();
        r.fisch = null;
        if (r.kram != null) {
            // Kram kommt nicht angeschwommen: Der Schwimmer zuckt einfach
            bissBeginnt(r, rnd);
            return true;
        }
        if (schwarm != null && uebernehmen(r, h, wy, rnd)) {
            r.zustand = Zustand.SCHWIMMT;
            return true;
        }
        r.fisch = a.fisch();
        r.cm = a.cm();
        Kreaturmodell m = tiere.modell(r.fisch.id());
        r.laenge = laenge(r.cm);
        r.skala = m != null ? m.skalierung(r.cm) : (float) r.laenge;
        r.waechst = true;
        r.weg = weg(r, h, wy, rnd);
        r.wegTick = 0;
        Fischweg.Punkt start = r.weg.bei(0);
        r.gier = start.gier();
        String id = r.fisch.id();
        // er taucht aus der Tiefe auf: winzig am Anfang, auf dem ersten Stück Weg wächst er zu seiner Größe
        r.anzeige = tiere.zeigen(id, h.getWorld(), start.x(), start.y(), start.z(),
                Kreaturlage.frei(r.gier, 0, 0, m != null ? m.vorne() : 0), r.skala * 0.05f, "schwimmt", e -> {
                    e.setViewRange(0.6f);
                    e.getPersistentDataContainer().set(markierung, PersistentDataType.STRING, id);
                });
        r.zustand = Zustand.SCHWIMMT;
        return true;
    }

    private boolean schwimmen(Runde r) {
        r.wegTick++;
        Fischweg.Punkt p = r.weg.bei(r.wegTick);
        // er dreht sich in seine Richtung, nicht schlagartig (wichtig für einen Fisch aus dem Schwarm)
        r.gier = drehen(r.gier, p.gier(), 20);
        World w = r.haken.getWorld();
        if (r.wegTick % 2 == 0 || r.wegTick >= r.weg.dauer()) {
            Kreaturmodell m = r.anzeige.modell();
            if (r.waechst && r.wegTick <= AUFTAUCHEN + 1) r.anzeige.naechsteGroesse(r.skala * (float) Math.min(1, 0.05 + 0.95 * r.wegTick / AUFTAUCHEN));
            // beim Innehalten wiegt er sich leicht und schaut
            float gier = p.ruht() ? r.gier + (float) Math.sin(r.wegTick * 0.25) * 12 : r.gier;
            r.anzeige.bewegen(p.x(), p.y(), p.z(), Kreaturlage.frei(gier, 0, 0, m != null ? m.vorne() : 0),
                    p.ruht() ? "ruhe" : "schwimmt", 2);
        }
        if (!p.ruht() && r.wegTick % 3 == 0) {
            // Bugwelle an der Oberfläche, wie beim Anschwimmen in Minecraft
            double rad = Math.toRadians(p.gier());
            double vx = -Math.sin(rad) * 0.04, vz = Math.cos(rad) * 0.04;
            w.spawnParticle(Particle.FISHING, p.x(), r.wasserY + 1.0, p.z(), 0, vz, 0.01, -vx, 1.0);
            w.spawnParticle(Particle.FISHING, p.x(), r.wasserY + 1.0, p.z(), 0, -vz, 0.01, vx, 1.0);
        }
        if (r.wegTick % 9 == 0) w.spawnParticle(Particle.BUBBLE, p.x(), p.y() + 0.1, p.z(), 1, 0.05, 0.05, 0.05, 0.02);
        if (r.wegTick >= r.weg.dauer()) bissBeginnt(r, ThreadLocalRandom.current());
        return true;
    }

    /**
     * Ein Fisch, der schon in der Nähe schwimmt, kommt neugierig zum Köder (wenn ihn das Wasser hinlässt).
     * @return true, wenn einer kommt
     */
    private boolean uebernehmen(Runde r, Location h, int wy, RandomGenerator rnd) {
        World w = h.getWorld();
        for (WasserFische.Uebergabe u : schwarm.nahe(h, NEUGIER)) {
            Location f = u.anzeige().ort();
            double laenge = laenge(u.cm());
            double a = Math.atan2(f.getZ() - h.getZ(), f.getX() - h.getX());
            // die Mitte des Fischs liegt hinter dem Haken, das Maul am Haken
            double ex = h.getX() + Math.cos(a) * laenge * 0.45, ez = h.getZ() + Math.sin(a) * laenge * 0.45;
            double tempo = rnd.nextDouble(0.06, 0.09);
            int pause = rnd.nextInt(8, 25);
            double bogen = rnd.nextDouble(0.3, 0.7) * (rnd.nextBoolean() ? 1 : -1);
            Fischweg weg = new Fischweg(f.getX(), f.getY(), f.getZ(), ex, wy + TIEFE, ez, bogen, tempo, pause);
            if (!imWasser(w, weg)) weg = new Fischweg(f.getX(), f.getY(), f.getZ(), ex, wy + TIEFE, ez, 0, tempo, pause);
            if (!imWasser(w, weg) || !schwarm.abgeben(u)) continue;
            r.fisch = u.art();
            r.cm = u.cm();
            r.laenge = laenge;
            r.skala = u.skala();
            r.waechst = false;
            r.anzeige = u.anzeige();
            r.anzeige.naechsteGroesse(u.skala());
            r.weg = weg;
            r.wegTick = 0;
            r.gier = weg.bei(0).gier();
            return true;
        }
        return false;
    }

    /** Er beißt: Der Schwimmer taucht weg, es spritzt. Jetzt einholen! */
    private void bissBeginnt(Runde r, RandomGenerator rnd) {
        r.zustand = Zustand.BEISST;
        r.biss = rnd.nextInt(22, 37);
        Location h = r.haken.getLocation();
        r.haken.setVelocity(r.haken.getVelocity().add(new Vector(0, -0.32, 0)));
        World w = h.getWorld();
        w.playSound(h, Sound.ENTITY_FISHING_BOBBER_SPLASH, SoundCategory.NEUTRAL, 0.35f, (float) rnd.nextDouble(0.8, 1.2));
        w.spawnParticle(Particle.BUBBLE, h.getX(), h.getY() + 0.3, h.getZ(), 6, 0.2, 0.0, 0.2, 0.2);
        w.spawnParticle(Particle.FISHING, h.getX(), h.getY() + 0.3, h.getZ(), 6, 0.2, 0.0, 0.2, 0.2);
    }

    private boolean beissen(Runde r, RandomGenerator rnd) {
        Location h = r.haken.getLocation();
        if (r.tick % 4 == 0) r.haken.setVelocity(r.haken.getVelocity().add(new Vector(0, -0.06 * rnd.nextDouble(), 0)));
        if (r.anzeige != null && r.tick % 2 == 0) {
            Kreaturmodell m = r.anzeige.modell();
            float gier = r.gier + (float) Math.sin(r.tick * 0.8) * 10;
            r.anzeige.bewegen(fischX(r, h), r.wasserY + TIEFE, fischZ(r, h), Kreaturlage.frei(gier, -8, 0, m != null ? m.vorne() : 0),
                    "zappelt", 2);
        }
        if (--r.biss > 0) return true;
        // zu lange gewartet: Er lässt los und schwimmt weiter
        if (r.fisch != null) {
            davonschwimmen(r);
            meldung(r.spieler, T.t("Zu spät – er ist weitergeschwommen."));
        }
        r.zustand = Zustand.WARTET;
        r.warten = wartezeit(r, rnd);
        r.fisch = null;
        r.kram = null;
        return true;
    }

    /** Beim Biss eingeholt. @return true, wenn die Runde damit vorbei ist */
    private boolean anhauen(Runde r) {
        if (r.fisch == null) {
            kramLanden(r);
            return true;
        }
        if (!drillAn.getAsBoolean()) {
            landen(r);
            return true;
        }
        var rnd = ThreadLocalRandom.current();
        r.drill = new Drill(Drill.staerke(r.fisch, r.cm), rnd);
        r.phase = r.drill.phase();
        r.zustand = Zustand.DRILL;
        Location h = r.haken.getLocation();
        r.bissStelle = new Vector(h.getX(), 0, h.getZ());
        r.ufer = ufer(r, h);
        h.getWorld().spawnParticle(Particle.SPLASH, h.getX(), h.getY() + 0.2, h.getZ(), 10, 0.2, 0.05, 0.2, 0.1);
        anzeigen(r);
        return false;
    }

    /** Während des Drills eingeholt. @return true, wenn die Runde damit vorbei ist */
    private boolean einholen(Runde r) {
        Drill d = r.drill;
        Drill.Phase vorher = d.phase();
        if (!d.einholen()) return false;
        Location h = r.haken.getLocation();
        if (vorher == Drill.Phase.ZIEHT) {
            // gegen den Zug: Die Schnur knarzt
            h.getWorld().playSound(r.spieler.getLocation(), Sound.ITEM_LEAD_TIED, SoundCategory.PLAYERS, 0.6f,
                    (float) (0.6 + d.spannung()));
        }
        return ausgang(r);
    }

    private boolean drillen(Runde r, RandomGenerator rnd) {
        Drill d = r.drill;
        d.tick(rnd);
        Location h = r.haken.getLocation();
        World w = h.getWorld();
        if (d.phase() != r.phase) {
            r.phase = d.phase();
            if (r.phase == Drill.Phase.WARNT) {
                // er zuckt: gleich zieht er
                r.haken.setVelocity(r.haken.getVelocity().add(new Vector(0, -0.22, 0)));
                w.playSound(h, Sound.ENTITY_FISHING_BOBBER_SPLASH, SoundCategory.NEUTRAL, 0.4f, 1.4f);
            } else if (r.phase == Drill.Phase.ZIEHT) {
                w.playSound(h, Sound.ENTITY_FISH_SWIM, SoundCategory.NEUTRAL, 0.6f, 0.8f);
            }
        }
        if (d.stand() != Drill.Stand.LAEUFT) return !ausgang(r);
        // Der Schwimmer folgt dem Fisch: zwischen Ufer und Bissstelle, je nachdem, wie weit er heran ist
        Vector weg = r.bissStelle.clone().subtract(r.ufer);
        double zx = r.ufer.getX() + weg.getX() * d.abstand(), zz = r.ufer.getZ() + weg.getZ() * d.abstand();
        double dx = zx - h.getX(), dz = zz - h.getZ();
        Vector fort = new Vector(h.getX() - r.spieler.getLocation().getX(), 0, h.getZ() - r.spieler.getLocation().getZ());
        if (fort.lengthSquared() < 1e-6) fort = new Vector(0, 0, 1);
        fort.normalize();
        Vector v;
        if (d.phase() == Drill.Phase.ZIEHT) {
            // er zerrt den Schwimmer im Zickzack unter Wasser und vom Ufer weg
            double quer = Math.sin(r.tick * 0.45) * 0.08;
            v = new Vector(dx * 0.15 + fort.getX() * 0.04 - fort.getZ() * quer, -0.05,
                    dz * 0.15 + fort.getZ() * 0.04 + fort.getX() * quer);
            if (r.tick % 3 == 0) {
                w.spawnParticle(Particle.SPLASH, h.getX(), h.getY() + 0.2, h.getZ(), 5, 0.15, 0.05, 0.15, 0.1);
                w.spawnParticle(Particle.BUBBLE, h.getX(), h.getY() - 0.2, h.getZ(), 2, 0.1, 0.1, 0.1, 0.05);
            }
        } else {
            v = new Vector(klemmen(dx * 0.25, 0.22), r.haken.getVelocity().getY(), klemmen(dz * 0.25, 0.22));
            if (r.tick % 6 == 0) w.spawnParticle(Particle.FISHING, h.getX(), h.getY() + 0.1, h.getZ(), 1, 0.1, 0, 0.1, 0.02);
        }
        r.haken.setVelocity(v);
        if (r.anzeige != null && r.tick % 2 == 0) {
            // Er hängt mit dem Maul am Haken. In Ruhe kommt er mit dem Maul voran heran; bevor er zieht, dreht er
            // sich weg vom Ufer (daran sieht man den Zug kommen), beim Ziehen schlägt er hin und her.
            float fortGier = Insektenbahn.gierZu(fort.getX(), fort.getZ());
            boolean ruhig = d.phase() == Drill.Phase.RUHIG, zieht = d.phase() == Drill.Phase.ZIEHT;
            r.gier = drehen(r.gier, ruhig ? fortGier + 180 : fortGier, ruhig ? 30 : 45);
            float wackeln = (float) Math.sin(r.tick * (zieht ? 0.5 : 0.2)) * (zieht ? 25 : 6);
            Kreaturmodell m = r.anzeige.modell();
            r.anzeige.bewegen(fischX(r, h), r.wasserY + TIEFE, fischZ(r, h),
                    Kreaturlage.frei(r.gier + wackeln, zieht ? -10 : 0, 0, m != null ? m.vorne() : 0),
                    ruhig ? "schwimmt" : "zappelt", 2);
        }
        if (r.tick % 2 == 0) anzeigen(r);
        return true;
    }

    /** Ist der Drill entschieden? Dann landen oder entkommen lassen. @return true, wenn die Runde vorbei ist */
    private boolean ausgang(Runde r) {
        return switch (r.drill.stand()) {
            case GEFANGEN -> {
                landen(r);
                yield true;
            }
            case ENTKOMMEN -> {
                entkommen(r);
                yield true;
            }
            default -> {
                anzeigen(r);
                yield false;
            }
        };
    }

    // ---- Ende einer Runde ------------------------------------------------------------------------

    /** Gefangen: Er springt aus dem Wasser und zeigt sich (Fangschau), ab in die Tasche. */
    private void landen(Runde r) {
        Player p = r.spieler;
        Kreatur k = r.fisch;
        int cm = r.cm;
        int bisher = fang.rekord(p, k);
        boolean rekord = bisher > 0 && cm > bisher;
        Location h = r.haken.getLocation();
        r.haken.remove();
        if (!imDialog.test(p)) p.sendActionBar(Component.empty());
        geben(p, items.create(k.id(), 1));
        belohnen(r);
        fang.gefangen(p, k, cm);
        TierAnzeige a = r.anzeige;
        r.anzeige = null;
        if (a == null || !a.gueltig()) {
            Kreaturmodell m = tiere.modell(k.id());
            float skala = m != null ? m.skalierung(cm) : (float) r.laenge;
            String id = k.id();
            a = tiere.zeigen(id, h.getWorld(), h.getX(), h.getY() - 0.3, h.getZ(), Kreaturlage.frei(r.gier, 0, 0,
                    m != null ? m.vorne() : 0), skala, "zappelt", e -> {
                e.setViewRange(0.6f);
                e.getPersistentDataContainer().set(markierung, PersistentDataType.STRING, id);
            });
        }
        Fangschau s = new Fangschau(plugin, p, a, k, cm, rekord, Math.max(0.18, r.laenge), markierung, bedrock.test(p));
        schauen.add(s);
        s.starten();
    }

    private void kramLanden(Runde r) {
        Player p = r.spieler;
        Location h = r.haken.getLocation();
        r.haken.remove();
        h.getWorld().spawnParticle(Particle.SPLASH, h.getX(), h.getY() + 0.2, h.getZ(), 12, 0.2, 0.05, 0.2, 0.1);
        Optional<ItemDef> kram = catalog.item(r.kram);
        if (kram.isEmpty()) return;
        geben(p, items.create(r.kram, 1));
        belohnen(r);
        fang.kram(p, kram.get());
    }

    /** Die Schnur ist gerissen (oder er hat sich nach langer Zeit losgerissen). */
    private void entkommen(Runde r) {
        Location h = r.haken.getLocation();
        boolean gerissen = r.drill.spannung() >= 1;
        r.haken.remove();
        if (gerissen) h.getWorld().playSound(h, Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.5f, 1.6f);
        h.getWorld().spawnParticle(Particle.SPLASH, h.getX(), h.getY() + 0.2, h.getZ(), 16, 0.3, 0.05, 0.3, 0.2);
        davonschwimmen(r);
        meldung(r.spieler, gerissen ? T.t("Die Schnur ist gerissen – der Fisch ist auf und davon.")
                : T.t("Er hat sich losgerissen. Beim nächsten Mal!"));
    }

    /** Die Runde endet ohne Fang; ein sichtbarer Fisch schwimmt davon. */
    private void schluss(Runde r, boolean melden) {
        davonschwimmen(r);
        if (melden) meldung(r.spieler, T.t("Der Fisch ist entwischt."));
    }

    /** Der Fisch dreht ab und verschwindet in der Tiefe. */
    private void davonschwimmen(Runde r) {
        TierAnzeige a = r.anzeige;
        r.anzeige = null;
        if (a == null || !a.gueltig()) return;
        Location l = a.ort();
        Location s = r.spieler.getLocation();
        Vector fort = new Vector(l.getX() - s.getX(), 0, l.getZ() - s.getZ());
        if (fort.lengthSquared() < 1e-6) fort = new Vector(0, 0, 1);
        fort.normalize();
        Kreaturmodell m = a.modell();
        a.naechsteGroesse(a.skala() * 0.05f);
        a.bewegen(l.getX() + fort.getX() * 2.5, l.getY() - 0.3, l.getZ() + fort.getZ() * 2.5,
                Kreaturlage.frei(Insektenbahn.gierZu(fort.getX(), fort.getZ()), -10, 0, m != null ? m.vorne() : 0), "schwimmt", 14);
        unterwegs.add(a);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (unterwegs.remove(a)) a.entfernen();
        }, 15L);
    }

    /** Wie beim Angeln in Minecraft: etwas Erfahrung, die Statistik, und die Angel nutzt sich ein wenig ab. */
    private void belohnen(Runde r) {
        Player p = r.spieler;
        p.giveExp(1 + ThreadLocalRandom.current().nextInt(6));
        p.incrementStatistic(Statistic.FISH_CAUGHT);
        ItemStack rute = p.getInventory().getItem(r.hand);
        if (rute.getType() != Material.FISHING_ROD) return;
        ItemStack danach = rute.damage(1, p);
        if (danach != rute) p.getInventory().setItem(r.hand, danach);
    }

    private static void geben(Player p, ItemStack st) {
        p.getInventory().addItem(st).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    private void meldung(Player p, String text) {
        if (p.isOnline() && !imDialog.test(p)) p.sendActionBar(Component.text(text, GRAU));
    }

    // ---- Anzeige im Drill ------------------------------------------------------------------------

    private void anzeigen(Runde r) {
        if (!imDialog.test(r.spieler)) r.spieler.sendActionBar(meter(r.drill));
    }

    /** Die Zeile über der Schnellleiste: was der Fisch gerade macht, wie weit er noch draußen ist, die Spannung. */
    static Component meter(Drill d) {
        String was = switch (d.phase()) {
            case RUHIG -> T.t("Ruhig – jetzt einholen!");
            case WARNT -> T.t("Achtung, gleich zieht er!");
            case ZIEHT -> T.t("Er zieht – locker lassen!");
        };
        TextColor farbe = switch (d.phase()) {
            case RUHIG -> GRUEN;
            case WARNT -> GELB;
            case ZIEHT -> ROT;
        };
        int heran = (int) Math.round((1 - d.abstand()) * 10);
        int spannung = (int) Math.ceil(d.spannung() * 5 - 1e-9);
        TextColor sp = spannung <= 2 ? GRUEN : spannung == 3 ? GELB : ROT;
        return Component.text(was, farbe)
                .append(Component.text("   "))
                .append(Component.text("■".repeat(heran), BLAU))
                .append(Component.text("□".repeat(10 - heran), GRAU))
                .append(Component.text("   " + T.t("Schnur") + " ", GRAU))
                .append(Component.text("▮".repeat(spannung), sp))
                .append(Component.text("▯".repeat(5 - spannung), GRAU));
    }

    // ---- Hilfen --------------------------------------------------------------------------------

    /** Was anbeißt: ein Fisch mit Größe, oder Kram. */
    private record Auswahl(Kreatur fisch, int cm, String kram) {
    }

    private Auswahl auswaehlen(Player p, Location haken, RandomGenerator r) {
        Kreatur.Ort ort = gewaesserHinweis.apply(haken).orElseGet(() -> gewaesser(haken));
        boolean insel = inselWelt.test(haken.getWorld());
        List<Kreatur> moeglich = moeglich(p, haken, ort);
        if (r.nextDouble() < KRAM_CHANCE || moeglich.isEmpty()) {
            // über den Wolken wirft niemand Stiefel weg: dort hängt höchstens Seetang am Haken
            String id = insel || ort == Kreatur.Ort.MEER && r.nextBoolean() ? "seetang"
                    : List.of("stiefel", "dose", "seetang").get(r.nextInt(3));
            return new Auswahl(null, 0, id);
        }
        Kreatur k = Verfuegbarkeit.gewichtet(moeglich, Kreatur::seltenheit, r);
        return new Auswahl(k, Verfuegbarkeit.groesse(k, r), null);
    }

    /** Welche Fische hier gerade unterwegs sind: nach Gewässer, Monat, Uhrzeit, Wetter und Welt. */
    private List<Kreatur> moeglich(Player p, Location l, Kreatur.Ort ort) {
        Moment m = time.moment(p);
        return Verfuegbarkeit.verfuegbar(catalog.kreaturen(Kreatur.Art.FISCH), ort, m, sued, inselWelt.test(l.getWorld()));
    }

    /** Eine Fischart, die hier gerade schwimmen könnte (für die Fische, die man im Wasser sieht), oder keine. */
    public Optional<Kreatur> artBei(Player p, Location l, Predicate<Kreatur> passt, RandomGenerator r) {
        Kreatur.Ort ort = gewaesserHinweis.apply(l).orElseGet(() -> gewaesser(l));
        List<Kreatur> moeglich = moeglich(p, l, ort).stream().filter(passt).toList();
        return moeglich.isEmpty() ? Optional.empty() : Optional.of(Verfuegbarkeit.gewichtet(moeglich, Kreatur::seltenheit, r));
    }

    /** Länge in Blöcken, wie sie das 3D-Modell zeigt. */
    static double laenge(int cm) {
        return Math.max(Kreaturmodell.FISCH_MIN, Math.min(Kreaturmodell.FISCH_MAX, cm / 100.0));
    }

    /** Wie lange es dauert, bis etwas anbeißt (Ticks): 4 bis 18 Sekunden, mit Köder, Regen und Anglerglück weniger. */
    private int wartezeit(Runde r, RandomGenerator rnd) {
        double t = rnd.nextInt(80, 361);
        double faktor = wartezeit.applyAsDouble(r.spieler);
        if (faktor > 0 && faktor < 1) t *= faktor;
        ItemStack rute = r.spieler.getInventory().getItem(r.hand);
        t -= 50 * rute.getEnchantmentLevel(Enchantment.LURE);
        if (time.moment(r.spieler).weather() != WeatherForecast.Weather.KLAR) t *= 0.8;
        return (int) Math.max(30, t);
    }

    /**
     * Woher der Fisch kommt: ein Stück draußen, eher vom Spieler weg, auf einem Weg, der ganz im Wasser liegt.
     * Findet sich keiner (eine Pfütze, ein schmaler Graben), steigt er kurz hinter dem Schwimmer von unten auf.
     */
    private Fischweg weg(Runde r, Location h, int wy, RandomGenerator rnd) {
        World w = h.getWorld();
        Location s = r.spieler.getLocation();
        double fort = Math.atan2(h.getZ() - s.getZ(), h.getX() - s.getX());
        double y = wy + TIEFE;
        int pause = rnd.nextInt(8, 25);
        double tempo = rnd.nextDouble(0.07, 0.1);
        for (int versuch = 0; versuch < 10; versuch++) {
            double a = fort + Math.toRadians(rnd.nextDouble(-110, 110));
            double d = rnd.nextDouble(2.5, 5.0);
            // die Mitte des Fischs liegt hinter dem Haken, das Maul am Haken
            double ex = h.getX() + Math.cos(a) * r.laenge * 0.45, ez = h.getZ() + Math.sin(a) * r.laenge * 0.45;
            double sx = h.getX() + Math.cos(a) * d, sz = h.getZ() + Math.sin(a) * d;
            double bogen = rnd.nextDouble(0.4, 1.0) * (rnd.nextBoolean() ? 1 : -1);
            Fischweg weg = new Fischweg(sx, y, sz, ex, y, ez, bogen, tempo, pause);
            if (imWasser(w, weg)) return weg;
            weg = new Fischweg(sx, y, sz, ex, y, ez, 0, tempo, pause);
            if (imWasser(w, weg)) return weg;
        }
        double ex = h.getX() + Math.cos(fort) * r.laenge * 0.45, ez = h.getZ() + Math.sin(fort) * r.laenge * 0.45;
        return new Fischweg(ex + Math.cos(fort) * 0.6, y - 0.25, ez + Math.sin(fort) * 0.6, ex, y, ez, 0, 0.03, pause / 2);
    }

    /** Liegt der ganze Weg im Wasser? */
    static boolean imWasser(World w, Fischweg weg) {
        for (int t = 0; t <= weg.dauer(); t += 2) {
            Fischweg.Punkt p = weg.bei(t);
            int bx = (int) Math.floor(p.x()), bz = (int) Math.floor(p.z());
            if (!w.isChunkLoaded(bx >> 4, bz >> 4) || !wasser(w.getBlockAt(bx, (int) Math.floor(p.y()), bz))) return false;
        }
        return true;
    }

    /** Wohin er im Drill gezogen wird: vom Haken Richtung Spieler, solange Wasser ist. */
    private static Vector ufer(Runde r, Location h) {
        World w = h.getWorld();
        Location s = r.spieler.getLocation();
        Vector zu = new Vector(s.getX() - h.getX(), 0, s.getZ() - h.getZ());
        double weit = zu.length();
        if (weit < 1e-6) return new Vector(h.getX(), 0, h.getZ());
        zu.multiply(1 / weit);
        Vector letzte = new Vector(h.getX(), 0, h.getZ());
        for (double d = 0.4; d < weit - 1.2; d += 0.4) {
            double x = h.getX() + zu.getX() * d, z = h.getZ() + zu.getZ() * d;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (!w.isChunkLoaded(bx >> 4, bz >> 4) || !wasser(w.getBlockAt(bx, r.wasserY, bz))) break;
            letzte = new Vector(x, 0, z);
        }
        return letzte;
    }

    /** Wo die Mitte des Fischs ist, wenn sein Maul am Haken hängt. */
    private static double fischX(Runde r, Location h) {
        return h.getX() + Math.sin(Math.toRadians(r.gier)) * r.laenge * 0.45;
    }

    private static double fischZ(Runde r, Location h) {
        return h.getZ() - Math.cos(Math.toRadians(r.gier)) * r.laenge * 0.45;
    }

    /** Der Wasserblock, in dem der Schwimmer treibt (oder darunter), sonst Integer.MIN_VALUE. */
    private static int wasserUnter(Location l) {
        Block b = l.getBlock();
        if (wasser(b)) return b.getY();
        Block u = b.getRelative(0, -1, 0);
        return wasser(u) ? u.getY() : Integer.MIN_VALUE;
    }

    /** Wasser, in dem ein Fisch schwimmen kann (auch zwischen Seegras und Tang und in gefluteten Blöcken). */
    static boolean wasser(Block b) {
        Material t = b.getType();
        if (t == Material.WATER || t == Material.SEAGRASS || t == Material.TALL_SEAGRASS || t == Material.KELP
                || t == Material.KELP_PLANT) return true;
        return b.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged();
    }

    /** Von einer Blickrichtung um höchstens {@code schritt} Grad zur nächsten drehen (den kürzeren Weg). */
    static float drehen(float von, float nach, float schritt) {
        double d = Insektenbahn.winkel(nach, von);
        return Insektenbahn.norm((float) (von + Math.max(-schritt, Math.min(schritt, d))));
    }

    private static double klemmen(double v, double grenze) {
        return Math.max(-grenze, Math.min(grenze, v));
    }

    /** Fluss, Teich oder Meer? Erst nach Biom, sonst nach der Größe der Wasserfläche. */
    public static Kreatur.Ort gewaesser(Location l) {
        World w = l.getWorld();
        Biome b = w.getBiome(l.getBlockX(), l.getBlockY(), l.getBlockZ());
        String key = b.key().value().toLowerCase(Locale.ROOT);
        if (key.contains("ocean") || key.contains("beach") || key.contains("shore")) return Kreatur.Ort.MEER;
        if (key.contains("river")) return Kreatur.Ort.FLUSS;
        if (key.contains("swamp")) return Kreatur.Ort.TEICH;
        int wasser = 0;
        int y = l.getBlockY();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                Material m = w.getBlockAt(l.getBlockX() + dx, y, l.getBlockZ() + dz).getType();
                Material unten = w.getBlockAt(l.getBlockX() + dx, y - 1, l.getBlockZ() + dz).getType();
                if (m == Material.WATER || unten == Material.WATER) wasser++;
            }
        }
        if (wasser < 60) return Kreatur.Ort.TEICH;
        return wasser > 250 ? Kreatur.Ort.MEER : Kreatur.Ort.FLUSS;
    }

    /** Ein Bild des Angelns (Fisch im Wasser, Maßband)? */
    public boolean istAngelbild(Entity e) {
        return e.getPersistentDataContainer().has(markierung, PersistentDataType.STRING);
    }

    /** Alle Fische und Maßbänder weg (Plugin aus). */
    public void entfernenAlle() {
        for (Runde r : runden.values()) {
            if (r.anzeige != null) r.anzeige.entfernen();
        }
        runden.clear();
        schauen.forEach(Fangschau::ende);
        schauen.clear();
        unterwegs.forEach(TierAnzeige::entfernen);
        unterwegs.clear();
    }
}
