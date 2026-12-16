package dev.pfotenhain.gemeinde;

import dev.pfotenhain.stadt.Bauplan;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Das Geisterbild beim Abstecken: Wer ein Bauschild hält, sieht das Bauwerk als leuchtende
 * Block-Anzeigen genau dort, wo Bruno es bauen würde, grün umrandet, wenn es passt, sonst rot. Nur
 * dieser Spieler sieht es. Alle Teile reiten auf einer unsichtbaren Wurzel; zeigt der Spieler auf eine
 * andere Stelle, reicht ein Teleport der Wurzel, und das Bild gleitet hinterher. Neu aufgebaut wird
 * es nur, wenn sich Projekt oder Drehung ändern.
 *
 * <p>Bedrock zeigt keine Anzeigen; dort bleiben die Funken am Rand der Baufläche.
 */
final class Geisterbild {

    /** Mehr Teile zeigt ein Bild nicht (das größte Bauwerk hat keine 200 sichtbaren Blöcke). */
    static final int HOECHSTENS = 400;
    private static final Color PASST = Color.fromRGB(0x6FB04A);
    private static final Color PASST_NICHT = Color.fromRGB(0xD0605A);
    /** Ein Hauch größer als ein Block: Die unterste Schicht liegt im Boden und soll darauf sichtbar sein. */
    private static final float GROESSE = 1.004f;

    private final Plugin plugin;
    private final Map<UUID, Bild> bilder = new HashMap<>();
    private final Map<String, BlockData> daten = new HashMap<>();

    private static final class Bild {
        final String plan;
        final int drehung;
        final BlockDisplay wurzel;
        final List<BlockDisplay> teile;
        int x;
        int y;
        int z;
        boolean ok;

        Bild(String plan, int drehung, BlockDisplay wurzel, List<BlockDisplay> teile, int x, int y, int z, boolean ok) {
            this.plan = plan;
            this.drehung = drehung;
            this.wurzel = wurzel;
            this.teile = teile;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ok = ok;
        }
    }

    Geisterbild(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Zeigt das Bild eines (schon gedrehten) Plans mit der Nordwest-Ecke der untersten Schicht bei
     * (x, y, z), oder schiebt ein vorhandenes dorthin.
     *
     * @param plan id des Projekts; ein anderes Projekt oder eine andere Drehung baut das Bild neu
     */
    void zeigen(Player p, String plan, int drehung, Bauplan g, World w, int x, int y, int z, boolean ok) {
        Bild b = bilder.get(p.getUniqueId());
        if (b != null && (!b.plan.equals(plan) || b.drehung != drehung || !b.wurzel.isValid() || b.wurzel.getWorld() != w)) {
            entfernen(b);
            bilder.remove(p.getUniqueId());
            b = null;
        }
        if (b == null) {
            bilder.put(p.getUniqueId(), aufbauen(p, plan, drehung, g, w, x, y, z, ok));
            return;
        }
        if (b.x != x || b.y != y || b.z != z) {
            // seit Paper 1.21.10 nehmen Teleports ihre Mitfahrer immer mit
            b.wurzel.teleport(new Location(w, x, y, z));
            b.x = x;
            b.y = y;
            b.z = z;
        }
        if (b.ok != ok) {
            for (BlockDisplay t : b.teile) t.setGlowColorOverride(ok ? PASST : PASST_NICHT);
            b.ok = ok;
        }
    }

    private Bild aufbauen(Player p, String plan, int drehung, Bauplan g, World w, int x, int y, int z, boolean ok) {
        Location ort = new Location(w, x, y, z);
        BlockDisplay wurzel = w.spawn(ort, BlockDisplay.class, d -> {
            verstecken(d);
            d.setBlock(Material.AIR.createBlockData());
            d.setTeleportDuration(3);
        });
        p.showEntity(plugin, wurzel);
        List<BlockDisplay> teile = new ArrayList<>();
        Color farbe = ok ? PASST : PASST_NICHT;
        for (int[] c : sichtbar(g)) {
            BlockData bd = daten(g.block(g.zeichen(c), Map.of()));
            if (bd == null) continue;
            BlockDisplay t = w.spawn(ort, BlockDisplay.class, d -> {
                verstecken(d);
                d.setBlock(bd);
                d.setTransformation(new Transformation(
                        new Vector3f(c[0] - (GROESSE - 1) / 2, c[1] - (GROESSE - 1) / 2, c[2] - (GROESSE - 1) / 2),
                        new Quaternionf(), new Vector3f(GROESSE), new Quaternionf()));
                d.setGlowing(true);
                d.setGlowColorOverride(farbe);
                d.setBrightness(new Display.Brightness(15, 15));
            });
            wurzel.addPassenger(t);
            p.showEntity(plugin, t);
            teile.add(t);
            if (teile.size() >= HOECHSTENS) break;
        }
        return new Bild(plan, drehung, wurzel, teile, x, y, z, ok);
    }

    private static void verstecken(Display d) {
        d.setVisibleByDefault(false);
        d.setPersistent(false);
    }

    /** Block-Text → BlockData (einmal je Text); Luft, Wasser und Unbekanntes werden ausgelassen. */
    private BlockData daten(String id) {
        if (durchsichtig(id)) return null;
        return daten.computeIfAbsent(id, k -> {
            try {
                return Bukkit.createBlockData(k);
            } catch (IllegalArgumentException e) {
                return null;
            }
        });
    }

    /** Luft und Flüssigkeiten: Block-Anzeigen zeigen sie nicht, und man sieht durch sie hindurch. */
    static boolean durchsichtig(String id) {
        int k = id.indexOf('[');
        String name = k < 0 ? id : id.substring(0, k);
        return switch (name) {
            case "minecraft:air", "minecraft:cave_air", "minecraft:water", "minecraft:lava", "minecraft:bubble_column",
                 "minecraft:light" -> true;
            default -> false;
        };
    }

    /**
     * Die Zellen, die man von außen sehen kann: belegt (kein Leerzeichen, keine Luft) und mit
     * mindestens einer Seite zu Luft, Leerzeichen oder dem Rand des Plans.
     */
    static List<int[]> sichtbar(Bauplan g) {
        List<int[]> r = new ArrayList<>();
        int[][] seiten = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] c : g.zellen()) {
            if (frei(g, g.zeichen(c))) continue;
            for (int[] s : seiten) {
                if (frei(g, g.zeichen(c[0] + s[0], c[1] + s[1], c[2] + s[2]))) {
                    r.add(c);
                    break;
                }
            }
        }
        return r;
    }

    /** Leerzeichen, Luft und Wasser: Hier sieht man durch. */
    private static boolean frei(Bauplan g, char c) {
        if (c == ' ' || c == '.') return true;
        String id = g.palette().get(c);
        return id == null || durchsichtig(id);
    }

    /** Nimmt die Bilder aller Spieler weg, die nicht mehr in {@code behalten} stehen. */
    void nurFuer(Set<UUID> behalten) {
        Iterator<Map.Entry<UUID, Bild>> it = bilder.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Bild> e = it.next();
            if (behalten.contains(e.getKey())) continue;
            entfernen(e.getValue());
            it.remove();
        }
    }

    void weg(Player p) {
        Bild b = bilder.remove(p.getUniqueId());
        if (b != null) entfernen(b);
    }

    void alleWeg() {
        bilder.values().forEach(Geisterbild::entfernen);
        bilder.clear();
    }

    private static void entfernen(Bild b) {
        for (BlockDisplay t : b.teile) t.remove();
        b.wurzel.remove();
    }
}
