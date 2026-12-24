package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.sprache.T;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reiht Glyphen zu Dialogbox und Brettchen aneinander und merkt sich, wo der Stift gerade steht.
 *
 * <p>Gerechnet wird in Viertelpixeln ({@link HudLayout#teil}). Minecraft setzt Bitmap-Glyphen nur mit
 * ganzen Pixeln Abstand; nach jedem Zeichen rückt deshalb bei Bedarf eine unsichtbare
 * Leerzeichen-Glyphe nach, samt der Unterschneidung der Schrift. Gleicher Algorithmus wie
 * tools/pack/setzer.py (Golden-Tests).
 */
final class Stift {

    static final String WEISS = "#ffffff";

    private final HudLayout L;
    private final String font;
    private final Map<String, HudLayout.Glyph> glyphs;
    private final List<Integer> strips;
    private final Map<String, HudLayout.Strip> strip;
    private final List<FrameComposer.Segment> segs = new ArrayList<>();
    private int pen;

    Stift(HudLayout layout, String font, Map<String, HudLayout.Glyph> glyphs, List<Integer> strips,
          Map<String, HudLayout.Strip> strip) {
        this.L = layout;
        this.font = font;
        this.glyphs = glyphs;
        this.strips = strips;
        this.strip = strip;
    }

    void neu() {
        segs.clear();
        pen = 0;
    }

    List<FrameComposer.Segment> fertig() {
        return List.copyOf(segs);
    }

    /** Wo der Stift steht, in Viertelpixeln. */
    int pen() {
        return pen;
    }

    private void emit(String font, String text, String color, int adv) {
        segs.add(new FrameComposer.Segment(font, text, color));
        pen += adv;
    }

    /** Leerzeichen-Glyphen, die zusammen d Viertelpixel weit rücken (größte zuerst, gleiches Vorzeichen wie d). */
    private String abstand(int d) {
        StringBuilder sb = new StringBuilder();
        int rest = d;
        for (Map.Entry<Integer, String> e : (d < 0 ? L.spaces.headMap(0).entrySet() : L.spaces.descendingMap().headMap(0).entrySet())) {
            int v = e.getKey();
            while (rest != 0 && Math.abs(rest) >= Math.abs(v)) {
                sb.append(e.getValue());
                rest -= v;
            }
        }
        if (rest != 0) {
            throw new IllegalStateException(T.t("Abstand nicht darstellbar: {0}", d));
        }
        return sb.toString();
    }

    /** Stift auf x (Viertelpixel) setzen. */
    void zu(int x) {
        if (x != pen) {
            emit(font, abstand(x - pen), WEISS, x - pen);
        }
    }

    /** Bildstück mit der linken Kante bei x (GUI-Pixel). */
    void bild(String key, int x, String color) {
        HudLayout.Glyph g = glyphs.get(key);
        if (g == null) {
            throw new IllegalStateException(T.t("HUD-Glyphe fehlt: {0}", key));
        }
        zu(x * L.teil);
        emit(font, g.ch(), color, g.advance() * L.teil);
    }

    /** Element aus Enden und Streifen, das von x bis x + w reicht (GUI-Pixel). */
    void streifen(String name, int x, int w, String color) {
        HudLayout.Strip m = strip.get(name);
        int links = x - m.rand();
        int rechts = x + w + m.rand();
        bild(name + ".l", links, color);
        int rest = rechts - links - 2 * m.cap();
        for (int s : strips) {
            while (rest >= s) {
                bild(name + ".m" + s, rechts - m.cap() - rest, color);
                rest -= s;
            }
        }
        bild(name + ".r", rechts - m.cap(), color);
    }

    /** Text ab x (Viertelpixel). Farbige Symbole behalten ihre Farbe. */
    void text(String font, String s, int x, String color) {
        zu(x - L.vorlauf);
        StringBuilder cur = new StringBuilder();
        String curColor = null;
        int adv = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            String col = L.colored(cp) ? WEISS : color;
            if (!col.equals(curColor) && !cur.isEmpty()) {
                emit(font, cur.toString(), curColor, adv);
                cur.setLength(0);
                adv = 0;
            }
            curColor = col;
            HudLayout.Zeichen z = L.zeichen(cp);
            int kern = i < s.length() ? L.kern(cp, s.codePointAt(i)) : 0;
            cur.appendCodePoint(cp);
            if (z.rest() + kern != 0) {
                cur.append(abstand(z.rest() + kern));
            }
            adv += z.breite() + kern;
        }
        if (!cur.isEmpty()) {
            emit(font, cur.toString(), curColor, adv);
        }
    }
}
