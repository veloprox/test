package dev.pfotenhain.gasse;

import dev.pfotenhain.stadt.Bauplan;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Eine einfache schräge Ansicht (isometrisch) aus Blöcken, nur für Vorschaubilder in Tests.
 * Der Betrachter steht im Südosten und schaut von oben; {@code drehung} dreht die Szene vorher um
 * Vierteldrehungen im Uhrzeigersinn (0 zeigt Süd- und Ostseiten, 2 Nord- und Westseiten, 3 Süd- und
 * Westseiten). Treppen, Stufen, Falltüren, Türen, Schilder, Zäune, Scheiben und Mauern haben ihre Form.
 */
public final class Iso {

    record Voxel(int x, int y, int z, String block) {
    }

    private final Map<Long, Voxel> voxel = new LinkedHashMap<>();
    private final int u;

    public Iso(int pixelProBlock) {
        this.u = pixelProBlock;
    }

    private static long schluessel(int x, int y, int z) {
        return ((long) (x + 100_000) << 40) | ((long) (y + 1000) << 20) | (z + 100_000);
    }

    /** Setzt einen Block; Luft entfernt, was an der Stelle war. */
    public void add(int x, int y, int z, String block) {
        long k = schluessel(x, y, z);
        if (block == null || block.endsWith(":air") || block.equals("air")) {
            voxel.remove(k);
            return;
        }
        voxel.put(k, new Voxel(x, y, z, block));
    }

    public BufferedImage bild(int drehung) {
        return bild(drehung, Integer.MAX_VALUE);
    }

    /** Zeichnet alles bis zur Höhe {@code bisY} (darüber weggeschnitten); Hintergrund hell, mit Rand. */
    public BufferedImage bild(int drehung, int bisY) {
        int d = Math.floorMod(drehung, 4);
        List<Voxel> v = new ArrayList<>();
        for (Voxel a : voxel.values()) {
            if (a.y() > bisY) continue;
            int x = a.x();
            int z = a.z();
            for (int i = 0; i < d; i++) {
                int nx = -z - 1;
                z = x;
                x = nx;
            }
            v.add(new Voxel(x, a.y(), z, Bauplan.drehen(a.block(), d)));
        }
        int minSx = Integer.MAX_VALUE, maxSx = Integer.MIN_VALUE, minSy = Integer.MAX_VALUE, maxSy = Integer.MIN_VALUE;
        for (Voxel a : v) {
            int sx = (a.x() - a.z()) * u;
            int sy = (a.x() + a.z()) * u / 2 - a.y() * u;
            minSx = Math.min(minSx, sx - 2 * u);
            maxSx = Math.max(maxSx, sx + 2 * u);
            minSy = Math.min(minSy, sy - 2 * u);
            maxSy = Math.max(maxSy, sy + 2 * u);
        }
        int rand = 12;
        int w = Math.max(1, maxSx - minSx + 2 * rand);
        int h = Math.max(1, maxSy - minSy + 2 * rand);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xFDF8EC));
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        v.sort(Comparator.comparingInt((Voxel a) -> a.x() + a.z()).thenComparingInt(Voxel::y)
                .thenComparingInt(Voxel::x));
        int ox = rand - minSx;
        int oy = rand - minSy;
        for (Voxel a : v) zeichnen(g, a, ox, oy);
        g.dispose();
        return img;
    }

    /** Ungefähre Farbe eines Blocks (für Karten von oben). */
    public static int farbe(String block) {
        return Blockfarben.farbe(block);
    }

    /** Mehrere Bilder nebeneinander, unten bündig. */
    public static BufferedImage nebeneinander(BufferedImage... bilder) {
        int w = 0;
        int h = 0;
        for (BufferedImage b : bilder) {
            w += b.getWidth();
            h = Math.max(h, b.getHeight());
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0xFDF8EC));
        g.fillRect(0, 0, w, h);
        int x = 0;
        for (BufferedImage b : bilder) {
            g.drawImage(b, x, h - b.getHeight(), null);
            x += b.getWidth();
        }
        g.dispose();
        return out;
    }

    private void zeichnen(Graphics2D g, Voxel a, int ox, int oy) {
        int farbe = Blockfarben.farbe(a.block());
        int alpha = Blockfarben.durchsichtig(a.block()) ? 150 : 255;
        List<double[]> kisten = kisten(a.block());
        kisten.sort(Comparator.comparingDouble((double[] k) -> k[0] + k[3] + k[2] + k[5]).thenComparingDouble(k -> k[1]));
        for (double[] k : kisten) {
            double x0 = a.x() + k[0], x1 = a.x() + k[3];
            double y0 = a.y() + k[1], y1 = a.y() + k[4];
            double z0 = a.z() + k[2], z1 = a.z() + k[5];
            flaeche(g, ox, oy, new double[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, farbe, 1.0, alpha);
            flaeche(g, ox, oy, new double[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, farbe, 0.80, alpha);
            flaeche(g, ox, oy, new double[][]{{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}}, farbe, 0.64, alpha);
        }
    }

    // ---- Formen ---------------------------------------------------------------------------------

    private static double[] kiste(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new double[]{x0, y0, z0, x1, y1, z1};
    }

    private static String wert(String block, String schluessel) {
        int k = block.indexOf('[');
        if (k < 0) return null;
        for (String teil : block.substring(k + 1, block.length() - 1).split(",")) {
            int gleich = teil.indexOf('=');
            if (gleich > 0 && teil.substring(0, gleich).equals(schluessel)) return teil.substring(gleich + 1);
        }
        return null;
    }

    /** Eine dünne Platte an der Seite {@code seite} der Zelle (north, east, south, west). */
    private static double[] platte(String seite, double dicke, double y0, double y1) {
        return switch (seite == null ? "north" : seite) {
            case "south" -> kiste(0, y0, 1 - dicke, 1, y1, 1);
            case "east" -> kiste(1 - dicke, y0, 0, 1, y1, 1);
            case "west" -> kiste(0, y0, 0, dicke, y1, 1);
            default -> kiste(0, y0, 0, 1, y1, dicke);
        };
    }

    private static String gegenueber(String r) {
        if (r == null) return "south";
        return switch (r) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            default -> "east";
        };
    }

    /** Die Hälfte der Grundfläche auf der Seite {@code r}: {x0, z0, x1, z1}. */
    private static double[] haelfte(String r) {
        return switch (r == null ? "north" : r) {
            case "south" -> new double[]{0, .5, 1, 1};
            case "east" -> new double[]{.5, 0, 1, 1};
            case "west" -> new double[]{0, 0, .5, 1};
            default -> new double[]{0, 0, 1, .5};
        };
    }

    static List<double[]> kisten(String block) {
        String b = block.replace("minecraft:", "");
        String name = b.contains("[") ? b.substring(0, b.indexOf('[')) : b;
        String facing = wert(b, "facing");
        List<double[]> k = new ArrayList<>();
        if (name.endsWith("_stairs")) {
            boolean oben = "top".equals(wert(b, "half"));
            double[] h = haelfte(facing);
            k.add(oben ? kiste(0, .5, 0, 1, 1, 1) : kiste(0, 0, 0, 1, .5, 1));
            k.add(oben ? kiste(h[0], 0, h[1], h[2], .5, h[3]) : kiste(h[0], .5, h[1], h[2], 1, h[3]));
            return k;
        }
        if (name.endsWith("_slab")) {
            String t = wert(b, "type");
            k.add("top".equals(t) ? kiste(0, .5, 0, 1, 1, 1) : "double".equals(t) ? kiste(0, 0, 0, 1, 1, 1)
                    : kiste(0, 0, 0, 1, .5, 1));
            return k;
        }
        if (name.endsWith("_trapdoor")) {
            if ("true".equals(wert(b, "open"))) k.add(platte(gegenueber(facing), .1875, 0, 1));
            else if ("top".equals(wert(b, "half"))) k.add(kiste(0, .8125, 0, 1, 1, 1));
            else k.add(kiste(0, 0, 0, 1, .1875, 1));
            return k;
        }
        if (name.endsWith("_door")) {
            k.add(platte(gegenueber(facing), .1875, 0, 1));
            return k;
        }
        if (name.endsWith("_wall_sign")) {
            k.add(platte(gegenueber(facing), .125, .25, .8));
            return k;
        }
        if (name.endsWith("_hanging_sign")) {
            k.add(kiste(.1, .05, .4, .9, .65, .6));
            return k;
        }
        if (name.endsWith("_sign")) {
            k.add(kiste(.45, 0, .45, .55, .55, .55));
            k.add(kiste(0, .55, .44, 1, 1, .56));
            return k;
        }
        boolean zaun = name.endsWith("_fence");
        boolean mauer = name.endsWith("_wall");
        boolean scheibe = name.endsWith("glass_pane") || name.equals("iron_bars");
        if (zaun || mauer || scheibe) {
            double d = zaun ? .25 : mauer ? .5 : .125;
            double arm = zaun ? .125 : mauer ? .375 : .125;
            double y0 = zaun ? .4 : 0;
            double y1 = zaun ? .9 : mauer ? .8 : 1;
            k.add(kiste(.5 - d / 2, 0, .5 - d / 2, .5 + d / 2, 1, .5 + d / 2));
            for (String s : new String[]{"north", "east", "south", "west"}) {
                String w = wert(b, s);
                if (w == null || w.equals("false") || w.equals("none")) continue;
                double a0 = .5 - arm / 2;
                double a1 = .5 + arm / 2;
                k.add(switch (s) {
                    case "north" -> kiste(a0, y0, 0, a1, y1, .5);
                    case "south" -> kiste(a0, y0, .5, a1, y1, 1);
                    case "east" -> kiste(.5, y0, a0, 1, y1, a1);
                    default -> kiste(0, y0, a0, .5, y1, a1);
                });
            }
            return k;
        }
        if (name.endsWith("_fence_gate")) {
            boolean quer = "north".equals(facing) || "south".equals(facing);
            k.add(quer ? kiste(0, .3, .44, 1, .95, .56) : kiste(.44, .3, 0, .56, .95, 1));
            return k;
        }
        if (name.endsWith("chain")) {
            String achse = wert(b, "axis");
            if ("x".equals(achse)) k.add(kiste(0, .45, .45, 1, .55, .55));
            else if ("z".equals(achse)) k.add(kiste(.45, .45, 0, .55, .55, 1));
            else k.add(kiste(.45, 0, .45, .55, 1, .55));
            return k;
        }
        if (name.equals("campfire")) {
            k.add(kiste(0, 0, 0, 1, .44, 1));
            return k;
        }
        if (name.endsWith("_bed")) {
            k.add(kiste(0, 0, 0, 1, .56, 1));
            return k;
        }
        if (name.equals("lantern")) {
            k.add("true".equals(wert(b, "hanging")) ? kiste(.31, .06, .31, .69, .56, .69) : kiste(.31, 0, .31, .69, .5, .69));
            return k;
        }
        if (name.startsWith("potted_") || name.equals("flower_pot") || name.equals("decorated_pot")) {
            k.add(name.equals("decorated_pot") ? kiste(.06, 0, .06, .94, 1, .94) : kiste(.31, 0, .31, .69, .45, .69));
            return k;
        }
        if (name.equals("bell")) {
            k.add(kiste(.25, .2, .25, .75, .8, .75));
            return k;
        }
        if (name.equals("cake")) {
            k.add(kiste(.06, 0, .06, .94, .5, .94));
            return k;
        }
        if (name.equals("brewing_stand")) {
            k.add(kiste(.4, 0, .4, .6, .9, .6));
            return k;
        }
        if (name.equals("cauldron") || name.equals("lectern")) {
            k.add(kiste(0, 0, 0, 1, .9, 1));
            return k;
        }
        double breite = Blockfarben.breite(block);
        double hoehe = Blockfarben.hoehe(block);
        double r = (1 - breite) / 2;
        k.add(kiste(r, 0, r, 1 - r, hoehe, 1 - r));
        return k;
    }

    private void flaeche(Graphics2D g, int ox, int oy, double[][] ecken, int rgb, double licht, int alpha) {
        Polygon p = new Polygon();
        for (double[] e : ecken) {
            double sx = (e[0] - e[2]) * u;
            double sy = (e[0] + e[2]) * u / 2.0 - e[1] * u;
            p.addPoint((int) Math.round(ox + sx), (int) Math.round(oy + sy));
        }
        int c = Blockfarben.dunkler(rgb, licht);
        g.setColor(new Color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, alpha));
        g.fillPolygon(p);
    }
}
