package dev.pfotenhain.item;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.natur.Kreatur;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Alle Gegenstände und Kreaturen aus items.yml und kreaturen.yml. */
public final class ItemCatalog {

    /**
     * Blöcke, die eine Tapete tragen dürfen: gewachstes Kupfer, das das Ressourcenpaket umfärbt
     * (tools/pack/tapeten.py). waxed_oxidized_cut_copper fehlt mit Absicht, daraus sind die
     * Kupferdächer von Rathaus und Lindengasse.
     */
    public static final List<String> TAPETEN_TRAEGER = List.of("waxed_copper_block", "waxed_exposed_copper",
            "waxed_weathered_copper", "waxed_oxidized_copper", "waxed_cut_copper", "waxed_exposed_cut_copper",
            "waxed_weathered_cut_copper", "waxed_chiseled_copper", "waxed_exposed_chiseled_copper",
            "waxed_weathered_chiseled_copper", "waxed_oxidized_chiseled_copper");

    private final Map<String, ItemDef> items = new LinkedHashMap<>();
    private final Map<String, Kreatur> kreaturen = new LinkedHashMap<>();
    /** Tapete → Block, der sie trägt ("minecraft:waxed_copper_block") */
    private final Map<String, String> tapeten = new LinkedHashMap<>();

    public static ItemCatalog load(YamlConfiguration itemsYml, YamlConfiguration kreaturenYml, List<String> problems) {
        ItemCatalog c = new ItemCatalog();
        c.readKreaturen(kreaturenYml.getConfigurationSection("fische"), Kreatur.Art.FISCH, problems);
        c.readKreaturen(kreaturenYml.getConfigurationSection("insekten"), Kreatur.Art.INSEKT, problems);
        c.readItems(itemsYml.getConfigurationSection("fossilien"), ItemDef.Gruppe.FOSSIL, problems);
        c.readItems(itemsYml.getConfigurationSection("kram"), ItemDef.Gruppe.KRAM, problems);
        c.readItems(itemsYml.getConfigurationSection("werkzeug"), ItemDef.Gruppe.WERKZEUG, problems);
        c.readItems(itemsYml.getConfigurationSection("essen"), ItemDef.Gruppe.ESSEN, problems);
        c.readItems(itemsYml.getConfigurationSection("obst"), ItemDef.Gruppe.OBST, problems);
        c.readItems(itemsYml.getConfigurationSection("getraenke"), ItemDef.Gruppe.GETRAENK, problems);
        c.readItems(itemsYml.getConfigurationSection("kurios"), ItemDef.Gruppe.KURIOS, problems);
        c.readItems(itemsYml.getConfigurationSection("accessoires"), ItemDef.Gruppe.ACCESSOIRE, problems);
        c.readItems(itemsYml.getConfigurationSection("tapeten"), ItemDef.Gruppe.TAPETE, problems);
        c.readItems(itemsYml.getConfigurationSection("gui"), ItemDef.Gruppe.GUI, problems);
        return c;
    }

    private void readKreaturen(ConfigurationSection sec, Kreatur.Art art, List<String> problems) {
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            try {
                Kreatur.Ort ort = Kreatur.Ort.of(s.getString("ort", art == Kreatur.Art.FISCH ? "fluss" : "luft"));
                if (ort.art() != art) {
                    problems.add(T.t("{0}: Ort {1} passt nicht zu {2}", id, ort, art));
                }
                boolean insel = s.getBoolean("insel", false);
                int maske = 0;
                for (int m : s.getIntegerList("monate")) {
                    if (m < 1 || m > 12) problems.add(T.t("{0}: ungültiger Monat {1}", id, m));
                    else maske |= 1 << m;
                }
                // Über den Wolken ist immer Sommer: Inseltiere gibt es ohne Angabe das ganze Jahr
                if (maske == 0 && insel && !s.contains("monate")) maske = 0b1_1111_1111_1110;
                if (maske == 0) problems.add(T.t("{0}: keine Monate", id));
                List<int[]> zeiten = zeiten(s.getList("zeit"), id, problems);
                List<Integer> g = s.getIntegerList("groesse");
                int min = g.size() == 2 ? g.get(0) : 0;
                int max = g.size() == 2 ? g.get(1) : 0;
                if (art == Kreatur.Art.FISCH && (g.size() != 2 || min <= 0 || max < min)) {
                    problems.add(T.t("{0}: groesse braucht [min, max]", id));
                }
                Kreatur k = new Kreatur(id, s.getString("name", id), Genus.of(s.getString("genus")), art, ort, maske,
                        zeiten, Kreatur.Wetter.of(s.getString("wetter")), min, max, s.getInt("preis", 0),
                        Math.max(1, s.getInt("seltenheit", 50)), s.getString("satz", ""),
                        art == Kreatur.Art.INSEKT && s.getBoolean("fliegt", ort.fliegend()), insel);
                kreaturen.put(id, k);
                items.put(id, new ItemDef(id, k.name(), k.genus(),
                        art == Kreatur.Art.FISCH ? ItemDef.Gruppe.FISCH : ItemDef.Gruppe.INSEKT,
                        k.preis(), Math.max(1, s.getInt("stapel", 1)), k.satz()));
            } catch (IllegalArgumentException e) {
                problems.add(id + ": " + e.getMessage());
            }
        }
    }

    private static List<int[]> zeiten(List<?> raw, String id, List<String> problems) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<int[]> out = new ArrayList<>();
        if (raw.getFirst() instanceof Number) {
            out.add(fenster(raw, id, problems));
        } else {
            for (Object o : raw) {
                if (o instanceof List<?> l) out.add(fenster(l, id, problems));
            }
        }
        return List.copyOf(out);
    }

    private static int[] fenster(List<?> l, String id, List<String> problems) {
        if (l.size() != 2 || !(l.get(0) instanceof Number a) || !(l.get(1) instanceof Number b)) {
            problems.add(T.t("{0}: zeit braucht [von, bis]", id));
            return new int[]{0, 0};
        }
        int von = a.intValue();
        int bis = b.intValue();
        if (von < 0 || von > 24 || bis < 0 || bis > 24) problems.add(T.t("{0}: Stunde außerhalb 0..24", id));
        return new int[]{von % 24, bis % 24};
    }

    private void readItems(ConfigurationSection sec, ItemDef.Gruppe gruppe, List<String> problems) {
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            if (items.containsKey(id)) problems.add(T.t("doppelte ID {0}", id));
            // Was man aufsetzt, stapelt sich nicht (Bedrock kann keine stapelbaren Kleidungsstücke)
            int stapel = gruppe == ItemDef.Gruppe.ACCESSOIRE ? 1 : Math.max(1, Math.min(99, s.getInt("stapel", 16)));
            if (gruppe == ItemDef.Gruppe.TAPETE && !traeger(id, s.getString("block", ""), problems)) continue;
            items.put(id, new ItemDef(id, s.getString("name", id), Genus.of(s.getString("genus")), gruppe,
                    s.getInt("preis", 0), stapel, s.getString("text", "")));
        }
    }

    /** Merkt sich den Block einer Tapete. Ohne gültigen Block gibt es die Tapete nicht. */
    private boolean traeger(String id, String block, List<String> problems) {
        if (!TAPETEN_TRAEGER.contains(block)) {
            problems.add(T.t("{0}: block muss einer dieser Blöcke sein: {1}", id, String.join(", ", TAPETEN_TRAEGER)));
            return false;
        }
        if (tapeten.containsValue("minecraft:" + block)) {
            problems.add(T.t("{0}: Auf {1} liegt schon eine andere Tapete", id, block));
            return false;
        }
        tapeten.put(id, "minecraft:" + block);
        return true;
    }

    /**
     * Fügt einen Gegenstand hinzu, der nicht aus items.yml kommt (Möbel aus moebel.yml).
     *
     * @return false, wenn die ID schon vergeben ist
     */
    public boolean hinzufuegen(ItemDef def, List<String> problems) {
        if (items.containsKey(def.id())) {
            problems.add(T.t("doppelte ID {0}", def.id()));
            return false;
        }
        items.put(def.id(), def);
        return true;
    }

    public Optional<ItemDef> item(String id) {
        return Optional.ofNullable(items.get(id));
    }

    /** Der Block, der diese Tapete trägt ("minecraft:waxed_copper_block"), falls es eine Tapete ist. */
    public Optional<String> tapete(String id) {
        return Optional.ofNullable(tapeten.get(id));
    }

    public Optional<Kreatur> kreatur(String id) {
        return Optional.ofNullable(kreaturen.get(id));
    }

    public Map<String, ItemDef> items() {
        return Collections.unmodifiableMap(items);
    }

    public List<Kreatur> kreaturen(Kreatur.Art art) {
        return kreaturen.values().stream().filter(k -> k.art() == art).toList();
    }

    public List<ItemDef> gruppe(ItemDef.Gruppe g) {
        return items.values().stream().filter(d -> d.gruppe() == g).toList();
    }
}
