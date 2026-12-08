package dev.pfotenhain.item;

/**
 * Ein Gegenstand von Pfotenhain.
 *
 * @param id     ID, zugleich Item-Modell {@code pfotenhain:<id>} (Möbel: {@code pfotenhain:moebel/<id>})
 * @param name   Anzeigename
 * @param genus  für Artikel in Texten
 * @param gruppe Fisch, Insekt, Fossil, Kram, Werkzeug, Möbel oder Menü-Symbol
 * @param preis  Ankaufspreis bei Kiko in Eicheln (0 = unverkäuflich)
 * @param stapel Stapelgröße
 * @param text   Beschreibung (bei Fossilien: Tamsins Erklärung)
 */
public record ItemDef(String id, String name, Genus genus, Gruppe gruppe, int preis, int stapel, String text) {

    public enum Gruppe {
        FISCH("Fisch"), INSEKT("Insekt"), FOSSIL("Fossil"), KRAM("Kram"), WERKZEUG("Werkzeug"), MOEBEL("Möbel"),
        GUI("Symbol");

        private final String anzeige;

        Gruppe(String anzeige) {
            this.anzeige = anzeige;
        }

        public String anzeige() {
            return anzeige;
        }

        /** Kann im Museum ausgestellt werden. */
        public boolean museal() {
            return this == FISCH || this == INSEKT || this == FOSSIL;
        }
    }

    /** Pfad des Item-Modells im Namensraum pfotenhain: "hecht" oder "moebel/kirsch_stuhl". */
    public String modell() {
        return gruppe == Gruppe.MOEBEL ? "moebel/" + id : id;
    }

    /** "einen Hecht" */
    public String mitArtikelAkk() {
        return genus.einen() + " " + name;
    }

    /** "ein Hecht" */
    public String mitArtikel() {
        return genus.ein() + " " + name;
    }
}
