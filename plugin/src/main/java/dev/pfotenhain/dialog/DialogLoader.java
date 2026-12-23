package dev.pfotenhain.dialog;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Liest Dialoge aus YAML. Format:
 * <pre>
 * mira.willkommen:
 *   sprecher: mira
 *   seiten:
 *     - "Einfache Seite."
 *     - text: "Seite mit Auswahl?"
 *       auswahl:
 *         - text: "Ja!"
 *           weiter: mira.tour
 *         - text: "Später."
 *           aktion: ["jingle:schade"]
 *   danach: mira.xyz
 *   aktion: ["flag:mira_getroffen"]
 * </pre>
 * {@code weiter} und {@code danach} dürfen auch Listen sein: Dann geht es zufällig bei einem der
 * genannten Dialoge weiter (intern als {@code a|b|c} gespeichert).
 */
public final class DialogLoader {

    private DialogLoader() {
    }

    public static Map<String, Dialog> loadDirectory(Path dir, List<String> problems) throws IOException {
        return loadDirectory(dir, pfad -> true, problems);
    }

    /** Wie {@link #loadDirectory(Path, List)}, aber nur Dateien, deren Pfad im Ordner (mit '/') {@code welche} zulässt. */
    public static Map<String, Dialog> loadDirectory(Path dir, Predicate<String> welche, List<String> problems) throws IOException {
        Map<String, Dialog> all = new LinkedHashMap<>();
        if (!Files.isDirectory(dir)) {
            return all;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")
                    && welche.test(dir.relativize(p).toString().replace('\\', '/'))).sorted().toList()) {
                try (Reader r = Files.newBufferedReader(f)) {
                    YamlConfiguration yaml;
                    try {
                        yaml = yaml(r);
                    } catch (InvalidConfigurationException e) {
                        problems.add(T.t("{0}: kein gültiges YAML: {1}", f.getFileName(), e.getMessage()));
                        continue;
                    }
                    Map<String, Dialog> part = parse(yaml, problems, f.getFileName().toString());
                    for (String id : part.keySet()) {
                        if (all.containsKey(id)) {
                            problems.add(T.t("{0}: Dialog {1} ist doppelt", f.getFileName(), id));
                        }
                    }
                    all.putAll(part);
                }
            }
        }
        return all;
    }

    /**
     * Liest YAML mit '/' als Pfadtrenner: Dialog-IDs enthalten Punkte ({@code mira.gruss.tag}) und
     * dürfen nicht als verschachtelte Abschnitte gelesen werden.
     */
    public static YamlConfiguration yaml(Reader r) throws IOException, InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        y.load(r);
        return y;
    }

    public static Map<String, Dialog> parse(ConfigurationSection root, List<String> problems, String source) {
        Map<String, Dialog> out = new LinkedHashMap<>();
        for (String id : root.getKeys(false)) {
            ConfigurationSection d = root.getConfigurationSection(id);
            if (d == null) {
                problems.add(T.t("{0}: {1} ist kein Abschnitt", source, id));
                continue;
            }
            List<Dialog.Page> pages = new ArrayList<>();
            for (Object o : d.getList("seiten", List.of())) {
                Dialog.Page page = page(o, id, problems, source);
                if (page != null) pages.add(page);
            }
            if (pages.isEmpty()) {
                problems.add(T.t("{0}: {1} hat keine Seiten", source, id));
                continue;
            }
            out.put(id, new Dialog(id, d.getString("sprecher", ""), List.copyOf(pages), target(d.get("danach")),
                    stringList(d.get("aktion"))));
        }
        return out;
    }

    private static Dialog.Page page(Object o, String id, List<String> problems, String source) {
        if (o instanceof String s) {
            return new Dialog.Page(s, List.of(), List.of());
        }
        if (o instanceof Map<?, ?> m) {
            Object text = m.get("text");
            if (text == null) {
                problems.add(T.t("{0}: {1} – Seite ohne text", source, id));
                return null;
            }
            List<Dialog.Choice> choices = new ArrayList<>();
            Object raw = m.get("auswahl");
            if (raw instanceof List<?> list) {
                for (Object c : list) {
                    if (c instanceof String s) {
                        choices.add(new Dialog.Choice(s, null, List.of()));
                    } else if (c instanceof Map<?, ?> cm && cm.get("text") != null) {
                        choices.add(new Dialog.Choice(String.valueOf(cm.get("text")), target(cm.get("weiter")),
                                stringList(cm.get("aktion"))));
                    }
                }
                if (choices.size() > 4) {
                    problems.add(T.t("{0}: {1} – höchstens 4 Antworten, Rest ignoriert", source, id));
                    choices = new ArrayList<>(choices.subList(0, 4));
                }
            }
            return new Dialog.Page(String.valueOf(text), List.copyOf(choices), stringList(m.get("aktion")));
        }
        problems.add(T.t("{0}: {1} – unbekanntes Seitenformat", source, id));
        return null;
    }

    private static List<String> stringList(Object o) {
        if (o == null) return List.of();
        if (o instanceof List<?> l) return l.stream().map(String::valueOf).toList();
        return List.of(String.valueOf(o));
    }

    /** Sprungziel: ein Dialog oder eine Liste (zufällige Wahl), als {@code a|b|c}; leer = keins. */
    static String target(Object o) {
        List<String> ids = stringList(o).stream().map(String::trim).filter(x -> !x.isEmpty()).toList();
        return ids.isEmpty() ? null : String.join("|", ids);
    }
}
