package dev.pfotenhain.haus;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.moebel.Einrichtung;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.moebel.MoebelKatalog;
import dev.pfotenhain.stadt.Stadt;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import dev.pfotenhain.stadt.StadtService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Sieht sich das Haus einer Stadt an, wenn ein Nachbar zu Besuch kommt: was in welchem Zimmer steht
 * (Möbel, Pflanzen und Lichter aus Minecraft, umgestaltete Wände), wie der Rundgang durch die Zimmer
 * verläuft und was der Nachbar davon hält ({@link Hausbewertung}).
 */
public final class Hausrundgang {

    /** Sets ohne eigenen Stil: Sie passen zu allem und zählen nicht als „aus einem Guss“. */
    public static final Set<String> OHNE_STIL = Set.of("gruenzeug", "teppiche", "wand_decke");
    /** In dieser Reihenfolge schaut sich ein Gast um (Dachboden und Keller über die Leiter). */
    static final List<Raumplan.Raum> REIHENFOLGE = List.of(Raumplan.Raum.HAUPT, Raumplan.Raum.HINTEN,
            Raumplan.Raum.LINKS, Raumplan.Raum.RECHTS, Raumplan.Raum.OBEN, Raumplan.Raum.KELLER);
    /** Pflanzen aus Minecraft, die nicht schon über Blumen, Setzlinge und Blumentöpfe zählen. */
    private static final Set<String> PFLANZEN = Set.of("AZALEA", "FLOWERING_AZALEA", "BIG_DRIPLEAF", "SMALL_DRIPLEAF",
            "FERN", "LARGE_FERN", "CACTUS", "BAMBOO", "SUGAR_CANE", "SWEET_BERRY_BUSH", "BUSH", "FIREFLY_BUSH",
            "SPORE_BLOSSOM", "MOSS_CARPET", "GLOW_LICHEN", "VINE", "HANGING_ROOTS");
    private static final int SUCHE_HOECHSTENS = 3000;

    /**
     * Ein Rundgang mit dem Urteil am Ende.
     *
     * @param halte  ein Halt je Zimmer, zuletzt zurück ins große Zimmer
     * @param urteil was der Gast vom Haus hält
     */
    public record Rundgang(List<Halt> halte, Hausbewertung.Ergebnis urteil) {
        public Rundgang {
            halte = List.copyOf(halte);
        }
    }

    /**
     * Ein Halt beim Rundgang (alles in Weltkoordinaten).
     *
     * @param weg     Felder bis hierher; weniger als zwei heißt: über die Leiter hinklettern
     * @param y       Höhe der Füße
     * @param stehen  wo man stehen bleibt
     * @param schauen wohin man dabei schaut
     * @param gedanke was einem dabei durch den Kopf geht
     */
    public record Halt(List<Punkt> weg, double y, Punkt stehen, Location schauen, String gedanke) {
        public Halt {
            weg = List.copyOf(weg);
        }
    }

    private final StadtService staedte;
    private final Supplier<MoebelKatalog> katalog;

    /** @param katalog der aktuelle Möbelkatalog (nach /pfote neuladen ein anderer) */
    public Hausrundgang(StadtService staedte, Supplier<MoebelKatalog> katalog) {
        this.staedte = staedte;
        this.katalog = katalog;
    }

    /** Die Sets mit eigenem Stil und wie viele Stücke dazugehören. */
    public static Map<String, Hausbewertung.Stilset> stilsets(MoebelKatalog k) {
        Map<String, Hausbewertung.Stilset> m = new LinkedHashMap<>();
        k.sets().forEach((id, set) -> {
            if (!OHNE_STIL.contains(id) && !k.set(id).isEmpty()) m.put(id, new Hausbewertung.Stilset(set.name(), k.set(id).size()));
        });
        return m;
    }

    /** Was in den Zimmern steht, ohne Rundgang (z. B. für /pfote haus). Leer, wenn es noch kein Haus gibt. */
    public Optional<Hausbewertung.Ergebnis> bewerten(Stadt s, Hausbewertung.Geschmack g) {
        return rundgang(s, g, null).map(Rundgang::urteil);
    }

    /**
     * Der Rundgang eines Gastes, der bei {@code start} steht (oder ohne Wege, wenn {@code start} fehlt).
     * Leer, wenn die Stadt noch keine Innenräume hat.
     */
    public Optional<Rundgang> rundgang(Stadt s, Hausbewertung.Geschmack g, Location start) {
        World w = staedte.welt();
        if (s.innenStufe() == null || w == null) return Optional.empty();
        Raumplan plan = Raumplan.fuer(s.innenStufe());
        int[] m = staedte.hausMitte(s);
        Map<Raumplan.Raum, List<Moebel>> moebel = new EnumMap<>(Raumplan.Raum.class);
        Map<Raumplan.Raum, List<Einrichtung.Stueck>> stuecke = new EnumMap<>(Raumplan.Raum.class);
        for (Einrichtung.Stueck st : s.einrichtung().alle()) {
            if (st.vonNachbar()) continue;
            Optional<Moebel> mb = katalog.get().moebel(st.moebel());
            Optional<Raumplan.Raum> r = plan.raumBei(st.x() - m[0], st.y() - Raumplan.Y, st.z() - m[1]);
            if (mb.isEmpty() || r.isEmpty()) continue;
            moebel.computeIfAbsent(r.get(), k -> new ArrayList<>()).add(mb.get());
            stuecke.computeIfAbsent(r.get(), k -> new ArrayList<>()).add(st);
        }
        List<Hausbewertung.Zimmer> zimmer = new ArrayList<>();
        for (Raumplan.Raum r : REIHENFOLGE) {
            Raumplan.Box b = plan.raeume().get(r);
            if (b == null) continue;
            int[] zaehlung = zaehlen(w, m, b);
            zimmer.add(new Hausbewertung.Zimmer(r, (b.x2() - b.x1() + 1) * (b.z2() - b.z1() + 1),
                    moebel.getOrDefault(r, List.of()), zaehlung[0], zaehlung[1], gestaltet(w, m, plan, r)));
        }
        Hausbewertung.Ergebnis urteil = Hausbewertung.bewerten(zimmer, stilsets(katalog.get()), g);
        if (start == null) return Optional.of(new Rundgang(List.of(), urteil));

        List<Halt> halte = new ArrayList<>();
        Punkt da = new Punkt(start.getBlockX(), start.getBlockZ());
        int ebeneDa = start.getBlockY() - Raumplan.Y;
        Halt ersterHalt = null;
        for (Hausbewertung.Note n : urteil.noten()) {
            Raumplan.Raum r = n.raum();
            Raumplan.Box b = plan.raeume().get(r);
            int ebene = b.y1();
            Innenweg.Frei frei = frei(w, m, plan, ebene);
            Innenweg.Frei imZimmer = (x, z) -> b.enthaeltXZ(x - m[0], z - m[1]) && frei.frei(x, z);
            Optional<Punkt> platz = Innenweg.naechstesFreies(new Punkt(m[0] + b.mitteX(), m[1] + b.mitteZ()), imZimmer, 5);
            if (platz.isEmpty()) continue; // ganz zugestellt: von der Tür aus reinschauen reicht nicht, also auslassen
            List<Punkt> weg = ebene == ebeneDa ? Innenweg.suchen(da, platz.get(), frei, SUCHE_HOECHSTENS) : List.of();
            Location schauen = blickziel(w, m, b, stuecke.getOrDefault(r, List.of()), urteil.lieblingsstueck());
            Halt h = new Halt(weg, Raumplan.Y + ebene, platz.get(), schauen, Hausbewertung.gedanke(n, urteil.lieblingsstueck()));
            halte.add(h);
            if (ersterHalt == null) ersterHalt = h;
            da = platz.get();
            ebeneDa = ebene;
        }
        // Zum Schluss zurück ins große Zimmer, um zu sagen, wie es gefallen hat
        if (ersterHalt != null && halte.size() > 1) {
            int ebene = plan.raeume().get(Raumplan.Raum.HAUPT).y1();
            List<Punkt> weg = ebene == ebeneDa ? Innenweg.suchen(da, ersterHalt.stehen(), frei(w, m, plan, ebene), SUCHE_HOECHSTENS) : List.of();
            halte.add(new Halt(weg, ersterHalt.y(), ersterHalt.stehen(), ersterHalt.schauen(), T.t("So, jetzt hab ich alles gesehen.")));
        }
        return Optional.of(new Rundgang(halte, urteil));
    }

    /** Pflanzen und Lichter aus Minecraft in einem Zimmer: {pflanzen, lichter}. */
    private static int[] zaehlen(World w, int[] m, Raumplan.Box b) {
        int pflanzen = 0;
        int lichter = 0;
        for (int x = b.x1(); x <= b.x2(); x++) {
            for (int y = b.y1(); y <= b.y2(); y++) {
                for (int z = b.z1(); z <= b.z2(); z++) {
                    Block bl = w.getBlockAt(m[0] + x, Raumplan.Y + y, m[1] + z);
                    Material t = bl.getType();
                    if (t.isAir() || t == Material.LIGHT || t == Material.BARRIER) continue;
                    if (bl.getBlockData() instanceof Bisected bi && bi.getHalf() == Bisected.Half.TOP) continue;
                    if (pflanze(t)) pflanzen++;
                    else if (bl.getBlockData().getLightEmission() > 0) lichter++;
                }
            }
        }
        return new int[]{pflanzen, lichter};
    }

    /**
     * Die Lichtstärken aller Lichtquellen aus Minecraft in den Zimmern eines Hauses (Laternen, Kerzen,
     * Fackeln, Leuchtstein …), fürs {@link Fensterlicht}. Möbel zählen hier nicht: Ihre Lichtblöcke und
     * Träger leuchten nicht selbst. Nur mit geladenen Chunks.
     *
     * @param m die Hausmitte
     */
    public static List<Integer> minecraftLichter(World w, int[] m, Raumplan plan) {
        List<Integer> out = new ArrayList<>();
        for (Raumplan.Box b : plan.raeume().values()) {
            for (int x = b.x1(); x <= b.x2(); x++) {
                for (int y = b.y1(); y <= b.y2(); y++) {
                    for (int z = b.z1(); z <= b.z2(); z++) {
                        Block bl = w.getBlockAt(m[0] + x, Raumplan.Y + y, m[1] + z);
                        Material t = bl.getType();
                        if (t.isAir() || t == Material.LIGHT || t == Material.BARRIER) continue;
                        if (bl.getBlockData() instanceof Bisected bi && bi.getHalf() == Bisected.Half.TOP) continue;
                        int licht = bl.getBlockData().getLightEmission();
                        if (licht > 0) out.add(licht);
                    }
                }
            }
        }
        return out;
    }

    static boolean pflanze(Material t) {
        return t.name().startsWith("POTTED_") || Tag.FLOWERS.isTagged(t) || Tag.SAPLINGS.isTagged(t) || PFLANZEN.contains(t.name());
    }

    /** Sind Wände, Boden oder Decke eines Zimmers umgestaltet? */
    private static boolean gestaltet(World w, int[] m, Raumplan plan, Raumplan.Raum r) {
        for (Raumplan.Teil teil : List.of(Raumplan.Teil.WAND, Raumplan.Teil.BODEN, Raumplan.Teil.DECKE)) {
            for (Raumplan.Pos p : plan.teile(r, teil)) {
                Optional<Raumplan.Stein> st = plan.stein(p.x(), p.y(), p.z());
                if (st.isEmpty()) continue;
                Material soll = Material.matchMaterial(st.get().block().replaceFirst("\\[.*", ""));
                Material ist = w.getBlockAt(m[0] + p.x(), Raumplan.Y + p.y(), m[1] + p.z()).getType();
                if (soll != null && ist != soll && !ist.isAir()) return true;
            }
        }
        return false;
    }

    /** Freie Felder auf einer Ebene (Füße und Kopf frei; Teppiche aus Minecraft darf man betreten). */
    private static Innenweg.Frei frei(World w, int[] m, Raumplan plan, int ebene) {
        return (x, z) -> {
            int rx = x - m[0];
            int rz = z - m[1];
            if (!plan.frei(rx, ebene, rz) || !plan.frei(rx, ebene + 1, rz)) return false;
            Block fuss = w.getBlockAt(x, Raumplan.Y + ebene, z);
            Block kopf = fuss.getRelative(0, 1, 0);
            boolean fussFrei = fuss.isPassable() || Tag.WOOL_CARPETS.isTagged(fuss.getType())
                    || fuss.getType() == Material.MOSS_CARPET;
            return fussFrei && kopf.isPassable();
        };
    }

    /** Wohin man in einem Zimmer schaut: aufs Lieblingsstück, sonst aufs teuerste Möbel, sonst in die Mitte. */
    private Location blickziel(World w, int[] m, Raumplan.Box b, List<Einrichtung.Stueck> stuecke, Moebel liebling) {
        Einrichtung.Stueck ziel = stuecke.stream()
                .max(Comparator.<Einrichtung.Stueck>comparingInt(st -> liebling != null && st.moebel().equals(liebling.id()) ? 1 : 0)
                        .thenComparingInt(st -> katalog.get().moebel(st.moebel()).map(Moebel::preis).orElse(0)))
                .orElse(null);
        if (ziel != null) return new Location(w, ziel.x() + 0.5, ziel.y() + 0.5, ziel.z() + 0.5);
        return new Location(w, m[0] + b.mitteX() + 0.5, Raumplan.Y + b.y1() + 0.5, m[1] + b.mitteZ() + 0.5);
    }
}
