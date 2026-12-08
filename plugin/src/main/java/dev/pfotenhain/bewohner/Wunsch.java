package dev.pfotenhain.bewohner;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Ein Wunsch eines Nachbarn: ein bestimmter Fisch, ein Insekt, eine Blume oder etwas zu essen.
 *
 * @param key        "pfotenhain:hecht" oder "minecraft:poppy"
 * @param text       im Akkusativ für Sätze: "einen Hecht", "ein paar Süßbeeren"
 * @param art        fisch, insekt, blume oder essen
 * @param belohnung  so viele Eicheln gibt es dafür
 */
public record Wunsch(String key, String text, String art, int belohnung) {

    /** Blumen und Essen, die man in jeder Stadt findet oder bei Juniper bekommt. */
    public static final List<Wunsch> ALLTAG = List.of(
            new Wunsch("minecraft:dandelion", "einen Löwenzahn", "blume", 300),
            new Wunsch("minecraft:poppy", "eine Mohnblume", "blume", 300),
            new Wunsch("minecraft:cornflower", "eine Kornblume", "blume", 300),
            new Wunsch("minecraft:allium", "einen Zierlauch", "blume", 300),
            new Wunsch("minecraft:azure_bluet", "ein Porzellansternchen", "blume", 300),
            new Wunsch("minecraft:oxeye_daisy", "eine Margerite", "blume", 300),
            new Wunsch("minecraft:lily_of_the_valley", "ein Maiglöckchen", "blume", 350),
            new Wunsch("minecraft:red_tulip", "eine rote Tulpe", "blume", 350),
            new Wunsch("minecraft:pink_tulip", "eine rosa Tulpe", "blume", 350),
            new Wunsch("minecraft:white_tulip", "eine weiße Tulpe", "blume", 350),
            new Wunsch("minecraft:orange_tulip", "eine orange Tulpe", "blume", 350),
            new Wunsch("minecraft:sweet_berries", "ein paar Süßbeeren", "essen", 400),
            new Wunsch("minecraft:bread", "ein Brot", "essen", 400),
            new Wunsch("minecraft:apple", "einen Apfel", "essen", 450));

    /** Belohnung für einen Fisch oder ein Insekt: anderthalbmal so viel, wie Kiko zahlt. */
    public static int belohnung(int preis) {
        return Math.max(300, (int) Math.round(preis * 1.5 / 10.0) * 10);
    }

    /** Wählt nach den Wunsch-Gewichten des Charakters eine Art und daraus einen Wunsch. */
    public static Optional<Wunsch> waehlen(Charakter c, List<Wunsch> kandidaten, RandomGenerator r) {
        Map<String, List<Wunsch>> nachArt = new LinkedHashMap<>();
        for (Wunsch w : kandidaten) nachArt.computeIfAbsent(w.art(), k -> new ArrayList<>()).add(w);
        Map<String, Integer> gewichte = new LinkedHashMap<>();
        c.wuensche().forEach((art, g) -> {
            if (nachArt.containsKey(art)) gewichte.put(art, g);
        });
        if (gewichte.isEmpty()) nachArt.keySet().forEach(a -> gewichte.put(a, 1));
        int summe = gewichte.values().stream().mapToInt(Integer::intValue).sum();
        if (summe <= 0) return Optional.empty();
        int wurf = r.nextInt(summe);
        for (Map.Entry<String, Integer> e : gewichte.entrySet()) {
            wurf -= e.getValue();
            if (wurf < 0) {
                List<Wunsch> l = nachArt.get(e.getKey());
                return Optional.of(l.get(r.nextInt(l.size())));
            }
        }
        return Optional.empty();
    }
}
