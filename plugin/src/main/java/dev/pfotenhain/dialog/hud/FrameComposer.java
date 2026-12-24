package dev.pfotenhain.dialog.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.List;

/**
 * Baut ein Bild der Dialogbox als Actionbar-Text: Sprechblase mit einem Streifen in der Farbe der
 * Figur, Namensschild, bis zu drei Textzeilen, Weiter-Pfeil und Antworten mit Markierung. Gleicher
 * Algorithmus wie tools/pack/setzer.py (Golden-Test).
 */
public final class FrameComposer {

    /** Ein Textstück in einer Schrift und Farbe. */
    public record Segment(String font, String text, String color) {
    }

    /**
     * Was in einem Bild zu sehen ist.
     *
     * @param arrow Phase der Bewegung (0 oder 1) für den Weiter-Pfeil, bei Antworten für den Zeiger;
     *              null: noch kein Pfeil
     */
    public record Frame(String name, String nameColor, List<String> lines, List<String> choices, int selected,
                        Integer arrow) {
    }

    private final HudLayout L;
    private final Stift s;

    public FrameComposer(HudLayout layout) {
        this.L = layout;
        this.s = new Stift(layout, layout.hudFont, layout.glyphs, layout.strips, layout.strip);
    }

    public HudLayout layout() {
        return L;
    }

    public List<Segment> compose(Frame f) {
        s.neu();
        int teil = L.teil;
        String farbe = f.nameColor() == null ? L.color("ohne") : f.nameColor();
        for (HudLayout.Stueck t : L.panelBack) {
            s.bild(t.key(), t.x(), farbe);
        }
        for (HudLayout.Stueck t : L.panelFront) {
            s.bild(t.key(), t.x(), Stift.WEISS);
        }
        if (f.name() != null && !f.name().isEmpty()) {
            int w = L.width(f.name()) + 2 * L.platePad;
            s.streifen("schild_rand", L.plateX, w, Stift.WEISS);
            s.streifen("schild", L.plateX, w, farbe);
            s.text(L.nameFont, f.name(), L.plateX * teil + (w * teil - L.breite(f.name())) / 2, namensfarbe(farbe));
        }
        List<String> lines = f.lines() == null ? List.of() : f.lines();
        for (int i = 0; i < Math.min(lines.size(), L.lines); i++) {
            s.text(L.lineFonts.get(i), lines.get(i), L.textX * teil, L.color("text"));
        }
        List<String> choices = f.choices();
        if (choices != null && !choices.isEmpty()) {
            antworten(choices.subList(0, Math.min(choices.size(), L.choiceMax)), f.selected(), farbe,
                    f.arrow() != null && f.arrow() == 1);
        } else if (f.arrow() != null) {
            s.bild(L.arrowFrames.get(f.arrow()), L.arrowX, kraeftig(farbe));
        }
        s.zu(L.panelWidth * teil);
        return s.fertig();
    }

    private void antworten(List<String> choices, int selected, String farbe, boolean schritt) {
        int n = choices.size();
        int breit = 0;
        for (String c : choices) {
            breit = Math.max(breit, L.width(c));
        }
        int w = Math.max(L.choiceMin, L.choicePadLeft + breit + L.choicePadRight);
        int x = L.choiceRight - w;
        s.streifen("antwort" + n + "_hinten", x, w, farbe);
        s.streifen("antwort" + n + "_vorn", x, w, Stift.WEISS);
        if (selected >= 0 && selected < n) {
            int k = n - selected;
            s.streifen("band" + k, x + L.choiceBand, w - 2 * L.choiceBand, Stift.WEISS);
            s.bild("zeiger" + k, x + L.choicePointer + (schritt ? L.choiceStep : 0), Stift.WEISS);
        }
        for (int j = 0; j < n; j++) {
            s.text(L.choiceFonts.get(n - 1 - j), choices.get(j), (x + L.choicePadLeft) * L.teil,
                    L.color(j == selected ? "choice_selected" : "choice"));
        }
    }

    /** Gesamtbreite in GUI-Pixeln (muss der Breite der Blase entsprechen, damit sie mittig steht). */
    public int pen() {
        return s.pen() / L.teil;
    }

    /** Schriftfarbe für ein Namensschild: weiß, auf hellen Farben ein sehr dunkler Ton derselben Farbe. */
    static String namensfarbe(String schild) {
        int[] c = rgb(schild);
        if (helligkeit(c) < 168000) {
            return Stift.WEISS;
        }
        return hex(c[0] * 38 / 100, c[1] * 34 / 100, c[2] * 34 / 100);
    }

    /** Helle Farben etwas dunkler, damit der Pfeil auf der hellen Blase gut zu sehen ist. */
    static String kraeftig(String farbe) {
        int[] c = rgb(farbe);
        int hell = helligkeit(c);
        if (hell <= 145000) {
            return farbe;
        }
        return hex(c[0] * 145000 / hell, c[1] * 145000 / hell, c[2] * 145000 / hell);
    }

    private static int[] rgb(String farbe) {
        int v = Integer.parseInt(farbe.substring(1), 16);
        return new int[]{v >> 16 & 255, v >> 8 & 255, v & 255};
    }

    private static int helligkeit(int[] c) {
        return 299 * c[0] + 587 * c[1] + 114 * c[2];
    }

    private static String hex(int r, int g, int b) {
        return String.format("#%02x%02x%02x", r, g, b);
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
