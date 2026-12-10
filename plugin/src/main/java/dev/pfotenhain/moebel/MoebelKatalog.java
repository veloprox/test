package dev.pfotenhain.moebel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.pfotenhain.item.Genus;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Alle Möbel: Namen, Preise und Sets aus moebel.yml, Größe, Sitze, Ablagen und Licht aus
 * moebel-modelle.json (die schreibt {@code python -m tools.pack.build} aus den Modellen).
 */
public final class MoebelKatalog {

    /**
     * Ein Set aus moebel.yml (Kirschgarten, Waldhütte …).
     *
     * @param laden ID des Ladens, in dem es das Set gibt (z. B. "wilma"), leer = Momos Möbelecke
     */
    public record Moebelset(String id, String name, String text, String laden) {
        public Moebelset {
            laden = laden == null ? "" : laden.trim();
        }

        /** Gibt es das Set in Momos Möbelecke? */
        public boolean beiMomo() {
            return laden.isEmpty();
        }
    }

    private final Map<String, Moebel> moebel = new LinkedHashMap<>();
    private final Map<String, Moebelset> sets = new LinkedHashMap<>();
    private final List<String> buecher = new ArrayList<>();
    private final List<String> funde = new ArrayList<>();

    private MoebelKatalog() {
    }

    public static MoebelKatalog leer() {
        return new MoebelKatalog();
    }

    /**
     * @param yml     moebel.yml
     * @param modelle moebel-modelle.json (aus dem Plugin)
     */
    public static MoebelKatalog laden(YamlConfiguration yml, Reader modelle, List<String> probleme) {
        MoebelKatalog k = new MoebelKatalog();
        JsonObject daten;
        try {
            daten = JsonParser.parseReader(modelle).getAsJsonObject().getAsJsonObject("moebel");
        } catch (JsonParseException | IllegalStateException | NullPointerException e) {
            probleme.add("moebel-modelle.json ist kaputt: " + e.getMessage());
            return k;
        }
        if (daten == null) {
            probleme.add("moebel-modelle.json: der Abschnitt moebel fehlt");
            return k;
        }
        ConfigurationSection s = yml.getConfigurationSection("sets");
        if (s != null) {
            for (String id : s.getKeys(false)) {
                k.sets.put(id, new Moebelset(id, s.getString(id + ".name", id), s.getString(id + ".text", ""),
                        s.getString(id + ".laden", "")));
            }
        }
        ConfigurationSection m = yml.getConfigurationSection("moebel");
        java.util.Set<Integer> nummern = new HashSet<>();
        List<Moebel> liste = new ArrayList<>();
        if (m != null) {
            for (String id : m.getKeys(false)) {
                ConfigurationSection c = m.getConfigurationSection(id);
                if (c == null) continue;
                JsonObject modell = daten.has(id) && daten.get(id).isJsonObject() ? daten.getAsJsonObject(id) : null;
                if (modell == null) {
                    probleme.add(id + ": kein Modell (neue Möbel brauchen ein Modell in tools/pack/moebel.py)");
                    continue;
                }
                int nr = c.getInt("nr", -1);
                if (nr <= 0 || !nummern.add(nr)) {
                    probleme.add(id + ": nr fehlt oder ist doppelt");
                    continue;
                }
                int preis = c.getInt("preis", 0);
                if (preis <= 0) probleme.add(id + ": preis fehlt");
                String set = c.getString("set", "");
                if (!k.sets.containsKey(set)) probleme.add(id + ": unbekanntes Set \"" + set + "\"");
                Optional<Moebel.Aktion> aktion = Moebel.Aktion.von(c.getString("aktion"));
                if (aktion.isEmpty()) probleme.add(id + ": unbekannte aktion \"" + c.getString("aktion") + "\"");
                try {
                    liste.add(modell(id, nr, c.getString("name", id), Genus.of(c.getString("genus")), set,
                            Math.max(1, preis), c.getString("text", ""), aktion.orElse(Moebel.Aktion.KEINE), modell));
                } catch (RuntimeException e) {
                    probleme.add(id + ": Modelldaten passen nicht: " + e.getMessage());
                }
            }
        }
        for (String id : daten.keySet()) {
            if (m == null || !m.isConfigurationSection(id)) probleme.add(id + ": Modell ohne Eintrag in moebel.yml");
        }
        liste.sort(Comparator.comparingInt(Moebel::nr));
        for (Moebel x : liste) {
            String fehler = pruefen(x);
            if (fehler != null) probleme.add(x.id() + ": " + fehler);
            else k.moebel.put(x.id(), x);
        }
        k.buecher.addAll(yml.getStringList("buecher").stream().filter(b -> !b.isBlank()).toList());
        k.funde.addAll(yml.getStringList("mikroskop").stream().filter(b -> !b.isBlank()).toList());
        return k;
    }

    private static Moebel modell(String id, int nr, String name, Genus genus, String set, int preis, String text,
                                 Moebel.Aktion aktion, JsonObject o) {
        Moebel.Typ typ = Moebel.Typ.von(o.get("typ").getAsString())
                .orElseThrow(() -> new IllegalArgumentException("unbekannter typ " + o.get("typ")));
        List<Moebel.Zelle> zellen = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("zellen")) {
            JsonObject z = e.getAsJsonObject();
            JsonArray box = z.getAsJsonArray("box");
            zellen.add(new Moebel.Zelle(pos(z.getAsJsonArray("pos")), z.get("fest").getAsBoolean(),
                    new Moebel.Box(box.get(0).getAsDouble(), box.get(1).getAsDouble(), box.get(2).getAsDouble(),
                            box.get(3).getAsDouble(), box.get(4).getAsDouble(), box.get(5).getAsDouble()),
                    z.has("licht") ? z.get("licht").getAsInt() : 0, texte(z.getAsJsonArray("traeger")),
                    texte(z.getAsJsonArray("traeger_aus"))));
        }
        List<Moebel.Punkt> sitze = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("sitze")) {
            JsonArray a = e.getAsJsonArray();
            sitze.add(new Moebel.Punkt(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()));
        }
        List<Raster.Pos> ablage = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("ablage")) ablage.add(pos(e.getAsJsonArray()));
        String modell = o.get("modell").getAsString();
        String aus = o.has("modell_aus") ? o.get("modell_aus").getAsString() : modell;
        return new Moebel(id, nr, name, genus, set, preis, text, aktion, typ, zellen, sitze, ablage,
                o.has("licht") ? o.get("licht").getAsInt() : 0, modell, aus);
    }

    private static Raster.Pos pos(JsonArray a) {
        return new Raster.Pos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    private static List<String> texte(JsonArray a) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : a) out.add(e.getAsString());
        return out;
    }

    /** Die Regeln, auf die sich das Aufstellen verlässt. @return Fehlertext oder null */
    static String pruefen(Moebel m) {
        if (m.zellen().stream().noneMatch(z -> z.pos().equals(new Raster.Pos(0, 0, 0)))) return "der Ankerblock fehlt";
        if (m.zellen().stream().map(Moebel.Zelle::pos).distinct().count() != m.zellen().size()) return "doppelte Zellen";
        if ((m.typ() == Moebel.Typ.KLEIN || m.typ() == Moebel.Typ.DECKE) && m.zellen().size() != 1) {
            return m.typ().id() + " braucht genau eine Zelle";
        }
        if (m.typ() == Moebel.Typ.TEPPICH && m.zellen().stream().anyMatch(z -> z.pos().y() != 0 || z.fest())) {
            return "Teppiche liegen flach und ohne Barriere";
        }
        if (m.typ() != Moebel.Typ.BODEN && m.zellen().stream().anyMatch(Moebel.Zelle::fest)) {
            return "nur Bodenmöbel bekommen Barrieren";
        }
        if (m.zellen().stream().anyMatch(z -> Math.abs(z.pos().x()) > 1 || Math.abs(z.pos().z()) > 1
                || z.pos().y() < 0 || z.pos().y() > 2)) {
            return "eine Zelle liegt zu weit vom Anker";
        }
        for (Raster.Pos a : m.ablage()) {
            if (m.zellen().stream().noneMatch(z -> z.pos().equals(a))) return "Ablage " + a + " gehört nicht zum Möbel";
            if (m.zellen().stream().anyMatch(z -> z.pos().equals(a.oben()))) return "über der Ablage " + a + " ist kein Platz";
        }
        if (m.lampe() != m.lichtZelle().isPresent()) return "Lampe ohne Lichtzelle (oder umgekehrt)";
        if (m.licht() < 0 || m.licht() > 15) return "Lichtstärke außerhalb 0 bis 15";
        if (m.zellen().stream().filter(z -> z.licht() > 0).count() > 1) return "mehr als eine Lichtzelle";
        return null;
    }

    public Optional<Moebel> moebel(String id) {
        return Optional.ofNullable(moebel.get(id));
    }

    /**
     * Passt das als Lieblingsmöbel in die Ecke eines Nachbarhäuschens? Ein Block Grundfläche, höchstens
     * zwei hoch, nichts an Wand oder Decke; ein Sockel nur unter Kleinem, und er hat oben eine Ablage.
     *
     * @param sockel worauf es steht, oder null
     * @return was nicht passt (leer: alles gut)
     */
    public List<String> alsLieblingsmoebel(String id, String sockel) {
        List<String> fehler = new ArrayList<>();
        Moebel m = moebel.get(id);
        if (m == null) {
            fehler.add(id + " gibt es nicht in moebel.yml");
            return fehler;
        }
        if (m.typ() != Moebel.Typ.BODEN && m.typ() != Moebel.Typ.KLEIN) fehler.add(id + " steht nicht auf dem Boden");
        if (m.zellen().stream().anyMatch(z -> z.pos().x() != 0 || z.pos().z() != 0 || z.pos().y() > 1)) {
            fehler.add(id + " ist größer als ein Block Grundfläche und zwei Blöcke Höhe");
        }
        if (sockel == null) return fehler;
        Moebel so = moebel.get(sockel);
        if (so == null) {
            fehler.add("Sockel " + sockel + " gibt es nicht in moebel.yml");
        } else if (so.typ() != Moebel.Typ.BODEN || so.zellen().size() != 1 || !so.istAblage(new Raster.Pos(0, 0, 0))) {
            fehler.add("Sockel " + sockel + " ist kein Bodenmöbel aus einem Block mit Ablage");
        }
        if (m.typ() != Moebel.Typ.KLEIN) fehler.add("auf einem Sockel steht nur Kleines, " + id + " ist zu groß");
        return fehler;
    }

    public Optional<Moebel> nummer(int nr) {
        return moebel.values().stream().filter(m -> m.nr() == nr).findFirst();
    }

    /** Alle Möbel, nach Katalognummer. */
    public Collection<Moebel> alle() {
        return java.util.Collections.unmodifiableCollection(moebel.values());
    }

    public Map<String, Moebelset> sets() {
        return java.util.Collections.unmodifiableMap(sets);
    }

    /** Gibt es dieses Möbel in Momos Möbelecke (oder nur in einem anderen Laden)? */
    public boolean beiMomo(Moebel m) {
        Moebelset s = sets.get(m.set());
        return s == null || s.beiMomo();
    }

    public List<Moebel> set(String id) {
        return moebel.values().stream().filter(m -> m.set().equals(id)).toList();
    }

    public List<String> buecher() {
        return List.copyOf(buecher);
    }

    /** Was man unter dem Mikroskop entdeckt (aktion: mikroskop). */
    public List<String> mikroskop() {
        return List.copyOf(funde);
    }

    public int groesse() {
        return moebel.size();
    }
}
