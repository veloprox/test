package dev.pfotenhain.gasse;

import dev.pfotenhain.stadt.Bauplan;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Zeichnet die Lindengasse als Karte, in zwei schrägen Ansichten und jedes Haus einzeln nach
 * {@code build/lindengasse/}. Das ist kein echter Test, sondern eine Vorschau zum Anschauen ohne Server.
 */
class LindengasseVorschauTest {

    private static final File ORDNER = new File("build/lindengasse");

    static Gassenplan plaene() {
        List<String> probleme = new ArrayList<>();
        Gassenplan g = Gassenplan.laden(YamlConfiguration.loadConfiguration(new File("src/main/resources/lindengasse.yml")),
                probleme);
        assertEquals(List.of(), probleme);
        return g;
    }

    @Test
    void writesPreview() throws IOException {
        LindengasseLayout l = LindengasseLayout.get();
        Gassenplan plaene = plaene();
        ORDNER.mkdirs();
        Map<Long, String> oben = new HashMap<>();
        Iso iso = new Iso(4);
        fuellen(iso, l, -100, 97, -34, 34);
        for (Gassenplan.Haus h : plaene.alle()) {
            if (Gassenplan.platz(h).keller()) continue; // unter der Erde: nur einzeln (haus-keller.png)
            setzen(h, (x, y, z, b) -> {
                iso.add(x, y, z, b);
                long k = ((long) x << 32) | (z & 0xFFFFFFFFL);
                String alt = oben.get(k);
                if (!b.endsWith(":air") && (alt == null || y >= Integer.parseInt(alt.substring(0, alt.indexOf(' '))))) {
                    oben.put(k, y + " " + b);
                }
            });
        }
        ImageIO.write(karte(l, 4, oben), "png", new File(ORDNER, "karte.png"));
        ImageIO.write(iso.bild(0), "png", new File(ORDNER, "gasse-sued.png"));
        ImageIO.write(iso.bild(2), "png", new File(ORDNER, "gasse-nord.png"));
        for (Gassenplan.Haus h : plaene.alle()) {
            ImageIO.write(einzeln(h), "png", new File(ORDNER, "haus-" + h.id() + ".png"));
        }
        assertTrue(new File(ORDNER, "karte.png").isFile());
    }

    interface Setzer {
        void setzen(int x, int y, int z, String block);
    }

    /** Ein Haus an seinem Platz in der Welt, gedreht zur Gasse. */
    static void setzen(Gassenplan.Haus h, Setzer s) {
        Gassenplan.Stelle e = Gassenplan.ecke(h);
        Bauplan g = Gassenplan.gedreht(h);
        for (int[] pos : g.zellen()) {
            s.setzen(e.x() + pos[0], e.y() + pos[1], e.z() + pos[2], g.block(g.zeichen(pos), h.werte()));
        }
    }

    /** Ein Haus allein, ungedreht (vorne = Süden): von vorn rechts, vorn links, hinten und das Erdgeschoss. */
    static BufferedImage einzeln(Gassenplan.Haus h) {
        Bauplan p = h.plan();
        Iso iso = new Iso(10);
        for (int z = -1; z <= p.tiefe(); z++) {
            for (int x = -1; x <= p.breite(); x++) iso.add(x, 0, z, "minecraft:grass_block");
        }
        for (int[] pos : p.zellen()) iso.add(pos[0], pos[1], pos[2], p.block(p.zeichen(pos), h.werte()));
        return Iso.nebeneinander(iso.bild(0), iso.bild(3), iso.bild(2), iso.bild(0, 4));
    }

    static void fuellen(Iso iso, LindengasseLayout l, int x1, int x2, int z1, int z2) {
        for (int z = z1; z <= z2; z++) {
            for (int x = x1; x <= x2; x++) {
                int h = l.hoehe(x, z);
                int tiefer = h;
                for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) tiefer = Math.min(tiefer, l.hoehe(x + n[0], z + n[1]));
                for (int y = Math.max(tiefer, h - 3); y < h; y++) iso.add(x, y, z, l.unter(x, z));
                iso.add(x, h, z, l.oben(x, z));
                int w = l.wasser(x, z);
                for (int y = h + 1; y <= w; y++) iso.add(x, y, z, "minecraft:water");
                for (LindengasseLayout.Stueck s : l.stuecke(x, z)) iso.add(x, s.y(), z, s.block());
            }
        }
    }

    /** Von oben: der oberste Block jeder Säule, höher = heller; freie Bauplätze orange umrandet. */
    static BufferedImage karte(LindengasseLayout l, int px, Map<Long, String> haeuser) {
        int von = -LindengasseLayout.GRENZE - 4;
        int bis = LindengasseLayout.GRENZE + 4;
        int n = bis - von;
        BufferedImage img = new BufferedImage(n * px, n * px, BufferedImage.TYPE_INT_RGB);
        for (int z = von; z < bis; z++) {
            for (int x = von; x < bis; x++) {
                String block = l.oben(x, z);
                int y = l.hoehe(x, z);
                if (l.wasser(x, z) > 0) {
                    block = "minecraft:water";
                    y = l.wasser(x, z);
                }
                for (LindengasseLayout.Stueck s : l.stuecke(x, z)) {
                    if (s.y() >= y) {
                        block = s.block();
                        y = s.y();
                    }
                }
                String haus = haeuser.get(((long) x << 32) | (z & 0xFFFFFFFFL));
                if (haus != null) {
                    y = Integer.parseInt(haus.substring(0, haus.indexOf(' ')));
                    block = haus.substring(haus.indexOf(' ') + 1);
                }
                int rgb = Blockfarben.farbe(block);
                rgb = Blockfarben.dunkler(rgb, Math.min(1.25, 0.82 + (y - LindengasseLayout.BODEN) * 0.025));
                if (!LindengasseLayout.drinnen(x, z)) rgb = Blockfarben.dunkler(rgb, 0.5);
                for (LindengasseLayout.Bauplatz p : LindengasseLayout.PLAETZE) {
                    if (p.keller()) continue;
                    int[] f = p.flaeche();
                    boolean kante = (x == f[0] || x == f[2]) && z >= f[1] && z <= f[3]
                            || (z == f[1] || z == f[3]) && x >= f[0] && x <= f[2];
                    if (kante && haus == null) rgb = 0xE07B39;
                }
                for (int dy = 0; dy < px; dy++) {
                    for (int dx = 0; dx < px; dx++) img.setRGB((x - von) * px + dx, (z - von) * px + dy, rgb);
                }
            }
        }
        return img;
    }
}
