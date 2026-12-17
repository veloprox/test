package dev.pfotenhain.item;

import dev.pfotenhain.sprache.T;
/**
 * Ein Gegenstand von Pfotenhain.
 *
 * @param id     ID, zugleich Item-Modell {@code pfotenhain:<id>} (Möbel: {@code pfotenhain:moebel/<id>},
 *               Accessoires: {@code pfotenhain:accessoire/<id>})
 * @param name   Anzeigename
 * @param genus  für Artikel in Texten
 * @param gruppe Fisch, Insekt, Fossil, Kram, Werkzeug, Möbel, Leckerei (Honig), Getränk (aus dem Café,
 *               zum Trinken), Fundstück, Accessoire (für den Kopf), Menü-Symbol, Obst (von den
 *               Obstbäumen, zum Pflanzen) oder Tapete (auch Böden, aus Brunos Tapetenregal)
 * @param preis  Ankaufspreis bei Kiko in Eicheln (0 = unverkäuflich)
 * @param stapel Stapelgröße
 * @param text   Beschreibung (bei Fossilien: Tamsins Erklärung)
 */
public record ItemDef(String id, String name, Genus genus, Gruppe gruppe, int preis, int stapel, String text) {

    public enum Gruppe {
        FISCH(T.k("Fisch")), INSEKT(T.k("Insekt")), FOSSIL(T.k("Fossil")), KRAM(T.k("Kram")), WERKZEUG(T.k("Werkzeug")), MOEBEL(T.k("Möbel")),
        ESSEN(T.k("Leckerei")), GETRAENK(T.k("Getränk")), KURIOS(T.k("Fundstück")), ACCESSOIRE(T.k("Accessoire")), GUI(T.k("Symbol")),
        OBST(T.k("Obst")), TAPETE(T.k("Tapete oder Boden"));

        private final String anzeige;

        Gruppe(String anzeige) {
            this.anzeige = anzeige;
        }

        public String anzeige() {
            return T.t(anzeige);
        }

        /** Kann im Museum ausgestellt werden. */
        public boolean museal() {
            return this == FISCH || this == INSEKT || this == FOSSIL;
        }
    }

    /** Pfad des Item-Modells im Namensraum pfotenhain: "hecht", "moebel/kirsch_stuhl" oder "accessoire/strohhut". */
    public String modell() {
        return switch (gruppe) {
            case MOEBEL -> "moebel/" + id;
            case ACCESSOIRE -> "accessoire/" + id;
            default -> id;
        };
    }

    /** "einen Hecht" */
    public String mitArtikelAkk() {
        return genus.einen(name);
    }

    /** "ein Hecht" */
    public String mitArtikel() {
        return genus.ein(name);
    }
}
