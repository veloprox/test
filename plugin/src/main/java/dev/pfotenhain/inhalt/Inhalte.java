package dev.pfotenhain.inhalt;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Hält die mitgelieferten Dateien im Datenordner (Dialoge, Figuren, Inhalte, config.yml) bei Updates
 * aktuell, ohne Änderungen der Admins zu überschreiben.
 *
 * <p>In {@code inhalte-stand.txt} merkt sich das Plugin, welche Fassung jeder Datei es zuletzt
 * mitgebracht hat. Bringt eine neue Version eine neue Fassung mit, gilt:
 * <ul>
 *   <li>Datei unverändert (gleich der zuletzt mitgebrachten oder einer bekannten alten Fassung):
 *       wird ersetzt.</li>
 *   <li>Datei geändert: bleibt, wie sie ist. Die neue Fassung liegt als {@code <datei>.neu} daneben.
 *       config.yml und npcs.yml werden stattdessen um fehlende Einträge ergänzt.</li>
 * </ul>
 * Bekannte alte Fassungen (aus der Zeit vor {@code inhalte-stand.txt}) stehen in
 * {@code inhalte-fassungen.txt} im Plugin; erzeugt mit {@code tools/inhalte_fassungen.py}.
 */
public final class Inhalte {

    /** Dateien voller Baupläne: Ein Haus oder Bauwerk kommt immer ganz aus einer Fassung, nie gemischt. */
    private static final Set<String> BAUPLAENE = Set.of("lindengasse.yml", "projekte.yml");

    public static final String STAND = "inhalte-stand.txt";
    public static final String FASSUNGEN = "inhalte-fassungen.txt";

    public enum Aktion {
        /** Datei fehlte und wurde angelegt. */
        ANGELEGT,
        /** Datei ist schon die mitgebrachte Fassung. */
        AKTUELL,
        /** Unveränderte alte Fassung durch die neue ersetzt. */
        AKTUALISIERT,
        /** Geänderte Datei um fehlende Einträge ergänzt (config.yml, npcs.yml). */
        ERGAENZT,
        /** Geänderte Datei behalten, neue Fassung als .neu daneben gelegt. */
        NEU_DANEBEN,
        /** Geänderte Datei, und seit dem letzten Abgleich kam nichts Neues dazu. */
        BEHALTEN
    }

    /** Was mit einer Datei geschehen ist; {@code ergaenzt} nennt die neuen Schlüssel. */
    public record Ergebnis(String pfad, Aktion aktion, List<String> ergaenzt) {
    }

    /** Wie mit einer geänderten Datei umgegangen wird, wenn eine neue Fassung kommt. */
    public enum Art {
        /** Neue Fassung als .neu daneben legen (Dialoge, Inhalte). */
        DANEBEN,
        /** Fehlende Einträge ergänzen (Einstellungen, Figuren mit gespeicherten Positionen). */
        ERGAENZEN
    }

    private Inhalte() {
    }

    /**
     * Die Entscheidung für eine Datei, ohne Dateizugriffe.
     *
     * @param datei   Prüfsumme der Datei im Datenordner, null wenn sie fehlt
     * @param jar     Prüfsumme der mitgebrachten Fassung
     * @param zuletzt Prüfsumme der beim letzten Abgleich mitgebrachten Fassung, null wenn unbekannt
     * @param alt     Prüfsummen bekannter alter Fassungen dieser Datei
     */
    static Aktion entscheiden(String datei, String jar, String zuletzt, Set<String> alt, Art art) {
        if (datei == null) return Aktion.ANGELEGT;
        if (datei.equals(jar)) return Aktion.AKTUELL;
        if (jar.equals(zuletzt)) return Aktion.BEHALTEN;
        if (datei.equals(zuletzt) || alt.contains(datei)) return Aktion.AKTUALISIERT;
        return art == Art.ERGAENZEN ? Aktion.ERGAENZT : Aktion.NEU_DANEBEN;
    }

    /**
     * Gleicht alle Dateien ab und schreibt den neuen Stand.
     *
     * @param ordner  Datenordner des Plugins
     * @param dateien Pfade (relativ, mit '/') und wie mit geänderten Fassungen umzugehen ist
     * @param quelle  liest eine Datei aus dem Plugin (null, wenn es sie nicht gibt)
     */
    public static List<Ergebnis> abgleichen(Path ordner, Map<String, Art> dateien, Function<String, InputStream> quelle)
            throws IOException {
        Map<String, Set<String>> alt = new HashMap<>();
        try (InputStream in = quelle.apply(FASSUNGEN)) {
            if (in != null) alt = lesen(in);
        }
        Path standDatei = ordner.resolve(STAND);
        Map<String, String> stand = new TreeMap<>();
        if (Files.isRegularFile(standDatei)) {
            try (InputStream in = Files.newInputStream(standDatei)) {
                lesen(in).forEach((pfad, summen) -> stand.put(pfad, summen.iterator().next()));
            }
        }
        List<Ergebnis> out = new ArrayList<>();
        for (Map.Entry<String, Art> e : dateien.entrySet()) {
            String pfad = e.getKey();
            byte[] jar;
            try (InputStream in = quelle.apply(pfad)) {
                if (in == null) continue;
                jar = in.readAllBytes();
            }
            Path ziel = ordner.resolve(pfad);
            Path neu = ziel.resolveSibling(ziel.getFileName() + ".neu");
            String jarSumme = summe(jar);
            String dateiSumme = Files.isRegularFile(ziel) ? summe(Files.readAllBytes(ziel)) : null;
            Aktion a = entscheiden(dateiSumme, jarSumme, stand.get(pfad), alt.getOrDefault(pfad, Set.of()), e.getValue());
            List<String> ergaenzt = List.of();
            switch (a) {
                case ANGELEGT, AKTUALISIERT -> {
                    schreiben(ziel, jar);
                    Files.deleteIfExists(neu);
                }
                case AKTUELL -> Files.deleteIfExists(neu);
                case NEU_DANEBEN -> schreiben(neu, jar);
                case ERGAENZT -> {
                    try {
                        ergaenzt = ergaenzen(ziel, jar);
                    } catch (InvalidConfigurationException ex) {
                        // kaputte Datei des Admins: nicht anfassen, neue Fassung daneben legen
                        schreiben(neu, jar);
                        a = Aktion.NEU_DANEBEN;
                    }
                }
                case BEHALTEN -> {
                }
            }
            stand.put(pfad, jarSumme);
            out.add(new Ergebnis(pfad, a, ergaenzt));
        }
        StringBuilder b = new StringBuilder(T.t("# Pfotenhain merkt sich hier, welche Fassung der mitgelieferten Dateien\n# zuletzt mitkam. So erkennt es bei Updates, ob du eine Datei geändert hast. Bitte nicht ändern.\n"));
        stand.forEach((pfad, s) -> b.append(s).append("  ").append(pfad).append('\n'));
        schreiben(standDatei, b.toString().getBytes(StandardCharsets.UTF_8));
        return out;
    }

    /**
     * Ergänzt eine YAML-Datei um alle Einträge der neuen Fassung, die ihr fehlen (samt Kommentaren).
     * Vorhandene Werte bleiben, wie sie sind.
     *
     * @return die ergänzten Schlüssel (jeweils der oberste fehlende)
     */
    static List<String> ergaenzen(Path datei, byte[] jar) throws IOException, InvalidConfigurationException {
        YamlConfiguration neu = new YamlConfiguration();
        neu.loadFromString(new String(jar, StandardCharsets.UTF_8));
        YamlConfiguration alt = new YamlConfiguration();
        alt.options().width(4096);
        alt.loadFromString(Files.readString(datei, StandardCharsets.UTF_8));
        List<String> dazu = new ArrayList<>();
        Set<String> neueAbschnitte = new HashSet<>();
        for (String key : neu.getKeys(true)) {
            if (alt.contains(key)) continue;
            int punkt = key.lastIndexOf('.');
            String eltern = punkt < 0 ? null : key.substring(0, punkt);
            // nie einen Wert des Admins in einen Abschnitt verwandeln
            if (eltern != null && !alt.isConfigurationSection(eltern)) continue;
            if (neu.isConfigurationSection(key)) {
                alt.createSection(key);
                neueAbschnitte.add(key);
            } else {
                alt.set(key, neu.get(key));
            }
            alt.setComments(key, neu.getComments(key));
            alt.setInlineComments(key, neu.getInlineComments(key));
            if (eltern == null || !neueAbschnitte.contains(eltern)) dazu.add(key);
        }
        if (!dazu.isEmpty()) schreiben(datei, alt.saveToString().getBytes(StandardCharsets.UTF_8));
        return dazu;
    }

    /**
     * Liest eine Inhaltsdatei aus dem Datenordner. Hat der Admin sie geändert und liegt die neue Fassung noch
     * als {@code <datei>.neu} daneben, kommen Einträge dazu, die es nur dort gibt (neue Gegenstände, Briefe,
     * Häuser der Lindengasse …). Was schon da ist, bleibt, auch Listen. Ohne .neu-Datei gilt die Datei allein.
     */
    public static YamlConfiguration laden(File datei) {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei);
        File neu = new File(datei.getPath() + ".neu");
        if (!neu.isFile() || y.getKeys(false).isEmpty()) return y;
        fehlendesDazu(y, YamlConfiguration.loadConfiguration(neu), BAUPLAENE.contains(datei.getName()) ? 2 : Integer.MAX_VALUE);
        return y;
    }

    /** Legt in {@code y} an, was es nur in {@code n} gibt; ab {@code ebenen} Schritten nach unten nur noch ganze Einträge. */
    private static void fehlendesDazu(ConfigurationSection y, ConfigurationSection n, int ebenen) {
        for (String k : n.getKeys(false)) {
            ConfigurationSection s = n.getConfigurationSection(k);
            if (!y.contains(k)) {
                if (s == null) y.set(k, n.get(k));
                else fehlendesDazu(y.createSection(k), s, Integer.MAX_VALUE);
            } else if (s != null && ebenen > 1 && y.isConfigurationSection(k)) {
                fehlendesDazu(y.getConfigurationSection(k), s, ebenen - 1);
            }
        }
    }

    /** Liest Zeilen "prüfsumme  pfad" (wie sha256sum); # beginnt einen Kommentar. */
    static Map<String, Set<String>> lesen(InputStream in) throws IOException {
        Map<String, Set<String>> out = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String zeile;
            while ((zeile = r.readLine()) != null) {
                zeile = zeile.strip();
                if (zeile.isEmpty() || zeile.startsWith("#")) continue;
                String[] teile = zeile.split("\\s+", 2);
                if (teile.length == 2 && teile[0].matches("[0-9a-f]{64}")) {
                    out.computeIfAbsent(teile[1], k -> new LinkedHashSet<>()).add(teile[0]);
                }
            }
        }
        return out;
    }

    static String summe(byte[] daten) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(daten));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void schreiben(Path ziel, byte[] daten) throws IOException {
        Files.createDirectories(ziel.getParent());
        Path tmp = ziel.resolveSibling(ziel.getFileName() + ".tmp");
        Files.write(tmp, daten);
        try {
            Files.move(tmp, ziel, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(tmp, ziel, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
