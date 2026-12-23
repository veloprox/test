package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.item.Genus;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Ein Möbelstück aus moebel.yml mit den Daten seines Modells aus moebel-modelle.json. Alle Zellen,
 * Sitze und Ablagen sind ungedreht (Vorderseite nach Süden) und relativ zum Ankerblock.
 *
 * @param nr        feste Nummer im Katalog
 * @param preis     Preis bei Momo und im Katalog (Kiko kauft für ein Viertel an)
 * @param zellen    die Blöcke, die das Möbel belegt (der Anker ist immer dabei)
 * @param sitze     Sitzflächen in Pixeln, relativ zur Ecke des Ankerblocks
 * @param ablage    Zellen, auf deren Oberseite kleine Dinge stehen können
 * @param licht     Lichtstärke der Lampe (0 = keine Lampe)
 * @param modell    Item-Modell für Java (eingeschaltet)
 * @param modellAus Item-Modell, wenn die Lampe aus ist (sonst wie {@code modell})
 */
public record Moebel(String id, int nr, String name, Genus genus, String set, int preis, String text, Aktion aktion,
                     Typ typ, List<Zelle> zellen, List<Punkt> sitze, List<Raster.Pos> ablage, int licht,
                     String modell, String modellAus) {

    /** Wo ein Möbel hin darf. */
    public enum Typ {
        /** steht auf dem Boden (auch Tische, Regale, Betten) */
        BODEN,
        /** liegt flach auf dem Boden, andere Möbel dürfen darauf */
        TEPPICH,
        /** hängt an einer Wand */
        WAND,
        /** klein: auf dem Boden oder auf einer Ablage (Tisch, Regal, Kommode …) */
        KLEIN,
        /** hängt an der Decke */
        DECKE;

        public static Optional<Typ> von(String s) {
            if (s == null) return Optional.empty();
            for (Typ t : values()) {
                if (t.name().equalsIgnoreCase(s.trim())) return Optional.of(t);
            }
            return Optional.empty();
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Was ein Rechtsklick macht (neben Sitzen und Licht). BIENEN übernimmt die Imkerei, WALZER und TROMMELN
     * spielen ein Stück aus {@link Moebelmusik}, MIKROSKOP zeigt einen Fund aus der Liste „mikroskop“,
     * WERKBANK öffnet das Handwerksfeld.
     */
    public enum Aktion {
        KEINE, UHR, GLOBUS, BUCH, BIENEN, WALZER, TROMMELN, MIKROSKOP, WERKBANK;

        public static Optional<Aktion> von(String s) {
            if (s == null || s.isBlank()) return Optional.of(KEINE);
            for (Aktion a : values()) {
                if (a.name().equalsIgnoreCase(s.trim())) return Optional.of(a);
            }
            return Optional.empty();
        }
    }

    /** Ein Punkt in Pixeln (16 = ein Block). */
    public record Punkt(double x, double y, double z) {
    }

    /** Ein Quader in Pixeln innerhalb einer Zelle (0 bis 16). */
    public record Box(double x1, double y1, double z1, double x2, double y2, double z2) {
        public Box {
            if (x1 > x2 || y1 > y2 || z1 > z2) throw new IllegalArgumentException(T.t("Box mit vertauschten Ecken"));
        }
    }

    /**
     * Ein Block, den das Möbel belegt.
     *
     * @param pos        Lage relativ zum Anker (ungedreht)
     * @param fest       bekommt eine Barriere (man läuft nicht hindurch)
     * @param box        sichtbarer Teil in diesem Block (für die Klickfläche)
     * @param licht      Lichtstärke in diesem Block (nur bei der Lichtzelle einer Lampe)
     * @param traeger    Bedrock-Ersatzblock je Drehung 0 bis 3 (Notenblock-Zustand)
     * @param traegerAus dasselbe für die ausgeschaltete Lampe
     */
    public record Zelle(Raster.Pos pos, boolean fest, Box box, int licht, List<String> traeger, List<String> traegerAus) {
        public Zelle {
            if (traeger.size() != 4 || traegerAus.size() != 4) throw new IllegalArgumentException(T.t("vier Drehungen nötig"));
            traeger = List.copyOf(traeger);
            traegerAus = List.copyOf(traegerAus);
        }

        /** Der Bedrock-Ersatzblock für diese Drehung. */
        public String traeger(int drehung, boolean an) {
            return (an ? traeger : traegerAus).get(Math.floorMod(drehung, 4));
        }
    }

    public Moebel {
        zellen = List.copyOf(zellen);
        sitze = List.copyOf(sitze);
        ablage = List.copyOf(ablage);
    }

    /** Lässt sich ein- und ausschalten. */
    public boolean lampe() {
        return licht > 0;
    }

    /** So viel zahlt Kiko beim Ankauf. */
    public int ankauf() {
        return preis / 4;
    }

    /** Die Zelle, in der das Licht einer Lampe sitzt. */
    public Optional<Zelle> lichtZelle() {
        return zellen.stream().filter(z -> z.licht() > 0).findFirst();
    }

    public boolean istAblage(Raster.Pos zelle) {
        return ablage.contains(zelle);
    }

    /** "der Kirschholzstuhl" */
    public String mitArtikel() {
        return genus.der(name);
    }

    /** "einen Kirschholzstuhl" */
    public String mitArtikelAkk() {
        return genus.einen(name);
    }

    /** "dem Ohrensessel", "der Stehlampe" (Dativ, z. B. nach "auf"). */
    public String mitArtikelDat() {
        return genus.dem(name);
    }
}
