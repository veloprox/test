package dev.pfotenhain.bewohner;

import dev.pfotenhain.item.ItemDef;
import dev.pfotenhain.spieler.Spielstand;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Woran sich Nachbarn erinnern: an ein Geschenk, über das sie sich sehr gefreut haben, und an den
 * letzten erfüllten Wunsch. Ein paar Tage später erzählen sie davon („Danke nochmal für den Hecht!“).
 * Die Texte stehen immer mit bestimmtem Artikel im Akkusativ da, damit sie in jeden Satz passen.
 */
public final class Erinnerungen {

    /** Älter als so viele Tage wird eine Erinnerung nicht mehr erzählt. */
    public static final int FRISCH_TAGE = 14;
    /** So oft (in Prozent) erzählt jemand beim ersten Gespräch des Tages davon. */
    public static final int CHANCE = 60;

    /** Häufige Geschenke aus Minecraft mit Artikel. Alles andere bekommt einen Text nach seiner Art. */
    private static final Map<String, String> NAMEN = new HashMap<>();

    static {
        for (Wunsch w : Wunsch.ALLTAG) NAMEN.put(w.key().substring("minecraft:".length()), bestimmt(w.text()));
        String[][] liste = {
                {"blue_orchid", "die blaue Orchidee"}, {"sunflower", "die Sonnenblume"}, {"lilac", "den Flieder"},
                {"rose_bush", "den Rosenstrauch"}, {"peony", "die Pfingstrose"}, {"torchflower", "die Fackellilie"},
                {"pink_petals", "die Blütenblätter"}, {"wildflowers", "die Wildblumen"}, {"cactus_flower", "die Kaktusblüte"},
                {"cake", "den Kuchen"}, {"cookie", "die Kekse"}, {"pumpkin_pie", "den Kürbiskuchen"},
                {"honey_bottle", "den Honig"}, {"golden_apple", "den goldenen Apfel"}, {"glow_berries", "die Leuchtbeeren"},
                {"melon_slice", "die Melone"}, {"baked_potato", "die Ofenkartoffel"}, {"mushroom_stew", "die Pilzsuppe"},
                {"carrot", "die Karotte"}, {"golden_carrot", "die goldene Karotte"},
                {"diamond", "den Diamanten"}, {"emerald", "den Smaragd"}, {"amethyst_shard", "den Amethyst"},
                {"gold_ingot", "den Goldbarren"}, {"heart_of_the_sea", "das Herz des Meeres"},
                {"nautilus_shell", "die Nautilusschale"}, {"echo_shard", "die Echoscherbe"}, {"quartz", "den Quarz"},
                {"note_block", "den Notenblock"}, {"jukebox", "den Plattenspieler"}, {"bell", "die Glocke"},
                {"goat_horn", "das Ziegenhorn"}, {"fishing_rod", "die Angel"}, {"spyglass", "das Fernrohr"},
                {"compass", "den Kompass"}, {"clock", "die Uhr"}, {"brush", "den Pinsel"}, {"shears", "die Schere"},
                {"lantern", "die Laterne"}, {"candle", "die Kerze"}, {"bookshelf", "das Bücherregal"},
                {"flower_pot", "den Blumentopf"}, {"painting", "das Gemälde"}, {"campfire", "das Lagerfeuer"},
                {"fern", "den Farn"}, {"bamboo", "den Bambus"}, {"cactus", "den Kaktus"}, {"moss_block", "das Moos"},
                {"azalea", "die Azalee"}, {"flowering_azalea", "die blühende Azalee"}, {"lily_pad", "das Seerosenblatt"},
                {"firefly_bush", "den Glühwürmchenbusch"}, {"book", "das Buch"}, {"string", "das Garn"},
                {"leather", "das Leder"}};
        for (String[] e : liste) NAMEN.put(e[0], e[1]);
    }

    private Erinnerungen() {
    }

    /** „einen Hecht“ → „den Hecht“, „eine Mohnblume“ → „die Mohnblume“, „ein paar Süßbeeren“ → „die Süßbeeren“. */
    public static String bestimmt(String unbestimmt) {
        String t = unbestimmt.strip();
        if (t.startsWith("ein paar ")) return "die " + t.substring(9);
        if (t.startsWith("einen ")) return "den " + t.substring(6);
        if (t.startsWith("eine ")) return "die " + t.substring(5);
        if (t.startsWith("ein ")) return "das " + t.substring(4);
        return t;
    }

    /** Text für ein Geschenk: der Name aus Pfotenhain mit Artikel, sonst ein bekannter Name oder die Art. */
    public static String geschenk(Optional<ItemDef> def, String material, Geschmack.Art art) {
        if (def.isPresent()) return def.get().genus().den() + " " + def.get().name();
        String m = material.toLowerCase(Locale.ROOT);
        if (m.startsWith("minecraft:")) m = m.substring(10);
        String bekannt = NAMEN.get(m);
        if (bekannt != null) return bekannt;
        if (m.endsWith("_sapling")) return "den Setzling";
        if (m.startsWith("music_disc_")) return "die Schallplatte";
        if (m.endsWith("_wool")) return "die Wolle";
        if (m.endsWith("_carpet")) return "den Teppich";
        if (m.endsWith("_bed")) return "das Bett";
        if (m.endsWith("_banner")) return "das Banner";
        if (m.endsWith("_candle")) return "die Kerze";
        return art(art);
    }

    /** Was man sagt, wenn man das Geschenk nicht genauer benennen kann. */
    public static String art(Geschmack.Art art) {
        return switch (art) {
            case FISCH -> "den Fisch";
            case INSEKT -> "das Krabbeltier";
            case FOSSIL -> "das Fossil";
            case BLUME -> "die Blume";
            case ESSEN -> "das leckere Essen";
            case SCHMUCK -> "das Funkelding";
            case MUSIK -> "die Musik";
            case STOFF -> "den Stoff";
            case PFLANZE -> "die Pflanze";
            case WERKZEUG -> "das Werkzeug";
            case BAU -> "das Baumaterial";
            case MOEBEL -> "das Möbelstück";
            case MUELL -> "den Krempel";
            case KURIOS -> "das Fundstück";
            case ACCESSOIRE -> "das Accessoire";
            case SONSTIGES -> "das Geschenk";
        };
    }

    /** Alle Texte, die vorkommen können, außer Namen aus Pfotenhain (für den Breitentest). */
    public static java.util.Collection<String> bekannteTexte() {
        java.util.List<String> alle = new java.util.ArrayList<>(NAMEN.values());
        for (Geschmack.Art a : Geschmack.Art.values()) alle.add(art(a));
        return alle;
    }

    /**
     * Ist diese Erinnerung heute dran? Nur, was mindestens einen Tag her ist (sonst wäre es kein
     * „Weißt du noch?“) und höchstens {@link #FRISCH_TAGE} Tage.
     */
    public static boolean erzaehlbar(Spielstand.Erinnerung e, LocalDate heute) {
        if (e == null) return false;
        long tage = ChronoUnit.DAYS.between(e.tag(), heute);
        return tage >= 1 && tage <= FRISCH_TAGE;
    }
}
