package dev.pfotenhain.wirtschaft;

import dev.pfotenhain.sprache.T;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Ein Laden aus laden.yml: feste Angebote plus jeden Tag eine neue Auswahl.
 *
 * @param taeglich so viele Angebote kommen jeden Tag aus {@code auswahl} dazu
 */
public record Laden(String id, String titel, List<Angebot> immer, int taeglich, List<Angebot> auswahl) {

    /** Ein Angebot: entweder ein Pfotenhain-Gegenstand (item) oder ein Minecraft-Material. */
    public record Angebot(String item, Material material, int menge, int preis) {
        public String schluessel() {
            return item != null ? item : material.name().toLowerCase(Locale.ROOT);
        }
    }

    /** Die Auswahl des Tages: für alle Spieler gleich, jeden Tag anders. */
    public List<Angebot> heute(LocalDate tag) {
        List<Angebot> liste = new ArrayList<>(auswahl);
        long seed = tag.toEpochDay() * 31 + id.hashCode();
        Collections.shuffle(liste, new java.util.Random(new SplittableRandom(seed).nextLong()));
        return List.copyOf(liste.subList(0, Math.min(taeglich, liste.size())));
    }

    /** Läden und Ankaufspreise aus laden.yml. */
    public record Katalog(Map<String, Laden> laeden, Map<Material, Integer> ankauf) {

        public static Katalog load(YamlConfiguration y, java.util.function.Predicate<String> itemExists,
                                   List<String> problems) {
            Map<String, Laden> laeden = new LinkedHashMap<>();
            ConfigurationSection sec = y.getConfigurationSection("laeden");
            if (sec != null) {
                for (String id : sec.getKeys(false)) {
                    ConfigurationSection s = sec.getConfigurationSection(id);
                    if (s == null) continue;
                    laeden.put(id, new Laden(id, s.getString("titel", id),
                            angebote(s.getMapList("immer"), id, itemExists, problems),
                            Math.max(0, s.getInt("taeglich", 0)),
                            angebote(s.getMapList("auswahl"), id, itemExists, problems)));
                }
            }
            Map<Material, Integer> ankauf = new EnumMap<>(Material.class);
            ConfigurationSection a = y.getConfigurationSection("ankauf");
            if (a != null) {
                for (String k : a.getKeys(false)) {
                    Material m = Material.matchMaterial(k);
                    if (m == null || !m.isItem()) problems.add(T.t("ankauf: unbekanntes Material {0}", k));
                    else ankauf.put(m, Math.max(0, a.getInt(k)));
                }
            }
            return new Katalog(Collections.unmodifiableMap(laeden), Collections.unmodifiableMap(ankauf));
        }

        private static List<Angebot> angebote(List<Map<?, ?>> raw, String laden,
                                              java.util.function.Predicate<String> itemExists, List<String> problems) {
            List<Angebot> out = new ArrayList<>();
            for (Map<?, ?> m : raw) {
                Object item = m.get("item");
                Object mat = m.get("material");
                int menge = m.get("menge") instanceof Number n ? n.intValue() : 1;
                int preis = m.get("preis") instanceof Number n ? n.intValue() : -1;
                if (preis <= 0) {
                    problems.add(T.t("{0}: Angebot ohne Preis {1}", laden, m));
                    continue;
                }
                if (item != null) {
                    if (!itemExists.test(item.toString())) problems.add(T.t("{0}: unbekannter Gegenstand {1}", laden, item));
                    else out.add(new Angebot(item.toString(), null, Math.max(1, menge), preis));
                } else if (mat != null) {
                    Material material = Material.matchMaterial(mat.toString());
                    if (material == null || !material.isItem()) problems.add(T.t("{0}: unbekanntes Material {1}", laden, mat));
                    else out.add(new Angebot(null, material, Math.max(1, Math.min(menge, material.getMaxStackSize())), preis));
                } else {
                    problems.add(T.t("{0}: Angebot braucht item oder material", laden));
                }
            }
            return List.copyOf(out);
        }
    }
}
