package dev.pfotenhain.sprache;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Die Sprache des Servers: Englisch oder Deutsch (config.yml: sprache). Die Texte im Code sind auf
 * Deutsch geschrieben und dienen als Schlüssel; die englischen Fassungen stehen in sprache/en.yml.
 * Inhaltsdateien (Gegenstände, Nachbarn, Briefe …) haben ihre englischen Texte in sprache/en/, die
 * Dialoge in sprache/en/dialoge/.
 */
public final class Sprache {

    public enum Code {
        DE, EN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Code von(String s) {
            if (s == null) return EN;
            String t = s.trim().toLowerCase(Locale.ROOT);
            return t.startsWith("de") || t.equals("deutsch") || t.equals("german") ? DE : EN;
        }
    }

    /** Bis zum Laden der Config (und in den Tests) gilt Deutsch, die Sprache des Quelltexts. */
    private static volatile Code aktiv = Code.DE;
    private static volatile Map<String, String> englisch = Map.of();
    private static final Set<String> gemeldet = ConcurrentHashMap.newKeySet();
    private static volatile Consumer<String> fehlt = s -> { };

    private Sprache() {
    }

    public static Code aktiv() {
        return aktiv;
    }

    public static boolean englisch() {
        return aktiv == Code.EN;
    }

    /** Stellt die Sprache ein und nimmt die englische Tabelle (deutscher Text → englischer Text). */
    public static void setzen(Code code, Map<String, String> tabelle) {
        englisch = Map.copyOf(tabelle);
        aktiv = code;
        gemeldet.clear();
    }

    /** Wer erfahren soll, dass eine Übersetzung fehlt (einmal pro Text), z. B. das Log. */
    public static void beiFehlendem(Consumer<String> meldung) {
        fehlt = meldung == null ? s -> { } : meldung;
    }

    /** Der Text in der eingestellten Sprache (ohne Platzhalter). Fehlt die Übersetzung: Deutsch. */
    static String text(String deutsch) {
        if (aktiv != Code.EN) return deutsch;
        String en = englisch.get(deutsch);
        if (en != null) return en;
        if (gemeldet.add(deutsch)) fehlt.accept(deutsch);
        return deutsch;
    }

    /** Liest eine Übersetzungstabelle (YAML: "deutscher Text": "englischer Text"). */
    public static Map<String, String> tabelle(Reader r) {
        Object o = yaml().load(r);
        Map<String, String> out = new HashMap<>();
        if (o instanceof Map<?, ?> m) {
            m.forEach((k, v) -> {
                if (k != null && v != null) out.put(String.valueOf(k), String.valueOf(v));
            });
        }
        return out;
    }

    /** Liest die Tabelle aus dem Plugin (sprache/en.yml) und legt eine eigene aus dem Datenordner darüber. */
    public static Map<String, String> tabelle(InputStream eingebaut, Path eigene) throws IOException {
        Map<String, String> t = new HashMap<>();
        if (eingebaut != null) {
            try (Reader r = new InputStreamReader(eingebaut, StandardCharsets.UTF_8)) {
                t.putAll(tabelle(r));
            }
        }
        if (eigene != null && Files.isRegularFile(eigene)) {
            try (Reader r = Files.newBufferedReader(eigene, StandardCharsets.UTF_8)) {
                t.putAll(tabelle(r));
            }
        }
        return t;
    }

    private static Yaml yaml() {
        LoaderOptions o = new LoaderOptions();
        o.setMaxAliasesForCollections(50);
        o.setCodePointLimit(64 * 1024 * 1024);
        return new Yaml(new SafeConstructor(o));
    }

    /**
     * Legt eine Übersetzung über eine Inhaltsdatei: Texte aus {@code oben} ersetzen die gleichen Stellen
     * in {@code unten}. Abschnitte werden zusammengeführt, Listen von Abschnitten Eintrag für Eintrag.
     * Ersetzt werden nur Texte (und Listen von Texten), die es unten schon gibt: Passt der Aufbau nicht
     * mehr (z. B. weil jemand unten einen Eintrag ergänzt hat), bleibt die Stelle, wie sie ist, damit
     * keine Daten verloren gehen. {@code unten} wird dabei verändert.
     */
    public static Map<String, Object> ueberlagern(Map<String, Object> unten, Map<?, ?> oben) {
        for (Map.Entry<?, ?> e : oben.entrySet()) {
            String k = String.valueOf(e.getKey());
            if (!unten.containsKey(k)) continue;
            Object neu = ueberlagert(unten.get(k), e.getValue());
            if (neu != null) unten.put(k, neu);
        }
        return unten;
    }

    /** Der neue Wert für eine Stelle oder {@code null}, wenn sie bleiben soll. */
    private static Object ueberlagert(Object alt, Object neu) {
        if (neu == null || alt == null) return null;
        if (alt instanceof Map<?, ?> a && neu instanceof Map<?, ?> n) {
            return ueberlagern(kopie(a), n);
        }
        if (alt instanceof List<?> a && neu instanceof List<?> n && !a.isEmpty() && a.stream().allMatch(x -> x instanceof Map)) {
            if (a.size() != n.size()) return null;
            List<Object> liste = new ArrayList<>();
            for (int i = 0; i < a.size(); i++) {
                Object ni = n.get(i);
                liste.add(ni instanceof Map<?, ?> nm ? ueberlagern(kopie((Map<?, ?>) a.get(i)), nm) : a.get(i));
            }
            return liste;
        }
        return istText(alt) && istText(neu) ? neu : null;
    }

    /** Ein Text oder eine Liste von Texten (Zahlen, Schalter und Abschnitte bleiben, wie sie sind). */
    private static boolean istText(Object o) {
        if (o instanceof List<?> l) return l.stream().allMatch(x -> x == null || x instanceof String);
        return o instanceof String;
    }

    private static Map<String, Object> kopie(Map<?, ?> m) {
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    /** Liest YAML als verschachtelte Map (für {@link #ueberlagern}). */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> yamlMap(Reader r) {
        Object o = yaml().load(r);
        if (!(o instanceof Map<?, ?> m)) return new LinkedHashMap<>();
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }
}
