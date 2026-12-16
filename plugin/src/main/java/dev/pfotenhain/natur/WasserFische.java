package dev.pfotenhain.natur;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Fische, die man im Wasser sieht: Um jede Gründer:in ziehen ein paar Fische gemächlich ihre Bahnen
 * (höchstens angeln.fische-im-wasser), passend zu Gewässer, Monat, Uhrzeit und Wetter, als 3D-Modell in
 * ihrer echten Länge. Quallen und Seepferdchen treiben langsam und wiegen sich. Die Fische sind scheu: Wer
 * ins Wasser steigt, rennt oder zu nah herankommt, vor dem flitzen sie davon und tauchen ab, ebenso, wenn
 * ein Schwimmer direkt neben ihnen ins Wasser plumpst. Wer in Ruhe angelt, an dessen Köder schwimmt
 * vielleicht einer von ihnen ({@link AngelService} übernimmt ihn dann).
 */
public final class WasserFische implements Runnable {

    /** Ein Fisch, den der Angel-Dienst übernehmen kann: seine Anzeige, Art, Länge und volle Größe. */
    public record Uebergabe(TierAnzeige anzeige, Kreatur art, int cm, float skala) {
    }

    /** Wählt die Art für einen Fisch, der hier gerade schwimmen könnte. */
    @FunctionalInterface
    public interface Wahl {
        Optional<Kreatur> art(Player p, Location l, Predicate<Kreatur> passt, RandomGenerator r);
    }

    /** In so vielen Ticks taucht ein Fisch aus der Tiefe auf, und so lange taucht er wieder ab. */
    static final int AUFTAUCHEN = 15, ABTAUCHEN = 14;
    /** In diesem Abstand (Blöcke) um die Gründer:in tauchen Fische auf; ab ZU_WEIT verschwinden sie. */
    static final double NAH = 5, WEIT = 14, ZU_WEIT = 28;
    /** Mehr Fische als so viele gibt es auf dem ganzen Server nicht. */
    private static final int HOECHSTENS_ALLE = 48;

    private static final class Schwimmer {
        final UUID fuer;
        final Kreatur art;
        final int cm;
        final float skala;
        final boolean treibt;
        final double phase;
        final TierAnzeige anzeige;
        Fischweg weg;
        int wegTick;
        int alter;
        double x, y, z;
        float gier;
        long bis;
        boolean flieht;
        /** taucht ab: ab diesem Tick ist er fort */
        long fort = -1;

        Schwimmer(UUID fuer, Kreatur art, int cm, float skala, boolean treibt, double phase, TierAnzeige anzeige,
                  double x, double y, double z, float gier) {
            this.fuer = fuer;
            this.art = art;
            this.cm = cm;
            this.skala = skala;
            this.treibt = treibt;
            this.phase = phase;
            this.anzeige = anzeige;
            this.x = x;
            this.y = y;
            this.z = z;
            this.gier = gier;
        }
    }

    private final Plugin plugin;
    private final TierAnzeigen tiere;
    private final Predicate<World> pfotenhainWelt;
    private final Wahl wahl;
    private final IntSupplier hoechstens;
    private final NamespacedKey markierung;
    private final List<Schwimmer> fische = new ArrayList<>();
    private long tick;

    /** @param hoechstens config.yml angeln.fische-im-wasser: so viele Fische um jede Gründer:in, 0 = keine */
    public WasserFische(Plugin plugin, TierAnzeigen tiere, Predicate<World> pfotenhainWelt, Wahl wahl,
                        IntSupplier hoechstens) {
        this.plugin = plugin;
        this.tiere = tiere;
        this.pfotenhainWelt = pfotenhainWelt;
        this.wahl = wahl;
        this.hoechstens = hoechstens;
        this.markierung = new NamespacedKey(plugin, "wasserfisch");
    }

    @Override
    public void run() {
        tick++;
        var rnd = ThreadLocalRandom.current();
        int max = Math.max(0, Math.min(8, hoechstens.getAsInt()));
        if (tick % 40 == 0) auftauchen(max, rnd);
        if (tick % 5 == 0) erschrecken(rnd);
        for (Iterator<Schwimmer> it = fische.iterator(); it.hasNext(); ) {
            Schwimmer s = it.next();
            if (!weiter(s, max, rnd)) {
                s.anzeige.entfernen();
                it.remove();
            }
        }
    }

    // ---- Auftauchen -----------------------------------------------------------------------------

    private void auftauchen(int max, RandomGenerator rnd) {
        if (max <= 0 || !tiere.hatModelle()) return;
        Map<UUID, Integer> anzahl = new HashMap<>();
        for (Schwimmer s : fische) anzahl.merge(s.fuer, 1, Integer::sum);
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (fische.size() >= HOECHSTENS_ALLE) return;
            if (p.getGameMode() == GameMode.SPECTATOR || !pfotenhainWelt.test(p.getWorld())
                    || anzahl.getOrDefault(p.getUniqueId(), 0) >= max) continue;
            double[] platz = platz(p, rnd);
            if (platz == null) continue;
            Location l = new Location(p.getWorld(), platz[0], platz[1], platz[2]);
            Optional<Kreatur> art = wahl.art(p, l, this::passt, rnd);
            if (art.isEmpty()) continue;
            Kreatur k = art.get();
            Kreaturmodell m = tiere.modell(k.id());
            int cm = Verfuegbarkeit.groesse(k, rnd);
            float skala = m.skalierung(cm);
            float gier = rnd.nextFloat() * 360;
            TierAnzeige a = tiere.zeigen(k.id(), p.getWorld(), platz[0], platz[1], platz[2],
                    Kreaturlage.frei(gier, 0, 0, m.vorne()), skala * 0.05f, "schwimmt", e -> {
                        e.setViewRange(0.5f);
                        e.getPersistentDataContainer().set(markierung, PersistentDataType.STRING, k.id());
                    });
            Schwimmer s = new Schwimmer(p.getUniqueId(), k, cm, skala, "treiben".equals(m.bewegung()),
                    rnd.nextDouble(Math.PI * 2), a, platz[0], platz[1], platz[2], gier);
            s.bis = tick + rnd.nextInt(600, 1800);
            fische.add(s);
        }
    }

    /** Taugt das Modell dieser Art zum Schwimmen (der Frosch etwa sitzt lieber am Ufer)? */
    private boolean passt(Kreatur k) {
        Kreaturmodell m = tiere.modell(k.id());
        return m != null && ("treiben".equals(m.bewegung()) || m.fassungen().contains("schwimmt"));
    }

    /**
     * Ein Platz im offenen Wasser in einigem Abstand: die Oberfläche (über ihr frei, kein Wasser unter Tage)
     * oder bis zu zwei Schichten tiefer, mit Wasser ringsum, damit er dort auch schwimmen kann.
     */
    private static double[] platz(Player p, RandomGenerator rnd) {
        World w = p.getWorld();
        Location l = p.getLocation();
        for (int versuch = 0; versuch < 8; versuch++) {
            double a = rnd.nextDouble(Math.PI * 2), d = rnd.nextDouble(NAH, WEIT);
            int x = (int) Math.floor(l.getX() + Math.cos(a) * d), z = (int) Math.floor(l.getZ() + Math.sin(a) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int y = l.getBlockY() + 3; y >= l.getBlockY() - 8; y--) {
                Block b = w.getBlockAt(x, y, z);
                if (offenesWasser(b)) {
                    int tiefe = 1;
                    while (tiefe < 3 && offenesWasser(b.getRelative(0, -tiefe, 0))) tiefe++;
                    int schicht = y - rnd.nextInt(tiefe);
                    if (!ringsum(w, x, schicht, z)) break;
                    // an der Oberfläche knapp darunter, tiefer mitten im Block
                    double hoehe = schicht == y ? rnd.nextDouble(0.3, 0.45) : rnd.nextDouble(0.35, 0.6);
                    return new double[] {x + rnd.nextDouble(0.25, 0.75), schicht + hoehe, z + rnd.nextDouble(0.25, 0.75)};
                }
                if (!b.isPassable() || b.isLiquid()) break;
            }
        }
        return null;
    }

    /** Wasser, aber kein Wasserfall: Fische schwimmen nicht senkrecht in fallendem Wasser. */
    private static boolean offenesWasser(Block b) {
        if (!AngelService.wasser(b)) return false;
        return !(b.getBlockData() instanceof Levelled lv) || lv.getLevel() < 8;
    }

    /** Wenigstens drei der vier Nachbarn sind auch Wasser (sonst ist es nur eine Pfütze). */
    private static boolean ringsum(World w, int x, int y, int z) {
        int n = 0;
        if (offenesWasser(w.getBlockAt(x + 1, y, z))) n++;
        if (offenesWasser(w.getBlockAt(x - 1, y, z))) n++;
        if (offenesWasser(w.getBlockAt(x, y, z + 1))) n++;
        if (offenesWasser(w.getBlockAt(x, y, z - 1))) n++;
        return n >= 3;
    }

    // ---- Schwimmen ------------------------------------------------------------------------------

    /** @return false, wenn er verschwinden soll */
    private boolean weiter(Schwimmer s, int max, RandomGenerator rnd) {
        if (!s.anzeige.gueltig()) return false;
        if (s.fort >= 0) return tick < s.fort;
        s.alter++;
        if (tick % 20 == 0) {
            if (fern(s) || max == 0) return false;
            if (tick >= s.bis) {
                abtauchen(s);
                return true;
            }
        }
        if (s.weg == null || s.wegTick >= s.weg.dauer()) {
            if (s.flieht) {
                abtauchen(s);
                return true;
            }
            s.weg = bummeln(s, rnd);
            s.wegTick = 0;
        }
        s.wegTick++;
        Fischweg.Punkt p = s.weg.bei(s.wegTick);
        double dx = p.x() - s.x, dz = p.z() - s.z;
        boolean bewegt = dx * dx + dz * dz > 1e-6;
        // er dreht sich in die Richtung, in die er schwimmt, nicht schlagartig
        if (bewegt) s.gier = AngelService.drehen(s.gier, p.gier(), s.flieht ? 40 : 12);
        s.x = p.x();
        s.y = p.y();
        s.z = p.z();
        if (s.alter % 2 == 0) {
            if (s.alter <= AUFTAUCHEN + 2) {
                s.anzeige.naechsteGroesse(s.skala * (float) Math.min(1, 0.05 + 0.95 * s.alter / AUFTAUCHEN));
            }
            boolean ruht = p.ruht() || !bewegt;
            float wiegen = ruht || s.treibt ? (float) Math.sin(s.alter * 0.12 + s.phase) * 10 : 0;
            double heben = s.treibt ? Math.sin(s.alter * 0.06 + s.phase) * 0.08 : 0;
            Kreaturmodell m = s.anzeige.modell();
            s.anzeige.bewegen(s.x, s.y + heben, s.z, Kreaturlage.frei(s.gier + wiegen, 0, 0, m != null ? m.vorne() : 0),
                    ruht && !s.flieht ? "ruhe" : "schwimmt", 2);
        }
        return true;
    }

    /** Ein neues Stück Weg: meist ungefähr geradeaus, manchmal kehrt er um; findet er keins, hält er inne. */
    private static Fischweg bummeln(Schwimmer s, RandomGenerator rnd) {
        World w = s.anzeige.welt();
        double tempo = s.treibt ? rnd.nextDouble(0.008, 0.016) : rnd.nextDouble(0.022, 0.045);
        int pause = rnd.nextInt(0, s.treibt ? 20 : 50);
        for (int versuch = 0; versuch < 6; versuch++) {
            double g = Math.toRadians(s.gier + (versuch < 3 ? rnd.nextDouble(-70, 70) : rnd.nextDouble(-180, 180)));
            double d = s.treibt ? rnd.nextDouble(0.6, 1.8) : rnd.nextDouble(1.2, 4.0);
            double tx = s.x - Math.sin(g) * d, tz = s.z + Math.cos(g) * d;
            Fischweg weg = new Fischweg(s.x, s.y, s.z, tx, s.y, tz, rnd.nextDouble(-0.7, 0.7), tempo, pause);
            if (AngelService.imWasser(w, weg)) return weg;
        }
        return new Fischweg(s.x, s.y, s.z, s.x, s.y, s.z, 0, tempo, rnd.nextInt(20, 50));
    }

    /** Weit weg von der Gründer:in, für die er da ist (oder die ist fort)? Dann verschwindet er still. */
    private boolean fern(Schwimmer s) {
        Player p = plugin.getServer().getPlayer(s.fuer);
        if (p == null || !p.getWorld().equals(s.anzeige.welt())) return true;
        Location l = p.getLocation();
        double dx = l.getX() - s.x, dz = l.getZ() - s.z;
        return dx * dx + dz * dz > ZU_WEIT * ZU_WEIT;
    }

    // ---- Scheu ----------------------------------------------------------------------------------

    /** Wer ins Wasser steigt, rennt oder zu nah kommt, und Schwimmer direkt daneben verscheuchen ihn. */
    private void erschrecken(RandomGenerator rnd) {
        Map<World, List<FishHook>> haken = new HashMap<>();
        for (Schwimmer s : fische) {
            if (s.flieht || s.fort >= 0 || s.alter < AUFTAUCHEN) continue;
            World w = s.anzeige.welt();
            double[] schreck = null;
            for (Player p : w.getPlayers()) {
                if (p.getGameMode() == GameMode.SPECTATOR) continue;
                Location l = p.getLocation();
                double dx = l.getX() - s.x, dz = l.getZ() - s.z;
                if (erschrickt(dx * dx + dz * dz, l.getY() - s.y, p.isInWater() || p.isSwimming(), p.isSprinting())) {
                    schreck = new double[] {l.getX(), l.getZ()};
                    break;
                }
            }
            if (schreck == null) {
                for (FishHook h : haken.computeIfAbsent(w, x -> List.copyOf(x.getEntitiesByClass(FishHook.class)))) {
                    if (!h.isValid() || h.getState() != FishHook.HookState.BOBBING) continue;
                    Location l = h.getLocation();
                    double dx = l.getX() - s.x, dz = l.getZ() - s.z;
                    if (dx * dx + dz * dz < 1.6 * 1.6 && Math.abs(l.getY() - s.y) < 2.5) {
                        schreck = new double[] {l.getX(), l.getZ()};
                        break;
                    }
                }
            }
            if (schreck != null) fliehen(s, schreck[0], schreck[1], rnd);
        }
    }

    /**
     * Erschrickt ein Fisch vor jemandem? Wer ganz nah herankommt, immer; wer im Wasser ist oder rennt, schon von
     * weiter weg. Wer still am Ufer steht und angelt, stört ihn nicht.
     *
     * @param abstand2 waagerechter Abstand zum Quadrat
     * @param hoehe    wie viel höher (oder tiefer) die Person ist
     */
    static boolean erschrickt(double abstand2, double hoehe, boolean imWasser, boolean rennt) {
        if (Math.abs(hoehe) > 4) return false;
        return abstand2 < 2.2 * 2.2 || imWasser && abstand2 < 4.5 * 4.5 || rennt && abstand2 < 4 * 4;
    }

    /** Er flitzt davon, weg vom Schreck, und taucht dann ab. */
    private static void fliehen(Schwimmer s, double vonX, double vonZ, RandomGenerator rnd) {
        s.flieht = true;
        World w = s.anzeige.welt();
        w.spawnParticle(Particle.BUBBLE, s.x, s.y + 0.1, s.z, 4, 0.1, 0.05, 0.1, 0.05);
        double weg = Math.atan2(s.z - vonZ, s.x - vonX);
        for (int versuch = 0; versuch < 6; versuch++) {
            double a = weg + Math.toRadians(rnd.nextDouble(-60, 60));
            double d = rnd.nextDouble(3, 5.5);
            double tx = s.x + Math.cos(a) * d, tz = s.z + Math.sin(a) * d;
            Fischweg f = new Fischweg(s.x, s.y, s.z, tx, s.y, tz, rnd.nextDouble(-0.6, 0.6), s.treibt ? 0.05 : 0.17, 0);
            if (AngelService.imWasser(w, f)) {
                s.weg = f;
                s.wegTick = 0;
                return;
            }
        }
        s.weg = null;
        s.wegTick = 0;
    }

    /** Er schwimmt schräg nach unten und wird dabei kleiner, bis er in der Tiefe verschwunden ist. */
    private void abtauchen(Schwimmer s) {
        double rad = Math.toRadians(s.gier);
        Kreaturmodell m = s.anzeige.modell();
        s.anzeige.naechsteGroesse(s.skala * 0.05f);
        s.anzeige.bewegen(s.x - Math.sin(rad) * 0.8, s.y - 0.6, s.z + Math.cos(rad) * 0.8,
                Kreaturlage.frei(s.gier, -25, 0, m != null ? m.vorne() : 0), "schwimmt", ABTAUCHEN);
        s.fort = tick + ABTAUCHEN + 1;
    }

    // ---- für den Angel-Dienst -------------------------------------------------------------------

    /** Fische in der Nähe des Köders, die ruhig ihre Bahnen ziehen, die nächsten zuerst. */
    public List<Uebergabe> nahe(Location l, double radius) {
        List<Schwimmer> nah = new ArrayList<>();
        for (Schwimmer s : fische) {
            if (s.flieht || s.fort >= 0 || s.alter < AUFTAUCHEN || !s.anzeige.gueltig()
                    || !s.anzeige.welt().equals(l.getWorld())) continue;
            double dx = s.x - l.getX(), dz = s.z - l.getZ();
            if (dx * dx + dz * dz <= radius * radius && Math.abs(s.y - l.getY()) < 4) nah.add(s);
        }
        nah.sort(Comparator.comparingDouble(s -> (s.x - l.getX()) * (s.x - l.getX()) + (s.z - l.getZ()) * (s.z - l.getZ())));
        return nah.stream().map(s -> new Uebergabe(s.anzeige, s.art, s.cm, s.skala)).toList();
    }

    /** Der Angel-Dienst übernimmt diesen Fisch. @return false, wenn er nicht mehr da ist */
    public boolean abgeben(Uebergabe u) {
        return fische.removeIf(s -> s.anzeige == u.anzeige() && !s.flieht && s.fort < 0);
    }

    /** Ein Fisch, den man im Wasser sieht? */
    public boolean istWasserfisch(Entity e) {
        return e.getPersistentDataContainer().has(markierung, PersistentDataType.STRING);
    }

    /** Alle fort (Plugin aus). */
    public void entfernenAlle() {
        fische.forEach(s -> s.anzeige.entfernen());
        fische.clear();
    }
}
