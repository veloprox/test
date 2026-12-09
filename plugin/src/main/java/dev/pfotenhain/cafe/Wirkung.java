package dev.pfotenhain.cafe;

import net.kyori.adventure.bossbar.BossBar;

import java.util.Locale;
import java.util.Optional;

/**
 * Was ein Getränk aus dem Café Gemächlich für eine Weile bewirkt. Jede Wirkung knüpft an ein
 * Spielsystem an, das es schon gibt. Es wirkt immer nur ein Getränk; ein neues löst das alte ab.
 */
public enum Wirkung {
    /** Schneller laufen (Tempo I aus Minecraft). */
    FLINK("flink", "Flinke Pfoten", "Du läufst schneller.", BossBar.Color.YELLOW),
    /** Das erste Gespräch des Tages mit einem Nachbarn bringt mehr Freundschaft. */
    PLAUDERN("plaudern", "Plauderlaune", "Nachbarn plaudern lieber: Das erste Gespräch des Tages bringt mehr Freundschaft.",
            BossBar.Color.PINK),
    /** Insekten zeigen sich öfter, und es dürfen mehr in der Nähe sein. */
    LOCKEN("locken", "Süßer Duft", "Insekten zeigen sich öfter.", BossBar.Color.YELLOW),
    /** Fische beißen schneller (wie die Stadt-Charta „Anglerglück“, beides zusammen noch mehr). */
    GEDULD("geduld", "Anglerruhe", "Fische beißen schneller.", BossBar.Color.BLUE),
    /** Höher hüpfen (Sprungkraft I aus Minecraft). */
    LEICHT("leicht", "Frühlingshüpfer", "Du hüpfst höher.", BossBar.Color.PINK),
    /** Grabstellen und Treibgut funkeln, Zaras Schatzkarten zählen die Schritte. */
    SPUERNASE("spuernase", "Spürnase", "Grabstellen und Treibgut funkeln, Schatzkarten zählen die Schritte.",
            BossBar.Color.WHITE),
    /** Kiko zahlt beim Ankauf mehr. */
    ZIMT("zimt", "Zimtduft", "Kiko zahlt beim Ankauf 10 % mehr.", BossBar.Color.RED),
    /** Im Dunkeln gut sehen (Nachtsicht aus Minecraft). */
    WINTERLICHT("winterlicht", "Winterlicht", "Du siehst im Dunkeln gut.", BossBar.Color.PURPLE);

    /** Anglerruhe: so viel der üblichen Wartezeit auf einen Biss. */
    public static final double GEDULD_ZEIT = 0.65;
    /** Süßer Duft: so wahrscheinlich zeigt sich alle acht Ticks ein Insekt (sonst 0,55) … */
    public static final double LOCKEN_CHANCE = 0.9;
    /** … und so viele Insekten mehr dürfen gleichzeitig in der Nähe sein. */
    public static final int LOCKEN_MEHR = 2;
    /** Plauderlaune: so viele Freundschaftspunkte mehr beim ersten Gespräch des Tages. */
    public static final int PLAUDERN_EXTRA = 1;
    /** Zimtduft: so viel mehr zahlt Kiko (0,10 = 10 %). */
    public static final double ZIMT_AUFSCHLAG = 0.10;

    private final String id;
    private final String titel;
    private final String text;
    private final BossBar.Color farbe;

    Wirkung(String id, String titel, String text, BossBar.Color farbe) {
        this.id = id;
        this.titel = titel;
        this.text = text;
        this.farbe = farbe;
    }

    /** Name in cafe.yml, z. B. "plaudern". */
    public String id() {
        return id;
    }

    /** "Plauderlaune" */
    public String titel() {
        return titel;
    }

    /** "Nachbarn plaudern lieber: …" */
    public String text() {
        return text;
    }

    /** Farbe der Leiste oben am Bildschirm, solange die Wirkung anhält. */
    public BossBar.Color farbe() {
        return farbe;
    }

    public static Optional<Wirkung> von(String id) {
        if (id == null) return Optional.empty();
        String s = id.trim().toLowerCase(Locale.ROOT).replace("ü", "ue");
        for (Wirkung w : values()) {
            if (w.id.equals(s)) return Optional.of(w);
        }
        return Optional.empty();
    }
}
