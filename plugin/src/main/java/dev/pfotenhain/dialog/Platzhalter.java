package dev.pfotenhain.dialog;

import dev.pfotenhain.sprache.T;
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
            Map.entry("diese_stadt", "Wwwwwwwwwwwwwwwwhain"),
            Map.entry("gruender", "Wwwwwwwwwwwwwwww"),
            Map.entry("erloes", "123.456"),
            Map.entry("startgeld", "12.345"),
            Map.entry("fossilien", T.k("einen Säbelzahnschädel, eine Urvogelfeder und noch 3 weitere")),
            Map.entry("fossil_text", T.k("Ein Farnabdruck! Farne gab es schon, als Saurier durch die Wälder liefen. Sie haben sich kaum verändert. Sehr beständig.")),
            Map.entry("museum_fische", T.k("25 von 25")),
            Map.entry("museum_insekten", T.k("26 von 26")),
            Map.entry("museum_fossilien", T.k("10 von 10")),
            Map.entry("museum_gesamt", "61"),
            Map.entry("museum_fehlt", "61"),
            Map.entry("spruch", "papperlapapp"),
            Map.entry("erinnerung", T.k("den Riesenzackenbarsch")),
            Map.entry("vorschlag_eins", "papperlapapp"),
            Map.entry("vorschlag_zwei", "papperlapapp"),
            Map.entry("vorschlag_drei", "papperlapapp"),
            Map.entry("wunsch", T.k("einen Riesenzackenbarsch")),
            Map.entry("belohnung", "12.345"),
            Map.entry("freundschaft", T.k("beste Freunde")),
            Map.entry("herzen", "♥♥♡♡"),
            Map.entry("nachbar", "Mathilda"),
            // Geburtstage herausfinden: "heute", "morgen" oder "am 30. September"
            Map.entry("mein_geburtstag", T.k("am 30. September")),
            Map.entry("geburtstagskind", "Mathilda"),
            Map.entry("geburtstagskind_wann", T.k("am 30. September")),
            Map.entry("neue_nachbarn", T.k("Mathilda, Wuschel, Brösel, Bommel, Odette und Funkel")),
            Map.entry("ausbau_name", T.k("Haus mit Hinterzimmer")),
            Map.entry("ausbau_neu", T.k("einen Dachboden über dem großen Zimmer, mit Leiter und Luke")),
            Map.entry("ausbau_preis", "1.234.567"),
            Map.entry("kredit", "1.234.567"),
            Map.entry("konto", "123.456.789"),
            Map.entry("zinsen", "10.000"),
            Map.entry("zinssatz", "12,5 %"),
            Map.entry("haus_name", T.k("Haus mit Hinterzimmer")),
            Map.entry("haus_stufe", "8"),
            Map.entry("haus_stufen", "8"),
            Map.entry("porto", "12.345"),
            Map.entry("papier_preis", "12.345"),
            Map.entry("runden", T.k("um 7, um 9, um 11, um 13, um 16 und um 18 Uhr")),
            Map.entry("runden_sonntag", T.k("um 11 und um 13 Uhr")),
            Map.entry("otto_kommt", T.k("am Donnerstag um 18 Uhr")),
            Map.entry("pfoten", "5"),
            Map.entry("haus_lob", T.k("die vielen verschiedenen Sachen im großen Zimmer")),
            Map.entry("haus_tipp", T.k("Auf dem Dachboden würden ein paar Möbel aus demselben Set schön zusammenpassen.")),
            Map.entry("baeume", "12.345"),
            Map.entry("blumen", "12.345"),
            Map.entry("treibgut", "123"),
            Map.entry("bauwerke", "123"),
            Map.entry("moebel_katalog", T.k("399 von 399")),
            // Wilmas Imkerei (Lindengasse)
            Map.entry("honig_bestellung", T.k("4 Gläser Honig, egal welche Sorte")),
            Map.entry("honig_lohn", "12.345"),
            Map.entry("honig_gesamt", "1.234"),
            Map.entry("honig_dabei", T.k("3 Gläser")),
            Map.entry("schatz_preis", "1.000"),
            Map.entry("portraet_preis", "2.500"),
            Map.entry("lieblingsgetraenk", T.k("einen Kakao mit Sahne")),
            Map.entry("stempelkarte", "10"),
            Map.entry("schatz_offen", "3"),
            Map.entry("schatz_funde", "12"),
            // Gretas Ballonfahrten zur Wolkeninsel
            Map.entry("insel_preis", "12.345"),
            Map.entry("insel_minuten", "120"),
            Map.entry("insel_pro_tag", T.k("jeden Tag, so oft du magst")),
            Map.entry("sekunden", "120"),
            Map.entry("mitflieger", T.k("Wwwwwwwwwwwwwwww, Wwwwwwwwwwwwwwww und Wwwwwwwwwwwwwwww")),
            Map.entry("insel_name", T.k("Pusteblumenhügel")),
            Map.entry("aufgabe_menge", T.k("14 Insekten")),
            Map.entry("aufgabe_stand", T.k("14 von 14")),
            Map.entry("insel_rest", T.k("120 Minuten")),
            Map.entry("inselgeschenk", T.k("12.345 Eicheln und ein Wolkenwolkenwolkenmobile")),
            // Wettbewerbe: Riesenkürbis bei Wilma, Glühwürmchen-Nacht bei Elio
            Map.entry("wiegetag", T.k("30. September")),
            Map.entry("samen_ab", T.k("30. September")),
            Map.entry("kuerbis_gewicht", "1.234,5 kg"),
            Map.entry("kuerbis_platz", "123"),
            Map.entry("kuerbis_teilnehmer", "123"),
            Map.entry("kuerbis_erster", "Wwwwwwwwwwwwwwww"),
            Map.entry("kuerbis_bestwert", "1.234,5 kg"),
            Map.entry("nacht_tag", T.k("30. September")),
            Map.entry("nacht_gesamt", "12345"),
            Map.entry("muster_code", "WWWWWW"),
            Map.entry("muster_minuten", "1440"),
            Map.entry("muster_preis", "12.345"),
            Map.entry("muster_hoechstens", "28"),
            // Naturtage bei Dr. Tamsin
            Map.entry("naturtag_art", T.k("Krabbeltag")),
            Map.entry("naturtag_tag", T.k("Donnerstag, 30. September")),
            Map.entry("naturtag_punkte", "1.234"),
            Map.entry("naturtag_platz", "123"),
            Map.entry("naturtag_teilnehmer", "123"),
            Map.entry("naturtag_vorn", "Wwwwwwwwwwwwwwww"),
            Map.entry("club_zeiten", T.k("donnerstags, freitags und samstags von 20 bis 2 Uhr")),
            Map.entry("club_schluss", T.k("23:30 Uhr")),
            Map.entry("club_naechster", T.k("am Donnerstag ab 20 Uhr")));

    /** Die Beispiele in der eingestellten Sprache (für die Tests der englischen Dialoge). */
    public static Map<String, String> beispiele() {
        Map<String, String> out = new java.util.HashMap<>();
        BEISPIELE.forEach((k, v) -> out.put(k, v.chars().anyMatch(Character::isLetter) ? T.t(v) : v));
        return out;
    }

    private Platzhalter() {
    }
}
