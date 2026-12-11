package dev.pfotenhain.gemeinde;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.item.Genus;
import dev.pfotenhain.stadt.Bauplan;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Der Katalog der Stadtprojekte aus {@code projekte.yml}. Kaputte Einträge werden übersprungen und
 * als Problem gemeldet, damit ein Tippfehler nicht den ganzen Katalog lahmlegt.
 */
public final class ProjektKatalog {

    /** Größte erlaubte Grundfläche und Höhe eines Bauplans. */
    public static final int MAX_FLAECHE = 15;
    public static final int MAX_HOEHE = 24;
    /** Zeichen für die Stiftertafel (ein Schild) in einem Bauplan. */
    public static final char STIFTERTAFEL = 'Y';

    private final Map<String, Projekt> projekte;

    private ProjektKatalog(Map<String, Projekt> projekte) {
        this.projekte = projekte;
    }

    public static ProjektKatalog leer() {
        return new ProjektKatalog(Map.of());
    }

    public static ProjektKatalog laden(YamlConfiguration y, List<String> probleme) {
        Map<String, Projekt> out = new LinkedHashMap<>();
        ConfigurationSection alle = y.getConfigurationSection("projekte");
        if (alle == null) {
            probleme.add(T.t("Abschnitt \"projekte\" fehlt"));
            return new ProjektKatalog(out);
        }
        for (String id : alle.getKeys(false)) {
            ConfigurationSection c = alle.getConfigurationSection(id);
            if (c == null) continue;
            try {
                out.put(id, lesen(id, c));
            } catch (IllegalArgumentException e) {
                probleme.add(id + ": " + e.getMessage());
            }
        }
        return new ProjektKatalog(Collections.unmodifiableMap(out));
    }

    private static Projekt lesen(String id, ConfigurationSection c) {
        if (!id.matches("[a-z][a-z0-9_]{0,23}")) throw new IllegalArgumentException(T.t("ungültige ID (a-z, 0-9, _)"));
        String name = c.getString("name", "").strip();
        if (name.isEmpty() || name.length() > 24) throw new IllegalArgumentException(T.t("name fehlt oder ist länger als 24 Zeichen"));
        long preis = c.getLong("preis", 0);
        if (preis <= 0) throw new IllegalArgumentException(T.t("preis fehlt"));
        Projekt.Platz platz = Projekt.Platz.von(c.getString("platz"))
                .orElseThrow(() -> new IllegalArgumentException(T.t("platz: land, strand oder bruecke")));
        int note = c.getInt("note", 1);
        if (note < 1 || note > Stadtbericht.MAX_PFOTEN) throw new IllegalArgumentException(T.t("note: 1 bis {0}", Stadtbericht.MAX_PFOTEN));
        String anker = c.getString("anker", platz == Projekt.Platz.BRUECKE ? "vorne" : "mitte");
        if (!anker.equals("vorne") && !anker.equals("mitte")) throw new IllegalArgumentException(T.t("anker: mitte oder vorne"));
        Map<Character, String> zeichen = new HashMap<>();
        ConfigurationSection z = c.getConfigurationSection("zeichen");
        if (z == null) throw new IllegalArgumentException(T.t("zeichen fehlen"));
        for (String k : z.getKeys(false)) {
            if (k.length() != 1 || k.equals(" ") || k.equals(".")) {
                throw new IllegalArgumentException(T.t("Zeichen \"{0}\" muss genau ein Buchstabe sein (in Anführungszeichen)", k));
            }
            String block = z.getString(k, "").strip();
            if (!block.startsWith("minecraft:")) throw new IllegalArgumentException(T.t("Zeichen {0}: Block mit minecraft: angeben", k));
            zeichen.put(k.charAt(0), block);
        }
        String tafel = zeichen.get(STIFTERTAFEL);
        if (tafel != null && !tafel.contains("_sign")) throw new IllegalArgumentException(T.t("Y ist die Stiftertafel und muss ein Schild sein"));
        List<List<String>> schichten = new ArrayList<>();
        for (Object o : c.getList("schichten", List.of())) {
            if (!(o instanceof List<?> reihen)) throw new IllegalArgumentException(T.t("schichten: Liste von Listen erwartet"));
            List<String> s = new ArrayList<>();
            for (Object r : reihen) s.add(String.valueOf(r));
            schichten.add(s);
        }
        if (schichten.size() < 2 || schichten.getFirst().isEmpty()) {
            throw new IllegalArgumentException(T.t("mindestens zwei Schichten (Boden und darüber)"));
        }
        Bauplan plan = new Bauplan(id, zeichen, schichten);
        if (plan.breite() > MAX_FLAECHE || plan.tiefe() > MAX_FLAECHE || plan.hoehe() > MAX_HOEHE) {
            throw new IllegalArgumentException(T.t("zu groß (höchstens {0} × {1} × {2})", MAX_FLAECHE, MAX_FLAECHE, MAX_HOEHE));
        }
        if (plan.finde(STIFTERTAFEL).size() > 1) throw new IllegalArgumentException(T.t("höchstens eine Stiftertafel"));
        if (platz == Projekt.Platz.BRUECKE && plan.tiefe() < 5) throw new IllegalArgumentException(T.t("Brücken brauchen mindestens 5 Reihen"));
        String symbol = c.getString("symbol", "BRICKS").strip().toUpperCase(java.util.Locale.ROOT);
        return new Projekt(id, name, Genus.of(c.getString("genus")), preis, platz, note, symbol,
                c.getString("text", "").strip(), plan, anker.equals("vorne"));
    }

    public Collection<Projekt> alle() {
        return projekte.values();
    }

    public Optional<Projekt> projekt(String id) {
        return Optional.ofNullable(id == null ? null : projekte.get(id));
    }

    /** Was bei dieser Stadtnote (1–5 Pfoten) angeboten wird, in der Reihenfolge der Datei. */
    public List<Projekt> angebot(int note) {
        return projekte.values().stream().filter(p -> p.note() <= note).toList();
    }

    /** Alle Block-Texte aller Pläne in allen vier Drehungen (zum Prüfen beim Start). */
    public List<String> alleBloecke() {
        java.util.LinkedHashSet<String> alle = new java.util.LinkedHashSet<>();
        for (Projekt p : projekte.values()) {
            for (int v = 0; v < 4; v++) alle.addAll(p.plan().gedreht(v).palette().values());
        }
        return new ArrayList<>(alle);
    }

    /** Entfernt Projekte, deren Blöcke Minecraft nicht kennt (Prüfung beim Serverstart). */
    public ProjektKatalog ohne(java.util.Set<String> kaputt) {
        if (kaputt.isEmpty()) return this;
        Map<String, Projekt> rest = new LinkedHashMap<>(projekte);
        kaputt.forEach(rest::remove);
        return new ProjektKatalog(Collections.unmodifiableMap(rest));
    }
}
