package dev.pfotenhain.dialog;

/**
 * Das Mausrad in Gesprächen. Es verschiebt beim Spieler den gewählten Platz der Schnellleiste, der Server
 * stellt ihn jedes Mal zurück. Wer schnell dreht, meldet schon den nächsten Platz, bevor das Zurückstellen
 * angekommen ist: Dann zählt der Schritt vom zuletzt gemeldeten Platz aus.
 * <p>
 * Eine Zahlentaste sieht für den Server genauso aus wie das Mausrad, deshalb wählen Zahlen keine Antworten.
 */
final class Mausrad {

    private static final int PLAETZE = 9;
    /** So lange (Millisekunden) kann ein Zurückstellen noch unterwegs sein. */
    private static final long UNTERWEGS = 400;

    private int gemeldet = -1;
    private int richtung;
    private long wann;

    /**
     * @param fest  der Platz, den der Server festhält
     * @param neu   der Platz, den der Spieler meldet
     * @param jetzt Uhrzeit in Millisekunden
     * @return um wie viele Antworten die Auswahl weiterrückt, negativ nach oben
     */
    int schritte(int fest, int neu, long jetzt) {
        int schritte = weg(fest, neu);
        if (gemeldet >= 0 && jetzt - wann < UNTERWEGS) {
            int weiter = weg(gemeldet, neu);
            // Beides ist möglich. Wer dreht, dreht in dieselbe Richtung weiter, und das in kleinen Schritten
            boolean passt = Integer.signum(weiter) == richtung;
            if (passt && (Integer.signum(schritte) != richtung || Math.abs(weiter) < Math.abs(schritte))) schritte = weiter;
        }
        gemeldet = neu;
        richtung = Integer.signum(schritte);
        wann = jetzt;
        return schritte;
    }

    /** Der kürzere Weg von einem Platz zum anderen; hinter dem letzten Platz kommt wieder der erste. */
    private static int weg(int von, int nach) {
        return Math.floorMod(nach - von + PLAETZE / 2, PLAETZE) - PLAETZE / 2;
    }
}
