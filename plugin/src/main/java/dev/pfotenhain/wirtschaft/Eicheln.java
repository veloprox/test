package dev.pfotenhain.wirtschaft;

import dev.pfotenhain.sprache.Formate;
import dev.pfotenhain.sprache.T;
import java.util.Locale;

/** Die Währung von Pfotenhain. */
public final class Eicheln {

    private Eicheln() {
    }

    /** 1234567 → "1.234.567" */
    public static String format(long n) {
        return Formate.zahl(n);
    }

    /** "1 Eichel" / "1.234 Eicheln" */
    public static String text(long n) {
        return format(n) + (n == 1 ? T.t(" Eichel") : T.t(" Eicheln"));
    }
}
