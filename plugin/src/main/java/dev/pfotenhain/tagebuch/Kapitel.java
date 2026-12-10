package dev.pfotenhain.tagebuch;

import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * Die Kapitel des Tagebuchs. Jedes schaltet sich frei, sobald genug erlebt ist, und erzählt dann eine
 * kleine Geschichte. Das erste gibt es von Anfang an.
 */
public enum Kapitel {
    ANFANG("Ein neues Zuhause", "", s -> 1, 1,
            "Heute habe ich {stadt} gegründet. Noch ist alles neu: die Wege, die Bäume, die Nachbarn. "
                    + "Ich glaube, hier werde ich mich wohlfühlen."),
    ANGELGLUECK("Angelglück", "Fange zehn verschiedene Fische.", Tagebuch.Stand::fische, 10,
            "Zehn verschiedene Fische hatte ich schon an der Angel! Jeder hat sich anders gewehrt, "
                    + "und bei jedem habe ich mich gefreut wie beim ersten."),
    KRABBELKUNDE("Krabbelkunde", "Fange zehn verschiedene Insekten.", Tagebuch.Stand::insekten, 10,
            "Zehn verschiedene Insekten sind mir schon ins Netz gegangen. Wenn man genau hinschaut, "
                    + "summt und krabbelt es überall."),
    GROSSER_FANG("Der ganz große Fang", "Fange einen Fisch, der mindestens einen Meter lang ist.",
            Tagebuch.Stand::groessterFisch, 100,
            "Heute hing etwas Riesiges an der Angel. Über einen Meter! Ich musste mich mit allen Pfoten "
                    + "festhalten."),
    NACHBARSCHAFT("Gute Nachbarschaft", "Freunde dich mit drei Nachbarn an.", Tagebuch.Stand::freunde, 3,
            "Mit drei Nachbarn bin ich jetzt richtig befreundet. Man grüßt sich, man plaudert, "
                    + "man hilft sich. So fühlt sich Zuhause an."),
    BESTE_FREUNDE("Beste Freunde", "Erreiche mit jemandem aus der Nachbarschaft „beste Freunde“.",
            Tagebuch.Stand::besteFreunde, 1,
            "Es gibt jetzt jemanden in der Nachbarschaft, mit dem ich durch dick und dünn gehe. "
                    + "Beste Freunde! Das schreibe ich ganz groß in dieses Buch."),
    ZUHAUSE("Fünf Pfoten", "Lass dein Haus bei einem Besuch mit fünf Pfoten bewerten.",
            Tagebuch.Stand::hausPfoten, 5,
            "Fünf von fünf Pfoten für mein Haus! Ich habe jedes Möbelstück noch einmal angeschaut "
                    + "und mich ein bisschen gefreut."),
    GASTGEBER("Offene Tür", "Lade Nachbarn fünfmal zu dir nach Hause ein.", Tagebuch.Stand::besuche, 5,
            "Fünfmal hatte ich schon Besuch. Bei mir steht die Tür offen, und der Tee ist immer warm."),
    WOLKEN("Über den Wolken", "Flieg mit Greta im Ballon zur Wolkeninsel.", Tagebuch.Stand::ballon, 1,
            "Ich war über den Wolken! Unter uns nur weißes Meer, und mittendrin eine Insel mit Palmen. "
                    + "Greta hat die ganze Zeit geschnattert."),
    FESTTAGE("Festtage", "Feiere drei Feste mit.", Tagebuch.Stand::feste, 3,
            "Drei Feste habe ich schon mitgefeiert. Am schönsten ist es, wenn alle zusammenkommen."),
    BRIEFE("Post für alle", "Schreib fünf Briefe.", Tagebuch.Stand::briefe, 5,
            "Fünf Briefe habe ich schon geschrieben. Otto sagt, meine Schrift wird immer schöner."),
    EINGERICHTET("Eingerichtet", "Sammle zwanzig Möbel in deinem Möbelkatalog.", Tagebuch.Stand::moebel, 20,
            "Zwanzig Möbel stehen schon in meinem Katalog. Momo kennt meinen Geschmack inzwischen "
                    + "besser als ich.");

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
        return titel;
    }

    /** Was man dafür tun muss (bei verschlossenen Kapiteln zu lesen). */
    public String bedingung() {
        return bedingung;
    }

    /** Die kleine Geschichte des Kapitels ({stadt} = Name der Stadt). */
    public String text() {
        return text;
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
