package dev.pfotenhain.tutorial;

import dev.pfotenhain.sprache.T;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Die ersten Schritte in einer neuen Stadt: eine kleine Liste, die durch das Wichtigste führt. Sie
 * steht im Tagebuch; jeder erledigte Schritt bringt ein paar Eicheln, alle zusammen noch etwas
 * obendrauf. Rein rechnerisch: Was erledigt ist, ergibt sich aus der {@link Lage}.
 */
public enum ErsteSchritte {
    GIESSEN(T.k("Gründungsbaum gießen"), T.k("Gieß den Gründungsbaum auf dem Dorfplatz mit der Gießkanne."), Lage::gegossen),
    OBST(T.k("Obst pflücken"), T.k("Pflück eine Frucht auf der Obstwiese deiner Stadt."), Lage::obst),
    HALLO(T.k("Nachbarn begrüßen"), T.k("Sag jemandem aus der Nachbarschaft Hallo."), Lage::begruesst),
    FISCH(T.k("Einen Fisch fangen"), T.k("Fang mit der Angel einen Fisch."), Lage::fisch),
    INSEKT(T.k("Ein Insekt fangen"), T.k("Fang mit dem Netz ein Insekt."), Lage::insekt),
    FUND(T.k("Einen Fund bestimmen"), T.k("Grab an einer Grabstelle etwas aus und lass es von Dr. Tamsin im Museum bestimmen."), Lage::fund),
    RATHAUS(T.k("Das Rathaus besuchen"), T.k("Schau bei Mira im Rathaus am Dorfplatz vorbei."), Lage::rathaus);

    /** So viele Eicheln gibt es für jeden Schritt … */
    public static final long LOHN = 100;
    /** … und so viele noch einmal, wenn alle geschafft sind. */
    public static final long BONUS = 300;

    /** Was jemand schon getan hat. */
    public record Lage(boolean gegossen, boolean obst, boolean begruesst, boolean fisch, boolean insekt, boolean fund,
                       boolean rathaus) {
    }

    private final String titel;
    private final String aufgabe;
    private final Predicate<Lage> erfuellt;

    ErsteSchritte(String titel, String aufgabe, Predicate<Lage> erfuellt) {
        this.titel = titel;
        this.aufgabe = aufgabe;
        this.erfuellt = erfuellt;
    }

    /** Kennung für den Spielstand ("giessen"). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Kurz, für die Liste: "Gründungsbaum gießen". */
    public String titel() {
        return T.t(titel);
    }

    /** Was genau zu tun ist: "Gieß den Gründungsbaum …". */
    public String aufgabe() {
        return T.t(aufgabe);
    }

    public boolean erfuellt(Lage l) {
        return erfuellt.test(l);
    }

    /** Schritte, die jetzt erfüllt, aber noch nicht abgehakt sind, in Listenreihenfolge. */
    public static List<ErsteSchritte> neu(Lage l, Set<ErsteSchritte> erledigt) {
        List<ErsteSchritte> out = new ArrayList<>();
        for (ErsteSchritte s : values()) {
            if (!erledigt.contains(s) && s.erfuellt(l)) out.add(s);
        }
        return out;
    }

    /** Der nächste offene Schritt (oder null, wenn alles geschafft ist). */
    public static ErsteSchritte naechster(Set<ErsteSchritte> erledigt) {
        for (ErsteSchritte s : values()) {
            if (!erledigt.contains(s)) return s;
        }
        return null;
    }

    /** Die Liste fürs Tagebuch und den Chat: "✔ Gründungsbaum gießen", "○ Einen Fisch fangen" … */
    public static List<String> zeilen(Set<ErsteSchritte> erledigt) {
        List<String> out = new ArrayList<>();
        for (ErsteSchritte s : values()) out.add((erledigt.contains(s) ? "✔ " : "○ ") + s.titel());
        return out;
    }

    /** Ein leerer Satz zum Füllen. */
    public static Set<ErsteSchritte> keine() {
        return EnumSet.noneOf(ErsteSchritte.class);
    }
}
