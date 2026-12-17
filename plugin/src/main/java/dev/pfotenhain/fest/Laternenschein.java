package dev.pfotenhain.fest;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Laternenschein (seit 1.1): Wo jemand eine Laterne trägt, wird es ringsum hell. Dafür bekommen alle
 * Spieler:innen in der Nähe an der Laterne einen Lichtblock nur zum Schein (sendBlockChange), in der
 * Welt bleibt dort Luft. Geht die Laterne weiter, zeigt das Plugin wieder den echten Block.
 *
 * <p>Am Laternenfest leuchten die Laternen der Figuren und Nachbarn ({@link Laternen#tragen}), sonst
 * nur Laternenstäbe in der Hand von Gründer:innen. Läuft in Pfotenhain-Welten alle {@link #TAKT} Ticks.
 * Bedrock-Spieler:innen sehen das Licht auch: Geyser übersetzt den Lichtblock.
 */
public final class Laternenschein implements Runnable {

    /** So hell ist es an der Laterne (eine Fackel hat 14). */
    public static final int STUFE = 13;
    /** Alle so viele Ticks wandert der Schein mit. */
    public static final long TAKT = 5L;
    /** So weit (in Blöcken) sieht man den Schein einer Laterne. */
    static final int SICHT = 48;
    /** Jeder so vielte Durchlauf schickt alles noch einmal (falls ein Chunk neu geladen wurde). */
    static final int AUFFRISCHEN = 8;

    /** Ein Block in einer Welt. */
    record Punkt(int x, int y, int z) {
        static Punkt von(Block b) {
            return new Punkt(b.getX(), b.getY(), b.getZ());
        }

        Location ort(World w) {
            return new Location(w, x, y, z);
        }

        boolean nah(double px, double pz, int weite) {
            double dx = x + 0.5 - px, dz = z + 0.5 - pz;
            return dx * dx + dz * dz <= (double) weite * weite;
        }
    }

    /** Was einer Spielerin gerade gezeigt wird: Welt und Lichtblöcke. */
    private record Gezeigt(UUID welt, Set<Punkt> punkte) {
    }

    /**
     * Was in einem Durchlauf zu schicken ist: echte Blöcke dort, wo kein Licht mehr sein soll, und
     * Licht dort, wo es neu ist (beim Auffrischen überall).
     */
    record Plan(Set<Punkt> zurueck, Set<Punkt> setzen) {
        static Plan von(Set<Punkt> vorher, Set<Punkt> soll, boolean auffrischen) {
            Set<Punkt> zurueck = new HashSet<>(vorher);
            zurueck.removeAll(soll);
            Set<Punkt> setzen = new HashSet<>(soll);
            if (!auffrischen) setzen.removeAll(vorher);
            return new Plan(zurueck, setzen);
        }
    }

    private final Predicate<World> pfotenhainWelt;
    private final BooleanSupplier fest;
    private final BlockData licht;
    private final Map<UUID, Gezeigt> gezeigt = new HashMap<>();
    private long runde;

    /**
     * @param fest ob gerade Laternenfest ist (dann tragen auch Figuren und Nachbarn Laternen)
     */
    public Laternenschein(Predicate<World> pfotenhainWelt, BooleanSupplier fest) {
        this.pfotenhainWelt = pfotenhainWelt;
        this.fest = fest;
        this.licht = Material.LIGHT.createBlockData(d -> ((Levelled) d).setLevel(STUFE));
    }

    @Override
    public void run() {
        runde++;
        boolean festAn = fest.getAsBoolean();
        Map<UUID, Set<Punkt>> lichter = new HashMap<>();
        for (World w : Bukkit.getWorlds()) {
            if (!pfotenhainWelt.test(w)) continue;
            // Außerhalb des Festes tragen nur Gründer:innen Laternen: Dann reicht der Blick auf sie
            List<? extends LivingEntity> wer = festAn ? w.getLivingEntities() : w.getPlayers();
            for (LivingEntity le : wer) {
                if (!Laternen.traegt(le)) continue;
                Punkt p = platz(le);
                if (p != null) lichter.computeIfAbsent(w.getUID(), k -> new HashSet<>()).add(p);
            }
        }
        boolean auffrischen = runde % AUFFRISCHEN == 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            World w = p.getWorld();
            Gezeigt alt = gezeigt.get(p.getUniqueId());
            Set<Punkt> vorher = alt != null && alt.welt().equals(w.getUID()) ? alt.punkte() : Set.of();
            Set<Punkt> soll = new HashSet<>();
            Location l = p.getLocation();
            for (Punkt q : lichter.getOrDefault(w.getUID(), Set.of())) {
                if (q.nah(l.getX(), l.getZ(), SICHT)) soll.add(q);
            }
            if (vorher.isEmpty() && soll.isEmpty()) {
                gezeigt.remove(p.getUniqueId());
                continue;
            }
            Plan plan = Plan.von(vorher, soll, auffrischen);
            for (Punkt q : plan.zurueck()) p.sendBlockChange(q.ort(w), w.getBlockAt(q.x(), q.y(), q.z()).getBlockData());
            for (Punkt q : plan.setzen()) p.sendBlockChange(q.ort(w), licht);
            if (soll.isEmpty()) gezeigt.remove(p.getUniqueId());
            else gezeigt.put(p.getUniqueId(), new Gezeigt(w.getUID(), soll));
        }
        gezeigt.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    /** Wo das Licht hinkommt: auf Kopfhöhe, sonst zu den Füßen. Nur in Luft, nie in Wasser oder Blöcken. */
    static Punkt platz(LivingEntity le) {
        Block kopf = le.getEyeLocation().getBlock();
        if (kopf.getType().isAir()) return Punkt.von(kopf);
        Block fuss = le.getLocation().getBlock();
        return fuss.getType().isAir() ? Punkt.von(fuss) : null;
    }

    /** Beim Abschalten: Alle sehen wieder die echten Blöcke. */
    public void stop() {
        for (Map.Entry<UUID, Gezeigt> e : gezeigt.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || !p.getWorld().getUID().equals(e.getValue().welt())) continue;
            World w = p.getWorld();
            for (Punkt q : e.getValue().punkte()) {
                p.sendBlockChange(q.ort(w), w.getBlockAt(q.x(), q.y(), q.z()).getBlockData());
            }
        }
        gezeigt.clear();
    }
}
