package dev.pfotenhain.fest;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Alle Feste aus {@code feste.yml} und welche gerade laufen. Rein rechnerisch. Zeiten gelten in der
 * Ortszeit des Spielers, wie Uhrzeit und Spieltag.
 */
public final class Festkalender {

    /** Effekte, die das Plugin kennt. */
    public static final Set<String> EFFEKTE = Set.of("", "feuerwerk", "blueten", "laternen", "kuerbis", "gluehwuermchen");

    /** Ein laufendes Fest und das Jahr, in dem es begonnen hat (für „einmal pro Fest“). */
    public record Laufend(Fest fest, int jahr) {
        /** Kennung dieses einen Festtermins, z. B. "neujahr.2026". */
        public String termin() {
            return fest.id() + "." + jahr;
        }
    }

    private final List<Fest> feste;

    public Festkalender(List<Fest> feste) {
        this.feste = List.copyOf(feste);
    }

    public List<Fest> feste() {
        return feste;
    }

    public Optional<Fest> fest(String id) {
        return feste.stream().filter(f -> f.id().equals(id)).findFirst();
    }

    /** Die Feste, die zu dieser Ortszeit laufen. */
    public List<Laufend> laufend(LocalDateTime t) {
        List<Laufend> out = new ArrayList<>();
        for (Fest f : feste) {
            int jahr = f.laeuft(t);
            if (jahr >= 0) out.add(new Laufend(f, jahr));
        }
        return out;
    }

    /** Liest {@code feste.yml}. Fehlerhafte Einträge landen in {@code probleme} und werden übersprungen. */
    public static Festkalender laden(YamlConfiguration y, List<String> probleme) {
        List<Fest> out = new ArrayList<>();
        ConfigurationSection sec = y.getConfigurationSection("feste");
        if (sec == null) return new Festkalender(out);
        for (String id : sec.getKeys(false)) {
            ConfigurationSection c = sec.getConfigurationSection(id);
            if (c == null) {
                probleme.add(T.t("feste.{0}: erwartet name, von, bis", id));
                continue;
            }
            try {
                String[] von = zeitpunkt(c.getString("von", ""));
                String[] bis = zeitpunkt(c.getString("bis", ""));
                String effekt = c.getString("effekt", "");
                if (!EFFEKTE.contains(effekt)) {
                    probleme.add(T.t("feste.{0}: unbekannter effekt \"{1}\" ({2})", id, effekt, String.join(", ", EFFEKTE)));
                    effekt = "";
                }
                out.add(new Fest(id, c.getString("name", id), MonthDay.parse("--" + von[0]), LocalTime.parse(von[1]),
                        MonthDay.parse("--" + bis[0]), LocalTime.parse(bis[1]), effekt, c.getString("text", "")));
            } catch (DateTimeParseException | IllegalArgumentException e) {
                probleme.add(T.t("feste.{0}: von/bis bitte als \"MM-TT HH:MM\", z. B. \"12-31 18:00\"", id));
            }
        }
        return new Festkalender(out);
    }

    /** "12-31 18:00" → ["12-31", "18:00"]; ohne Uhrzeit gilt 05:00 (Beginn des Spieltags). */
    static String[] zeitpunkt(String s) {
        String[] t = s.trim().split("\\s+");
        if (t.length == 0 || t[0].isBlank()) throw new IllegalArgumentException("leer");
        String zeit = t.length > 1 ? t[1] : "05:00";
        if (zeit.length() == 4) zeit = "0" + zeit;
        return new String[]{t[0], zeit};
    }
}
