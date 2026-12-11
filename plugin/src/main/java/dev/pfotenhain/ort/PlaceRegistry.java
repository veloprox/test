package dev.pfotenhain.ort;

import dev.pfotenhain.sprache.T;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Logger;

/** Alle Orte aus config.yml (Abschnitt "orte"). Bei Überschneidungen gewinnt der kleinste Bereich. */
public final class PlaceRegistry {

    private final List<Place> places;

    public PlaceRegistry(List<Place> places) {
        this.places = places.stream().sorted(Comparator.comparingLong(Place::volume)).toList();
    }

    public static PlaceRegistry load(ConfigurationSection section, Logger log) {
        List<Place> list = new ArrayList<>();
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection s = section.getConfigurationSection(id);
                if (s == null) continue;
                List<Integer> min = s.getIntegerList("min");
                List<Integer> max = s.getIntegerList("max");
                if (min.size() != 3 || max.size() != 3) {
                    log.warning(T.t("Ort '{0}': min/max brauchen je drei Zahlen [x, y, z]", id));
                    continue;
                }
                DayOfWeek day = null;
                String dayName = s.getString("wochentag", "");
                if (!dayName.isBlank()) {
                    day = parseDay(dayName);
                    if (day == null) log.warning(T.t("Ort '{0}': unbekannter Wochentag {1}", id, dayName));
                }
                list.add(new Place(id, s.getString("welt", "world"),
                        Math.min(min.get(0), max.get(0)), Math.min(min.get(1), max.get(1)), Math.min(min.get(2), max.get(2)),
                        Math.max(min.get(0), max.get(0)), Math.max(min.get(1), max.get(1)), Math.max(min.get(2), max.get(2)),
                        s.getString("musik", ""), s.getString("ambiente", ""), day,
                        s.getInt("von", 0), s.getInt("bis", 24)));
            }
        }
        return new PlaceRegistry(list);
    }

    /** Wochentag auf Deutsch (samstag) oder Englisch (SATURDAY); null = unbekannt. */
    public static DayOfWeek parseDay(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        String[] german = {"montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag", "sonntag"};
        for (int i = 0; i < german.length; i++) {
            if (german[i].equals(n)) return DayOfWeek.of(i + 1);
        }
        try {
            return DayOfWeek.valueOf(n.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Dieselben Orte und dazu eingebaute (z. B. die Lindengasse). */
    public PlaceRegistry mit(List<Place> weitere) {
        List<Place> alle = new ArrayList<>(places);
        alle.addAll(weitere);
        return new PlaceRegistry(alle);
    }

    public Optional<Place> at(String world, double x, double y, double z, DayOfWeek day, int hour) {
        for (Place p : places) {
            if (p.contains(world, x, y, z) && p.activeAt(day, hour)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public List<Place> all() {
        return places;
    }
}
