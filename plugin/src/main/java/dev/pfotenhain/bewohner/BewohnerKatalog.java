package dev.pfotenhain.bewohner;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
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
import java.util.function.BiFunction;

/** Alle Charaktere und Nachbarn aus bewohner.yml. */
public final class BewohnerKatalog {

    public static final Set<String> STIMMEN = Set.of("piepsig", "hell", "mittel", "tief", "rau");
    /** Längstes Lieblingswort, das man einem Nachbarn beibringen kann (Zeichen). */
    public static final int SPRUCH_MAX = 12;

    private final Map<String, Charakter> charaktere;
    private final Map<String, Bewohner> bewohner;
    private final List<String> sprueche;

    private BewohnerKatalog(Map<String, Charakter> charaktere, Map<String, Bewohner> bewohner, List<String> sprueche) {
        this.charaktere = charaktere;
        this.bewohner = bewohner;
        this.sprueche = sprueche;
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
                    probleme.add(T.t("charaktere.{0}.wach: zwei Stunden von 0 bis 23 erwartet", id));
                }
                for (String d : c.getStringList("dankeschoen")) {
                    if (!d.trim().matches("[A-Za-z_:]+( +[1-9][0-9]?)?")) {
                        probleme.add(T.t("charaktere.{0}.dankeschoen: \"{1}\" (MATERIAL oder MATERIAL menge)", id, d));
                    }
                }
                double gehen = c.getDouble("gehen", Charakter.GEHEN_STANDARD);
                if (gehen < Charakter.GEHEN_MIN || gehen > Charakter.GEHEN_MAX) {
                    probleme.add(T.t("charaktere.{0}.gehen: {1} ({2} bis {3})", id, gehen, Charakter.GEHEN_MIN, Charakter.GEHEN_MAX));
                }
                String regen = c.getString("regen", "draussen");
                if (!regen.equals("draussen") && !regen.equals("drinnen")) {
                    probleme.add(T.t("charaktere.{0}.regen: {1} (draussen oder drinnen)", id, regen));
                }
                String zeichen = c.getString("zeichen", "keins");
                if (!Charakter.ZEICHEN.contains(zeichen)) {
                    probleme.add(T.t("charaktere.{0}.zeichen: {1} ({2})", id, zeichen, String.join(", ", Charakter.ZEICHEN)));
                }
                ch.put(id, new Charakter(id, c.getString("name", id), von, bis,
                        gewichte(c.getConfigurationSection("orte"), Charakter.ORTE, "charaktere." + id + ".orte", probleme),
                        arten(c.getStringList("mag"), "charaktere." + id + ".mag", probleme),
                        arten(c.getStringList("mag-nicht"), "charaktere." + id + ".mag-nicht", probleme),
                        gewichte(c.getConfigurationSection("wuensche"), Charakter.WUNSCH_ARTEN, "charaktere." + id + ".wuensche", probleme),
                        c.getString("hobby", "minecraft:flower_pot"), List.copyOf(c.getStringList("dankeschoen")),
                        List.copyOf(c.getStringList("gedanken")), gehen, regen.equals("drinnen"), zeichen,
                        sets(c.getStringList("einrichtung"), "charaktere." + id + ".einrichtung", probleme),
                        zimmer(c.getStringList("zimmer"), "charaktere." + id + ".zimmer", probleme)));
            }
        }
        Map<String, Bewohner> bw = new LinkedHashMap<>();
        ConfigurationSection bs = y.getConfigurationSection("bewohner");
        if (bs != null) {
            for (String id : bs.getKeys(false)) {
                ConfigurationSection b = bs.getConfigurationSection(id);
                if (b == null) continue;
                String pfad = "bewohner." + id;
                if (!id.matches("[a-z0-9_]+")) probleme.add(T.t("{0}: IDs nur aus a–z, 0–9 und _", pfad));
                Charakter c = ch.get(b.getString("charakter", ""));
                if (c == null) {
                    probleme.add(T.t("{0}.charakter: unbekannt ({1})", pfad, b.getString("charakter")));
                    continue;
                }
                String stimme = b.getString("stimme", "mittel");
                if (!STIMMEN.contains(stimme)) probleme.add(T.t("{0}.stimme: unbekannt ({1})", pfad, stimme));
                String dach = auswahl(b.getString("dach", "spruce"), Bauplan.DAECHER, pfad + ".dach", probleme);
                String wand = auswahl(b.getString("wand", "oak"), Bauplan.WAENDE, pfad + ".wand", probleme);
                String teppich = auswahl(b.getString("teppich", "red"), Bauplan.FARBEN, pfad + ".teppich", probleme);
                String farbe = b.getString("farbe", "#e07b39");
                if (!farbe.matches("#[0-9a-fA-F]{6}")) probleme.add(T.t("{0}.farbe: #rrggbb erwartet", pfad));
                java.time.MonthDay geburtstag = null;
                String g = b.getString("geburtstag");
                if (g != null) {
                    try {
                        geburtstag = java.time.MonthDay.parse("--" + g.trim());
                    } catch (java.time.format.DateTimeParseException e) {
                        probleme.add(T.t("{0}.geburtstag: \"MM-TT\" erwartet, z. B. \"04-23\" ({1})", pfad, g));
                    }
                }
                String moebel = moebelId(b.getString("moebel"), pfad + ".moebel", probleme);
                String sockel = moebelId(b.getString("sockel"), pfad + ".sockel", probleme);
                if (sockel != null && moebel == null) {
                    probleme.add(T.t("{0}.sockel: ohne Lieblingsmöbel (moebel) gibt es nichts, was darauf steht", pfad));
                    sockel = null;
                }
                bw.put(id, new Bewohner(id, b.getString("name", id), b.getString("art", ""), c, farbe, stimme,
                        (float) b.getDouble("tonhoehe", 1.0), (float) b.getDouble("tempo", 1.0), b.getBoolean("schmal"),
                        b.getString("spruch", ""), dach, wand, teppich, geburtstag, moebel, sockel));
            }
        }
        List<String> sprueche = new ArrayList<>();
        for (String w : y.getStringList("sprueche")) {
            String wort = w.trim();
            if (!gueltigerSpruch(wort)) {
                probleme.add(T.t("sprueche: \"{0}\" (Buchstaben, höchstens {1} Zeichen)", w, SPRUCH_MAX));
            } else if (sprueche.contains(wort)) {
                probleme.add(T.t("sprueche: \"{0}\" steht doppelt da", w));
            } else {
                sprueche.add(wort);
            }
        }
        return new BewohnerKatalog(Map.copyOf(ch), java.util.Collections.unmodifiableMap(bw), List.copyOf(sprueche));
    }

    /** Ein Lieblingswort zum Beibringen: Buchstaben (auch mit Leerzeichen oder Bindestrich), nicht zu lang. */
    public static boolean gueltigerSpruch(String wort) {
        return wort != null && wort.length() >= 2 && wort.length() <= SPRUCH_MAX
                && wort.matches("[\\p{L}]+(?:[ -][\\p{L}]+)*");
    }

    /** Lieblingssets (ob es die Sets gibt, prüft ein Test gegen moebel.yml). */
    private static List<String> sets(List<String> werte, String pfad, List<String> probleme) {
        List<String> out = new ArrayList<>();
        for (String w : werte) {
            if (w != null && w.matches("[a-z0-9_]+")) out.add(w);
            else probleme.add(T.t("{0}: eine Set-ID aus moebel.yml erwartet ({1})", pfad, w));
        }
        return out;
    }

    /** Die Einrichtung eines Zimmers (ob alles passt, prüft ein Test mit moebel.yml). */
    private static List<Zimmerstueck> zimmer(List<String> werte, String pfad, List<String> probleme) {
        List<Zimmerstueck> out = new ArrayList<>();
        for (String w : werte) {
            Optional<Zimmerstueck> st = Zimmerstueck.lesen(w);
            if (st.isPresent()) out.add(st.get());
            else probleme.add(T.t("{0}: \"{1}\" (Möbel x y z Drehung, x und z von -3 bis 3, y von 1 bis 4, Drehung 0 bis 3)", pfad, w));
        }
        return out;
    }

    /** Eine Möbel-ID (ob es das Möbel gibt, prüft das Plugin beim Start gegen moebel.yml). */
    private static String moebelId(String wert, String pfad, List<String> probleme) {
        if (wert == null || wert.isBlank()) return null;
        if (wert.matches("[a-z0-9_]+")) return wert;
        probleme.add(T.t("{0}: eine Möbel-ID aus moebel.yml erwartet ({1})", pfad, wert));
        return null;
    }

    private static String auswahl(String wert, List<String> erlaubt, String pfad, List<String> probleme) {
        if (erlaubt.contains(wert)) return wert;
        probleme.add(T.t("{0}: {1} gibt es nicht ({2})", pfad, wert, String.join(", ", erlaubt)));
        return erlaubt.getFirst();
    }

    private static Map<String, Integer> gewichte(ConfigurationSection s, List<String> erlaubt, String pfad, List<String> probleme) {
        Map<String, Integer> m = new LinkedHashMap<>();
        if (s == null) return m;
        for (String k : s.getKeys(false)) {
            if (!erlaubt.contains(k)) {
                probleme.add(T.t("{0}.{1}: unbekannt ({2})", pfad, k, String.join(", ", erlaubt)));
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
                probleme.add(T.t("{0}: unbekannte Art {1}", pfad, n));
            }
        }
        return s;
    }

    /**
     * Prüft die Lieblingsmöbel gegen moebel.yml (die der Katalog selbst nicht kennt). Was nicht passt, kommt
     * in die Probleme und wird gestrichen: Der Nachbar zieht dann ohne Lieblingsmöbel ein.
     *
     * @param pruefung Möbel-ID und Sockel (oder null) → Fehler, leer = passt
     * @return der Katalog mit den Nachbarn, deren Lieblingsmöbel passt oder die keins haben
     */
    public BewohnerKatalog lieblingsmoebelPruefen(BiFunction<String, String, List<String>> pruefung, List<String> probleme) {
        Map<String, Bewohner> bw = new LinkedHashMap<>();
        for (Bewohner b : bewohner.values()) {
            List<String> fehler = b.moebel() == null ? List.of() : pruefung.apply(b.moebel(), b.sockel());
            fehler.forEach(f -> probleme.add(T.t("{0}.moebel: {1}", b.id(), f)));
            bw.put(b.id(), fehler.isEmpty() ? b : b.ohneLieblingsmoebel());
        }
        return new BewohnerKatalog(charaktere, java.util.Collections.unmodifiableMap(bw), sprueche);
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

    /** Lieblingswörter, die man Nachbarn beibringen kann (bewohner.yml: sprueche). */
    public List<String> sprueche() {
        return sprueche;
    }

    /** "Brösel", "Brösel und Flitz", "Brösel, Flitz und Viola". */
    public static String aufzaehlung(List<String> namen) {
        return Formate.aufzaehlung(namen);
    }

    /** Für die Liste im Befehl: "Brösel (Bär, gemütlich)". */
    public static String kurz(Bewohner b) {
        return b.name() + " (" + b.art() + ", " + b.charakter().name() + ")";
    }

    public List<String> ids() {
        return new ArrayList<>(bewohner.keySet());
    }
}
