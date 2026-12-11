package dev.pfotenhain.sprache;

import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.fest.Festkalender;
import dev.pfotenhain.gasse.Gassenplan;
import dev.pfotenhain.gemeinde.ProjektKatalog;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.moebel.MoebelKatalog;
import dev.pfotenhain.npc.NpcRegistry;
import dev.pfotenhain.post.Brief;
import dev.pfotenhain.post.BriefVorlagen;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Die englischen Texte der Inhaltsdateien (sprache/en/*.yml): Jeder Name und jeder Text hat eine englische
 * Fassung, nichts steht an einer Stelle, die es auf Deutsch nicht gibt, und mit den englischen Texten laden
 * alle Dateien ohne Probleme (Lieblingswörter, Schilder, Briefe …).
 */
class EnglischeInhalteTest {

    private static final Path RES = SpracheTest.RES;
    private static final Pattern PLATZ = Pattern.compile("\\{([a-z_]+)}");
    /** Welche Stellen einer Datei Texte sind (Pfade wie bei getKeys(true)). */
    private static final Map<String, Pattern> TEXTE = Map.of(
            "kreaturen.yml", Pattern.compile("[^.]+\\.[^.]+\\.(name|satz)"),
            "items.yml", Pattern.compile("[^.]+\\.[^.]+\\.(name|text)"),
            "laden.yml", Pattern.compile("laeden\\.[^.]+\\.titel"),
            "bewohner.yml", Pattern.compile("charaktere\\.[^.]+\\.(name|gedanken)|bewohner\\.[^.]+\\.(name|art|spruch)|sprueche"),
            "briefe.yml", Pattern.compile("(figuren|bewohner)\\..+"),
            "feste.yml", Pattern.compile("feste\\.[^.]+\\.(name|text)"),
            "projekte.yml", Pattern.compile("projekte\\.[^.]+\\.(name|text)"),
            "moebel.yml", Pattern.compile("(sets|moebel)\\.[^.]+\\.(name|text)|buecher|mikroskop"),
            "lindengasse.yml", Pattern.compile("haeuser\\.[^.]+\\.(name|schilder\\..+)"),
            "npcs.yml", Pattern.compile("[^.]+\\.art"));

    @AfterEach
    void zurueck() {
        Sprache.setzen(Sprache.Code.DE, Map.of());
    }

    private static YamlConfiguration deutsch(String datei) {
        return YamlConfiguration.loadConfiguration(RES.resolve(datei).toFile());
    }

    private static YamlConfiguration englisch(String datei) {
        return YamlConfiguration.loadConfiguration(RES.resolve(Uebersetzung.ORDNER + datei).toFile());
    }

    /** Deutsch mit den englischen Texten darüber, wie im Plugin. */
    private static YamlConfiguration beide(String datei) {
        return Uebersetzung.ueberlagern(deutsch(datei), englisch(datei));
    }

    @Test
    void everyTextHasAnEnglishVersionAtAPlaceThatExists() {
        List<String> fehler = new ArrayList<>();
        assertEquals(TEXTE.keySet(), Set.copyOf(dateien()), "TEXTE kennt nicht jede englische Datei");
        for (String datei : dateien()) {
            YamlConfiguration de = deutsch(datei);
            YamlConfiguration en = englisch(datei);
            assertTrue(!en.getKeys(false).isEmpty(), datei + " ist leer");
            for (String k : en.getKeys(true)) {
                if (en.isConfigurationSection(k)) continue;
                if (!de.contains(k) || de.isConfigurationSection(k)) {
                    fehler.add(datei + ": " + k + " gibt es auf Deutsch nicht");
                } else if (!TEXTE.get(datei).matcher(k).matches()) {
                    fehler.add(datei + ": " + k + " ist kein Text");
                } else if (de.get(k) instanceof List<?> l && !l.isEmpty() && l.getFirst() instanceof Map
                        && en.getList(k, List.of()).size() != l.size()) {
                    fehler.add(datei + ": " + k + " braucht " + l.size() + " Fassungen wie auf Deutsch");
                }
            }
            for (String k : de.getKeys(true)) {
                if (!de.isConfigurationSection(k) && TEXTE.get(datei).matcher(k).matches() && !en.contains(k)) {
                    fehler.add(datei + ": " + k + " fehlt auf Englisch");
                }
            }
            texte(en, t -> {
                if (t.matches("(?s).*[äöüÄÖÜß].*")) fehler.add(datei + ": deutsch? " + t);
                if (t.matches("(?s).*\\bDear\\b.*")) fehler.add(datei + ": Anrede „Dear“: " + t);
                if (!t.equals(t.strip())) fehler.add(datei + ": Leerzeichen am Rand: \"" + t + "\"");
            });
        }
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    private static List<String> dateien() {
        try (var s = Files.list(RES.resolve(Uebersetzung.ORDNER))) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".yml")).sorted().toList();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Alle Texte in einem Abschnitt, auch in Listen und in Listen von Abschnitten. */
    private static void texte(Object o, Consumer<String> aus) {
        if (o instanceof org.bukkit.configuration.ConfigurationSection s) {
            s.getValues(false).values().forEach(v -> texte(v, aus));
        } else if (o instanceof Map<?, ?> m) {
            m.values().forEach(v -> texte(v, aus));
        } else if (o instanceof List<?> l) {
            l.forEach(v -> texte(v, aus));
        } else if (o instanceof String t) {
            aus.accept(t);
        }
    }

    @Test
    void everythingLoadsWithTheEnglishTexts() throws Exception {
        Sprache.setzen(Sprache.Code.EN, SpracheTest.tabelle());
        List<String> probleme = new ArrayList<>();
        ItemCatalog items = ItemCatalog.load(beide("items.yml"), beide("kreaturen.yml"), probleme);
        assertEquals("Pike", items.kreatur("hecht").orElseThrow().name());
        BewohnerKatalog bewohner = BewohnerKatalog.laden(beide("bewohner.yml"), probleme);
        assertEquals("Crumbs", bewohner.bewohner("broesel").orElseThrow().name());
        Festkalender.laden(beide("feste.yml"), probleme);
        ProjektKatalog.laden(beide("projekte.yml"), probleme);
        // Laden.Katalog.load braucht einen laufenden Server (siehe LadenTest): Hier nur, dass die Titel englisch
        // sind und Angebote und Ankaufspreise bleiben, wie sie sind
        YamlConfiguration ladenDe = deutsch("laden.yml");
        YamlConfiguration laden = beide("laden.yml");
        assertEquals("Kiko's Shop", laden.getString("laeden.kiko.titel"));
        assertEquals(ladenDe.getMapList("laeden.kiko.immer"), laden.getMapList("laeden.kiko.immer"));
        assertEquals(ladenDe.getConfigurationSection("ankauf").getValues(false),
                laden.getConfigurationSection("ankauf").getValues(false));
        BriefVorlagen.laden(beide("briefe.yml"), probleme);
        try (Reader r = Files.newBufferedReader(RES.resolve("moebel-modelle.json"), StandardCharsets.UTF_8)) {
            MoebelKatalog.laden(beide("moebel.yml"), r, probleme);
        }
        Gassenplan.laden(beide("lindengasse.yml"), probleme);
        NpcRegistry figuren = new NpcRegistry(RES.resolve("npcs.yml").toFile(), y -> Uebersetzung.ueberlagern(y, englisch("npcs.yml")));
        figuren.load();
        assertEquals("Fennec fox", figuren.get("mira").orElseThrow().species());
        assertEquals("Mira", figuren.get("mira").orElseThrow().name());
        assertEquals(1.15f, figuren.get("mira").orElseThrow().pitch(), 1e-6, "Zahlen bleiben");
        assertEquals(List.of(), probleme, String.join("\n", probleme));
    }

    /** Wie PostTest, mit englischen Beispielen: Jede Seite passt ins Buch, der Titel auf die Zeile. */
    @Test
    void englishLettersFitAndKeepTheirPlaceholders() {
        List<String> probleme = new ArrayList<>();
        BriefVorlagen en = BriefVorlagen.laden(beide("briefe.yml"), probleme);
        BriefVorlagen de = BriefVorlagen.laden(deutsch("briefe.yml"), probleme);
        assertEquals(List.of(), probleme);
        Map<String, String> laengste = new HashMap<>();
        laengste.put("spieler", "Abcdefghijklmnop");
        laengste.put("npc", "Dr. Tamsin");
        laengste.put("meine_stadt", "Allerschönstes Wies");
        laengste.put("stadt", "Pfotenhain");
        laengste.put("jahr", "2026");
        laengste.put("datum", "September 30");
        laengste.put("spruch", "fiddlesticks");
        laengste.put("neue_stadt", "Allerschönstes Wiese");
        laengste.put("nachbar", "Mathilda");
        laengste.put("runden", "at 7 AM, at 9 AM, at 11 AM, at 1 PM, at 4 PM and at 6 PM");
        laengste.put("runden_sonntag", "at 11 AM and at 1 PM");
        laengste.put("moebel", "16× Stack of suitcases");
        laengste.put("getraenk", "cherry blossom soda");
        laengste.put("insel", "Abcdefghijklmnopqrst");
        laengste.put("wiegetag", "September 30");
        laengste.put("kuerbis_gewicht", "1,234.5 kg");
        laengste.put("kuerbis_platz", "123");
        laengste.put("kuerbis_teilnehmer", "123");
        laengste.put("nacht_tag", "September 30");
        laengste.put("nacht_anzahl", "1234");
        laengste.put("nacht_gesamt", "12345");
        laengste.put("muster_name", "Wwwwwwwwwwwwwwwwwwwwwwww");
        assertEquals(de.alle().keySet(), en.alle().keySet());
        for (Map.Entry<String, List<BriefVorlagen.Vorlage>> e : en.alle().entrySet()) {
            List<BriefVorlagen.Vorlage> deutsch = de.alle().get(e.getKey());
            assertEquals(deutsch.size(), e.getValue().size(), e.getKey());
            for (int i = 0; i < deutsch.size(); i++) {
                BriefVorlagen.Vorlage f = e.getValue().get(i);
                String wo = e.getKey() + " #" + i;
                assertEquals(platzhalter(deutsch.get(i)), platzhalter(f), wo + ": andere Platzhalter als auf Deutsch");
                assertEquals(deutsch.get(i).geschenk(), f.geschenk(), wo);
                assertTrue(f.seiten().size() <= 3, wo + ": höchstens drei Seiten");
                BriefVorlagen.Vorlage voll = f.fuellen(laengste);
                for (String seite : voll.seiten()) {
                    assertTrue(seite.length() <= 230, wo + ": Seite zu lang (" + seite.length() + "): " + seite);
                    assertTrue(seite.split("\n", -1).length <= 12, wo + ": zu viele Zeilen");
                }
                assertTrue(voll.titel().length() <= Brief.TITEL_MAX, wo + ": Titel zu lang: " + voll.titel());
            }
        }
    }

    private static Set<String> platzhalter(BriefVorlagen.Vorlage v) {
        Set<String> out = new TreeSet<>();
        Matcher m = PLATZ.matcher(v.titel() + " " + String.join(" ", v.seiten()));
        while (m.find()) out.add(m.group(1));
        return out;
    }
}
