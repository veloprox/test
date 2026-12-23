package dev.pfotenhain.anzeige;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * Die großen Titel eines Spielers nacheinander: Was warten kann („Neues Kapitel“, „Bruno ist fertig!“),
 * kommt erst, wenn der vorige Titel ganz ausgeblendet ist. Rein rechnerisch, die Uhr kommt von außen
 * (Millisekunden).
 */
final class Titelfolge<T> {

    /** So lange bleibt der Himmel zwischen zwei Titeln leer. */
    static final long LUFT = 400;

    private final Deque<T> schlange = new ArrayDeque<>();
    private long frei;

    /** Jetzt erscheint ein Titel, der mit Ein- und Ausblenden so lange braucht. */
    void gezeigt(long jetzt, long dauer) {
        frei = jetzt + dauer + LUFT;
    }

    /** Der Titel ist vorzeitig weg. */
    void weg(long jetzt) {
        frei = Math.min(frei, jetzt + LUFT);
    }

    void anstellen(T titel) {
        schlange.add(titel);
    }

    /** Der nächste wartende Titel, sobald keiner mehr steht. Er zählt danach als vergeben. */
    Optional<T> naechster(long jetzt) {
        return jetzt < frei ? Optional.empty() : Optional.ofNullable(schlange.poll());
    }

    /** Steht nichts mehr und wartet nichts, kann die Folge weg. */
    boolean fertig(long jetzt) {
        return schlange.isEmpty() && jetzt >= frei;
    }
}
