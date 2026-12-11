package dev.pfotenhain.bewohner;

import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;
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
        String[][] liste = {
                {"dandelion", T.k("den Löwenzahn")}, {"poppy", T.k("die Mohnblume")}, {"cornflower", T.k("die Kornblume")},
                {"allium", T.k("den Zierlauch")}, {"azure_bluet", T.k("das Porzellansternchen")},
                {"oxeye_daisy", T.k("die Margerite")}, {"lily_of_the_valley", T.k("das Maiglöckchen")},
                {"red_tulip", T.k("die rote Tulpe")}, {"pink_tulip", T.k("die rosa Tulpe")}, {"white_tulip", T.k("die weiße Tulpe")},
                {"orange_tulip", T.k("die orange Tulpe")}, {"sweet_berries", T.k("die Süßbeeren")}, {"bread", T.k("das Brot")},
                {"apple", T.k("den Apfel")},
                {"blue_orchid", T.k("die blaue Orchidee")}, {"sunflower", T.k("die Sonnenblume")}, {"lilac", T.k("den Flieder")},
                {"rose_bush", T.k("den Rosenstrauch")}, {"peony", T.k("die Pfingstrose")}, {"torchflower", T.k("die Fackellilie")},
                {"pink_petals", T.k("die Blütenblätter")}, {"wildflowers", T.k("die Wildblumen")}, {"cactus_flower", T.k("die Kaktusblüte")},
                {"cake", T.k("den Kuchen")}, {"cookie", T.k("die Kekse")}, {"pumpkin_pie", T.k("den Kürbiskuchen")},
                {"honey_bottle", T.k("den Honig")}, {"golden_apple", T.k("den goldenen Apfel")}, {"glow_berries", T.k("die Leuchtbeeren")},
                {"melon_slice", T.k("die Melone")}, {"baked_potato", T.k("die Ofenkartoffel")}, {"mushroom_stew", T.k("die Pilzsuppe")},
                {"carrot", T.k("die Karotte")}, {"golden_carrot", T.k("die goldene Karotte")},
                {"diamond", T.k("den Diamanten")}, {"emerald", T.k("den Smaragd")}, {"amethyst_shard", T.k("den Amethyst")},
                {"gold_ingot", T.k("den Goldbarren")}, {"heart_of_the_sea", T.k("das Herz des Meeres")},
                {"nautilus_shell", T.k("die Nautilusschale")}, {"echo_shard", T.k("die Echoscherbe")}, {"quartz", T.k("den Quarz")},
                {"note_block", T.k("den Notenblock")}, {"jukebox", T.k("den Plattenspieler")}, {"bell", T.k("die Glocke")},
                {"goat_horn", T.k("das Ziegenhorn")}, {"fishing_rod", T.k("die Angel")}, {"spyglass", T.k("das Fernrohr")},
                {"compass", T.k("den Kompass")}, {"clock", T.k("die Uhr")}, {"brush", T.k("den Pinsel")}, {"shears", T.k("die Schere")},
                {"lantern", T.k("die Laterne")}, {"candle", T.k("die Kerze")}, {"bookshelf", T.k("das Bücherregal")},
                {"flower_pot", T.k("den Blumentopf")}, {"painting", T.k("das Gemälde")}, {"campfire", T.k("das Lagerfeuer")},
                {"fern", T.k("den Farn")}, {"bamboo", T.k("den Bambus")}, {"cactus", T.k("den Kaktus")}, {"moss_block", T.k("das Moos")},
                {"azalea", T.k("die Azalee")}, {"flowering_azalea", T.k("die blühende Azalee")}, {"lily_pad", T.k("das Seerosenblatt")},
                {"firefly_bush", T.k("den Glühwürmchenbusch")}, {"book", T.k("das Buch")}, {"string", T.k("das Garn")},
                {"leather", T.k("das Leder")}};
        for (String[] e : liste) NAMEN.put(e[0], e[1]);
    }

    private Erinnerungen() {
    }

    /** „einen Hecht“ → „den Hecht“, „eine Mohnblume“ → „die Mohnblume“, „ein paar Süßbeeren“ → „die Süßbeeren“. */
    public static String bestimmt(String unbestimmt) {
        String t = unbestimmt.strip();
        if (Sprache.englisch()) {
            for (String a : new String[] {"some ", "a few ", "an ", "a "}) {
                if (t.startsWith(a)) return "the " + t.substring(a.length());
            }
            return t;
        }
        if (t.startsWith("ein paar ")) return "die " + t.substring(9);
        if (t.startsWith("einen ")) return "den " + t.substring(6);
        if (t.startsWith("eine ")) return "die " + t.substring(5);
        if (t.startsWith("ein ")) return "das " + t.substring(4);
        return t;
    }

    /** Text für ein Geschenk: der Name aus Pfotenhain mit Artikel, sonst ein bekannter Name oder die Art. */
    public static String geschenk(Optional<ItemDef> def, String material, Geschmack.Art art) {
        if (def.isPresent()) return def.get().genus().den(def.get().name());
        String m = material.toLowerCase(Locale.ROOT);
        if (m.startsWith("minecraft:")) m = m.substring(10);
        String bekannt = NAMEN.get(m);
        if (bekannt != null) return T.t(bekannt);
        if (m.endsWith("_sapling")) return T.t("den Setzling");
        if (m.startsWith("music_disc_")) return T.t("die Schallplatte");
        if (m.endsWith("_wool")) return T.t("die Wolle");
        if (m.endsWith("_carpet")) return T.t("den Teppich");
        if (m.endsWith("_bed")) return T.t("das Bett");
        if (m.endsWith("_banner")) return T.t("das Banner");
        if (m.endsWith("_candle")) return T.t("die Kerze");
        return art(art);
    }

    /** Was man sagt, wenn man das Geschenk nicht genauer benennen kann. */
    public static String art(Geschmack.Art art) {
        return switch (art) {
            case FISCH -> T.t("den Fisch");
            case INSEKT -> T.t("das Krabbeltier");
            case FOSSIL -> T.t("das Fossil");
            case BLUME -> T.t("die Blume");
            case ESSEN -> T.t("das leckere Essen");
            case SCHMUCK -> T.t("das Funkelding");
            case MUSIK -> T.t("die Musik");
            case STOFF -> T.t("den Stoff");
            case PFLANZE -> T.t("die Pflanze");
            case WERKZEUG -> T.t("das Werkzeug");
            case BAU -> T.t("das Baumaterial");
            case MOEBEL -> T.t("das Möbelstück");
            case MUELL -> T.t("den Krempel");
            case KURIOS -> T.t("das Fundstück");
            case ACCESSOIRE -> T.t("das Accessoire");
            case SONSTIGES -> T.t("das Geschenk");
        };
    }

    /** Alle Texte, die vorkommen können, außer Namen aus Pfotenhain (für den Breitentest). */
    public static java.util.Collection<String> bekannteTexte() {
        java.util.List<String> alle = new java.util.ArrayList<>(NAMEN.values().stream().map(T::t).toList());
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
