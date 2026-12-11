package dev.pfotenhain.moebel;

import dev.pfotenhain.sprache.T;
import java.util.Optional;

/**
 * Die Regeln zum Aufstellen, ohne Server prüfbar: Ist an dieser Stelle Platz, und trägt der Boden,
 * die Wand oder die Decke? Was die Stadt erlaubt (Bauen, Grenzen, Anzahl), prüft der Dienst.
 */
public final class Platzierung {

    /** Was ein Block an einer Stelle für die Möbel bedeutet. */
    public interface Welt {
        /** Luft, Licht oder etwas, das beim Aufstellen weichen darf (Gras, Schneedecke). */
        boolean frei(int x, int y, int z);

        /** Trägt die Seite dieses Blocks, die in Richtung (dx, dy, dz) zeigt, ein Möbel? */
        boolean traegt(int x, int y, int z, int dx, int dy, int dz);
    }

    public enum Ergebnis {
        OK(""),
        BELEGT(T.k("Da steht schon etwas.")),
        KEIN_PLATZ(T.k("Dafür ist hier nicht genug Platz.")),
        KEIN_BODEN(T.k("Das braucht festen Boden darunter.")),
        KEINE_WAND(T.k("Das gehört an eine Wand.")),
        KEINE_DECKE(T.k("Das hängt man an die Decke.")),
        KEINE_ABLAGE(T.k("Darauf kann man nichts abstellen.")),
        NICHT_HIER(T.k("Hier darfst du nichts aufstellen.")),
        GRENZE(T.k("Das ragt über die Stadtgrenze.")),
        BAUSTELLE(T.k("Hier baut Bruno bald etwas. Stell es woanders hin.")),
        JEMAND(T.k("Da steht gerade jemand im Weg.")),
        ZU_VIELE(T.k("In dieser Stadt stehen schon sehr viele Möbel. Räum erst etwas weg."));

        private final String text;

        Ergebnis(String text) {
            this.text = text;
        }

        public String text() {
            return T.t(text);
        }

        public boolean ok() {
            return this == OK;
        }
    }

    private Platzierung() {
    }

    /** Darf {@code m} mit Anker (x, y, z) und dieser Drehung hier stehen? */
    public static Ergebnis pruefen(Moebel m, int x, int y, int z, int drehung, Welt w, Belegung b) {
        Einrichtung.Stueck probe = new Einrichtung.Stueck(0, m.id(), x, y, z, drehung, true);
        Belegung.Ebene ebene = Belegung.Ebene.von(m);
        for (Moebel.Zelle zelle : m.zellen()) {
            Raster.Pos p = probe.welt(zelle.pos());
            if (b.platz(ebene, p).isPresent()) return Ergebnis.BELEGT;
            boolean frei = w.frei(p.x(), p.y(), p.z());
            // Ein Teppich darf unter ein Möbel geschoben werden, alles andere braucht einen freien Block
            if (!frei && !(ebene == Belegung.Ebene.TEPPICH && b.platz(Belegung.Ebene.RAUM, p).isPresent())) {
                return Ergebnis.KEIN_PLATZ;
            }
        }
        int[] v = Raster.vorne(drehung);
        for (Moebel.Zelle zelle : m.zellen()) {
            Raster.Pos p = probe.welt(zelle.pos());
            switch (m.typ()) {
                case BODEN -> {
                    if (zelle.pos().y() == 0 && !boden(p.unten(), w, b)) return Ergebnis.KEIN_BODEN;
                }
                case TEPPICH -> {
                    if (!boden(p.unten(), w, b)) return Ergebnis.KEIN_BODEN;
                }
                case KLEIN -> {
                    Optional<Belegung.Platz> darunter = b.platz(Belegung.Ebene.RAUM, p.unten());
                    if (darunter.isPresent()) {
                        if (!darunter.get().ablage()) return Ergebnis.KEINE_ABLAGE;
                    } else if (!boden(p.unten(), w, b)) {
                        return Ergebnis.KEIN_BODEN;
                    }
                }
                case WAND -> {
                    Raster.Pos hinten = p.plus(-v[0], 0, -v[1]);
                    if (b.belegt(hinten) || !w.traegt(hinten.x(), hinten.y(), hinten.z(), v[0], 0, v[1])) {
                        return Ergebnis.KEINE_WAND;
                    }
                }
                case DECKE -> {
                    Raster.Pos oben = p.oben();
                    if (b.belegt(oben) || !w.traegt(oben.x(), oben.y(), oben.z(), 0, -1, 0)) return Ergebnis.KEINE_DECKE;
                }
            }
        }
        return Ergebnis.OK;
    }

    /** Fester Boden, der kein Möbel ist (auf Möbeln steht nur Kleines, und nur auf Ablagen). */
    private static boolean boden(Raster.Pos p, Welt w, Belegung b) {
        return b.platz(Belegung.Ebene.RAUM, p).isEmpty() && w.traegt(p.x(), p.y(), p.z(), 0, 1, 0);
    }
}
