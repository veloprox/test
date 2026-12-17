package dev.pfotenhain.post;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Briefe von Figuren und Nachbarn aus {@code briefe.yml}. Unter {@code figuren.<figur>.<anlass>} und
 * {@code bewohner.<charakter>.<anlass>} steht je eine Liste von Fassungen mit {@code titel} (optional),
 * {@code seiten} und {@code geschenk} (optional: {@code "CAKE"}, {@code "COOKIE 8"}, {@code "feuerwerk 6"}
 * oder {@code "dankeschoen"} für etwas aus der Dankeschön-Liste des Charakters); geschickt wird eine
 * davon. Platzhalter wie in Dialogen, siehe {@link #PLATZHALTER}.
 */
public final class BriefVorlagen {

    /** Platzhalter, die in Briefen erlaubt sind (Icons der Dialogschrift gehen in Büchern nicht). */
    public static final Set<String> PLATZHALTER = Set.of("spieler", "npc", "stadt", "meine_stadt", "jahr", "datum",
            "spruch", "nachbar", "runden", "runden_sonntag", "moebel", "neue_stadt", "getraenk", "insel",
            "wiegetag", "kuerbis_gewicht", "kuerbis_platz", "kuerbis_teilnehmer", "nacht_tag", "nacht_anzahl", "nacht_gesamt", "muster_name",
            "naturtag_art", "naturtag_tag", "naturtag_punkte", "naturtag_platz", "naturtag_teilnehmer", "naturtag_bester");

    private static final Pattern PLATZ = Pattern.compile("\\{([a-z_]+)}");

    /** Geschenk-Eintrag für „etwas aus der Dankeschön-Liste des Charakters“. */
    public static final String DANKESCHOEN = "dankeschoen";
    /** Geschenk-Eintrag für „das Lieblingsmöbel des Nachbarn“ (ohne Lieblingsmöbel: ein Dankeschön). */
    public static final String LIEBLINGSMOEBEL = "lieblingsmoebel";

    /** Eine Fassung eines Briefs; {@code geschenk} ist leer, wenn nichts beiliegt. */
    public record Vorlage(String titel, List<String> seiten, String geschenk) {
        public Vorlage {
            titel = titel == null ? "" : titel;
            seiten = List.copyOf(seiten);
            geschenk = geschenk == null ? "" : geschenk.strip();
        }

        public Vorlage(String titel, List<String> seiten) {
            this(titel, seiten, "");
        }

        /** Setzt die Platzhalter ein; unbekannte bleiben stehen. */
        public Vorlage fuellen(Map<String, String> werte) {
            List<String> s = new ArrayList<>();
            for (String seite : seiten) s.add(ersetzen(seite, werte));
            return new Vorlage(ersetzen(titel, werte), s, geschenk);
        }
    }

    private final Map<String, List<Vorlage>> vorlagen;

    private BriefVorlagen(Map<String, List<Vorlage>> vorlagen) {
        this.vorlagen = vorlagen;
    }

    public static BriefVorlagen leer() {
        return new BriefVorlagen(Map.of());
    }

    /** Liest {@code briefe.yml}; Fehler kommen in {@code probleme}. */
    public static BriefVorlagen laden(YamlConfiguration y, List<String> probleme) {
        Map<String, List<Vorlage>> v = new LinkedHashMap<>();
        for (String teil : List.of("figuren", "bewohner")) {
            ConfigurationSection wer = y.getConfigurationSection(teil);
            if (wer == null) continue;
            for (String id : wer.getKeys(false)) {
                ConfigurationSection anlaesse = wer.getConfigurationSection(id);
                if (anlaesse == null) {
                    probleme.add(T.t("{0}.{1}: erwartet Anlässe mit Briefen", teil, id));
                    continue;
                }
                anlaesse(teil, id, "", anlaesse, v, probleme);
            }
        }
        return new BriefVorlagen(Map.copyOf(v));
    }

    /** Ein Anlass darf Unterabschnitte haben: {@code fest.neujahr} steht in YAML als {@code fest: neujahr:}. */
    private static void anlaesse(String teil, String id, String vorne, ConfigurationSection s,
                                 Map<String, List<Vorlage>> v, List<String> probleme) {
        for (String key : s.getKeys(false)) {
            String anlass = vorne + key;
            ConfigurationSection tiefer = s.getConfigurationSection(key);
            if (tiefer != null) {
                anlaesse(teil, id, anlass + ".", tiefer, v, probleme);
                continue;
            }
            String pfad = teil + "." + id + "." + anlass;
            List<Vorlage> liste = new ArrayList<>();
            boolean kaputt = false;
            for (Map<?, ?> m : s.getMapList(key)) {
                Object titel = m.get("titel");
                Object seiten = m.get("seiten");
                Object geschenk = m.get("geschenk");
                if (!(seiten instanceof List<?> l) || l.isEmpty()) {
                    probleme.add(T.t("{0}: Fassung ohne seiten", pfad));
                    kaputt = true;
                    continue;
                }
                liste.add(new Vorlage(titel == null ? "" : titel.toString(), l.stream().map(String::valueOf).toList(),
                        geschenk == null ? "" : geschenk.toString()));
            }
            if (!liste.isEmpty()) v.put(schluessel(teil, id, anlass), List.copyOf(liste));
            else if (!kaputt) probleme.add(T.t("{0}: keine Fassung", pfad));
        }
    }

    private static String schluessel(String teil, String id, String anlass) {
        return teil + "." + id + "." + anlass;
    }

    public Optional<Vorlage> figur(String npc, String anlass, RandomGenerator r) {
        return waehlen(schluessel("figuren", npc, anlass), r);
    }

    public Optional<Vorlage> bewohner(String charakter, String anlass, RandomGenerator r) {
        return waehlen(schluessel("bewohner", charakter, anlass), r);
    }

    public boolean hatFigur(String npc, String anlass) {
        return vorlagen.containsKey(schluessel("figuren", npc, anlass));
    }

    /** Figuren, die zu einem Anlass schreiben ("fest.neujahr" → [mira]), sortiert. */
    public List<String> figurenMit(String anlass) {
        String ende = "." + anlass;
        return vorlagen.keySet().stream()
                .filter(k -> k.startsWith("figuren.") && k.endsWith(ende))
                .map(k -> k.substring("figuren.".length(), k.length() - ende.length()))
                .filter(id -> !id.contains("."))
                .sorted().toList();
    }

    public boolean hatBewohner(String charakter, String anlass) {
        return vorlagen.containsKey(schluessel("bewohner", charakter, anlass));
    }

    private Optional<Vorlage> waehlen(String key, RandomGenerator r) {
        List<Vorlage> l = vorlagen.get(key);
        if (l == null || l.isEmpty()) return Optional.empty();
        return Optional.of(l.get(r.nextInt(l.size())));
    }

    /** Alle Vorlagen mit ihrem Pfad ("bewohner.gemuetlich.dank"), für Tests. */
    public Map<String, List<Vorlage>> alle() {
        return vorlagen;
    }

    /** Alle Platzhalter in einem Text. */
    public static Set<String> platzhalter(String text) {
        Set<String> out = new java.util.TreeSet<>();
        Matcher m = PLATZ.matcher(text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    static String ersetzen(String text, Map<String, String> werte) {
        Matcher m = PLATZ.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String w = werte.get(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(w == null ? m.group() : w));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
