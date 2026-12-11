package dev.pfotenhain.muster;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Speichert Muster im Datenordner: jedes in {@code muster/<id>.yml}, damit eine Änderung nur eine
 * kleine Datei schreibt. {@code muster/zaehler.yml} merkt sich die nächste freie Nummer, damit keine
 * Nummer zweimal vergeben wird.
 */
public final class MusterAblage {

    private final File ordner;
    private final Logger log;

    public MusterAblage(File ordner, Logger log) {
        this.ordner = ordner;
        this.log = log;
    }

    /** Alle Muster nach Nummer. Kaputte Dateien bleiben liegen und werden gemeldet. */
    public Map<Integer, Muster> laden() {
        Map<Integer, Muster> alle = new TreeMap<>();
        File[] dateien = ordner.listFiles((d, n) -> n.matches("\\d{1,9}\\.yml"));
        if (dateien == null) return alle;
        int kaputt = 0;
        for (File f : dateien) {
            int id = Integer.parseInt(f.getName().substring(0, f.getName().length() - 4));
            Optional<Muster> m = lesen(id, YamlConfiguration.loadConfiguration(f));
            if (m.isPresent()) alle.put(id, m.get());
            else kaputt++;
        }
        if (kaputt > 0) log.warning(T.t("Muster: {0} Dateien in {1}/ sind nicht lesbar.", kaputt, ordner.getName()));
        return alle;
    }

    /** Die nächste freie Nummer (nie kleiner als die größte vorhandene + 1). */
    public int naechste(Map<Integer, Muster> alle) {
        int gespeichert = YamlConfiguration.loadConfiguration(new File(ordner, "zaehler.yml")).getInt("naechste", 1);
        int groesste = alle.isEmpty() ? 0 : alle.keySet().stream().max(Integer::compare).orElse(0);
        return Math.max(Math.max(1, gespeichert), groesste + 1);
    }

    public void zaehler(int naechste) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("naechste", naechste);
        schreiben(y, new File(ordner, "zaehler.yml"));
    }

    public void speichern(Muster m) {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of(T.t("Ein Muster aus Sashas Atelier. Vom Plugin verwaltet."),
                T.t("punkte: 32 × 32 Kartenfarben als Hex, zeilenweise (00 = durchsichtig).")));
        y.set("besitzer", m.besitzer().toString());
        y.set("besitzer-name", m.besitzerName());
        y.set("erstellt", m.erstellt().toString());
        y.set("karte", m.karte);
        fassung(y.createSection("aktuell"), m.aktuell);
        if (m.pruefung != null) fassung(y.createSection("pruefung"), m.pruefung);
        if (m.buch != null) {
            ConfigurationSection b = y.createSection("buch");
            fassung(b, m.buch.fassung);
            b.set("karte", m.buch.karte);
            b.set("sichtbar", m.buch.sichtbar);
            b.set("drucke", m.buch.drucke);
            b.set("von", m.buch.von);
        }
        schreiben(y, datei(m.id()));
    }

    public void loeschen(int id) {
        try {
            Files.deleteIfExists(datei(id).toPath());
        } catch (IOException e) {
            log.warning(T.t("Muster {0} nicht gelöscht: {1}", id, e.getMessage()));
        }
    }

    private File datei(int id) {
        return new File(ordner, id + ".yml");
    }

    private void schreiben(YamlConfiguration y, File f) {
        try {
            if (!ordner.isDirectory()) Files.createDirectories(ordner.toPath());
            y.save(f);
        } catch (IOException e) {
            log.warning(T.t("Muster: {0} nicht gespeichert: {1}", f.getName(), e.getMessage()));
        }
    }

    private static void fassung(ConfigurationSection c, Muster.Fassung f) {
        c.set("name", f.name());
        c.set("punkte", Muster.hex(f.punkte()));
        c.set("zeit", f.zeit().toString());
    }

    static Optional<Muster> lesen(int id, ConfigurationSection y) {
        try {
            UUID besitzer = UUID.fromString(y.getString("besitzer", ""));
            Optional<Muster.Fassung> aktuell = fassung(y.getConfigurationSection("aktuell"));
            if (aktuell.isEmpty()) return Optional.empty();
            Muster m = new Muster(id, besitzer, y.getString("besitzer-name", "?"), aktuell.get(),
                    Instant.parse(y.getString("erstellt", Instant.EPOCH.toString())));
            m.karte = y.getInt("karte", -1);
            m.pruefung = fassung(y.getConfigurationSection("pruefung")).orElse(null);
            ConfigurationSection b = y.getConfigurationSection("buch");
            Optional<Muster.Fassung> buch = fassung(b);
            if (buch.isPresent()) {
                m.buch = new Muster.Buch();
                m.buch.fassung = buch.get();
                m.buch.karte = b.getInt("karte", -1);
                m.buch.sichtbar = b.getBoolean("sichtbar", true);
                m.buch.drucke = Math.max(0, b.getInt("drucke", 0));
                m.buch.von = b.getString("von", "");
            }
            return Optional.of(m);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static Optional<Muster.Fassung> fassung(ConfigurationSection c) {
        if (c == null) return Optional.empty();
        Optional<String> name = Muster.name(c.getString("name", ""));
        Optional<byte[]> punkte = Muster.punkte(c.getString("punkte", ""), Kartenfarben::erlaubt);
        if (name.isEmpty() || punkte.isEmpty()) return Optional.empty();
        Instant zeit;
        try {
            zeit = Instant.parse(c.getString("zeit", ""));
        } catch (RuntimeException e) {
            zeit = Instant.EPOCH;
        }
        return Optional.of(new Muster.Fassung(name.get(), punkte.get(), zeit));
    }
}
