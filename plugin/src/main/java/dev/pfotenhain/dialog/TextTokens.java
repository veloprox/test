package dev.pfotenhain.dialog;

import dev.pfotenhain.sprache.T;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ersetzt Platzhalter wie {spieler}, {stadt}, {gruss} und Icons wie {eichel} im Dialogtext. */
public final class TextTokens {

    private static final Pattern TOKEN = Pattern.compile("\\{([a-z_]+)}");

    /** Ersatz für Icons auf Bedrock (dort gibt es die Java-Bitmapschrift nicht). */
    public static final Map<String, String> BEDROCK_ICONS = Map.ofEntries(
            Map.entry("eichel", T.k("Eicheln")), Map.entry("herz", "♥"),
            Map.entry("stern", "★"), Map.entry("note", "♪"), Map.entry("sonne", "☀"), Map.entry("wolke", "☁"),
            Map.entry("regen", "☂"), Map.entry("schnee", "❄"), Map.entry("blume", "✿"), Map.entry("brief", "✉"),
            Map.entry("mond", "☾"));

    private TextTokens() {
    }

    public static String apply(String text, Map<String, String> vars, Map<String, String> icons, boolean bedrock) {
        Matcher m = TOKEN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String name = m.group(1);
            String rep;
            if (vars.containsKey(name)) {
                rep = vars.get(name);
            } else if (icons.containsKey(name)) {
                rep = !bedrock ? icons.get(name) : name.equals("eichel") ? T.t(BEDROCK_ICONS.get(name)) : BEDROCK_ICONS.getOrDefault(name, "");
            } else {
                rep = m.group(0);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        String out = sb.toString();
        return bedrock ? out.replaceAll(" {2,}", " ").trim() : out;
    }
}
