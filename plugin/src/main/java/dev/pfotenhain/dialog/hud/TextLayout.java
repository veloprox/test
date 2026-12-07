package dev.pfotenhain.dialog.hud;

import java.util.ArrayList;
import java.util.List;

/** Zeilenumbruch und Seitenaufteilung mit den exakten Zeichenbreiten der Dialogschrift. */
public final class TextLayout {

    private TextLayout() {
    }

    /** Ersetzt Zeichen, die die Schrift nicht kennt, durch '?' (Leerzeichen bleiben). */
    public static String sanitize(HudLayout layout, String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n' || cp == ' ' || layout.supports(cp)) {
                sb.appendCodePoint(cp);
            } else if (cp == '\t') {
                sb.append(' ');
            } else {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    /** Bricht Text in Zeilen um; harte Umbrüche (\n) bleiben erhalten, überlange Wörter werden geteilt. */
    public static List<String> wrap(HudLayout layout, String text, int width) {
        List<String> out = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (word.isEmpty()) {
                    continue;
                }
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (layout.width(candidate) <= width) {
                    line.setLength(0);
                    line.append(candidate);
                    continue;
                }
                if (!line.isEmpty()) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                // Wort passt allein nicht: zeichenweise teilen
                String rest = word;
                while (layout.width(rest) > width) {
                    int cut = 0;
                    int w = 0;
                    while (cut < rest.length()) {
                        int cp = rest.codePointAt(cut);
                        int a = layout.advance(cp);
                        if (w + a > width) break;
                        w += a;
                        cut += Character.charCount(cp);
                    }
                    if (cut == 0) cut = Character.charCount(rest.codePointAt(0));
                    out.add(rest.substring(0, cut));
                    rest = rest.substring(cut);
                }
                line.append(rest);
            }
            out.add(line.toString());
        }
        while (out.size() > 1 && out.getLast().isEmpty()) {
            out.removeLast();
        }
        return out;
    }

    /** Teilt Zeilen in Bildschirmseiten zu je {@code perPage} Zeilen. */
    public static List<List<String>> paginate(List<String> lines, int perPage) {
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += perPage) {
            pages.add(List.copyOf(lines.subList(i, Math.min(lines.size(), i + perPage))));
        }
        if (pages.isEmpty()) {
            pages.add(List.of(""));
        }
        return pages;
    }

    /** Die ersten {@code count} Zeichen (Codepoints) einer Seite, für den Schreibmaschinen-Effekt. */
    public static List<String> reveal(List<String> page, int count) {
        List<String> out = new ArrayList<>(page.size());
        int left = count;
        for (String line : page) {
            if (left <= 0) break;
            int n = line.codePointCount(0, line.length());
            if (left >= n) {
                out.add(line);
                left -= n;
            } else {
                out.add(line.substring(0, line.offsetByCodePoints(0, left)));
                left = 0;
            }
        }
        return out;
    }

    public static int length(List<String> page) {
        int n = 0;
        for (String l : page) {
            n += l.codePointCount(0, l.length());
        }
        return n;
    }

    /** Codepoint an Position {@code index} über alle Zeilen der Seite hinweg. */
    public static int codePointAt(List<String> page, int index) {
        int left = index;
        for (String line : page) {
            int n = line.codePointCount(0, line.length());
            if (left < n) {
                return line.codePointAt(line.offsetByCodePoints(0, left));
            }
            left -= n;
        }
        return ' ';
    }
}
