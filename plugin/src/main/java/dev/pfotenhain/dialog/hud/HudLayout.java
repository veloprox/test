package dev.pfotenhain.dialog.hud;

import dev.pfotenhain.sprache.T;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Maße und Glyphen von Dialogbox und Brettchen aus hud-layout.json (erzeugt von tools/pack/hud.py).
 * Die Breiten stimmen exakt mit dem überein, was der Java-Client für die Bitmap-Schrift berechnet.
 *
 * <p>Zeichenbreiten zählen in Viertelpixeln ({@link #breite}), alles andere in GUI-Pixeln.
 */
public final class HudLayout {

    /** Datei im Ressourcenpaket mit der Prüfsumme des Layouts, zu dem seine Schriften gehören. */
    public static final String STAND_IM_PAKET = "assets/pfotenhain/hud-stand.txt";

    /** Bildstück: Zeichen, Vorschub im Spiel und Breite in GUI-Pixeln. */
    public record Glyph(String ch, int advance, int width) {
    }

    /** Textzeichen: Breite und was nach der Glyphe noch nachzurücken ist, beides in Viertelpixeln. */
    record Zeichen(int breite, int rest) {
    }

    /** Element aus zwei Enden (je cap breit) und Streifen; rand: so weit ragt das Bild seitlich heraus. */
    record Strip(int cap, int rand) {
    }

    /** Ein Stück der Sprechblase und seine linke Kante. */
    record Stueck(String key, int x) {
    }

    /** Prüfsumme des Layouts; im passenden Ressourcenpaket steht dieselbe in {@link #STAND_IM_PAKET}. */
    private final String stand;
    /** So viele Teile hat ein GUI-Pixel in den Breitenangaben. */
    final int teil;
    /** So viele Teile weit rechts beginnt die Tinte in ihrer Zelle. */
    final int vorlauf;
    final String hudFont;
    final List<String> lineFonts;
    final String nameFont;
    final List<String> choiceFonts;
    final TreeMap<Integer, String> spaces = new TreeMap<>();
    private final Map<Integer, Zeichen> zeichen = new HashMap<>();
    private final Map<Long, Integer> kern = new HashMap<>();
    private final Set<Integer> colored = new HashSet<>();
    private final Map<String, String> icons = new HashMap<>();
    final Map<String, Glyph> glyphs;
    final List<Integer> strips;
    final Map<String, Strip> strip;
    final int panelWidth;
    final List<Stueck> panelBack;
    final List<Stueck> panelFront;
    final int textX;
    final int textWidth;
    final int lines;
    final int plateX;
    final int platePad;
    final int arrowX;
    final List<String> arrowFrames;
    final int choiceRight;
    final int choiceMax;
    final int choiceMin;
    final int choicePadLeft;
    final int choicePadRight;
    final int choiceBand;
    final int choicePointer;
    final int choiceStep;
    private final Map<String, String> colors;
    /** Namensschild und Felder im Titel eines Menüs (Abschnitt "menue"). */
    final Menue menue;
    /** Das Brettchen oben in der Mitte (Abschnitt "brett"); null, wenn das Layout keins hat. */
    final Brett brett;

    /**
     * Maße des Namensschilds im Menütitel: Schriften, linke Kante ab dem Beginn der Titelzeile, größte Breite,
     * Rand links und rechts vom Text (bei langen Titeln der enge) und die Farbe für Menüs ohne Figur. Dazu die
     * Felder: ihre Glyphen je Reihe, die linke Kante des ersten, die Breite einer Kachel und wie viel Prozent
     * von der hellen Farbe der Tafel in Rand und Fläche der Kachel kommen.
     */
    record Menue(String schild, String text, int x, int max, int pad, int padEng, String farbe,
                 Map<String, Glyph> glyphs, int feldX, int kachel, String creme, int hellRand, int hellFlaeche) {

        static Menue aus(JsonObject m) {
            JsonObject f = m.getAsJsonObject("fonts");
            JsonObject h = m.getAsJsonObject("hell");
            return new Menue(f.get("schild").getAsString(), f.get("text").getAsString(), m.get("x").getAsInt(),
                    m.get("max").getAsInt(), m.get("pad").getAsInt(), m.get("pad_eng").getAsInt(), m.get("farbe").getAsString(),
                    glyphen(m.getAsJsonObject("glyphs")), m.get("feld_x").getAsInt(), m.get("kachel").getAsInt(),
                    m.get("creme").getAsString(), h.get("rand").getAsInt(), h.get("flaeche").getAsInt());
        }
    }

    /**
     * Maße und Glyphen des HUD-Brettchens (tools/pack/brett.py): Schriften, Bildstücke, Breiten der
     * großen Ziffern, Abstände, Raster der Breite und Farben.
     */
    record Brett(String font, String tag, String beutel, Map<String, Glyph> glyphs, List<Integer> strips,
                 Map<String, Strip> strip, Map<Integer, Integer> ziffern, int icon, int links, int iconAbstand,
                 int ampmAbstand, int tagAbstand, int rechts, int beutelRand, int raster, int min,
                 Map<String, String> himmel, Map<String, String> farben) {

        static Brett aus(JsonObject b) {
            JsonObject f = b.getAsJsonObject("fonts");
            JsonObject a = b.getAsJsonObject("abstand");
            Map<Integer, Integer> ziffern = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : b.getAsJsonObject("ziffern").entrySet()) {
                ziffern.put(e.getKey().codePointAt(0), e.getValue().getAsInt());
            }
            return new Brett(f.get("brett").getAsString(), f.get("tag").getAsString(), f.get("beutel").getAsString(),
                    glyphen(b.getAsJsonObject("glyphs")), streifen(b.getAsJsonArray("strips")),
                    enden(b.getAsJsonObject("strip")), Map.copyOf(ziffern), b.get("icon").getAsInt(),
                    a.get("links").getAsInt(), a.get("icon").getAsInt(), a.get("ampm").getAsInt(),
                    a.get("tag").getAsInt(), a.get("rechts").getAsInt(), a.get("beutel").getAsInt(),
                    b.get("raster").getAsInt(), b.get("min").getAsInt(), texte(b.getAsJsonObject("himmel")),
                    texte(b.getAsJsonObject("farben")));
        }

        /** Vorschub einer großen Ziffer; nur Ziffern und Doppelpunkt gibt es dort. */
        int ziffer(int cp) {
            Integer w = ziffern.get(cp);
            if (w == null) {
                throw new IllegalArgumentException(T.t("Zeichen fehlt in der großen Schrift: {0}", Character.toString(cp)));
            }
            return w;
        }

        /** Breite der großen Uhrzeit (ohne den Abstand hinter der letzten Ziffer). */
        int zeitBreite(String zeit) {
            return zeit.codePoints().map(this::ziffer).sum() - 1;
        }
    }

    private HudLayout(JsonObject o, String stand) {
        this.stand = stand;
        teil = o.get("teil").getAsInt();
        vorlauf = o.get("vorlauf").getAsInt();
        JsonObject fonts = o.getAsJsonObject("fonts");
        hudFont = fonts.get("hud").getAsString();
        lineFonts = strings(fonts.getAsJsonArray("lines"));
        nameFont = fonts.get("name").getAsString();
        choiceFonts = strings(fonts.getAsJsonArray("choices"));
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("spaces").entrySet()) {
            spaces.put(Integer.parseInt(e.getKey()), e.getValue().getAsString());
        }
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("advances").entrySet()) {
            JsonArray a = e.getValue().getAsJsonArray();
            zeichen.put(e.getKey().codePointAt(0), new Zeichen(a.get(0).getAsInt(), a.get(1).getAsInt()));
        }
        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("kern").entrySet()) {
            int links = e.getKey().codePointAt(0);
            for (Map.Entry<String, JsonElement> w : e.getValue().getAsJsonObject().entrySet()) {
                int wert = Integer.parseInt(w.getKey());
                w.getValue().getAsString().codePoints().forEach(rechts -> kern.put(paar(links, rechts), wert));
            }
        }
        for (JsonElement e : o.getAsJsonArray("colored")) {
            colored.add(e.getAsString().codePointAt(0));
        }
        icons.putAll(texte(o.getAsJsonObject("icons")));
        glyphs = glyphen(o.getAsJsonObject("glyphs"));
        strips = streifen(o.getAsJsonArray("strips"));
        strip = enden(o.getAsJsonObject("strip"));
        JsonObject panel = o.getAsJsonObject("panel");
        panelWidth = panel.get("width").getAsInt();
        panelBack = stuecke(panel.getAsJsonArray("back"));
        panelFront = stuecke(panel.getAsJsonArray("front"));
        JsonObject text = o.getAsJsonObject("text");
        textX = text.get("x").getAsInt();
        textWidth = text.get("width").getAsInt();
        lines = text.get("lines").getAsInt();
        JsonObject plate = o.getAsJsonObject("plate");
        plateX = plate.get("x").getAsInt();
        platePad = plate.get("pad").getAsInt();
        JsonObject arrow = o.getAsJsonObject("arrow");
        arrowX = arrow.get("x").getAsInt();
        arrowFrames = strings(arrow.getAsJsonArray("frames"));
        JsonObject c = o.getAsJsonObject("choices");
        choiceRight = c.get("right").getAsInt();
        choiceMax = c.get("max").getAsInt();
        choiceMin = c.get("min").getAsInt();
        choicePadLeft = c.get("pad_left").getAsInt();
        choicePadRight = c.get("pad_right").getAsInt();
        choiceBand = c.get("band").getAsInt();
        choicePointer = c.get("pointer").getAsInt();
        choiceStep = c.get("step").getAsInt();
        colors = texte(o.getAsJsonObject("colors"));
        menue = Menue.aus(o.getAsJsonObject("menue"));
        brett = o.has("brett") ? Brett.aus(o.getAsJsonObject("brett")) : null;
    }

    /** Gibt es das Brettchen in diesem Layout (also im Paket, aus dem es stammt)? */
    public boolean hatBrett() {
        return brett != null;
    }

    public static HudLayout load(InputStream in) throws IOException {
        if (in == null) {
            throw new IOException(T.t("hud-layout.json fehlt im Plugin"));
        }
        byte[] inhalt = in.readAllBytes();
        try {
            String stand = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(inhalt));
            return new HudLayout(JsonParser.parseString(new String(inhalt, StandardCharsets.UTF_8)).getAsJsonObject(), stand);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Gehört das Ressourcenpaket zu diesem Layout? In einem anderen Stand stehen hinter denselben Zeichen andere
     * Bilder: Dialogbox, Menütitel und Brettchen wären ein Durcheinander.
     *
     * @param imPaket Inhalt von {@link #STAND_IM_PAKET}, null, wenn es die Datei dort nicht gibt
     */
    public boolean passtZu(String imPaket) {
        return imPaket != null && imPaket.strip().equalsIgnoreCase(stand);
    }

    // ---- Lesen ----------------------------------------------------------------------------------

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(e -> out.add(e.getAsString()));
        return out;
    }

    private static Map<String, String> texte(JsonObject o) {
        Map<String, String> out = new HashMap<>();
        o.entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
        return out;
    }

    private static Map<String, Glyph> glyphen(JsonObject o) {
        Map<String, Glyph> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            JsonObject g = e.getValue().getAsJsonObject();
            out.put(e.getKey(), new Glyph(g.get("char").getAsString(), g.get("adv").getAsInt(), g.get("width").getAsInt()));
        }
        return out;
    }

    /** Streifenbreiten, die größte zuerst. */
    private static List<Integer> streifen(JsonArray a) {
        List<Integer> out = new ArrayList<>();
        a.forEach(e -> out.add(e.getAsInt()));
        out.sort(Collections.reverseOrder());
        return List.copyOf(out);
    }

    private static Map<String, Strip> enden(JsonObject o) {
        Map<String, Strip> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            JsonObject s = e.getValue().getAsJsonObject();
            out.put(e.getKey(), new Strip(s.get("cap").getAsInt(), s.get("rand").getAsInt()));
        }
        return out;
    }

    private static List<Stueck> stuecke(JsonArray a) {
        List<Stueck> out = new ArrayList<>();
        a.forEach(e -> out.add(new Stueck(e.getAsJsonArray().get(0).getAsString(), e.getAsJsonArray().get(1).getAsInt())));
        return List.copyOf(out);
    }

    // ---- Zeichen und Breiten --------------------------------------------------------------------

    private static long paar(int links, int rechts) {
        return (long) links << 32 | rechts;
    }

    /** Maße eines Zeichens der Textschrift; unbekannte Zeichen zählen wie '?'. */
    Zeichen zeichen(int codePoint) {
        Zeichen z = zeichen.get(codePoint);
        return z != null ? z : zeichen.get((int) '?');
    }

    /** Unterschneidung zweier aufeinanderfolgender Zeichen in Viertelpixeln (meist 0 oder negativ). */
    int kern(int links, int rechts) {
        return kern.getOrDefault(paar(links, rechts), 0);
    }

    public boolean supports(int codePoint) {
        return zeichen.containsKey(codePoint);
    }

    /** Breite eines Textes in Viertelpixeln, mit Unterschneidung. */
    int breite(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            w += zeichen(cp).breite() + (i < s.length() ? kern(cp, s.codePointAt(i)) : 0);
        }
        return w;
    }

    /** Breite eines Textes in ganzen GUI-Pixeln, aufgerundet. */
    public int width(String s) {
        return (breite(s) + teil - 1) / teil;
    }

    public boolean colored(int codePoint) {
        return colored.contains(codePoint);
    }

    /** Icon-Zeichen nach Name (eichel, herz, stern …) oder null. */
    public String icon(String name) {
        return icons.get(name);
    }

    public Map<String, String> icons() {
        return icons;
    }

    public int textWidth() {
        return textWidth;
    }

    public int lines() {
        return lines;
    }

    public int choiceMax() {
        return choiceMax;
    }

    public String color(String key) {
        return colors.getOrDefault(key, "#ffffff");
    }
}
