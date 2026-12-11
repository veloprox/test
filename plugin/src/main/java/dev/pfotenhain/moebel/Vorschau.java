package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.plattform.Platform;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Zeigt, wohin das Möbel in der Hand käme. Java: ein leuchtender Umriss des Modells (grün = passt,
 * rot = passt nicht), nur für den Spieler selbst sichtbar. Bedrock sieht keine ItemDisplays und bekommt
 * stattdessen Funken an den Kanten. Dazu steht in der Aktionsleiste, warum etwas nicht passt.
 */
final class Vorschau {

    private static final Color GRUEN = Color.fromRGB(0x8BE08B);
    private static final Color ROT = Color.fromRGB(0xE8695A);
    private static final TextColor OK = TextColor.color(0xA8D8A0);
    private static final TextColor NEIN = TextColor.color(0xE8A090);

    private final Plugin plugin;
    private final Platform platform;
    private final BiFunction<Moebel, Boolean, ItemStack> modell;
    private final NamespacedKey key;
    private final Map<UUID, Geist> geister = new HashMap<>();

    private static final class Geist {
        ItemDisplay display;
        String moebel;
        int x;
        int y;
        int z;
        int drehung = -1;
        Boolean ok;
        Platzierung.Ergebnis ergebnis;
        int hinweis = Integer.MIN_VALUE;
        int stillBis = Integer.MIN_VALUE;
    }

    Vorschau(Plugin plugin, Platform platform, BiFunction<Moebel, Boolean, ItemStack> modell) {
        this.plugin = plugin;
        this.platform = platform;
        this.modell = modell;
        this.key = new NamespacedKey(plugin, "moebel_vorschau");
    }

    boolean istGeist(Entity e) {
        return e.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    void zeigen(Player p, MoebelService.Ziel ziel, int takt) {
        Geist g = geister.computeIfAbsent(p.getUniqueId(), k -> new Geist());
        boolean ok = ziel.ergebnis().ok();
        if (platform.isBedrock(p)) {
            if (takt % 6 == 0) funken(p, ziel, ok);
        } else {
            umriss(p, g, ziel, ok);
        }
        boolean neu = g.ergebnis != ziel.ergebnis() || !ziel.moebel().id().equals(g.moebel);
        if (takt >= g.stillBis && (neu || takt - g.hinweis >= 40)) {
            g.hinweis = takt;
            p.sendActionBar(ok
                    ? Component.text(T.t("✿ Rechtsklick: {0} aufstellen", ziel.moebel().name()), OK)
                    : Component.text("✿ " + ziel.ergebnis().text(), NEIN));
        }
        g.ergebnis = ziel.ergebnis();
        g.moebel = ziel.moebel().id();
    }

    private void umriss(Player p, Geist g, MoebelService.Ziel ziel, boolean ok) {
        Location ort = new Location(p.getWorld(), ziel.x() + 0.5, ziel.y() + 0.5, ziel.z() + 0.5);
        if (g.display == null || !g.display.isValid() || !g.display.getWorld().equals(p.getWorld())) {
            if (g.display != null) g.display.remove();
            g.display = p.getWorld().spawn(ort, ItemDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setGlowing(true);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTeleportDuration(2);
                d.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
            });
            p.showEntity(plugin, g.display);
            g.drehung = -1;
            g.ok = null;
            g.x = ziel.x();
            g.y = ziel.y();
            g.z = ziel.z();
            g.display.setItemStack(modell.apply(ziel.moebel(), true));
        } else if (!ziel.moebel().id().equals(g.moebel)) {
            g.display.setItemStack(modell.apply(ziel.moebel(), true));
        }
        if (g.x != ziel.x() || g.y != ziel.y() || g.z != ziel.z()) {
            g.display.teleport(ort);
            g.x = ziel.x();
            g.y = ziel.y();
            g.z = ziel.z();
        }
        if (g.drehung != ziel.drehung()) {
            g.display.setInterpolationDelay(0);
            g.display.setInterpolationDuration(g.drehung < 0 ? 0 : 3);
            // ein Hauch größer, damit der Umriss nicht mit Nachbarn flackert
            g.display.setTransformation(MoebelService.transformation(ziel.drehung(), 1.002f));
            g.drehung = ziel.drehung();
        }
        if (g.ok == null || g.ok != ok) {
            g.display.setGlowColorOverride(ok ? GRUEN : ROT);
            g.ok = ok;
        }
    }

    /** Funken an den Kanten der Blöcke, die das Möbel belegen würde. */
    private void funken(Player p, MoebelService.Ziel ziel, boolean ok) {
        List<Raster.Pos> zellen = MoebelService.zielZellen(ziel);
        int x1 = Integer.MAX_VALUE, y1 = Integer.MAX_VALUE, z1 = Integer.MAX_VALUE;
        int x2 = Integer.MIN_VALUE, y2 = Integer.MIN_VALUE, z2 = Integer.MIN_VALUE;
        for (Raster.Pos z : zellen) {
            x1 = Math.min(x1, z.x());
            y1 = Math.min(y1, z.y());
            z1 = Math.min(z1, z.z());
            x2 = Math.max(x2, z.x() + 1);
            y2 = Math.max(y2, z.y() + 1);
            z2 = Math.max(z2, z.z() + 1);
        }
        Particle art = ok ? Particle.HAPPY_VILLAGER : Particle.SMOKE;
        double schritt = 0.5;
        // die vier senkrechten Kanten und die Kanten unten und oben
        for (double y = y1; y <= y2 + 1e-6; y += schritt) {
            for (double[] ecke : new double[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
                p.spawnParticle(art, ecke[0], y, ecke[1], 1, 0, 0, 0, 0);
            }
        }
        for (double x = x1; x <= x2 + 1e-6; x += schritt) {
            for (double y : new double[]{y1, y2}) {
                p.spawnParticle(art, x, y, z1, 1, 0, 0, 0, 0);
                p.spawnParticle(art, x, y, z2, 1, 0, 0, 0, 0);
            }
        }
        for (double z = z1; z <= z2 + 1e-6; z += schritt) {
            for (double y : new double[]{y1, y2}) {
                p.spawnParticle(art, x1, y, z, 1, 0, 0, 0, 0);
                p.spawnParticle(art, x2, y, z, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Die Aktionsleiste eine Weile in Ruhe lassen (dort steht gerade ein anderer Hinweis). */
    void still(Player p, int bisTakt) {
        geister.computeIfAbsent(p.getUniqueId(), k -> new Geist()).stillBis = bisTakt;
    }

    void weg(Player p) {
        Geist g = geister.remove(p.getUniqueId());
        if (g != null && g.display != null) g.display.remove();
    }

    void alleWeg() {
        for (Geist g : geister.values()) {
            if (g.display != null) g.display.remove();
        }
        geister.clear();
    }
}
