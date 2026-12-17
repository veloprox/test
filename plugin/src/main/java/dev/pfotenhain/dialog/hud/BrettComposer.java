package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.sprache.T;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Baut das HUD-Brettchen oben in der Mitte als Bossbar-Titel: Holzbrett an zwei Schnüren, Wetterbild,
 * große Uhrzeit, Trenner, rechts Tag und Eicheln, darunter zwei Sternchen. Gleicher Algorithmus wie
 * tools/pack/brett.py (Setzer), der die Golden-Datei für den Test schreibt.
 */
public final class BrettComposer {

    /**
     * Was das Brettchen zeigt.
     *
     * @param wetter  sonne, mond, regen, schnee oder wolke
     * @param zeit    "14:30" (nur Ziffern und Doppelpunkt)
     * @param ampm    "AM"/"PM" auf Englisch, sonst leer
     * @param tag     kleine Zeile oben, etwa "Mi. 17. Dez."
     * @param eicheln kleine Zeile unten, etwa Eichel-Icon und "1.234"
     * @param phase   0 oder 1: welches der beiden Sternchen gerade funkelt
     * @param nacht   nachts leuchten die Sternchen
     */
    public record Inhalt(String wetter, String zeit, String ampm, String tag, String eicheln, int phase,
                         boolean nacht) {
    }

    private final HudLayout L;
    private final HudLayout.Brett B;
    private final List<FrameComposer.Segment> segs = new ArrayList<>();
    private int pen;

    public BrettComposer(HudLayout layout) {
        this.L = layout;
        this.B = layout.brett;
        if (B == null) {
            throw new IllegalStateException(T.t("hud-layout.json enthält kein Brettchen"));
        }
    }

    public HudLayout layout() {
        return L;
    }

    /** Breite des Bretts und Versatz des Inhalts, damit er mittig steht (gerundet auf das Raster). */
    int[] breite(Inhalt i) {
        int zeitW = B.grossBreite(i.zeit());
        int ampmW = i.ampm().isEmpty() ? 0 : B.ampmAbstand() + L.width(i.ampm());
        int inhalt = B.links() + B.icon() + B.iconAbstand() + zeitW + ampmW + B.teil()
                + B.glyph("trenner").width() + B.teil()
                + Math.max(L.width(i.tag()), L.width(i.eicheln())) + B.rechts();
        int r = B.raster();
        int w = Math.max(B.min(), (inhalt + r - 1) / r * r);
        return new int[]{w, (w - inhalt) / 2};
    }

    public List<FrameComposer.Segment> compose(Inhalt i) {
        segs.clear();
        pen = 0;
        int[] b = breite(i);
        int w = b[0];
        brett(w);
        int x = b[1] + B.links();
        moveTo(x);
        glyph("wetter." + i.wetter());
        x += B.icon() + B.iconAbstand();
        moveTo(x);
        emit(B.grossFont(), i.zeit(), farbe("zeit"), B.grossBreite(i.zeit()));
        x += B.grossBreite(i.zeit());
        if (!i.ampm().isEmpty()) {
            x += B.ampmAbstand();
            moveTo(x);
            text(B.ampm(), i.ampm(), farbe("ampm"));
            x += L.width(i.ampm());
        }
        x += B.teil();
        moveTo(x);
        glyph("trenner");
        x += B.glyph("trenner").width() + B.teil();
        moveTo(x);
        text(B.z1(), i.tag(), farbe("tag"));
        moveTo(x);
        text(B.z2(), i.eicheln(), farbe("eicheln"));
        for (int s = 0; s < B.sternX().size(); s++) {
            int sx = B.sternX().get(s);
            moveTo(sx >= 0 ? sx : w + sx);
            int p = s == 0 ? i.phase() : 1 - i.phase();
            glyph("stern." + (i.nacht() ? "n" : "") + p);
        }
        moveTo(w);
        return List.copyOf(segs);
    }

    /** Gesamtbreite nach dem letzten compose (gleich der Breite des Bretts). */
    public int pen() {
        return pen;
    }

    private String farbe(String key) {
        return B.farben().getOrDefault(key, "#4b3621");
    }

    private void emit(String font, String text, String color, int adv) {
        segs.add(new FrameComposer.Segment(font, text, color));
        pen += adv;
    }

    private void moveTo(int x) {
        int d = x - pen;
        if (d == 0) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        int rest = d;
        for (Map.Entry<Integer, String> e : (d < 0 ? L.spaces.headMap(0).entrySet() : L.spaces.descendingMap().headMap(0).entrySet())) {
            int v = e.getKey();
            while (Math.abs(rest) >= Math.abs(v) && (rest < 0) == (v < 0)) {
                sb.append(e.getValue());
                rest -= v;
            }
        }
        if (rest != 0) {
            throw new IllegalStateException(T.t("Abstand nicht darstellbar: {0}", d));
        }
        emit(B.font(), sb.toString(), "#ffffff", d);
    }

    private void glyph(String key) {
        HudLayout.Glyph g = B.glyph(key);
        emit(B.font(), g.ch(), "#ffffff", g.advance());
    }

    private void brett(int w) {
        moveTo(0);
        glyph("brett.l");
        moveTo(B.cap());
        int rest = w - 2 * B.cap();
        for (int s : B.strips()) {
            while (rest >= s) {
                glyph("brett.m" + s);
                rest -= s;
                moveTo(w - B.cap() - rest);
            }
        }
        moveTo(w - B.cap());
        glyph("brett.r");
    }

    private void text(String font, String s, String color) {
        StringBuilder cur = new StringBuilder();
        String curColor = null;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            String col = L.colored(cp) ? "#ffffff" : color;
            if (curColor != null && !col.equals(curColor) && !cur.isEmpty()) {
                String t = cur.toString();
                emit(font, t, curColor, L.width(t));
                cur.setLength(0);
            }
            curColor = col;
            cur.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        if (!cur.isEmpty()) {
            String t = cur.toString();
            emit(font, t, curColor, L.width(t));
        }
    }
}
