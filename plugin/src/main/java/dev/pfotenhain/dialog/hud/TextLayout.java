package dev.pfotenhain.dialog.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Zeilenumbruch und Seitenaufteilung mit den exakten Zeichenbreiten der Dialogschrift. */
public final class TextLayout {

    /** So viel schlechter als am Satzende blättert es sich nach einem Komma, mitten im Satz und vor einem Symbol um. */
    private static final int NACH_KOMMA = 60;
    private static final int IM_SATZ = 200;
    private static final int VOR_SYMBOL = 300;

    private static final Pattern WORT = Pattern.compile("[^ \n]+");
    /** Kürzel und Ordnungszahlen („Dr. Tamsin“, „3. Dezember“): Hier endet kein Satz. */
    private static final Pattern KUERZEL = Pattern.compile("(?:Dr|Nr|St|Mr|Mrs|Ms|z|B|ca|bzw|\\d{1,2})\\.");

    /** Ein Wort im Text: Anfang und Ende, Breite in Viertelpixeln, harte Umbrüche davor. */
    private record Wort(String text, int von, int bis, int breite, int umbrueche) {

        /** Ein Symbol wie die Eichel oder ein Gedankenstrich: Es gehört zum Wort davor. */
        boolean symbol() {
            return text.codePoints().noneMatch(Character::isLetterOrDigit);
        }
    }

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

    /**
     * Bricht Text in Zeilen von höchstens {@code width} GUI-Pixeln um; harte Umbrüche (\n) bleiben erhalten,
     * überlange Wörter werden geteilt.
     */
    public static List<String> wrap(HudLayout layout, String text, int width) {
        int max = width * layout.teil;
        List<String> out = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (word.isEmpty()) {
                    continue;
                }
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (layout.breite(candidate) <= max) {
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
                while (layout.breite(rest) > max) {
                    int cut = Character.charCount(rest.codePointAt(0));
                    while (cut < rest.length()) {
                        int weiter = cut + Character.charCount(rest.codePointAt(cut));
                        if (layout.breite(rest.substring(0, weiter)) > max) break;
                        cut = weiter;
                    }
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

    /**
     * Teilt einen Text in Bildschirme zu höchstens {@code zeilen} Zeilen, so wenige wie möglich. Braucht er
     * mehrere, wird am Satzende umgeblättert, sonst nach einem Komma und nur zur Not mitten im Satz. Kommen
     * mehrere Stellen infrage, werden die Bildschirme möglichst gleich voll.
     */
    public static List<List<String>> bildschirme(HudLayout layout, String text, int width, int zeilen) {
        List<String> alle = wrap(layout, text, width);
        if (alle.size() <= zeilen) return List.of(List.copyOf(alle));
        List<Wort> w = new ArrayList<>();
        Matcher m = WORT.matcher(text);
        int ende = 0;
        while (m.find()) {
            int umbrueche = (int) text.substring(ende, m.start()).chars().filter(c -> c == '\n').count();
            w.add(new Wort(m.group(), m.start(), m.end(), layout.breite(m.group()), umbrueche));
            ende = m.end();
        }
        int max = width * layout.teil;
        if (w.stream().anyMatch(x -> x.breite() > max)) return paginate(alle, zeilen);

        // Von hinten: Wie geht es ab Wort i am besten weiter? Erst zählen die Bildschirme, dann die Stellen.
        int n = w.size();
        int[] schirme = new int[n + 1];
        int[] kosten = new int[n + 1];
        int[] naechster = new int[n + 1];
        int leerzeichen = layout.breite(" ");
        for (int i = n - 1; i >= 0; i--) {
            schirme[i] = Integer.MAX_VALUE;
            int zeile = 1;
            int x = 0;
            int gefuellt = 0;
            for (int j = i; j < n; j++) {
                Wort wort = w.get(j);
                if (j == i) {
                    x = wort.breite();
                } else if (wort.umbrueche() == 0 && x + leerzeichen + wort.breite() <= max) {
                    x += leerzeichen + wort.breite();
                } else {
                    zeile += Math.max(1, wort.umbrueche());
                    x = wort.breite();
                }
                if (zeile > zeilen) break;
                gefuellt += leerzeichen + wort.breite();
                int leer = 100 - Math.min(100, 100 * gefuellt / (zeilen * max));
                int s = 1 + schirme[j + 1];
                int k = leer * leer / 200 + kosten[j + 1] + (j + 1 < n ? strafe(w, j) : 0);
                if (s < schirme[i] || (s == schirme[i] && k < kosten[i])) {
                    schirme[i] = s;
                    kosten[i] = k;
                    naechster[i] = j + 1;
                }
            }
        }
        List<List<String>> out = new ArrayList<>();
        for (int i = 0; i < n; i = naechster[i]) {
            out.add(List.copyOf(wrap(layout, text.substring(w.get(i).von(), w.get(naechster[i] - 1).bis()), width)));
        }
        return out;
    }

    /** Wie sehr ein Seitenwechsel nach Wort {@code j} stört: am Satzende gar nicht, vor einem Symbol am meisten. */
    private static int strafe(List<Wort> w, int j) {
        Wort danach = w.get(j + 1);
        if (danach.umbrueche() > 0) return 0;
        if (danach.symbol()) return VOR_SYMBOL;
        for (int i = j; i >= 0; i--) {
            String s = w.get(i).text().replaceAll("[“”‘’\"')\\]]+$", "");
            if (s.isEmpty()) continue;
            char c = s.charAt(s.length() - 1);
            if (c == ',' || c == ';' || c == ':' || c == '–') return NACH_KOMMA;
            if (c == '.' || c == '!' || c == '?' || c == '…') {
                if (KUERZEL.matcher(s).matches()) return IM_SATZ;
                return Character.isLowerCase(danach.text().codePointAt(0)) ? NACH_KOMMA : 0;
            }
            if (!w.get(i).symbol()) return IM_SATZ;
        }
        return IM_SATZ;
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
