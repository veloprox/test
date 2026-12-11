package dev.pfotenhain.tagebuch;

import dev.pfotenhain.sprache.T;
import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * Die Kapitel des Tagebuchs. Jedes schaltet sich frei, sobald genug erlebt ist, und erzählt dann eine
 * kleine Geschichte. Das erste gibt es von Anfang an.
 */
public enum Kapitel {
    ANFANG(T.k("Ein neues Zuhause"), "", s -> 1, 1,
            T.k("Heute habe ich {stadt} gegründet. Noch ist alles neu: die Wege, die Bäume, die Nachbarn. Ich glaube, hier werde ich mich wohlfühlen.")),
    ANGELGLUECK(T.k("Angelglück"), T.k("Fange zehn verschiedene Fische."), Tagebuch.Stand::fische, 10,
            T.k("Zehn verschiedene Fische hatte ich schon an der Angel! Jeder hat sich anders gewehrt, und bei jedem habe ich mich gefreut wie beim ersten.")),
    KRABBELKUNDE(T.k("Krabbelkunde"), T.k("Fange zehn verschiedene Insekten."), Tagebuch.Stand::insekten, 10,
            T.k("Zehn verschiedene Insekten sind mir schon ins Netz gegangen. Wenn man genau hinschaut, summt und krabbelt es überall.")),
    GROSSER_FANG(T.k("Der ganz große Fang"), T.k("Fange einen Fisch, der mindestens einen Meter lang ist."),
            Tagebuch.Stand::groessterFisch, 100,
            T.k("Heute hing etwas Riesiges an der Angel. Über einen Meter! Ich musste mich mit allen Pfoten festhalten.")),
    NACHBARSCHAFT(T.k("Gute Nachbarschaft"), T.k("Freunde dich mit drei Nachbarn an."), Tagebuch.Stand::freunde, 3,
            T.k("Mit drei Nachbarn bin ich jetzt richtig befreundet. Man grüßt sich, man plaudert, man hilft sich. So fühlt sich Zuhause an.")),
    BESTE_FREUNDE(T.k("Beste Freunde"), T.k("Erreiche mit jemandem aus der Nachbarschaft „beste Freunde“."),
            Tagebuch.Stand::besteFreunde, 1,
            T.k("Es gibt jetzt jemanden in der Nachbarschaft, mit dem ich durch dick und dünn gehe. Beste Freunde! Das schreibe ich ganz groß in dieses Buch.")),
    ZUHAUSE(T.k("Fünf Pfoten"), T.k("Lass dein Haus bei einem Besuch mit fünf Pfoten bewerten."),
            Tagebuch.Stand::hausPfoten, 5,
            T.k("Fünf von fünf Pfoten für mein Haus! Ich habe jedes Möbelstück noch einmal angeschaut und mich ein bisschen gefreut.")),
    GASTGEBER(T.k("Offene Tür"), T.k("Lade Nachbarn fünfmal zu dir nach Hause ein."), Tagebuch.Stand::besuche, 5,
            T.k("Fünfmal hatte ich schon Besuch. Bei mir steht die Tür offen, und der Tee ist immer warm.")),
    WOLKEN(T.k("Über den Wolken"), T.k("Flieg mit Greta im Ballon zur Wolkeninsel."), Tagebuch.Stand::ballon, 1,
            T.k("Ich war über den Wolken! Unter uns nur weißes Meer, und mittendrin eine Insel mit Palmen. Greta hat die ganze Zeit geschnattert.")),
    FESTTAGE(T.k("Festtage"), T.k("Feiere drei Feste mit."), Tagebuch.Stand::feste, 3,
            T.k("Drei Feste habe ich schon mitgefeiert. Am schönsten ist es, wenn alle zusammenkommen.")),
    BRIEFE(T.k("Post für alle"), T.k("Schreib fünf Briefe."), Tagebuch.Stand::briefe, 5,
            T.k("Fünf Briefe habe ich schon geschrieben. Otto sagt, meine Schrift wird immer schöner.")),
    EINGERICHTET(T.k("Eingerichtet"), T.k("Sammle zwanzig Möbel in deinem Möbelkatalog."), Tagebuch.Stand::moebel, 20,
            T.k("Zwanzig Möbel stehen schon in meinem Katalog. Momo kennt meinen Geschmack inzwischen besser als ich."));

    private final String titel;
    private final String bedingung;
    private final ToIntFunction<Tagebuch.Stand> wert;
    private final int ziel;
    private final String text;

    Kapitel(String titel, String bedingung, ToIntFunction<Tagebuch.Stand> wert, int ziel, String text) {
        this.titel = titel;
        this.bedingung = bedingung;
        this.wert = wert;
        this.ziel = ziel;
        this.text = text;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String titel() {
        return T.t(titel);
    }

    /** Was man dafür tun muss (bei verschlossenen Kapiteln zu lesen). */
    public String bedingung() {
        return T.t(bedingung);
    }

    /** Die kleine Geschichte des Kapitels ({stadt} = Name der Stadt). */
    public String text() {
        return T.t(text);
    }

    public int ziel() {
        return ziel;
    }

    public int wert(Tagebuch.Stand s) {
        return wert.applyAsInt(s);
    }

    public boolean erfuellt(Tagebuch.Stand s) {
        return wert(s) >= ziel;
    }

    /** "7/10" (bei Zielen über 1, sonst leer). */
    public String fortschritt(Tagebuch.Stand s) {
        return ziel <= 1 || this == GROSSER_FANG ? "" : Math.min(wert(s), ziel) + "/" + ziel;
    }
}
