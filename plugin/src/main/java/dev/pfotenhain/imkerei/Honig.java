package dev.pfotenhain.imkerei;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.zeit.Season;

import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Die Regeln der Imkerei, ohne Server: welche Blüten zu welcher Honigsorte gehören, wie viel ein
 * Bienenkasten an einem Tag sammelt und was Wilma diese Woche bestellt.
 *
 * <p>Ein Bienenkasten sammelt über Nacht den Honig des Vortags. Wie viel, hängt von drei Dingen ab:
 * den Blüten im Umkreis ({@link #REICHWEITE} Blöcke), der Jahreszeit (im Winter ruhen die Bienen) und
 * dem Regen in den Flugstunden. Die Sorte richtet sich nach der Blütenfarbe, die ringsum überwiegt.</p>
 */
public final class Honig {

    /** So viele Gläser passen in einen Bienenkasten. */
    public static final int VOLL = 3;
    /** So weit fliegen die Bienen: Blöcke waagerecht vom Kasten. */
    public static final int REICHWEITE = 6;
    /** … und so weit nach unten und oben. */
    public static final int REICHWEITE_HOCH = 3;
    /** Ab so vielen Blüten sammeln die Bienen mit voller Kraft. */
    public static final int GENUG_BLUETEN = 12;
    /** Fast ohne Blüten: Ab so vielen Blättern ringsum gibt es Waldhonig. */
    public static final int WALD_BLAETTER = 20;
    /** Ab so vielen Blättern sammeln die Bienen im Wald mit voller Kraft. */
    public static final int GENUG_BLAETTER = 48;
    /** Flugstunden der Bienen: von 6 bis 20 Uhr. */
    public static final int FLUG_VON = 6;
    public static final int FLUG_BIS = 20;
    /** Länger als so viele Tage holt ein Kasten nicht nach (der Kasten ist dann sowieso voll). */
    static final int NACHHOLEN_HOECHSTENS = 14;

    /** Die sechs Honigsorten. {@code id} ist zugleich der Gegenstand in items.yml. */
    public enum Sorte {
        WIESE("wiesenhonig", T.k("Wiesenhonig")),
        LOEWENZAHN("loewenzahnhonig", T.k("Löwenzahnhonig")),
        KIRSCHBLUETE("kirschbluetenhonig", T.k("Kirschblütenhonig")),
        FLIEDER("fliederhonig", T.k("Fliederhonig")),
        ROSE("rosenhonig", T.k("Rosenhonig")),
        WALD("waldhonig", T.k("Waldhonig"));

        private final String id;
        private final String anzeige;

        Sorte(String id, String anzeige) {
            this.id = id;
            this.anzeige = anzeige;
        }

        /** ID des Gegenstands, z. B. "fliederhonig". */
        public String id() {
            return id;
        }

        /** "Fliederhonig" */
        public String anzeige() {
            return T.t(anzeige);
        }

        /** Für Schilder: höchstens 14 Zeichen je Zeile, lange Namen in zwei Zeilen. */
        public List<String> schild() {
            String a = anzeige();
            if (a.length() <= 14) return List.of(a, "");
            int leer = a.lastIndexOf(' ');
            if (leer > 0) return List.of(a.substring(0, leer), a.substring(leer + 1));
            int t = a.length() - "honig".length();
            return List.of(a.substring(0, t) + "-", "honig");
        }

        public static Optional<Sorte> von(String id) {
            if (id == null) return Optional.empty();
            String s = id.trim().toLowerCase(Locale.ROOT);
            for (Sorte x : values()) {
                if (x.id.equals(s) || x.name().toLowerCase(Locale.ROOT).equals(s)) return Optional.of(x);
            }
            return Optional.empty();
        }
    }

    /** Blüten nach Farbe: gelb, rot und rosa, lila und blau, weiß und bunt gemischt. */
    private static final Map<String, Sorte> BLUETEN = Map.ofEntries(
            Map.entry("dandelion", Sorte.LOEWENZAHN), Map.entry("sunflower", Sorte.LOEWENZAHN),
            Map.entry("wildflowers", Sorte.LOEWENZAHN),
            Map.entry("poppy", Sorte.ROSE), Map.entry("rose_bush", Sorte.ROSE), Map.entry("red_tulip", Sorte.ROSE),
            Map.entry("pink_tulip", Sorte.ROSE), Map.entry("orange_tulip", Sorte.ROSE), Map.entry("peony", Sorte.ROSE),
            Map.entry("torchflower", Sorte.ROSE),
            Map.entry("allium", Sorte.FLIEDER), Map.entry("lilac", Sorte.FLIEDER), Map.entry("blue_orchid", Sorte.FLIEDER),
            Map.entry("cornflower", Sorte.FLIEDER), Map.entry("flowering_azalea", Sorte.FLIEDER),
            Map.entry("flowering_azalea_leaves", Sorte.FLIEDER),
            Map.entry("oxeye_daisy", Sorte.WIESE), Map.entry("azure_bluet", Sorte.WIESE), Map.entry("white_tulip", Sorte.WIESE),
            Map.entry("lily_of_the_valley", Sorte.WIESE), Map.entry("spore_blossom", Sorte.WIESE),
            Map.entry("cactus_flower", Sorte.WIESE), Map.entry("pitcher_plant", Sorte.WIESE),
            Map.entry("open_eyeblossom", Sorte.WIESE), Map.entry("closed_eyeblossom", Sorte.WIESE));

    private Honig() {
    }

    /** Was ein Block für die Bienen ist. */
    public enum Fund {
        BLUETE, BLATT, NICHTS
    }

    /**
     * Ordnet einen Block ein, z. B. "poppy", "minecraft:potted_poppy" oder "oak_leaves".
     * Kirschbäume und Blütenblätter blühen nur im Frühling, sonst ist ein Kirschbaum Laub.
     *
     * @return die Sorte einer Blüte, oder empty (dann sagt {@link #fund} ob es Laub ist)
     */
    public static Optional<Sorte> bluete(String block, Season s) {
        String b = name(block);
        if (b.equals("cherry_leaves") || b.equals("pink_petals")) {
            return s == Season.FRUEHLING ? Optional.of(Sorte.KIRSCHBLUETE) : Optional.empty();
        }
        return Optional.ofNullable(BLUETEN.get(b));
    }

    public static Fund fund(String block, Season s) {
        if (bluete(block, s).isPresent()) return Fund.BLUETE;
        String b = name(block);
        return b.endsWith("_leaves") && !b.equals("pink_petals") ? Fund.BLATT : Fund.NICHTS;
    }

    /** "minecraft:potted_poppy" → "poppy" (Topfblumen besuchen die Bienen auch). */
    private static String name(String block) {
        String b = block.toLowerCase(Locale.ROOT).trim();
        int t = b.indexOf(':');
        if (t >= 0) b = b.substring(t + 1);
        if (b.startsWith("potted_")) b = b.substring(7);
        return b;
    }

    /**
     * Was die Bienen rings um einen Kasten finden.
     *
     * @param blueten Blüten je Sorte
     * @param blaetter Laubblöcke
     */
    public record Umgebung(Map<Sorte, Integer> blueten, int blaetter) {
        public static final Umgebung LEER = new Umgebung(Map.of(), 0);

        public Umgebung {
            EnumMap<Sorte, Integer> m = new EnumMap<>(Sorte.class);
            blueten.forEach((k, v) -> {
                if (v != null && v > 0) m.put(k, v);
            });
            blueten = java.util.Collections.unmodifiableMap(m);
            blaetter = Math.max(0, blaetter);
        }

        /** Alle Blüten zusammen. */
        public int anzahl() {
            return blueten.values().stream().mapToInt(Integer::intValue).sum();
        }

        /**
         * Die Sorte, die hier entsteht: Waldhonig fast ohne Blüten, aber mit viel Laub; Sortenhonig, wenn
         * eine Blütenfarbe deutlich überwiegt (mindestens 4 Blüten und 60 Prozent); sonst Wiesenhonig.
         * Leer, wenn die Bienen gar nichts finden.
         */
        public Optional<Sorte> sorte() {
            int alle = anzahl();
            if (alle < 3 && blaetter >= WALD_BLAETTER) return Optional.of(Sorte.WALD);
            if (alle == 0) return Optional.empty();
            Sorte beste = Sorte.WIESE;
            int max = 0;
            for (Sorte s : Sorte.values()) {
                int n = blueten.getOrDefault(s, 0);
                if (n > max) {
                    max = n;
                    beste = s;
                }
            }
            return Optional.of(max >= 4 && max * 5 >= alle * 3 ? beste : Sorte.WIESE);
        }

        /** Wie gut die Bienen hier sammeln: 0 bis 1. */
        public double kraft() {
            Optional<Sorte> s = sorte();
            if (s.isEmpty()) return 0;
            if (s.get() == Sorte.WALD) return 0.6 * Math.min(1.0, blaetter / (double) GENUG_BLAETTER);
            return Math.min(1.0, anzahl() / (double) GENUG_BLUETEN);
        }
    }

    /** Zählt Blöcke rings um einen Kasten (siehe {@link #bluete} und {@link #fund}). */
    public static final class Zaehler {
        private final Season jahreszeit;
        private final EnumMap<Sorte, Integer> blueten = new EnumMap<>(Sorte.class);
        private int blaetter;

        public Zaehler(Season jahreszeit) {
            this.jahreszeit = jahreszeit;
        }

        public void zaehlen(String block) {
            Optional<Sorte> s = bluete(block, jahreszeit);
            if (s.isPresent()) blueten.merge(s.get(), 1, Integer::sum);
            else if (fund(block, jahreszeit) == Fund.BLATT) blaetter++;
        }

        public Umgebung umgebung() {
            return new Umgebung(blueten, blaetter);
        }
    }

    /** Wie fleißig die Bienen in dieser Jahreszeit sind (Winter: Winterruhe). */
    public static double jahreszeit(Season s) {
        return switch (s) {
            case FRUEHLING -> 1.0;
            case SOMMER -> 1.2;
            case HERBST -> 0.6;
            case WINTER -> 0.0;
        };
    }

    /**
     * Der Honig eines Tages in Gläsern (oft ein Bruchteil: Der Rest bleibt im Kasten für morgen).
     *
     * @param regenStunden Flugstunden mit Regen oder Schnee (0 bis 14): Bei Dauerregen halb so viel
     */
    public static double tagesertrag(Umgebung u, Season s, int regenStunden) {
        int flug = FLUG_BIS - FLUG_VON;
        double regen = 1.0 - 0.5 * Math.min(flug, Math.max(0, regenStunden)) / flug;
        return u.kraft() * jahreszeit(s) * regen;
    }

    /**
     * Was in einem Bienenkasten ist.
     *
     * @param glaeser    fertige Gläser (0 bis {@link #VOLL})
     * @param angefangen das angefangene Glas (0 bis unter 1)
     * @param sorte      Sorte des Honigs im Kasten (null, solange noch nichts gesammelt ist)
     * @param tag        bis vor diesen Spieltag ist alles gesammelt
     */
    public record Kasten(int glaeser, double angefangen, Sorte sorte, LocalDate tag) {
        public Kasten {
            glaeser = Math.clamp(glaeser, 0, VOLL);
            angefangen = Double.isFinite(angefangen) ? Math.clamp(angefangen, 0.0, 0.999) : 0.0;
            if (glaeser >= VOLL) angefangen = 0.0;
        }

        /** Ein neu aufgestellter Kasten: Der erste Honig kommt am nächsten Morgen. */
        public static Kasten neu(LocalDate heute) {
            return new Kasten(0, 0.0, null, heute);
        }

        public boolean voll() {
            return glaeser >= VOLL;
        }

        /**
         * Sammelt die Tage vor {@code heute} nach (höchstens {@link #NACHHOLEN_HOECHSTENS}).
         *
         * @param regenStunden Flugstunden mit Niederschlag an einem Tag
         * @param jahreszeit   Jahreszeit eines Tags
         */
        public Kasten nachholen(LocalDate heute, Umgebung u, ToIntFunction<LocalDate> regenStunden,
                                Function<LocalDate, Season> jahreszeit) {
            if (!heute.isAfter(tag)) return this;
            LocalDate von = tag.isBefore(heute.minusDays(NACHHOLEN_HOECHSTENS)) ? heute.minusDays(NACHHOLEN_HOECHSTENS) : tag;
            int g = glaeser;
            double a = angefangen;
            Sorte so = sorte;
            for (LocalDate d = von; d.isBefore(heute); d = d.plusDays(1)) {
                double neu = tagesertrag(u, jahreszeit.apply(d), regenStunden.applyAsInt(d));
                if (neu <= 0 || g >= VOLL) continue;
                so = u.sorte().orElse(so);
                a += neu;
                while (a >= 1.0 && g < VOLL) {
                    g++;
                    a -= 1.0;
                }
            }
            return new Kasten(g, a, so, heute);
        }

        /** Nach der Ernte: leer, das angefangene Glas bleibt. */
        public Kasten geerntet() {
            return new Kasten(0, angefangen, sorte, tag);
        }
    }

    // ---- Wilmas Wochenbestellung ------------------------------------------------------------------

    /**
     * Was Wilma diese Woche sucht: so viele Gläser einer Sorte (im Winter: egal welche).
     *
     * @param sorte null = egal welche Sorte (im Winter, wenn die Bienen ruhen)
     * @param woche "2026-W49": jede Gründer:in kann einmal pro Woche liefern
     */
    public record Bestellung(Sorte sorte, int menge, String woche) {

        /** Passt dieses Glas zur Bestellung? */
        public boolean passt(Sorte s) {
            return s != null && (sorte == null || sorte == s);
        }

        /** Wilmas Dank: das Anderthalbfache von Kikos Preis, auf zehn Eicheln gerundet. */
        public int lohn(int stueckpreis) {
            return (int) Math.round(stueckpreis * menge * 1.5 / 10.0) * 10;
        }

        /** "3 Gläser Fliederhonig" oder "2 Gläser Honig, egal welche Sorte" */
        public String text() {
            return T.t("{0} Gläser {1}", menge, (sorte == null ? T.t("Honig, egal welche Sorte") : sorte.anzeige()));
        }

        /** Der Aushang am Schwarzen Brett (vier Zeilen, höchstens 15 Zeichen). */
        public List<String> aushang() {
            if (sorte == null) return List.of(T.t("Wilma sucht"), T.t("{0} Gläser Honig", menge), T.t("egal welche"), T.t("Sorte"));
            List<String> s = sorte.schild();
            return List.of(T.t("Wilma sucht"), T.t("{0} Gläser", menge), s.get(0), s.get(1).isEmpty() ? T.t("bis Sonntag") : s.get(1));
        }
    }

    /** Welche Sorten Wilma in welcher Jahreszeit bestellt (Kirschblüten nur im Frühling). */
    static List<Sorte> bestellbar(Season s) {
        return switch (s) {
            case FRUEHLING -> List.of(Sorte.WIESE, Sorte.LOEWENZAHN, Sorte.KIRSCHBLUETE, Sorte.FLIEDER, Sorte.ROSE);
            case SOMMER -> List.of(Sorte.WIESE, Sorte.LOEWENZAHN, Sorte.FLIEDER, Sorte.ROSE, Sorte.WALD);
            case HERBST -> List.of(Sorte.WIESE, Sorte.ROSE, Sorte.FLIEDER, Sorte.WALD);
            case WINTER -> List.of();
        };
    }

    /** "2026-W49" (ISO-Woche, beginnt am Montag). */
    public static String woche(LocalDate tag) {
        return tag.get(IsoFields.WEEK_BASED_YEAR) + "-W" + String.format("%02d", tag.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }

    /**
     * Wilmas Bestellung für die Woche dieses Tages: für alle gleich, jede Woche anders. Die Jahreszeit
     * zählt ab dem Montag der Woche, damit sich die Bestellung nicht mitten in der Woche ändert.
     */
    public static Bestellung bestellung(LocalDate tag, Function<LocalDate, Season> jahreszeit) {
        LocalDate montag = tag.minusDays(tag.getDayOfWeek().getValue() - 1L);
        String w = woche(tag);
        SplittableRandom r = new SplittableRandom(0x57696C6D61L ^ (montag.toEpochDay() * 0x9E3779B97F4A7C15L));
        List<Sorte> sorten = bestellbar(jahreszeit.apply(montag));
        if (sorten.isEmpty()) return new Bestellung(null, 2 + r.nextInt(2), w);
        return new Bestellung(sorten.get(r.nextInt(sorten.size())), 2 + r.nextInt(3), w);
    }
}
