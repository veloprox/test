package dev.pfotenhain.natur;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.pfotenhain.sprache.T;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Das 3D-Modell eines Tiers aus {@code kreatur-modelle.json} (erzeugt von {@code tools/pack/kreaturen.py}).
 * Der Ankerpunkt des Modells ist die Position der Anzeige: bei Insekten Bauch oder Füße, bei Fischen die
 * Mitte.
 *
 * @param id         das Tier (wie in kreaturen.yml)
 * @param ansicht    "oben" (liegt flach), "seite" oder "vorn" (steht aufrecht)
 * @param bewegung   wie es sich bewegt (flattern, krabbeln, schwimmen, …)
 * @param groesse    größte Ausdehnung in der Welt in Blöcken (Insekten; bei Fischen 0)
 * @param vorne      so viele Grad um die Hochachse drehen, damit der Kopf nach +z zeigt
 * @param laenge     Länge des Modells in Kopfrichtung (Pixel)
 * @param ausdehnung größte Ausdehnung des Modells (Pixel)
 * @param hoehe      so hoch reicht das Modell über den Ankerpunkt (Pixel)
 * @param fassungen  die Bewegungsbilder (flug, rast, schwimmt, ruhe, zappelt, glimmt), die erste ist der Standard
 */
public record Kreaturmodell(String id, String ansicht, String bewegung, double groesse, int vorne, double laenge,
                            double ausdehnung, double hoehe, List<String> fassungen) {

    /** So groß wird ein Fisch höchstens und mindestens (Blöcke), sonst wäre der Manta riesig und der Neonsalmler unsichtbar. */
    public static final double FISCH_MIN = 0.18;
    public static final double FISCH_MAX = 2.2;

    public Kreaturmodell {
        fassungen = List.copyOf(fassungen);
        if (fassungen.isEmpty() || laenge <= 0 || ausdehnung <= 0) {
            throw new IllegalArgumentException(T.t("kreatur-modelle.json: {0} hat kein ganzes Modell", id));
        }
    }

    /** Das Item-Modell einer Fassung; fehlt die gewünschte, nimmt es die erste passende aus der Liste, sonst den Standard. */
    public String modell(String... wunsch) {
        for (String w : wunsch) {
            if (fassungen.contains(w)) return "kreatur/" + id + "_" + w;
        }
        return "kreatur/" + id + "_" + fassungen.get(0);
    }

    /** Die Fassung, die {@link #modell} wählen würde. */
    public String fassung(String... wunsch) {
        for (String w : wunsch) {
            if (fassungen.contains(w)) return w;
        }
        return fassungen.get(0);
    }

    /** Skalierung für ein Insekt: so groß, wie es in der Welt sein soll. */
    public float skalierung() {
        return (float) (groesse * 16 / ausdehnung);
    }

    /** Skalierung für einen Fisch dieser Länge in Zentimetern (1 m = 1 Block, gedeckelt). */
    public float skalierung(int cm) {
        double laengeInBloecken = Math.max(FISCH_MIN, Math.min(FISCH_MAX, cm / 100.0));
        return (float) (laengeInBloecken * 16 / laenge);
    }

    /** Liegt das Modell flach (von oben gezeichnet)? */
    public boolean flach() {
        return "oben".equals(ansicht);
    }

    /** Liest {@code kreatur-modelle.json}; ein kaputtes Dokument ergibt eine IllegalArgumentException. */
    public static Map<String, Kreaturmodell> laden(Reader r) {
        try {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            Map<String, Kreaturmodell> out = new TreeMap<>();
            for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                JsonObject k = e.getValue().getAsJsonObject();
                List<String> fassungen = new ArrayList<>();
                for (JsonElement f : k.getAsJsonArray("fassungen")) fassungen.add(f.getAsString());
                out.put(e.getKey(), new Kreaturmodell(e.getKey(), k.get("ansicht").getAsString(),
                        k.get("bewegung").getAsString(), k.get("groesse").getAsDouble(), k.get("vorne").getAsInt(),
                        k.get("laenge").getAsDouble(), k.get("ausdehnung").getAsDouble(), k.get("hoehe").getAsDouble(),
                        fassungen));
            }
            if (out.isEmpty()) throw new IllegalArgumentException(T.t("kreatur-modelle.json ist leer"));
            return out;
        } catch (JsonParseException | IllegalStateException | NullPointerException | UnsupportedOperationException
                 | ClassCastException | NumberFormatException e) {
            throw new IllegalArgumentException(T.t("kreatur-modelle.json ist nicht lesbar: {0}", e.getMessage()), e);
        }
    }

    /** Wo die Item-Definition einer Fassung im Ressourcenpaket liegt. */
    public static String paketPfad(String modell) {
        return "assets/pfotenhain/items/" + modell + ".json";
    }
}
