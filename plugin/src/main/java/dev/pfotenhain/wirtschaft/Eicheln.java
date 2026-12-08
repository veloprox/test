package dev.pfotenhain.wirtschaft;

import java.util.Locale;

/** Die Währung von Pfotenhain. */
public final class Eicheln {

    private Eicheln() {
    }

    /** 1234567 → "1.234.567" */
    public static String format(long n) {
        return String.format(Locale.GERMANY, "%,d", n);
    }

    /** "1 Eichel" / "1.234 Eicheln" */
    public static String text(long n) {
        return format(n) + (n == 1 ? " Eichel" : " Eicheln");
    }
}
