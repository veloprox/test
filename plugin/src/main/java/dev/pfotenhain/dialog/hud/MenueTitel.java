package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.gui.Feldart;
import net.kyori.adventure.text.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Der Titel eines Menüs: ein Namensschild auf dem oberen Rand, mit denselben Bildern wie in der Dialogbox, und
 * dazu die Felder. Minecraft zeichnet den Titel über die Kiste, aber unter die Gegenstände. Er kann also Reihen
 * mit der Farbe der Tafel zudecken und Mulden und Kacheln nur dorthin setzen, wo etwas liegt.
 *
 * <p>Gleicher Algorithmus wie Menuetitel in tools/pack/setzer.py (Golden-Test).
 */
public final class MenueTitel {

    /** So breit ist ein Feld, und so weit liegen die Felder auseinander. */
    private static final int FELD = 18;
    private static final int SYMBOL = 16;
    /** So viele Pixel darf ein Symbol schräg neben einer Kachel in ihre runde Ecke ragen. */
    private static final int ECKE = 4;
    /** Unter diesen Spalten der letzten Reihe steht „Inventar“. */
    private static final int BESCHRIFTET = 3;

    private final HudLayout L;
    private final HudLayout.Menue M;
    private final Stift s;

    public MenueTitel(HudLayout layout) {
        this.L = layout;
        this.M = layout.menue;
        Map<String, HudLayout.Glyph> glyphs = new HashMap<>(layout.glyphs);
        glyphs.putAll(M.glyphs());
        this.s = new Stift(layout, M.schild(), glyphs, layout.strips, layout.strip);
    }

    /**
     * Der Titel als Text für {@code Bukkit.createInventory}.
     *
     * @param farbe  Farbe von Schild und Kacheln ("#rrggbb"), null: die allgemeine
     * @param felder was auf welchem Feld zu sehen ist; unbenutzte Felder fehlen und verschwinden
     */
    public Component titel(String titel, String farbe, int reihen, Map<Integer, Feldart> felder) {
        return FrameComposer.toComponent(setze(TextLayout.sanitize(L, titel), farbe, reihen, felder));
    }

    /** @param felder null: Alle Felder der Kiste bleiben zu sehen */
    List<FrameComposer.Segment> setze(String titel, String farbe, int reihen, Map<Integer, Feldart> felder) {
        s.neu();
        String f = farbe == null ? M.farbe() : farbe;
        if (felder != null) felder(f, reihen, felder);
        String t = kuerzen(titel);
        int breit = L.width(t);
        int w = breit + 2 * (breit + 2 * M.pad() <= M.max() ? M.pad() : M.padEng());
        s.streifen("schild_rand", M.x(), w, Stift.WEISS);
        s.streifen("schild", M.x(), w, f);
        s.text(M.text(), t, M.x() * L.teil + (w * L.teil - L.breite(t)) / 2, FrameComposer.namensfarbe(f));
        return s.fertig();
    }

    private void felder(String farbe, int reihen, Map<Integer, Feldart> felder) {
        Map<Integer, Feldart> arten = arten(reihen, felder);
        TreeSet<Integer> offen = new TreeSet<>(); // Reihen, in denen nicht jedes Feld eine Mulde ist
        for (int slot = 0; slot < 9 * reihen; slot++) {
            if (arten.get(slot) != Feldart.FELD) offen.add(slot / 9);
        }
        offen.forEach(r -> s.bild("leer" + r, M.feldX(), Stift.WEISS));
        arten.forEach((slot, art) -> {
            int r = slot / 9;
            int x = M.feldX() + FELD * (slot % 9);
            if (art == Feldart.WAHL) {
                int links = x - (M.kachel() - FELD) / 2;
                s.bild("kachel_rand" + r, links, aufhellen(farbe, M.creme(), M.hellRand()));
                s.bild("kachel" + r, links, aufhellen(farbe, M.creme(), M.hellFlaeche()));
            } else if (art == Feldart.FELD && offen.contains(r)) {
                s.bild("feld" + r, x, Stift.WEISS);
            }
        });
    }

    /** Die Arten, wie sie wirklich gezeichnet werden: Kacheln nur in Reihen, in denen alle davon Platz haben. */
    TreeMap<Integer, Feldart> arten(int reihen, Map<Integer, Feldart> felder) {
        TreeSet<Integer> eng = new TreeSet<>();
        felder.forEach((slot, art) -> {
            if (art == Feldart.WAHL && stoesstAn(slot, reihen, felder)) eng.add(slot / 9);
        });
        TreeMap<Integer, Feldart> out = new TreeMap<>(felder);
        out.replaceAll((slot, art) -> art == Feldart.WAHL && eng.contains(slot / 9) ? Feldart.FELD : art);
        return out;
    }

    private boolean stoesstAn(int slot, int reihen, Map<Integer, Feldart> felder) {
        if (slot / 9 == reihen - 1 && slot % 9 < BESCHRIFTET) return true;
        for (Map.Entry<Integer, Feldart> e : felder.entrySet()) {
            int anderer = e.getKey();
            if (anderer == slot) continue;
            int gross = switch (e.getValue()) {
                case SYMBOL -> SYMBOL;
                case FELD -> FELD;
                case WAHL -> M.kachel();
            };
            int halb = (M.kachel() + gross) / 2;
            int x = halb - FELD * Math.abs(anderer % 9 - slot % 9);
            int y = halb - FELD * Math.abs(anderer / 9 - slot / 9);
            if (x > 0 && y > 0 && (e.getValue() != Feldart.SYMBOL || Math.max(x, y) > ECKE)) return true;
        }
        return false;
    }

    /** Mischt so viel Prozent der hellen Farbe in eine andere. */
    static String aufhellen(String farbe, String hell, int prozent) {
        StringBuilder out = new StringBuilder("#");
        for (int i = 1; i < 7; i += 2) {
            int a = Integer.parseInt(farbe, i, i + 2, 16);
            int b = Integer.parseInt(hell, i, i + 2, 16);
            out.append(String.format("%02x", (a * (100 - prozent) + b * prozent + 50) / 100));
        }
        return out.toString();
    }

    /** Der Titel, nötigenfalls mit … am Ende, damit das Schild auf das Menü passt. */
    String kuerzen(String titel) {
        int platz = (M.max() - 2 * M.padEng()) * L.teil;
        if (L.breite(titel) <= platz) {
            return titel;
        }
        String t = titel;
        while (!t.isEmpty() && L.breite(t.stripTrailing() + "…") > platz) {
            t = t.substring(0, t.offsetByCodePoints(t.length(), -1));
        }
        return t.stripTrailing() + "…";
    }
}
