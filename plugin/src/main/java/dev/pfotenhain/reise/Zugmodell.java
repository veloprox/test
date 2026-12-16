package dev.pfotenhain.reise;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.pfotenhain.sprache.T;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/**
 * Der Zug aus {@code zug-modelle.json} (erzeugt von {@code tools/pack/zug.py}): Welche Modelle wo sitzen,
 * wie groß die Räder sind und wo Dampf und Rauch austreten. Alle Maße in Blöcken ab dem Sitzplatz der
 * Spielerin oder des Spielers im Wagen.
 *
 * @param sitz        so hoch über der Schiene liegt der Sitzplatz
 * @param vorn        so weit reicht der Zug vor den Sitzplatz (Puffer der Lok)
 * @param hinten      so weit reicht er dahinter (negativ, Puffer des Wagens)
 * @param teile       die Teile, die einfach mitfahren
 * @param achsen      die Achsen, die sich beim Fahren drehen
 * @param schornstein Oberkante des Schornsteins
 * @param zylinder    die Zylinder links und rechts, dort zischt beim Halten der Dampf heraus
 * @param fahrplan    wie der Zug einfährt, hält und wieder anfährt
 */
public record Zugmodell(double sitz, double vorn, double hinten, List<Teil> teile, List<Achse> achsen,
                        Punkt schornstein, List<Punkt> zylinder, Fahrplan fahrplan) {

    /** Ein Punkt im Zug ab dem Sitzplatz: nach links, nach oben und nach vorn (in Blöcken). */
    public record Punkt(double links, double oben, double vorn) {
    }

    /** Ein Modell (Item-Modell im Ressourcenpaket) und wo seine Mitte sitzt. */
    public record Teil(String modell, Punkt mitte) {
    }

    /** Eine Achse mit zwei Rädern; sie dreht sich um ihre Mitte, je nach Weg und Radius. */
    public record Achse(String modell, Punkt mitte, double radius) {
    }

    public Zugmodell {
        teile = List.copyOf(teile);
        achsen = List.copyOf(achsen);
        zylinder = List.copyOf(zylinder);
        if (teile.isEmpty() || sitz <= 0 || vorn <= 0 || hinten >= 0) {
            throw new IllegalArgumentException(T.t("zug-modelle.json beschreibt keinen ganzen Zug"));
        }
        for (Achse a : achsen) {
            if (a.radius() <= 0) throw new IllegalArgumentException(T.t("Ein Rad des Zugs hat keinen Radius: {0}", a.modell()));
        }
    }

    /** Alle Modelle, ohne doppelte (so prüft man, ob das Ressourcenpaket sie kennt). */
    public List<String> modelle() {
        List<String> out = new ArrayList<>();
        for (Teil t : teile) if (!out.contains(t.modell())) out.add(t.modell());
        for (Achse a : achsen) if (!out.contains(a.modell())) out.add(a.modell());
        return out;
    }

    /** Wo ein Item-Modell im Ressourcenpaket liegt: "pfotenhain:zug/wagen" → "assets/pfotenhain/items/zug/wagen.json". */
    public static String paketPfad(String modell) {
        int i = modell.indexOf(':');
        String namensraum = i < 0 ? "minecraft" : modell.substring(0, i);
        return "assets/" + namensraum + "/items/" + modell.substring(i + 1) + ".json";
    }

    /** Liest {@code zug-modelle.json}; ein kaputtes Dokument ergibt eine IllegalArgumentException. */
    public static Zugmodell laden(Reader r) {
        try {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            List<Teil> teile = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("teile")) {
                JsonObject t = e.getAsJsonObject();
                teile.add(new Teil(t.get("modell").getAsString(), punkt(t.getAsJsonArray("versatz"))));
            }
            List<Achse> achsen = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("achsen")) {
                JsonObject a = e.getAsJsonObject();
                achsen.add(new Achse(a.get("modell").getAsString(), punkt(a.getAsJsonArray("versatz")),
                        a.get("radius").getAsDouble()));
            }
            List<Punkt> zylinder = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("zylinder")) zylinder.add(punkt(e.getAsJsonArray()));
            JsonObject f = o.getAsJsonObject("fahrt");
            Fahrplan plan = new Fahrplan(f.get("strecke").getAsDouble(), f.get("tempo").getAsDouble(),
                    f.get("gleichmaessig").getAsInt(), f.get("auslauf").getAsDouble(), f.get("halt").getAsInt(),
                    f.get("anfahren").getAsDouble());
            return new Zugmodell(o.get("sitz_ueber_schiene").getAsDouble(), o.get("vorn").getAsDouble(),
                    o.get("hinten").getAsDouble(), teile, achsen, punkt(o.getAsJsonArray("schornstein")), zylinder, plan);
        } catch (JsonParseException | IllegalStateException | NullPointerException | UnsupportedOperationException
                 | ClassCastException | NumberFormatException e) {
            throw new IllegalArgumentException(T.t("zug-modelle.json ist nicht lesbar: {0}", e.getMessage()), e);
        }
    }

    private static Punkt punkt(JsonArray a) {
        if (a == null || a.size() != 3) throw new IllegalArgumentException(T.t("zug-modelle.json: Ein Punkt braucht drei Zahlen"));
        return new Punkt(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }
}
