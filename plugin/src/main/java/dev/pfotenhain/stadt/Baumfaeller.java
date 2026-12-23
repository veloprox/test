package dev.pfotenhain.stadt;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Fällt ganze Bäume: Stamm und Äste ab dem Fuß und das Laub, das danach an keinem Stamm mehr hängt, so
 * wie es im Spiel nach und nach verwelken würde. Gerechnet wird auf einer {@link Sicht}, die nur sagt,
 * was wo steht; so lässt es sich ohne Server prüfen.
 */
public final class Baumfaeller {

    /** Was an einer Stelle steht, aus Sicht der Bäume. */
    public enum Art {
        /** Holz: hält Laub; gefällt wird es, wenn es in einer Sorte am Fuß hängt. */
        HOLZ,
        /** Laub, das verwelkt, wenn kein Holz mehr nah genug ist. */
        LAUB,
        /** Gesetztes Laub: hält mit, bleibt aber immer stehen. */
        FESTES_LAUB,
        SONST
    }

    public interface Sicht {
        Art art(int x, int y, int z);

        /** Die Holzsorte an der Stelle (nur bei Holz gefragt). Ein Baum besteht aus einer Sorte. */
        default Object sorte(int x, int y, int z) {
            return null;
        }
    }

    public record Pos(int x, int y, int z) {
    }

    /** Was fällt: das Holz und das Laub, das danach keinen Halt mehr hat. */
    public record Faellung(Set<Pos> holz, Set<Pos> laub) {
        public static final Faellung NICHTS = new Faellung(Set.of(), Set.of());

        public boolean enthaelt(int x, int y, int z) {
            Pos p = new Pos(x, y, z);
            return holz.contains(p) || laub.contains(p);
        }

        public boolean leer() {
            return holz.isEmpty();
        }
    }

    /** So weit (waagrecht) darf ein Ast vom Fuß wegragen. */
    static final int AST = 7;
    /** So hoch darf ein Baum sein. */
    static final int HOEHE = 40;
    /** Bis zu so vielen Schritten durchs Laub hält Holz sein Laub (wie im Spiel). */
    static final int LAUB_HAELT = 6;
    /** Sicherheitsgrenze, falls doch einmal ein Holzhaus am Baum klebt. */
    static final int HOECHSTENS = 1500;

    private static final int[][] SECHS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private Baumfaeller() {
    }

    /**
     * Die Bäume, deren Füße bei {@code fuesse} stehen. {@code eigen} sagt für einen Fuß und eine Spalte
     * (x, z), ob Holz dort noch zu diesem Baum gehören kann (etwa, weil kein anderer Stamm näher steht).
     * Laub, das zwischen den Bäumen hing, fällt mit.
     */
    public static Faellung baeume(Sicht sicht, List<Pos> fuesse, BiPredicate<Pos, Pos> eigen) {
        Set<Pos> holz = new LinkedHashSet<>();
        for (Pos f : fuesse) holz.addAll(stamm(sicht, f, eigen));
        if (holz.isEmpty()) return Faellung.NICHTS;
        return new Faellung(holz, laubOhneHalt(sicht, holz));
    }

    /**
     * Der Fuß des Baums, an dem das Holz bei {@code p} hängt. Von dort geht es durch Holz derselben Sorte
     * (über Kanten und Ecken) nur abwärts oder zur Seite, nie hinauf: Vom Ast führt das zum Stamm, aber
     * nicht über eine Krone, die eine andere berührt, auf den Nachbarbaum hinauf. Gezählt wird nur Holz,
     * für das {@code zaehlt} gilt. Der Fuß ist das tiefste gefundene Holz; stehen dort mehrere (dicke
     * Stämme), das, das {@code p} waagrecht am nächsten steht. Null, wenn bei {@code p} kein Holz ist.
     */
    public static Pos fuss(Sicht sicht, Pos p, Predicate<Pos> zaehlt) {
        if (sicht.art(p.x(), p.y(), p.z()) != Art.HOLZ || !zaehlt.test(p)) return null;
        Object sorte = sicht.sorte(p.x(), p.y(), p.z());
        Set<Pos> gesehen = new HashSet<>();
        ArrayDeque<Pos> offen = new ArrayDeque<>();
        gesehen.add(p);
        offen.add(p);
        Pos best = p;
        while (!offen.isEmpty() && gesehen.size() < HOECHSTENS) {
            Pos q = offen.poll();
            if (q.y() < best.y() || (q.y() == best.y() && waagrecht2(q, p) < waagrecht2(best, p))) best = q;
            for (int dy = -1; dy <= 0; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        Pos n = new Pos(q.x() + dx, q.y() + dy, q.z() + dz);
                        if (Math.abs(n.x() - p.x()) > AST || Math.abs(n.z() - p.z()) > AST || p.y() - n.y() > HOEHE) continue;
                        if (gesehen.contains(n) || sicht.art(n.x(), n.y(), n.z()) != Art.HOLZ) continue;
                        if (!Objects.equals(sicht.sorte(n.x(), n.y(), n.z()), sorte) || !zaehlt.test(n)) continue;
                        gesehen.add(n);
                        offen.add(n);
                    }
                }
            }
        }
        return best;
    }

    private static long waagrecht2(Pos a, Pos b) {
        long dx = a.x() - b.x();
        long dz = a.z() - b.z();
        return dx * dx + dz * dz;
    }

    /** Stamm und Äste ab dem Fuß: Holz derselben Sorte, über Kanten und Ecken verbunden. */
    static Set<Pos> stamm(Sicht sicht, Pos fuss, BiPredicate<Pos, Pos> eigen) {
        if (sicht.art(fuss.x(), fuss.y(), fuss.z()) != Art.HOLZ) return Set.of();
        Object sorte = sicht.sorte(fuss.x(), fuss.y(), fuss.z());
        Set<Pos> holz = new LinkedHashSet<>();
        ArrayDeque<Pos> offen = new ArrayDeque<>();
        holz.add(fuss);
        offen.add(fuss);
        while (!offen.isEmpty() && holz.size() < HOECHSTENS) {
            Pos p = offen.poll();
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        Pos n = new Pos(p.x() + dx, p.y() + dy, p.z() + dz);
                        if (n.y() < fuss.y() || n.y() > fuss.y() + HOEHE) continue;
                        if (Math.abs(n.x() - fuss.x()) > AST || Math.abs(n.z() - fuss.z()) > AST || holz.contains(n)) continue;
                        if (sicht.art(n.x(), n.y(), n.z()) != Art.HOLZ || !Objects.equals(sicht.sorte(n.x(), n.y(), n.z()), sorte)) continue;
                        if (!eigen.test(fuss, n)) continue;
                        holz.add(n);
                        offen.add(n);
                    }
                }
            }
        }
        return holz;
    }

    /**
     * Das Laub, das ohne {@code holz} kein Holz mehr in Reichweite hat. Wie im Spiel zählt nur der Weg
     * durchs Laub (sechs Nachbarn), höchstens {@link #LAUB_HAELT} Schritte.
     */
    static Set<Pos> laubOhneHalt(Sicht sicht, Set<Pos> holz) {
        // 1. Laub bis zu doppelt so weit vom gefällten Holz: was nah ist, hing vielleicht daran, und was
        //    dahinter liegt, könnte es über anderes Holz noch halten
        Map<Pos, Integer> schritte = new HashMap<>();
        Map<Pos, Art> art = new HashMap<>();
        ArrayDeque<Pos> offen = new ArrayDeque<>();
        for (Pos h : holz) {
            schritte.put(h, 0);
            offen.add(h);
        }
        Set<Pos> anderesHolz = new HashSet<>();
        while (!offen.isEmpty()) {
            Pos p = offen.poll();
            int s = schritte.get(p);
            if (s >= 2 * LAUB_HAELT) continue;
            for (int[] d : SECHS) {
                Pos n = new Pos(p.x() + d[0], p.y() + d[1], p.z() + d[2]);
                if (schritte.containsKey(n) || anderesHolz.contains(n)) continue;
                Art a = art.computeIfAbsent(n, q -> sicht.art(q.x(), q.y(), q.z()));
                if (a == Art.HOLZ) {
                    anderesHolz.add(n);
                } else if (a == Art.LAUB || a == Art.FESTES_LAUB) {
                    schritte.put(n, s + 1);
                    offen.add(n);
                }
            }
        }
        // 2. Von allem anderen Holz aus: welches Laub hält noch?
        Set<Pos> haelt = new HashSet<>();
        Map<Pos, Integer> weit = new HashMap<>();
        for (Pos h : anderesHolz) {
            weit.put(h, 0);
            offen.add(h);
        }
        while (!offen.isEmpty()) {
            Pos p = offen.poll();
            int s = weit.get(p);
            if (s >= LAUB_HAELT) continue;
            for (int[] d : SECHS) {
                Pos n = new Pos(p.x() + d[0], p.y() + d[1], p.z() + d[2]);
                Integer schritt = schritte.get(n);
                if (schritt == null || schritt == 0 || weit.containsKey(n)) continue;
                weit.put(n, s + 1);
                haelt.add(n);
                offen.add(n);
            }
        }
        Set<Pos> weg = new LinkedHashSet<>();
        for (Map.Entry<Pos, Integer> e : schritte.entrySet()) {
            int s = e.getValue();
            if (s >= 1 && s <= LAUB_HAELT && !haelt.contains(e.getKey()) && art.get(e.getKey()) == Art.LAUB) weg.add(e.getKey());
        }
        return weg;
    }

    /**
     * Laub in einem Kasten, das an gar keinem Holz hängt: Reste von Bäumen, deren Stamm schon weg ist. Holz
     * knapp außerhalb zählt mit; gesetztes Laub hält anderes, bleibt aber selbst immer stehen.
     */
    public static Set<Pos> losesLaub(Sicht sicht, Pos von, Pos bis) {
        Map<Pos, Integer> weit = new HashMap<>();
        Set<Pos> laub = new LinkedHashSet<>();
        ArrayDeque<Pos> offen = new ArrayDeque<>();
        for (int x = von.x() - LAUB_HAELT; x <= bis.x() + LAUB_HAELT; x++) {
            for (int z = von.z() - LAUB_HAELT; z <= bis.z() + LAUB_HAELT; z++) {
                for (int y = von.y() - LAUB_HAELT; y <= bis.y() + LAUB_HAELT; y++) {
                    Art a = sicht.art(x, y, z);
                    Pos p = new Pos(x, y, z);
                    if (a == Art.HOLZ) {
                        weit.put(p, 0);
                        offen.add(p);
                    } else if (a == Art.LAUB && x >= von.x() && x <= bis.x() && y >= von.y() && y <= bis.y()
                            && z >= von.z() && z <= bis.z()) {
                        laub.add(p);
                    }
                }
            }
        }
        while (!offen.isEmpty()) {
            Pos p = offen.poll();
            int s = weit.get(p);
            if (s >= LAUB_HAELT) continue;
            for (int[] d : SECHS) {
                Pos n = new Pos(p.x() + d[0], p.y() + d[1], p.z() + d[2]);
                if (weit.containsKey(n)) continue;
                Art a = sicht.art(n.x(), n.y(), n.z());
                if (a != Art.LAUB && a != Art.FESTES_LAUB) continue;
                weit.put(n, s + 1);
                offen.add(n);
            }
        }
        laub.removeAll(weit.keySet());
        return laub;
    }

    // ---- In der Welt --------------------------------------------------------------------------------

    /** Sicht auf die Welt (nur geladene Chunks; was nicht geladen ist, zählt wie Luft). */
    public static Sicht sicht(World w) {
        return new Sicht() {
            @Override
            public Art art(int x, int y, int z) {
                if (y < w.getMinHeight() || y >= w.getMaxHeight() || !w.isChunkLoaded(x >> 4, z >> 4)) return Art.SONST;
                Block b = w.getBlockAt(x, y, z);
                if (Tag.LOGS.isTagged(b.getType())) return Art.HOLZ;
                if (b.getBlockData() instanceof Leaves l) return l.isPersistent() ? Art.FESTES_LAUB : Art.LAUB;
                return Art.SONST;
            }

            @Override
            public Object sorte(int x, int y, int z) {
                return w.getBlockAt(x, y, z).getType();
            }
        };
    }

    /** Fällt in der Welt: erst das Laub, dann das Holz, dazu Schnee, der darauf lag. Nichts fällt herunter. */
    public static void ausfuehren(World w, Faellung f) {
        for (Set<Pos> teil : List.of(f.laub(), f.holz())) {
            for (Pos p : teil) {
                w.getBlockAt(p.x(), p.y(), p.z()).setType(Material.AIR, false);
                Block oben = w.getBlockAt(p.x(), p.y() + 1, p.z());
                if (oben.getType() == Material.SNOW) oben.setType(Material.AIR, false);
            }
        }
    }
}
