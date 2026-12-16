package dev.pfotenhain.bewohner;

import dev.pfotenhain.stadt.Nachbarzimmer;

import java.util.Optional;

/**
 * Ein Möbelstück im Zimmer eines Nachbarn, aus bewohner.yml ({@code charaktere.<id>.zimmer}) als Text
 * {@code "<möbel> <x> <y> <z> <drehung>"}. Die Lage ist relativ zur Mitte des Zimmers (siehe
 * {@link Nachbarzimmer}): x und z von -3 bis 3, y von 1 (auf dem Boden) bis 4 (unter der Decke).
 *
 * @param drehung 0 bis 3: Vorderseite nach Süden, Westen, Norden oder Osten
 */
public record Zimmerstueck(String moebel, int x, int y, int z, int drehung) {

    /** Liest "ohrensessel -2 1 2 3"; leer, wenn der Text nicht passt. */
    public static Optional<Zimmerstueck> lesen(String text) {
        if (text == null) return Optional.empty();
        String[] t = text.trim().split("\\s+");
        if (t.length != 5 || !t[0].matches("[a-z0-9_]+")) return Optional.empty();
        try {
            int x = Integer.parseInt(t[1]);
            int y = Integer.parseInt(t[2]);
            int z = Integer.parseInt(t[3]);
            int d = Integer.parseInt(t[4]);
            if (!Nachbarzimmer.innen(x, y, z) || d < 0 || d > 3) return Optional.empty();
            return Optional.of(new Zimmerstueck(t[0], x, y, z, d));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return moebel + " " + x + " " + y + " " + z + " " + drehung;
    }
}
