package dev.pfotenhain.dialog;

import java.util.Map;

/**
 * Platzhalter, die nicht die Dialog-Engine selbst kennt, sondern die Spielsysteme liefern
 * (Geldbeutel, Stadt, Museum, Laden). Die Werte hier sind absichtlich lang: Die Inhaltstests
 * prüfen damit, ob jede Seite auch im schlimmsten Fall in die Dialogbox passt.
 */
public final class Platzhalter {

    public static final Map<String, String> BEISPIELE = Map.ofEntries(
            Map.entry("eicheln", "1.234.567"),
            Map.entry("meine_stadt", "Wwwwwwwwwwwwwwwwhain"),
            Map.entry("erloes", "123.456"),
            Map.entry("startgeld", "12.345"),
            Map.entry("fossilien", "einen Säbelzahnschädel, eine Urvogelfeder und noch 3 weitere"),
            Map.entry("fossil_text", "Ein Farnabdruck! Farne gab es schon, als Saurier durch die Wälder liefen. "
                    + "Sie haben sich kaum verändert. Sehr beständig."),
            Map.entry("museum_fische", "25 von 25"),
            Map.entry("museum_insekten", "26 von 26"),
            Map.entry("museum_fossilien", "10 von 10"),
            Map.entry("museum_gesamt", "61"),
            Map.entry("museum_fehlt", "61"),
            Map.entry("spruch", "papperlapapp"),
            Map.entry("erinnerung", "den Riesenzackenbarsch"),
            Map.entry("vorschlag_eins", "papperlapapp"),
            Map.entry("vorschlag_zwei", "papperlapapp"),
            Map.entry("vorschlag_drei", "papperlapapp"),
            Map.entry("wunsch", "einen Riesenzackenbarsch"),
            Map.entry("belohnung", "12.345"),
            Map.entry("freundschaft", "beste Freunde"),
            Map.entry("herzen", "♥♥♡♡"),
            Map.entry("nachbar", "Mathilda"),
            Map.entry("neue_nachbarn", "Mathilda, Wuschel, Brösel, Bommel, Odette und Funkel"),
            Map.entry("ausbau_name", "Haus mit Hinterzimmer"),
            Map.entry("ausbau_neu", "einen Dachboden über dem großen Zimmer, mit Leiter und Luke"),
            Map.entry("ausbau_preis", "1.234.567"),
            Map.entry("kredit", "1.234.567"),
            Map.entry("konto", "123.456.789"),
            Map.entry("zinsen", "10.000"),
            Map.entry("zinssatz", "12,5 %"),
            Map.entry("haus_name", "Haus mit Hinterzimmer"),
            Map.entry("haus_stufe", "8"),
            Map.entry("haus_stufen", "8"),
            Map.entry("porto", "12.345"),
            Map.entry("papier_preis", "12.345"),
            Map.entry("runden", "um 7, um 9, um 11, um 13, um 16 und um 18 Uhr"),
            Map.entry("runden_sonntag", "um 11 und um 13 Uhr"),
            Map.entry("otto_kommt", "am Donnerstag um 18 Uhr"),
            Map.entry("pfoten", "5"),
            Map.entry("haus_lob", "die vielen verschiedenen Sachen im großen Zimmer"),
            Map.entry("haus_tipp", "Auf dem Dachboden würden ein paar Möbel aus demselben Set schön zusammenpassen."),
            Map.entry("baeume", "12.345"),
            Map.entry("blumen", "12.345"),
            Map.entry("treibgut", "123"),
            Map.entry("bauwerke", "123"),
            Map.entry("moebel_katalog", "399 von 399"),
            // Wilmas Imkerei (Lindengasse)
            Map.entry("honig_bestellung", "4 Gläser Honig, egal welche Sorte"),
            Map.entry("honig_lohn", "12.345"),
            Map.entry("honig_gesamt", "1.234"),
            Map.entry("honig_dabei", "3 Gläser"),
            Map.entry("schatz_preis", "1.000"),
            Map.entry("portraet_preis", "2.500"),
            Map.entry("lieblingsgetraenk", "einen Kakao mit Sahne"),
            Map.entry("stempelkarte", "10"),
            Map.entry("schatz_offen", "3"),
            Map.entry("schatz_funde", "12"),
            // Gretas Ballonfahrten zur Wolkeninsel
            Map.entry("insel_preis", "12.345"),
            Map.entry("insel_minuten", "120"),
            Map.entry("insel_pro_tag", "jeden Tag, so oft du magst"),
            Map.entry("sekunden", "120"),
            Map.entry("mitflieger", "Wwwwwwwwwwwwwwww, Wwwwwwwwwwwwwwww und Wwwwwwwwwwwwwwww"),
            Map.entry("insel_name", "Pusteblumenhügel"),
            Map.entry("aufgabe_menge", "14 Insekten"),
            Map.entry("aufgabe_stand", "14 von 14"),
            Map.entry("insel_rest", "120 Minuten"),
            Map.entry("inselgeschenk", "12.345 Eicheln und ein Wolkenwolkenwolkenmobile"),
            // Wettbewerbe: Riesenkürbis bei Wilma, Glühwürmchen-Nacht bei Elio
            Map.entry("wiegetag", "30. September"),
            Map.entry("samen_ab", "30. September"),
            Map.entry("kuerbis_gewicht", "1.234,5 kg"),
            Map.entry("kuerbis_platz", "123"),
            Map.entry("kuerbis_teilnehmer", "123"),
            Map.entry("kuerbis_erster", "Wwwwwwwwwwwwwwww"),
            Map.entry("kuerbis_bestwert", "1.234,5 kg"),
            Map.entry("nacht_tag", "30. September"),
            Map.entry("nacht_gesamt", "12345"),
            Map.entry("muster_code", "WWWWWW"),
            Map.entry("muster_minuten", "1440"),
            Map.entry("muster_preis", "12.345"),
            Map.entry("muster_hoechstens", "28"));

    private Platzhalter() {
    }
}
