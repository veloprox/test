package dev.pfotenhain.melden;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Alle Meldungen, gespeichert in {@code meldungen.yml}. Wer meldet, hat höchstens
 * {@value #OFFEN_HOECHSTENS} offene Meldungen, meldet niemanden doppelt und nicht sich selbst. Von den
 * erledigten bleiben die neuesten {@value #ERLEDIGTE_BEHALTEN}.
 */
public final class Meldungen {

    public static final int OFFEN_HOECHSTENS = 5;
    public static final int TEXT_MAX = 200;
    public static final int ERLEDIGTE_BEHALTEN = 300;

    public enum Ergebnis { OK, SELBST, DOPPELT, ZU_VIELE }

    private final File datei;
    private final Logger log;
    private final Map<Integer, Meldung> alle = new TreeMap<>();
    private int naechste = 1;

    public Meldungen(File datei, Logger log) {
        this.datei = datei;
        this.log = log;
    }

    /** Darf {@code von} das melden? Bei einem Muster ist {@code ziel} die Person, der es gehört. */
    public Ergebnis pruefen(UUID von, Meldung.Art art, UUID ziel, int muster) {
        if (von.equals(ziel)) return Ergebnis.SELBST;
        int offen = 0;
        for (Meldung m : alle.values()) {
            if (!m.offen() || !m.von().equals(von)) continue;
            offen++;
            if (m.art() == art && (art == Meldung.Art.SPIELER ? m.ziel().equals(ziel) : m.muster() == muster)) {
                return Ergebnis.DOPPELT;
            }
        }
        return offen >= OFFEN_HOECHSTENS ? Ergebnis.ZU_VIELE : Ergebnis.OK;
    }

    /** Legt eine Meldung an (vorher {@link #pruefen} fragen) und räumt alte erledigte weg. */
    public Meldung melden(UUID von, String vonName, Meldung.Art art, UUID ziel, String zielName, int muster,
                          String musterName, Meldung.Grund grund, String text, String ort, Instant jetzt) {
        Meldung m = new Meldung(naechste++, jetzt, von, vonName, art, ziel, zielName, muster, musterName,
                grund.passt(art) ? grund : Meldung.Grund.ANDERES, text(text), ort == null ? "" : ort);
        alle.put(m.id(), m);
        aufraeumen();
        return m;
    }

    public Optional<Meldung> meldung(int id) {
        return Optional.ofNullable(alle.get(id));
    }

    /** Offene Meldungen, die neuesten zuerst. */
    public List<Meldung> offen() {
        return alle.values().stream().filter(Meldung::offen)
                .sorted(Comparator.comparing(Meldung::zeit).thenComparing(Meldung::id).reversed()).toList();
    }

    /** Erledigte Meldungen, die zuletzt erledigten zuerst. */
    public List<Meldung> erledigte() {
        return alle.values().stream().filter(m -> !m.offen())
                .sorted(Comparator.comparing((Meldung m) -> m.erledigt).thenComparing(Meldung::id).reversed()).toList();
    }

    public int offenVon(UUID von) {
        return (int) alle.values().stream().filter(m -> m.offen() && m.von().equals(von)).count();
    }

    /** @return false, wenn es die Meldung nicht gibt oder sie schon erledigt ist */
    public boolean erledigen(int id, String von, Instant jetzt) {
        Meldung m = alle.get(id);
        if (m == null || !m.offen()) return false;
        m.erledigt = jetzt;
        m.erledigtVon = von;
        aufraeumen();
        return true;
    }

    /** Alle offenen Meldungen zu einem Muster (etwa nachdem es entfernt wurde). */
    public List<Meldung> offenZuMuster(int muster) {
        return offen().stream().filter(m -> m.art() == Meldung.Art.MUSTER && m.muster() == muster).toList();
    }

    private void aufraeumen() {
        List<Meldung> erledigt = erledigte();
        for (int i = ERLEDIGTE_BEHALTEN; i < erledigt.size(); i++) alle.remove(erledigt.get(i).id());
    }

    /** Eigene Worte: ohne Steuerzeichen, Leerraum zusammengefasst, höchstens {@value #TEXT_MAX} Zeichen. */
    static String text(String roh) {
        if (roh == null) return "";
        String t = roh.replaceAll("[\\p{Cc}\\p{Cf}\\p{Co}\\p{Cn}]", " ").replaceAll("\\s+", " ").strip();
        if (t.codePointCount(0, t.length()) > TEXT_MAX) {
            t = t.substring(0, t.offsetByCodePoints(0, TEXT_MAX - 1)).strip() + "…";
        }
        return t;
    }

    // ---- Speichern ------------------------------------------------------------------------------

    public void laden() {
        alle.clear();
        if (!datei.isFile()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(datei);
        ConfigurationSection liste = y.getConfigurationSection("meldungen");
        int kaputt = 0;
        int groesste = 0;
        if (liste != null) {
            for (String schluessel : liste.getKeys(false)) {
                Optional<Meldung> m = lesen(schluessel, liste.getConfigurationSection(schluessel));
                if (m.isEmpty()) {
                    kaputt++;
                    continue;
                }
                alle.put(m.get().id(), m.get());
                groesste = Math.max(groesste, m.get().id());
            }
        }
        naechste = Math.max(Math.max(1, y.getInt("naechste", 1)), groesste + 1);
        if (kaputt > 0) log.warning(T.t("meldungen.yml: {0} Meldungen sind nicht lesbar.", kaputt));
    }

    public void speichern() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Meldungen an das Team (/pfote melden, Übersicht: /pfote meldungen)."),
                T.t("Vom Plugin verwaltet.")));
        y.set("naechste", naechste);
        ConfigurationSection liste = y.createSection("meldungen");
        for (Meldung m : alle.values()) {
            ConfigurationSection c = liste.createSection(String.valueOf(m.id()));
            c.set("zeit", m.zeit().toString());
            c.set("von", m.von().toString());
            c.set("von-name", m.vonName());
            c.set("art", m.art().name().toLowerCase(java.util.Locale.ROOT));
            c.set("ziel", m.ziel().toString());
            c.set("ziel-name", m.zielName());
            if (m.art() == Meldung.Art.MUSTER) {
                c.set("muster", m.muster());
                c.set("muster-name", m.musterName());
            }
            c.set("grund", m.grund().id());
            if (!m.text().isEmpty()) c.set("text", m.text());
            if (!m.ort().isEmpty()) c.set("ort", m.ort());
            if (!m.offen()) {
                c.set("erledigt", m.erledigt.toString());
                c.set("erledigt-von", m.erledigtVon());
            }
        }
        try {
            Files.createDirectories(datei.toPath().toAbsolutePath().getParent());
            y.save(datei);
        } catch (IOException e) {
            log.warning(T.t("meldungen.yml nicht gespeichert: {0}", e.getMessage()));
        }
    }

    private static Optional<Meldung> lesen(String schluessel, ConfigurationSection c) {
        if (c == null) return Optional.empty();
        try {
            int id = Integer.parseInt(schluessel);
            Meldung.Art art = Meldung.Art.valueOf(c.getString("art", "").toUpperCase(java.util.Locale.ROOT));
            Meldung m = new Meldung(id, Instant.parse(c.getString("zeit", "")), UUID.fromString(c.getString("von", "")),
                    c.getString("von-name", "?"), art, UUID.fromString(c.getString("ziel", "")),
                    c.getString("ziel-name", "?"), c.getInt("muster", -1), c.getString("muster-name", ""),
                    Meldung.Grund.lesen(c.getString("grund", "")).orElse(Meldung.Grund.ANDERES),
                    text(c.getString("text", "")), c.getString("ort", ""));
            String erledigt = c.getString("erledigt");
            if (erledigt != null) {
                m.erledigt = Instant.parse(erledigt);
                m.erledigtVon = c.getString("erledigt-von", "");
            }
            return Optional.of(m);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
