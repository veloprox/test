package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.sprache.T;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Baut ein Bild der Dialogbox als Actionbar-Text: Holzrahmen, Namensschild, bis zu drei Textzeilen,
 * Weiter-Pfeil und Auswahlschild. Gleicher Algorithmus wie tools/pack/vorschau.py (Golden-Test).
 */
public final class FrameComposer {

    /** Ein Textstück in einer Schrift und Farbe. */
    public record Segment(String font, String text, String color) {
    }

    /** Was in einem Bild zu sehen ist. */
    public record Frame(String name, String nameColor, List<String> lines, List<String> choices, int selected,
                        Integer arrow) {
    }

    private final HudLayout L;
    private final List<Segment> segs = new ArrayList<>();
    private int pen;

    public FrameComposer(HudLayout layout) {
        this.L = layout;
    }

    public HudLayout layout() {
        return L;
    }

    public List<Segment> compose(Frame f) {
        segs.clear();
        pen = 0;
        int pieces = L.panelPieces.size();
        for (int i = 0; i < pieces; i++) {
            moveTo(i * (L.panelWidth / pieces));
            hud(L.panelPieces.get(i), "#ffffff");
        }
        int end = pen;
        if (f.name() != null && !f.name().isEmpty()) {
            int w = L.width(f.name()) + 2 * L.platePad;
            stripRow("plate", L.plateX, w, f.nameColor() == null ? "#e07b39" : f.nameColor());
            moveTo(L.plateX + L.platePad);
            text(L.nameFont, f.name(), L.color("name"));
        }
        List<String> lines = f.lines() == null ? List.of() : f.lines();
        for (int i = 0; i < Math.min(lines.size(), L.lines); i++) {
            moveTo(L.textX);
            text(L.lineFonts.get(i), lines.get(i), L.color("text"));
        }
        if (f.arrow() != null) {
            moveTo(L.arrowX);
            hud(L.arrowFrames.get(f.arrow()), "#ffffff");
        }
        List<String> choices = f.choices();
        if (choices != null && !choices.isEmpty()) {
            int n = Math.min(choices.size(), L.choiceMax);
            int cursorW = L.advance(L.cursor.codePointAt(0)) + L.cursorGap;
            int maxW = 0;
            for (int j = 0; j < n; j++) {
                maxW = Math.max(maxW, L.width(choices.get(j)));
            }
            int w = L.choicePadLeft + cursorW + maxW + L.choicePadRight;
            int x = L.choiceRight - w;
            stripRow("choice" + n, x, w, "#ffffff");
            for (int j = 0; j < n; j++) {
                String font = L.choiceFonts.get(n - 1 - j);
                if (j == f.selected()) {
                    moveTo(x + L.choicePadLeft);
                    text(font, L.cursor, L.color("choice_selected"));
                    moveTo(x + L.choicePadLeft + cursorW);
                    text(font, choices.get(j), L.color("choice_selected"));
                } else {
                    moveTo(x + L.choicePadLeft + cursorW);
                    text(font, choices.get(j), L.color("choice"));
                }
            }
        }
        moveTo(end);
        return List.copyOf(segs);
    }

    /** Gesamtbreite (muss der Breite des Rahmens entsprechen, damit er mittig steht). */
    public int pen() {
        return pen;
    }

    private void emit(String font, String text, String color, int adv) {
        segs.add(new Segment(font, text, color));
        pen += adv;
    }

    private void moveTo(int x) {
        int d = x - pen;
        if (d == 0) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        int rest = d;
        // größte Leerzeichen-Glyphen zuerst (gleiches Vorzeichen wie d)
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
        emit(L.hudFont, sb.toString(), "#ffffff", d);
    }

    private void hud(String key, String color) {
        HudLayout.Glyph g = L.glyph(key);
        emit(L.hudFont, g.ch(), color, g.advance());
    }

    private void stripRow(String prefix, int x, int width, String color) {
        moveTo(x);
        hud(prefix + ".l", color);
        moveTo(x + L.cap);
        int rest = width - 2 * L.cap;
        for (int s : L.strips) {
            while (rest >= s) {
                hud(prefix + ".m" + s, color);
                rest -= s;
                moveTo(x + width - L.cap - rest);
            }
        }
        moveTo(x + width - L.cap);
        hud(prefix + ".r", color);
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

    /** Segmente → Adventure-Komponente ohne Schatten und Formatierung. */
    public static Component toComponent(List<Segment> segments) {
        TextComponent.Builder root = Component.text()
                .shadowColor(ShadowColor.none())
                .decoration(TextDecoration.ITALIC, false)
                .decoration(TextDecoration.BOLD, false);
        for (Segment s : segments) {
            root.append(Component.text(s.text())
                    .font(Key.key(s.font()))
                    .color(TextColor.fromHexString(s.color()))
                    .shadowColor(ShadowColor.none()));
        }
        return root.build();
    }
}
