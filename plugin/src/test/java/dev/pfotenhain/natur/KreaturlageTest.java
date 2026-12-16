package dev.pfotenhain.natur;

import dev.pfotenhain.AnzeigeImClient;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Wie die Tiermodelle im Java-Client liegen. Von oben gezeichnete Tiere haben den Kopf im Modell bei -z
 * (vorne 180), von der Seite gezeichnete bei -x (vorne 90); oben ist +y.
 */
class KreaturlageTest {

    private static final Vector3f KOPF_OBEN = new Vector3f(0, 0, -1);
    private static final Vector3f KOPF_SEITE = new Vector3f(-1, 0, 0);
    private static final Vector3f HOCH = new Vector3f(0, 1, 0);

    private static void gleich(Vector3f erwartet, Vector3f ist, String was) {
        assertEquals(erwartet.x, ist.x, 1e-4, was + " (x) " + ist);
        assertEquals(erwartet.y, ist.y, 1e-4, was + " (y) " + ist);
        assertEquals(erwartet.z, ist.z, 1e-4, was + " (z) " + ist);
    }

    private static Vector3f richtung(Transformation t, Vector3f modell) {
        return AnzeigeImClient.richtung(t, 0f, 0f, modell);
    }

    @Test
    void derAnkerDesModellsSitztAufDerAnzeige() {
        Transformation t = Kreaturlage.transformation(Kreaturlage.frei(37, 12, -8, 180), 0.7f);
        gleich(new Vector3f(), AnzeigeImClient.punkt(t, 0f, 0f, new Vector3f(0.5f, 0.5f, 0.5f)), "Anker");
        Transformation s = Kreaturlage.transformation(Kreaturlage.stamm(0, 1, 40, 90, true), 0.3f);
        gleich(new Vector3f(), AnzeigeImClient.punkt(s, 0f, 0f, new Vector3f(0.5f, 0.5f, 0.5f)), "Anker am Stamm");
    }

    @Test
    void derKopfZeigtInDieBlickrichtung() {
        for (float gier : new float[]{0, 90, 180, 270, 33}) {
            double w = Math.toRadians(gier);
            Vector3f soll = new Vector3f((float) -Math.sin(w), 0, (float) Math.cos(w));
            Transformation oben = Kreaturlage.transformation(Kreaturlage.frei(gier, 0, 0, 180), 1f);
            gleich(soll, richtung(oben, KOPF_OBEN), "von oben gezeichnet, Gier " + gier);
            gleich(HOCH, richtung(oben, HOCH), "oben bleibt oben, Gier " + gier);
            Transformation seite = Kreaturlage.transformation(Kreaturlage.frei(gier, 0, 0, 90), 1f);
            gleich(soll, richtung(seite, KOPF_SEITE), "von der Seite gezeichnet, Gier " + gier);
            gleich(HOCH, richtung(seite, HOCH), "oben bleibt oben (Seite), Gier " + gier);
        }
        assertEquals(0f, Insektenbahn.gierZu(0, 1), 1e-4);
        assertEquals(90f, Insektenbahn.gierZu(-1, 0), 1e-4);
        assertEquals(180f, Insektenbahn.gierZu(0, -1), 1e-4);
        assertEquals(270f, Insektenbahn.gierZu(1, 0), 1e-4);
    }

    @Test
    void nickenHebtDenKopfUndRollenDieLinkeSeite() {
        Vector3f kopf = richtung(Kreaturlage.transformation(Kreaturlage.frei(0, 30, 0, 180), 1f), KOPF_OBEN);
        assertTrue(kopf.y > 0.49 && kopf.z > 0.85, "Kopf hoch: " + kopf);
        // Blick nach Süden (+z): links ist +x, im von oben gezeichneten Modell also -x
        Vector3f links = richtung(Kreaturlage.transformation(Kreaturlage.frei(0, 0, 20, 180), 1f), new Vector3f(-1, 0, 0));
        assertTrue(links.y > 0.3 && links.x > 0.9, "linke Seite hoch: " + links);
    }

    @Test
    void amStammLiegtDerBauchAnDerRinde() {
        double[][] seiten = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
        for (double[] n : seiten) {
            String wo = "Außenseite " + n[0] + "/" + n[1];
            Vector3f aussen = new Vector3f((float) n[0], 0, (float) n[1]);
            Transformation t = Kreaturlage.transformation(Kreaturlage.stamm(n[0], n[1], 0, 180, false), 1f);
            gleich(aussen, richtung(t, HOCH), "Rücken nach außen, " + wo);
            gleich(HOCH, richtung(t, KOPF_OBEN), "Kopf nach oben, " + wo);
            Transformation runter = Kreaturlage.transformation(Kreaturlage.stamm(n[0], n[1], 180, 180, false), 1f);
            gleich(new Vector3f(0, -1, 0), richtung(runter, KOPF_OBEN), "Kopf nach unten, " + wo);
            double[] tg = Kreaturlage.tangente(n[0], n[1]);
            Transformation quer = Kreaturlage.transformation(Kreaturlage.stamm(n[0], n[1], 90, 180, false), 1f);
            gleich(new Vector3f((float) tg[0], 0, (float) tg[1]), richtung(quer, KOPF_OBEN), "Kopf entlang der Rinde, " + wo);
            assertEquals(0, tg[0] * n[0] + tg[1] * n[1], 1e-9, "die Tangente liegt auf der Rinde");
            // von der Seite gezeichnet: die Bildseite (+z) nach außen, der Kopf nach oben
            Transformation seite = Kreaturlage.transformation(Kreaturlage.stamm(n[0], n[1], 0, 90, true), 1f);
            gleich(aussen, richtung(seite, new Vector3f(0, 0, 1)), "Bild nach außen, " + wo);
            gleich(HOCH, richtung(seite, KOPF_SEITE), "Kopf nach oben (Seite), " + wo);
        }
    }

    @Test
    void dieGroesseWirktGleichmaessig() {
        Transformation t = Kreaturlage.transformation(Kreaturlage.frei(0, 0, 0, 180), 0.25f);
        assertEquals(0.25f, richtung(t, KOPF_OBEN).length(), 1e-5);
        assertEquals(0.25f, richtung(t, HOCH).length(), 1e-5);
    }
}
