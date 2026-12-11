package dev.pfotenhain.cafe;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.zeit.Season;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Elios Karte aus {@code cafe.yml}: welche Getränke es gibt, was sie kosten und bewirken und in
 * welcher Jahreszeit. Dazu die Regeln für Stempelkarte und Stammgäste. Reine Logik ohne Server.
 */
public final class Karte {

    /** Die Obergrenze für {@code minuten}. */
    public static final int MINUTEN_HOECHSTENS = 120;

    /**
     * Ein Getränk auf der Karte.
     *
     * @param zeit die Jahreszeit, in der es das Getränk gibt; null = immer
     */
    public record Getraenk(String id, long preis, Wirkung wirkung, int minuten, Season zeit) {
        public boolean immer() {
            return zeit == null;
        }

        public boolean gibtEs(Season s) {
            return zeit == null || zeit == s;
        }

        public long millis() {
            return minuten * 60_000L;
        }
    }

    private final Map<String, Getraenk> getraenke;
    private final int stempelkarte;
    private final int stammgast;

    private Karte(Map<String, Getraenk> getraenke, int stempelkarte, int stammgast) {
        this.getraenke = Collections.unmodifiableMap(getraenke);
        this.stempelkarte = stempelkarte;
        this.stammgast = stammgast;
    }

    public static Karte leer() {
        return new Karte(new LinkedHashMap<>(), 0, 3);
    }

    /**
     * @param istGetraenk ob es den Gegenstand in items.yml unter "getraenke" gibt
     */
    public static Karte laden(ConfigurationSection y, Predicate<String> istGetraenk, List<String> probleme) {
        if (y == null) return leer();
        int stempel = Math.max(0, Math.min(100, y.getInt("stempelkarte", 10)));
        int stamm = Math.max(1, Math.min(100, y.getInt("stammgast", 3)));
        Map<String, Getraenk> out = new LinkedHashMap<>();
        ConfigurationSection g = y.getConfigurationSection("getraenke");
        if (g == null) {
            probleme.add(T.t("cafe.yml: Abschnitt getraenke fehlt"));
            return new Karte(out, stempel, stamm);
        }
        for (String id : g.getKeys(false)) {
            ConfigurationSection s = g.getConfigurationSection(id);
            if (s == null) continue;
            if (!istGetraenk.test(id)) {
                probleme.add(T.t("cafe.yml: {0} steht nicht in items.yml unter getraenke", id));
                continue;
            }
            Optional<Wirkung> w = Wirkung.von(s.getString("wirkung"));
            if (w.isEmpty()) {
                probleme.add(T.t("cafe.yml: {0} hat keine bekannte Wirkung ({1})", id, s.getString("wirkung")));
                continue;
            }
            long preis = s.getLong("preis", 0);
            if (preis <= 0) {
                probleme.add(T.t("cafe.yml: {0} braucht einen Preis", id));
                continue;
            }
            int minuten = s.getInt("minuten", 0);
            if (minuten < 1 || minuten > MINUTEN_HOECHSTENS) {
                probleme.add(T.t("cafe.yml: {0}: minuten muss zwischen 1 und {1} liegen", id, MINUTEN_HOECHSTENS));
                minuten = Math.max(1, Math.min(MINUTEN_HOECHSTENS, minuten));
            }
            String zeit = s.getString("zeit", "immer").trim().toLowerCase(Locale.ROOT);
            Season saison = null;
            if (!zeit.equals("immer")) {
                try {
                    saison = Season.valueOf(zeit.replace("ü", "ue").toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    probleme.add(T.t("cafe.yml: {0}: unbekannte Zeit {1} (immer, fruehling, sommer, herbst, winter)", id, zeit));
                    continue;
                }
            }
            out.put(id, new Getraenk(id, preis, w.get(), minuten, saison));
        }
        return new Karte(out, stempel, stamm);
    }

    public Collection<Getraenk> alle() {
        return getraenke.values();
    }

    public Optional<Getraenk> getraenk(String id) {
        return Optional.ofNullable(getraenke.get(id));
    }

    /** Was heute auf der Karte steht: erst alles, was es immer gibt, dann die Getränke der Jahreszeit. */
    public List<Getraenk> heute(Season s) {
        List<Getraenk> out = new ArrayList<>();
        for (Getraenk g : getraenke.values()) {
            if (g.immer()) out.add(g);
        }
        for (Getraenk g : getraenke.values()) {
            if (!g.immer() && g.zeit() == s) out.add(g);
        }
        return out;
    }

    /** Jeder wievielte Becher aufs Haus geht (0 = keine Stempelkarte). */
    public int stempelkarte() {
        return stempelkarte;
    }

    /** Ab so vielen Bestellungen einer Sorte ist sie „das Übliche“. */
    public int stammgast() {
        return stammgast;
    }

    /** Geht der nächste Becher aufs Haus? {@code becher} = wie viele es bisher waren. */
    public static boolean frei(int becher, int jeder) {
        return jeder > 0 && (becher + 1) % jeder == 0;
    }

    /** Wie viele Becher noch bezahlt werden, bevor einer aufs Haus geht (0 = der nächste ist frei). */
    public static int bisFrei(int becher, int jeder) {
        return jeder <= 0 ? -1 : jeder - 1 - Math.floorMod(becher, jeder);
    }

    /**
     * Das Übliche: die am häufigsten bestellte Sorte, sobald es mindestens {@code ab} Bestellungen
     * sind. Bei Gleichstand gewinnt die zuletzt bestellte, sonst die erste in der Reihenfolge.
     */
    public static Optional<String> ueblich(Map<String, Integer> bestellt, String zuletzt, int ab) {
        String beste = null;
        int meiste = 0;
        for (Map.Entry<String, Integer> e : bestellt.entrySet()) {
            int n = e.getValue() == null ? 0 : e.getValue();
            if (n < ab) continue;
            if (n > meiste || (n == meiste && e.getKey().equals(zuletzt))) {
                beste = e.getKey();
                meiste = n;
            }
        }
        return Optional.ofNullable(beste);
    }
}
