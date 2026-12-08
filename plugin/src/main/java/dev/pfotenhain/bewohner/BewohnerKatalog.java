package dev.pfotenhain.bewohner;

import dev.pfotenhain.stadt.Bauplan;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Alle Charaktere und Nachbarn aus bewohner.yml. */
public final class BewohnerKatalog {

    public static final Set<String> STIMMEN = Set.of("piepsig", "hell", "mittel", "tief", "rau");

    private final Map<String, Charakter> charaktere;
    private final Map<String, Bewohner> bewohner;

    private BewohnerKatalog(Map<String, Charakter> charaktere, Map<String, Bewohner> bewohner) {
        this.charaktere = charaktere;
        this.bewohner = bewohner;
    }

    public static BewohnerKatalog laden(YamlConfiguration y, List<String> probleme) {
        Map<String, Charakter> ch = new LinkedHashMap<>();
        ConfigurationSection cs = y.getConfigurationSection("charaktere");
        if (cs != null) {
            for (String id : cs.getKeys(false)) {
                ConfigurationSection c = cs.getConfigurationSection(id);
                if (c == null) continue;
                List<Integer> wach = c.getIntegerList("wach");
                int von = wach.size() == 2 ? wach.get(0) : 7;
                int bis = wach.size() == 2 ? wach.get(1) : 22;
                if (wach.size() != 2 || von < 0 || von > 23 || bis < 0 || bis > 23) {
                    probleme.add("charaktere." + id + ".wach: zwei Stunden von 0 bis 23 erwartet");
                }
                for (String d : c.getStringList("dankeschoen")) {
                    if (!d.trim().matches("[A-Za-z_:]+( +[1-9][0-9]?)?")) {
                        probleme.add("charaktere." + id + ".dankeschoen: \"" + d + "\" (MATERIAL oder MATERIAL menge)");
                    }
                }
                ch.put(id, new Charakter(id, c.getString("name", id), von, bis,
                        gewichte(c.getConfigurationSection("orte"), Charakter.ORTE, "charaktere." + id + ".orte", probleme),
                        arten(c.getStringList("mag"), "charaktere." + id + ".mag", probleme),
                        arten(c.getStringList("mag-nicht"), "charaktere." + id + ".mag-nicht", probleme),
                        gewichte(c.getConfigurationSection("wuensche"), Charakter.WUNSCH_ARTEN, "charaktere." + id + ".wuensche", probleme),
                        c.getString("hobby", "minecraft:flower_pot"), List.copyOf(c.getStringList("dankeschoen")),
                        List.copyOf(c.getStringList("gedanken"))));
            }
        }
        Map<String, Bewohner> bw = new LinkedHashMap<>();
        ConfigurationSection bs = y.getConfigurationSection("bewohner");
        if (bs != null) {
            for (String id : bs.getKeys(false)) {
                ConfigurationSection b = bs.getConfigurationSection(id);
                if (b == null) continue;
                String pfad = "bewohner." + id;
                if (!id.matches("[a-z0-9_]+")) probleme.add(pfad + ": IDs nur aus a–z, 0–9 und _");
                Charakter c = ch.get(b.getString("charakter", ""));
                if (c == null) {
                    probleme.add(pfad + ".charakter: unbekannt (" + b.getString("charakter") + ")");
                    continue;
                }
                String stimme = b.getString("stimme", "mittel");
                if (!STIMMEN.contains(stimme)) probleme.add(pfad + ".stimme: unbekannt (" + stimme + ")");
                String dach = auswahl(b.getString("dach", "spruce"), Bauplan.DAECHER, pfad + ".dach", probleme);
                String wand = auswahl(b.getString("wand", "oak"), Bauplan.WAENDE, pfad + ".wand", probleme);
                String teppich = auswahl(b.getString("teppich", "red"), Bauplan.FARBEN, pfad + ".teppich", probleme);
                String farbe = b.getString("farbe", "#e07b39");
                if (!farbe.matches("#[0-9a-fA-F]{6}")) probleme.add(pfad + ".farbe: #rrggbb erwartet");
                java.time.MonthDay geburtstag = null;
                String g = b.getString("geburtstag");
                if (g != null) {
                    try {
                        geburtstag = java.time.MonthDay.parse("--" + g.trim());
                    } catch (java.time.format.DateTimeParseException e) {
                        probleme.add(pfad + ".geburtstag: \"MM-TT\" erwartet, z. B. \"04-23\" (" + g + ")");
                    }
                }
                bw.put(id, new Bewohner(id, b.getString("name", id), b.getString("art", ""), c, farbe, stimme,
                        (float) b.getDouble("tonhoehe", 1.0), (float) b.getDouble("tempo", 1.0), b.getBoolean("schmal"),
                        b.getString("spruch", ""), dach, wand, teppich, geburtstag));
            }
        }
        return new BewohnerKatalog(Map.copyOf(ch), java.util.Collections.unmodifiableMap(bw));
    }

    private static String auswahl(String wert, List<String> erlaubt, String pfad, List<String> probleme) {
        if (erlaubt.contains(wert)) return wert;
        probleme.add(pfad + ": " + wert + " gibt es nicht (" + String.join(", ", erlaubt) + ")");
        return erlaubt.getFirst();
    }

    private static Map<String, Integer> gewichte(ConfigurationSection s, List<String> erlaubt, String pfad, List<String> probleme) {
        Map<String, Integer> m = new LinkedHashMap<>();
        if (s == null) return m;
        for (String k : s.getKeys(false)) {
            if (!erlaubt.contains(k)) {
                probleme.add(pfad + "." + k + ": unbekannt (" + String.join(", ", erlaubt) + ")");
                continue;
            }
            int w = s.getInt(k);
            if (w > 0) m.put(k, w);
        }
        return m;
    }

    private static Set<Geschmack.Art> arten(List<String> namen, String pfad, List<String> probleme) {
        Set<Geschmack.Art> s = EnumSet.noneOf(Geschmack.Art.class);
        for (String n : namen) {
            try {
                s.add(Geschmack.Art.valueOf(n.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                probleme.add(pfad + ": unbekannte Art " + n);
            }
        }
        return s;
    }

    public Optional<Bewohner> bewohner(String id) {
        return Optional.ofNullable(bewohner.get(id));
    }

    /** Bewohner zu einer NPC-ID wie "bewohner.broesel". */
    public Optional<Bewohner> zuNpc(String npcId) {
        if (npcId == null || !npcId.startsWith(Bewohner.PRAEFIX)) return Optional.empty();
        return bewohner(npcId.substring(Bewohner.PRAEFIX.length()));
    }

    public Collection<Bewohner> alle() {
        return bewohner.values();
    }

    public Map<String, Charakter> charaktere() {
        return charaktere;
    }

    /** Für die Liste im Befehl: "Brösel (Bär, gemütlich)". */
    /** "Brösel", "Brösel und Flitz", "Brösel, Flitz und Viola". */
    public static String aufzaehlung(List<String> namen) {
        if (namen.size() <= 1) return String.join("", namen);
        return String.join(", ", namen.subList(0, namen.size() - 1)) + " und " + namen.getLast();
    }

    public static String kurz(Bewohner b) {
        return b.name() + " (" + b.art() + ", " + b.charakter().name() + ")";
    }

    public List<String> ids() {
        return new ArrayList<>(bewohner.keySet());
    }
}
