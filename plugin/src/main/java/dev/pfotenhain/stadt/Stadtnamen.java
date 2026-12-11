package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.Sprache;

import java.util.Collection;
import java.util.Locale;
import java.util.SplittableRandom;

/**
 * Namensvorschläge für neue Städte: zwei Wortteile aus der Natur, je nach eingestellter Sprache
 * („Kleebach“, „Otterbucht“ bzw. „Mossbrook“, „Pebblecove“). Den Vorschlag sieht man auf dem
 * Stadtplan der Stadtwahl; bei der Gründung kann man ihn ändern.
 */
public final class Stadtnamen {

    static final String[] VORNE_DE = {"Moos", "Klee", "Linden", "Weiden", "Birken", "Erlen", "Holunder", "Schlehen",
            "Hasel", "Ahorn", "Farn", "Distel", "Kirsch", "Apfel", "Brombeer", "Mohn", "Kiesel", "Nebel", "Sonnen", "Tau",
            "Wolken", "Heide", "Bienen", "Grillen", "Eulen", "Igel", "Otter", "Biber", "Lerchen", "Hummel"};
    static final String[] HINTEN_DE = {"bach", "au", "wiese", "tal", "winkel", "grund", "furt", "hügel", "mühle", "ufer",
            "brunn", "feld", "hof", "heim", "rode", "weiler", "bucht", "holz", "born", "matt"};
    static final String[] VORNE_EN = {"Moss", "Clover", "Willow", "Hazel", "Bramble", "Fern", "Thistle", "Maple",
            "Elder", "Birch", "Alder", "Apple", "Cherry", "Poppy", "Pebble", "Misty", "Sunny", "Dew", "Cloud", "Heather",
            "Honey", "Cricket", "Owl", "Otter", "Beaver", "Acorn", "Puddle", "Mallow", "Sorrel", "Bluebell"};
    static final String[] HINTEN_EN = {"brook", "dale", "field", "glen", "hollow", "meadow", "wick", "stead", "ford",
            "hill", "mill", "bank", "well", "combe", "cove", "wood", "nook", "bury", "mere", "lea"};

    private Stadtnamen() {
    }

    /**
     * Ein Vorschlag, der zum Startwert gehört (dieselbe Gegend zeigt denselben Namen) und noch keiner
     * Stadt in {@code vergeben} gehört (ohne Groß/Klein).
     */
    public static String vorschlag(long seed, Collection<String> vergeben) {
        return vorschlag(seed, vergeben, Sprache.englisch());
    }

    static String vorschlag(long seed, Collection<String> vergeben, boolean englisch) {
        String[] vorne = englisch ? VORNE_EN : VORNE_DE;
        String[] hinten = englisch ? HINTEN_EN : HINTEN_DE;
        SplittableRandom r = new SplittableRandom(seed ^ 0x6E616D656E5EEDL);
        String name = null;
        for (int versuch = 0; versuch < 40; versuch++) {
            name = vorne[r.nextInt(vorne.length)] + hinten[r.nextInt(hinten.length)];
            if (!vergeben(name, vergeben)) return name;
        }
        return name;
    }

    private static boolean vergeben(String name, Collection<String> vergeben) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String v : vergeben) {
            if (v != null && v.toLowerCase(Locale.ROOT).equals(n)) return true;
        }
        return false;
    }
}
