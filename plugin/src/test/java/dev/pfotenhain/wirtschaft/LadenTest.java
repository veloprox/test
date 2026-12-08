package dev.pfotenhain.wirtschaft;

import dev.pfotenhain.item.ItemCatalog;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prüft laden.yml. {@link Laden.Katalog#load} braucht einen laufenden Server ({@code Material#isItem}
 * fragt die Registry), deshalb liest der Test die Angebote selbst und prüft die Namen über
 * {@link Material#matchMaterial}, das ohne Server auskommt.
 */
class LadenTest {

    static final Path RES = Path.of("src", "main", "resources");
    private static ItemCatalog catalog;
    private static final Map<String, Laden> LAEDEN = new LinkedHashMap<>();
    private static final Map<Material, Integer> ANKAUF = new LinkedHashMap<>();
    private static final List<String> PROBLEME = new ArrayList<>();

    @BeforeAll
    static void load() {
        catalog = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), PROBLEME);
        YamlConfiguration y = YamlConfiguration.loadConfiguration(RES.resolve("laden.yml").toFile());
        ConfigurationSection sec = y.getConfigurationSection("laeden");
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            LAEDEN.put(id, new Laden(id, s.getString("titel", id), angebote(id, s.getMapList("immer")),
                    s.getInt("taeglich"), angebote(id, s.getMapList("auswahl"))));
        }
        ConfigurationSection a = y.getConfigurationSection("ankauf");
        for (String k : a.getKeys(false)) {
            Material m = Material.matchMaterial(k);
            if (m == null) PROBLEME.add("ankauf: " + k);
            else ANKAUF.put(m, a.getInt(k));
        }
    }

    private static List<Laden.Angebot> angebote(String laden, List<Map<?, ?>> raw) {
        List<Laden.Angebot> out = new ArrayList<>();
        for (Map<?, ?> m : raw) {
            int menge = m.get("menge") instanceof Number n ? n.intValue() : 1;
            int preis = m.get("preis") instanceof Number n ? n.intValue() : -1;
            if (preis <= 0 || menge <= 0 || menge > 64) PROBLEME.add(laden + ": Preis/Menge " + m);
            if (m.get("item") != null) {
                String item = m.get("item").toString();
                if (catalog.item(item).isEmpty()) PROBLEME.add(laden + ": unbekannter Gegenstand " + item);
                out.add(new Laden.Angebot(item, null, menge, preis));
            } else {
                Material mat = m.get("material") == null ? null : Material.matchMaterial(m.get("material").toString());
                if (mat == null) PROBLEME.add(laden + ": unbekanntes Material " + m);
                else out.add(new Laden.Angebot(null, mat, menge, preis));
            }
        }
        return out;
    }

    @Test
    void everyOfferIsKnown() {
        assertEquals(List.of(), PROBLEME);
        assertTrue(LAEDEN.keySet().containsAll(Set.of("kiko", "juniper")));
        Set<String> immer = new HashSet<>();
        LAEDEN.get("kiko").immer().forEach(a -> immer.add(a.schluessel()));
        // Ohne Netz, Angel und Schaufel kann niemand Eicheln verdienen.
        assertTrue(immer.containsAll(Set.of("netz", "fishing_rod", "stone_shovel")), immer.toString());
        assertTrue(ANKAUF.size() >= 10);
    }

    @Test
    void dailyStockIsTheSameForEveryoneAndChangesOverTheWeek() {
        LocalDate tag = LocalDate.of(2026, 12, 8);
        for (Laden l : LAEDEN.values()) {
            List<Laden.Angebot> heute = l.heute(tag);
            assertEquals(heute, l.heute(tag), l.id());
            assertEquals(Math.min(l.taeglich(), l.auswahl().size()), heute.size(), l.id());
            assertEquals(heute.size(), new HashSet<>(heute).size(), l.id() + ": doppelt");
            assertTrue(l.auswahl().containsAll(heute));
            Set<List<Laden.Angebot>> woche = new HashSet<>();
            for (int i = 0; i < 7; i++) woche.add(l.heute(tag.plusDays(i)));
            assertTrue(woche.size() >= 5, l.id() + ": zu wenig Abwechslung");
        }
    }

    @Test
    void sellingNeverBeatsBuying() {
        // Was man kaufen kann, darf man nicht für mehr zurückverkaufen, sonst druckt man Eicheln.
        List<String> fehler = new ArrayList<>();
        for (Laden l : LAEDEN.values()) {
            List<Laden.Angebot> alle = new ArrayList<>(l.immer());
            alle.addAll(l.auswahl());
            for (Laden.Angebot a : alle) {
                int stueckpreis = Math.max(1, a.preis() / a.menge());
                int ankauf = a.material() != null ? ANKAUF.getOrDefault(a.material(), 0)
                        : catalog.item(a.item()).map(d -> d.preis()).orElse(0);
                if (ankauf >= stueckpreis) fehler.add(l.id() + ": " + a.schluessel() + " " + ankauf + " >= " + stueckpreis);
            }
        }
        assertEquals(List.of(), fehler);
    }
}
