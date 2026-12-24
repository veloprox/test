package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.sprache.T;

import java.util.List;

/**
 * Baut das HUD-Brettchen oben in der Mitte als Bossbar-Titel: ein helles Schild mit Wetterbild, großer
 * Uhrzeit und Tag, darunter ein Streifen in der Farbe des Himmels und ein gelbes Schildchen mit den
 * Eicheln. Gleicher Algorithmus wie tools/pack/brett.py (Setzer), der die Golden-Datei für den Test
 * schreibt.
 */
public final class BrettComposer {

    /**
     * Was das Brettchen zeigt.
     *
     * @param wetter  sonne, mond, regen, schnee oder wolke
     * @param zeit    "14:30" (nur Ziffern und Doppelpunkt)
     * @param ampm    "AM"/"PM" auf Englisch, sonst leer
     * @param tag     kleine Zeile hinter der Uhrzeit, etwa "Mi. 17. Dez."
     * @param eicheln Schildchen darunter, etwa Eichel-Symbol und "1.234"
     * @param phase   0 oder 1: der Doppelpunkt der Uhr blinkt (bei 1 ist er blass)
     * @param himmel  morgen, tag, abend oder nacht: Farbe des Streifens
     */
    public record Inhalt(String wetter, String zeit, String ampm, String tag, String eicheln, int phase,
                         String himmel) {
    }

    private final HudLayout L;
    private final HudLayout.Brett B;
    private final Stift s;

    public BrettComposer(HudLayout layout) {
        this.L = layout;
        this.B = layout.brett;
        if (B == null) {
            throw new IllegalStateException(T.t("hud-layout.json enthält kein Brettchen"));
        }
        this.s = new Stift(layout, B.font(), B.glyphs(), B.strips(), B.strip());
    }

    public HudLayout layout() {
        return L;
    }

    /** Breite des Schilds und Versatz des Inhalts, damit er mittig steht (gerundet auf das Raster). */
    int[] breite(Inhalt i) {
        int inhalt = B.links() + B.icon() + B.iconAbstand() + B.zeitBreite(i.zeit())
                + (i.ampm().isEmpty() ? 0 : B.ampmAbstand() + L.width(i.ampm()))
                + B.tagAbstand() + L.width(i.tag()) + B.rechts();
        int r = B.raster();
        int w = Math.max(B.min(), (inhalt + r - 1) / r * r);
        return new int[]{w, (w - inhalt) / 2};
    }

    public List<FrameComposer.Segment> compose(Inhalt i) {
        s.neu();
        int teil = L.teil;
        int[] b = breite(i);
        int w = b[0];
        s.streifen("brett_hinten", 0, w, B.himmel().getOrDefault(i.himmel(), L.color("ohne")));
        s.streifen("brett_vorn", 0, w, Stift.WEISS);
        int x = b[1] + B.links();
        s.bild("wetter." + i.wetter(), x, Stift.WEISS);
        x += B.icon() + B.iconAbstand();
        for (int k = 0; k < i.zeit().length(); k++) {
            char c = i.zeit().charAt(k);
            s.bild("ziffer." + c, x, farbe(c == ':' && i.phase() == 1 ? "blass" : "zeit"));
            x += B.ziffer(c);
        }
        x -= 1;
        if (!i.ampm().isEmpty()) {
            x += B.ampmAbstand();
            s.text(B.tag(), i.ampm(), x * teil, farbe("tag"));
            x += L.width(i.ampm());
        }
        x += B.tagAbstand();
        s.text(B.tag(), i.tag(), x * teil, farbe("tag"));
        int bw = L.width(i.eicheln()) + 2 * B.beutelRand();
        bw += (w - bw) & 1;
        int bx = (w - bw) / 2;
        s.streifen("beutel", bx, bw, Stift.WEISS);
        s.text(B.beutel(), i.eicheln(), bx * teil + (bw * teil - L.breite(i.eicheln())) / 2, farbe("eicheln"));
        s.zu(w * teil);
        return s.fertig();
    }

    /** Gesamtbreite in GUI-Pixeln nach dem letzten compose (gleich der Breite des Schilds). */
    public int pen() {
        return s.pen() / L.teil;
    }

    private String farbe(String key) {
        return B.farben().getOrDefault(key, "#5e4634");
    }
}
