package dev.pfotenhain.insel;

import dev.pfotenhain.gasse.Iso;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Zeichnet einige Wolkeninseln schräg von oben und als Karte nach {@code build/wolkeninsel/}. Das ist
 * kein echter Test, sondern eine Vorschau zum Anschauen ohne Server (wie die der Lindengasse). Auf der
 * Karte sind Gretas Federn rot, Greta lila und die Ankunftsplätze im Korb blau.
 */
class WolkeninselVorschauTest {

    private static final File ORDNER = new File("build/wolkeninsel");

    /** Wasser und Wiese in den Farben des Inselbioms (nur für die Vorschau). */
    private static final String INSELWASSER = "pfotenhain:inselwasser";
    private static final String INSELWIESE = "pfotenhain:inselwiese";

    /** Erde und Gestein: Was ganz von solchen Blöcken umgeben ist, sieht man nicht. */
    private static final Set<String> DICHT = Set.of(INSELWIESE, Inselplan.GRAS, Inselplan.SAND, Inselplan.ERDE,
            Inselplan.SANDSTEIN, Inselplan.STEIN, Inselplan.ANDESIT, Inselplan.KALZIT, Inselplan.TUFF, Inselplan.TON,
            Inselplan.PFAD);

    @Test
    void writesPreview() throws IOException {
        ORDNER.mkdirs();
        BufferedImage[] bilder = new BufferedImage[4];
        BufferedImage[] gross = new BufferedImage[2];
        for (int platz = 0; platz < 4; platz++) {
            Inselplan p = Inselplan.von(platz);
            Map<Long, String> bloecke = bloecke(p);
            Iso iso = new Iso(4);
            Iso klein = new Iso(2);
            for (Map.Entry<Long, String> e : bloecke.entrySet()) {
                int[] pos = pos(e.getKey());
                if (verdeckt(bloecke, pos)) continue;
                iso.add(pos[0] - p.mitteX(), pos[1], pos[2] - p.mitteZ(), e.getValue());
                klein.add(pos[0] - p.mitteX(), pos[1], pos[2] - p.mitteZ(), e.getValue());
            }
            ImageIO.write(iso.bild(0), "png", new File(ORDNER, "insel-" + platz + ".png"));
            if (platz == 0) gross[0] = iso.bild(0);
            if (platz == 2) gross[1] = iso.bild(3);
            ImageIO.write(iso.bild(2), "png", new File(ORDNER, "insel-" + platz + "-nord.png"));
            ImageIO.write(karte(p, bloecke, 4), "png", new File(ORDNER, "karte-" + platz + ".png"));
            bilder[platz] = klein.bild(platz % 2 == 0 ? 0 : 3);
        }
        ImageIO.write(Iso.nebeneinander(bilder), "png", new File(ORDNER, "inseln.png"));
        // für docs/bilder/wolkeninsel.png
        ImageIO.write(Iso.nebeneinander(gross), "png", new File(ORDNER, "wolkeninsel.png"));
        assertTrue(new File(ORDNER, "inseln.png").isFile());
    }

    /** Alle Blöcke einer Insel, so wie der Generator sie setzt (ohne das Wolkenmeer). */
    static Map<Long, String> bloecke(Inselplan p) {
        Map<Long, String> out = new HashMap<>();
        int r = Inselplan.REICHWEITE;
        for (int x = p.mitteX() - r; x <= p.mitteX() + r; x++) {
            for (int z = p.mitteZ() - r; z <= p.mitteZ() + r; z++) {
                Optional<Inselplan.Spalte> sp = p.spalte(x, z);
                if (sp.isEmpty()) {
                    for (Inselplan.Stueck s : p.gebaut(x, z)) out.put(key(x, s.y(), z), s.block());
                    continue;
                }
                Inselplan.Spalte s = sp.get();
                for (int y = s.unten(); y < s.oben(); y++) out.put(key(x, y, z), p.gestein(x, y, z, s));
                out.put(key(x, s.oben(), z), s.decke().equals(Inselplan.GRAS) ? INSELWIESE : s.decke());
                if (s.nass()) {
                    for (int y = s.oben() + 1; y <= s.wasser(); y++) out.put(key(x, y, z), INSELWASSER);
                }
                if (p.wurzeln(x, z)) out.put(key(x, s.unten() - 1, z), Inselplan.WURZELN);
                for (Inselplan.Stueck st : p.stuecke(x, z, s)) out.put(key(x, st.y(), z), st.block());
            }
        }
        return out;
    }

    private static boolean verdeckt(Map<Long, String> bloecke, int[] pos) {
        if (!dicht(bloecke.get(key(pos[0], pos[1], pos[2])))) return false;
        int[][] nachbarn = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] n : nachbarn) {
            if (!dicht(bloecke.get(key(pos[0] + n[0], pos[1] + n[1], pos[2] + n[2])))) return false;
        }
        return true;
    }

    private static boolean dicht(String block) {
        return block != null && DICHT.contains(block);
    }

    /** Von oben: der oberste Block jeder Säule, heller je höher; dazu Federn, Greta und der Korb. */
    static BufferedImage karte(Inselplan p, Map<Long, String> bloecke, int px) {
        int r = Inselplan.REICHWEITE;
        int n = 2 * r + 1;
        Map<Long, int[]> oben = new HashMap<>();
        for (Map.Entry<Long, String> e : bloecke.entrySet()) {
            int[] pos = pos(e.getKey());
            long k = key(pos[0], 0, pos[2]);
            int[] alt = oben.get(k);
            if (alt == null || pos[1] > alt[0]) oben.put(k, new int[]{pos[1], Iso.farbe(e.getValue())});
        }
        BufferedImage img = new BufferedImage(n * px, n * px, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xBFE3FF));
        g.fillRect(0, 0, n * px, n * px);
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                int wx = p.mitteX() - r + x;
                int wz = p.mitteZ() - r + z;
                int[] o = oben.get(key(wx, 0, wz));
                if (o == null) {
                    if (Inselplan.wolke(wx, wz) > 0) {
                        g.setColor(new Color(0xF4F8FC));
                        g.fillRect(x * px, z * px, px, px);
                    }
                    continue;
                }
                double licht = Math.max(0.7, Math.min(1.15, 1.0 + (o[0] - Inselplan.STRAND) * 0.02));
                g.setColor(new Color(heller(o[1], licht)));
                g.fillRect(x * px, z * px, px, px);
            }
        }
        g.setColor(new Color(0xE0201C));
        for (Inselplan.Stelle f : p.federStellen()) {
            g.fillOval((f.x() - p.mitteX() + r) * px - px / 2, (f.z() - p.mitteZ() + r) * px - px / 2, px * 2, px * 2);
        }
        g.setColor(new Color(0x2050E0));
        for (int i = 0; i < 4; i++) {
            Inselplan.Platz a = p.ankunft(i);
            g.fillRect((int) Math.floor(a.x() - p.mitteX() + r) * px + 1, (int) Math.floor(a.z() - p.mitteZ() + r) * px + 1,
                    px - 2, px - 2);
        }
        Inselplan.Platz gr = p.greta();
        g.setColor(new Color(0x9030C0));
        g.fillOval((int) Math.floor(gr.x() - p.mitteX() + r) * px - px / 2, (int) Math.floor(gr.z() - p.mitteZ() + r) * px - px / 2,
                px * 2, px * 2);
        g.dispose();
        return img;
    }

    private static int heller(int rgb, double f) {
        int rr = (int) Math.min(255, Math.round(((rgb >> 16) & 0xFF) * f));
        int gg = (int) Math.min(255, Math.round(((rgb >> 8) & 0xFF) * f));
        int bb = (int) Math.min(255, Math.round((rgb & 0xFF) * f));
        return (rr << 16) | (gg << 8) | bb;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + (1 << 20)) << 42) | ((long) (y + 512) << 21) | (z + (1 << 20));
    }

    private static int[] pos(long k) {
        int x = (int) (k >>> 42) - (1 << 20);
        int y = (int) ((k >>> 21) & ((1 << 21) - 1)) - 512;
        int z = (int) (k & ((1 << 21) - 1)) - (1 << 20);
        return new int[]{x, y, z};
    }
}
