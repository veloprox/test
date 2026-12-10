package dev.pfotenhain.fest;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;

/**
 * Ein Fest im Jahreslauf, z. B. das Neujahrsfeuerwerk vom 31.12. 18:00 bis 1.1. 3:00. Ein Fest darf
 * über den Jahreswechsel gehen; es gehört dann zu dem Jahr, in dem es beginnt.
 *
 * @param id      kurze Kennung, auch für Dialoge ({@code mira.gruss.fest.<id>}) und Briefe
 * @param name    Anzeigename ("Laternenfest")
 * @param vonTag  erster Tag
 * @param vonZeit Uhrzeit am ersten Tag
 * @param bisTag  Tag, an dem das Fest endet
 * @param bisZeit Uhrzeit, zu der es endet (ausschließlich)
 * @param effekt  was dazu passiert: {@code feuerwerk}, {@code blueten}, {@code laternen}, {@code kuerbis}
 *                (Kürbiswiegen), {@code gluehwuermchen} (Glühwürmchen-Nacht) oder leer
 * @param text    ein Satz, der zu Beginn im Chat erscheint (oder leer)
 */
public record Fest(String id, String name, MonthDay vonTag, LocalTime vonZeit, MonthDay bisTag, LocalTime bisZeit,
                   String effekt, String text) {

    public Fest {
        effekt = effekt == null ? "" : effekt;
        text = text == null ? "" : text;
    }

    public Fest(String id, String name, MonthDay vonTag, LocalTime vonZeit, MonthDay bisTag, LocalTime bisZeit,
                String effekt) {
        this(id, name, vonTag, vonZeit, bisTag, bisZeit, effekt, "");
    }

    /** Beginn im Jahr {@code jahr}. */
    public LocalDateTime beginn(int jahr) {
        return vonTag.atYear(jahr).atTime(vonZeit);
    }

    /** Ende des Fests, das im Jahr {@code jahr} beginnt (bei Festen über Neujahr im Jahr danach). */
    public LocalDateTime ende(int jahr) {
        LocalDateTime b = beginn(jahr);
        LocalDateTime e = bisTag.atYear(jahr).atTime(bisZeit);
        return e.isAfter(b) ? e : bisTag.atYear(jahr + 1).atTime(bisZeit);
    }

    /**
     * Läuft das Fest zu dieser Ortszeit? @return das Jahr, in dem dieses Fest begonnen hat, oder -1
     */
    public int laeuft(LocalDateTime t) {
        for (int jahr = t.getYear() - 1; jahr <= t.getYear(); jahr++) {
            if (!t.isBefore(beginn(jahr)) && t.isBefore(ende(jahr))) return jahr;
        }
        return -1;
    }
}
