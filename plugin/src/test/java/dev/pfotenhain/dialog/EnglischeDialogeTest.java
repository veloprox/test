package dev.pfotenhain.dialog;

import dev.pfotenhain.bewohner.Erinnerungen;
import dev.pfotenhain.bewohner.Wunsch;
import dev.pfotenhain.dialog.hud.HudLayout;
import dev.pfotenhain.dialog.hud.TextLayout;
import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.item.Genus;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.natur.Fang;
import dev.pfotenhain.natur.Kreatur;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.Uebersetzung;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Die englischen Dialoge (sprache/en/dialoge): derselbe Aufbau wie auf Deutsch (IDs, Sprecher, Ziele, Aktionen,
 * Antworten und Platzhalter), und mit englischen Beispielwerten passt jede Seite und jede Antwort in die Box.
 * Was die deutschen Dialoge sonst noch erfüllen müssen (Ziele, Aktionen, Figuren), prüft {@link DialogContentTest};
 * weil der Aufbau gleich ist, gilt es damit auch für Englisch.
 */
class EnglischeDialogeTest {

    private static final Path RES = DialogContentTest.RES;
    private static final Pattern TOKEN = Pattern.compile("\\{([a-z_]+)}");
    /** Wie in {@link DialogContentTest}: Antworten höchstens 150 Pixel, eine Seite höchstens drei Bildschirme. */
    private static final int MAX_CHOICE_WIDTH = 150;
    private static final int MAX_SCREENS = 3;

    private static HudLayout layout;
    private static Map<String, Dialog> deutsch;
    private static Map<String, Dialog> englisch;
    private static Map<String, String> vars;
    private static Map<String, String> varsBedrock;
    private static ItemCatalog catalog;

    @BeforeAll
    static void laden() throws Exception {
        try (Reader r = Files.newBufferedReader(RES.resolve("sprache/en.yml"), StandardCharsets.UTF_8)) {
            Sprache.setzen(Sprache.Code.EN, Sprache.tabelle(r));
        }
        try (InputStream in = EnglischeDialogeTest.class.getResourceAsStream("/hud-layout.json")) {
            layout = HudLayout.load(in);
        }
        List<String> probleme = new ArrayList<>();
        deutsch = DialogLoader.loadDirectory(RES.resolve("dialoge"), probleme);
        englisch = DialogLoader.loadDirectory(RES.resolve(Uebersetzung.ORDNER + "dialoge"), probleme);
        assertEquals(List.of(), probleme, "Ladeprobleme");
        // Ein Mittwoch (der längste englische Wochentag) und ein langer Spielername: schlimmster Fall für Breiten
        ZonedDateTime t = ZonedDateTime.of(2026, 12, 9, 21, 30, 0, 0, ZoneId.of("Europe/Berlin"));
        Moment m = new Moment(t, t.toLocalDate(), Season.WINTER, WeatherForecast.Weather.KLAR, false);
        String vorhersage = DialogEngine.forecastSentence(m, 14);
        vars = new HashMap<>(DialogEngine.variables("WWWWWWWWWWWWWWWW", "Pfotenhain", null, m, vorhersage, false));
        vars.putAll(Platzhalter.beispiele());
        varsBedrock = new HashMap<>(DialogEngine.variables("Lena", "Pfotenhain", null, m, vorhersage, true));
        varsBedrock.putAll(Platzhalter.beispiele());
        catalog = ItemCatalog.load(beide("items.yml"), beide("kreaturen.yml"), new ArrayList<>());
        // Der breiteste Wunsch, den ein Nachbar äußern kann
        List<String> wuensche = new ArrayList<>(Wunsch.alltag().stream().map(Wunsch::text).toList());
        for (Kreatur.Art art : List.of(Kreatur.Art.FISCH, Kreatur.Art.INSEKT)) {
            catalog.kreaturen(art).forEach(k -> wuensche.add(k.mitArtikelAkk()));
        }
        setzen("wunsch", breitester(wuensche));
        // Die breiteste Erinnerung: jeder Gegenstand, jedes Möbel und alle festen Texte („the …“)
        List<String> erinnerungen = new ArrayList<>(Erinnerungen.bekannteTexte());
        catalog.items().values().forEach(d -> erinnerungen.add(d.genus().den(d.name())));
        ConfigurationSection ms = beide("moebel.yml").getConfigurationSection("moebel");
        if (ms != null) {
            for (String id : ms.getKeys(false)) {
                erinnerungen.add(Genus.of(ms.getString(id + ".genus")).den(ms.getString(id + ".name", id)));
            }
        }
        setzen("erinnerung", breitester(erinnerungen));
    }

    @AfterAll
    static void zurueck() {
        Sprache.setzen(Sprache.Code.DE, Map.of());
    }

    /** Die deutsche Datei mit den englischen Texten darüber, wie im Plugin. */
    private static YamlConfiguration beide(String datei) {
        return Uebersetzung.ueberlagern(YamlConfiguration.loadConfiguration(RES.resolve(datei).toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve(Uebersetzung.ORDNER + datei).toFile()));
    }

    private static String breitester(List<String> texte) {
        return texte.stream().max(Comparator.comparingInt(layout::width)).orElseThrow();
    }

    private static void setzen(String name, String wert) {
        vars.put(name, wert);
        varsBedrock.put(name, wert);
    }

    private static Set<String> platzhalter(String text) {
        Set<String> out = new TreeSet<>();
        Matcher m = TOKEN.matcher(text == null ? "" : text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    @Test
    void sameDialoguesAsInGerman() {
        assertEquals(new TreeSet<>(deutsch.keySet()), new TreeSet<>(englisch.keySet()),
                "Jeder Dialog braucht eine englische Fassung (und umgekehrt)");
        List<String> fehler = new ArrayList<>();
        for (Dialog de : deutsch.values()) {
            Dialog en = englisch.get(de.id());
            String id = de.id();
            if (!Objects.equals(de.speaker(), en.speaker())) fehler.add(id + ": Sprecher " + en.speaker());
            if (!Objects.equals(de.next(), en.next())) fehler.add(id + ": danach " + en.next());
            if (!de.actions().equals(en.actions())) fehler.add(id + ": Aktionen " + en.actions());
            if (de.pages().size() != en.pages().size()) {
                fehler.add(id + ": " + en.pages().size() + " statt " + de.pages().size() + " Seiten");
                continue;
            }
            for (int i = 0; i < de.pages().size(); i++) {
                Dialog.Page pd = de.pages().get(i);
                Dialog.Page pe = en.pages().get(i);
                String wo = id + ", Seite " + (i + 1);
                if (!pd.actions().equals(pe.actions())) fehler.add(wo + ": Aktionen " + pe.actions());
                if (!platzhalter(pd.text()).equals(platzhalter(pe.text()))) {
                    fehler.add(wo + ": Platzhalter " + platzhalter(pe.text()) + " statt " + platzhalter(pd.text()));
                }
                if (pd.choices().size() != pe.choices().size()) {
                    fehler.add(wo + ": " + pe.choices().size() + " statt " + pd.choices().size() + " Antworten");
                    continue;
                }
                for (int j = 0; j < pd.choices().size(); j++) {
                    Dialog.Choice cd = pd.choices().get(j);
                    Dialog.Choice ce = pe.choices().get(j);
                    String a = wo + ", Antwort " + (j + 1);
                    if (!Objects.equals(cd.next(), ce.next())) fehler.add(a + ": weiter zu " + ce.next());
                    if (!cd.actions().equals(ce.actions())) fehler.add(a + ": Aktionen " + ce.actions());
                    if (!platzhalter(cd.text()).equals(platzhalter(ce.text()))) fehler.add(a + ": andere Platzhalter");
                }
            }
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    @Test
    void englishTextsFitTheBox() {
        List<String> fehler = new ArrayList<>();
        for (Dialog d : englisch.values()) {
            for (Dialog.Page p : d.pages()) {
                seite(d.id(), p.text(), fehler);
                for (Dialog.Choice c : p.choices()) {
                    text(d.id(), c.text(), fehler);
                    int w = layout.width(TextTokens.apply(c.text(), Map.of(), layout.icons(), false));
                    if (w > MAX_CHOICE_WIDTH) fehler.add(d.id() + ": Antwort zu breit (" + w + " px): " + c.text());
                }
            }
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    /** Fang-Meldungen, Kram aus dem Wasser und Tamsins Fossil-Beschreibungen, mit den englischen Namen. */
    @Test
    void englishCatchAndFindTextsFit() {
        List<String> fehler = new ArrayList<>();
        List<Kreatur> alle = new ArrayList<>(catalog.kreaturen(Kreatur.Art.FISCH));
        alle.addAll(catalog.kreaturen(Kreatur.Art.INSEKT));
        for (Kreatur k : alle) {
            List<Dialog.Page> seiten = new ArrayList<>(Fang.seiten(k, 999, true, false));
            seiten.addAll(Fang.seiten(k, 999, false, true));
            for (Dialog.Page p : seiten) seite("fang." + k.id(), p.text(), fehler);
        }
        for (ItemDef d : catalog.items().values()) {
            if (d.gruppe() == ItemDef.Gruppe.KRAM) {
                seite("kram." + d.id(), dev.pfotenhain.sprache.T.t("Oh … {0}. {1}", d.mitArtikel(), d.text()), fehler);
            }
            if (d.gruppe() == ItemDef.Gruppe.FOSSIL) seite("fossil." + d.id(), d.text(), fehler);
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    /** Brunos Angebot nennt jede Stufe beim englischen Namen. */
    @Test
    void everyEnglishHouseStageFitsBrunosOffer() {
        List<String> fehler = new ArrayList<>();
        Map<String, String> vorher = new HashMap<>(vars);
        try {
            for (Hausstufe h : Hausstufe.values()) {
                vars.put("ausbau_name", h.anzeigename());
                vars.put("ausbau_neu", h.neu());
                vars.put("haus_name", h.anzeigename());
                for (String id : englisch.keySet().stream().filter(k -> k.startsWith("bruno.haus.")).sorted().toList()) {
                    for (Dialog.Page p : englisch.get(id).pages()) seite(id + " (" + h + ")", p.text(), fehler);
                }
            }
        } finally {
            vars.clear();
            vars.putAll(vorher);
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    private static void seite(String wo, String text, List<String> fehler) {
        text(wo, text, fehler);
        int zeilen = TextLayout.wrap(layout, TextTokens.apply(text, vars, layout.icons(), false), layout.textWidth()).size();
        if (zeilen > MAX_SCREENS * layout.lines()) fehler.add(wo + ": zu lang (" + zeilen + " Zeilen): " + text);
    }

    /** Bekannte Platzhalter, Zeichen aus der Schrift, Englisch ohne Umlaute und ohne „Dear“. */
    private static void text(String wo, String text, List<String> fehler) {
        for (String t : platzhalter(text)) {
            if (!vars.containsKey(t) && !layout.icons().containsKey(t)) fehler.add(wo + ": unbekannter Platzhalter {" + t + "}");
        }
        String java = TextTokens.apply(text, vars, layout.icons(), false);
        java.codePoints().filter(cp -> cp != ' ' && cp != '\n' && !layout.supports(cp)).distinct()
                .forEach(cp -> fehler.add(wo + ": Zeichen fehlt in der Schrift: '" + Character.toString(cp) + "'"));
        if (java.matches("(?s).*[äöüÄÖÜß].*")) fehler.add(wo + ": noch deutsch? " + java);
        if (text.matches("(?s).*\\bDear\\b.*")) fehler.add(wo + ": Anrede „Dear“: " + text);
        String bedrock = TextTokens.apply(text, varsBedrock, layout.icons(), true);
        if (bedrock.codePoints().anyMatch(cp -> cp >= 0xE000 && cp <= 0xF8FF)) fehler.add(wo + ": Bedrock-Text enthält Java-Icons");
        if (bedrock.isBlank()) fehler.add(wo + ": Bedrock-Text ist leer");
    }
}
