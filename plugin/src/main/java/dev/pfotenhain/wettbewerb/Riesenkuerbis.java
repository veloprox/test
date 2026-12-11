package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.sprache.Formate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Der Riesenkürbis, rein rechnerisch: wie viel er an einem gegossenen Tag zulegt, wie groß er dann in
 * der Welt aussieht und wer beim Wiegen vorn liegt. Gewichte in Kilogramm.
 *
 * <p>Wer jeden Tag gießt, bekommt einen Bonus (bis zu sieben Tage am Stück). Ein Kürbis wächst erst
 * langsam, dann immer schneller und wird über 900 kg kaum noch schwerer. Über eine ganze Saison
 * (September bis zum Wiegetag) wird er bei täglichem Gießen etwa 800 kg schwer, bei jedem zweiten Tag
 * etwa 150 kg (siehe {@code WettbewerbTest}).
 */
public final class Riesenkuerbis {

    /** So schwer ist er gleich nach dem Säen. */
    public static final double START_KG = 0.5;
    /** Ab diesem Gewicht ist er zwei, drei, vier Stufen groß (Stufe 1 = ein einzelner Kürbis). */
    public static final int[] STUFE_AB_KG = {0, 25, 120, 350};
    /** So viel Platz braucht das Beet: 3 × 3 Blöcke und vier Blöcke hoch (mit Stiel). */
    public static final int BREITE = 3;
    public static final int HOEHE = 4;
    /** Ab so vielen Tagen am Stück gibt es keinen weiteren Bonus. */
    public static final int SERIE_HOECHSTENS = 7;
    /** Darüber wächst er kaum noch. */
    public static final double GRENZE_KG = 900;

    private Riesenkuerbis() {
    }

    /**
     * Zuwachs an einem gegossenen Tag.
     *
     * @param kg      Gewicht vorher
     * @param serie   so vielter Tag am Stück gegossen (1 = gestern nicht)
     * @param zufall  0 … 1 (das Wetter, die Laune des Kürbisses)
     */
    public static double zuwachs(double kg, int serie, double zufall) {
        double wachstum = 0.075 * kg * Math.max(0, 1 - kg / GRENZE_KG);
        double basis = 1.5 + wachstum + Math.min(Math.max(serie, 0), SERIE_HOECHSTENS) * 0.5;
        return basis * (0.85 + 0.3 * Math.max(0, Math.min(1, zufall)));
    }

    /** Der wievielte Tag am Stück ist heute, wenn zuletzt am Tag {@code gegossen} gegossen wurde? */
    public static int serie(LocalDate gegossen, LocalDate heute, int bisher) {
        return gegossen != null && gegossen.plusDays(1).equals(heute) ? bisher + 1 : 1;
    }

    /** 1 bis 4: wie groß er in der Welt aussieht. */
    public static int stufe(double kg) {
        int s = 1;
        for (int i = 0; i < STUFE_AB_KG.length; i++) {
            if (kg >= STUFE_AB_KG[i]) s = i + 1;
        }
        return s;
    }

    /**
     * Die Kürbisblöcke einer Stufe, relativ zur Mitte des Beets ({@code dy = 0} ist die erste Lage über
     * dem Boden). Jede Stufe enthält die kleineren.
     */
    public static List<int[]> form(int stufe) {
        List<int[]> f = new ArrayList<>();
        switch (Math.max(1, Math.min(4, stufe))) {
            case 1 -> f.add(new int[]{0, 0, 0});
            case 2 -> {
                plus(f, 0);
                f.add(new int[]{0, 1, 0});
            }
            case 3 -> {
                voll(f, 0);
                plus(f, 1);
            }
            default -> {
                voll(f, 0);
                voll(f, 1);
                plus(f, 2);
            }
        }
        return f;
    }

    /** Wo der Stiel sitzt: oben auf der Mitte. */
    public static int[] stiel(int stufe) {
        return new int[]{0, switch (Math.max(1, Math.min(4, stufe))) {
            case 1 -> 1;
            case 2, 3 -> 2;
            default -> 3;
        }, 0};
    }

    private static void plus(List<int[]> f, int dy) {
        f.add(new int[]{0, dy, 0});
        f.add(new int[]{1, dy, 0});
        f.add(new int[]{-1, dy, 0});
        f.add(new int[]{0, dy, 1});
        f.add(new int[]{0, dy, -1});
    }

    private static void voll(List<int[]> f, int dy) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) f.add(new int[]{dx, dy, dz});
        }
    }

    /** "312,5 kg" */
    public static String kg(double kg) {
        return Formate.zahl(Math.floor(kg * 10) / 10, 1) + " kg";
    }

    /** Wie viele Kürbiskuchen Wilma nach dem Wiegen aus dem Kürbis backt (1 bis 16). */
    public static int kuchen(double kg) {
        return (int) Math.max(1, Math.min(16, Math.floor(kg / 50)));
    }

    /** Ein gewogener Kürbis. */
    public record Gewogen(UUID spieler, String name, double kg, long um) {
    }

    /** Die schwersten zuerst; bei gleichem Gewicht, wer zuerst gewogen hat. */
    public static List<Gewogen> rangliste(Collection<Gewogen> alle) {
        List<Gewogen> l = new ArrayList<>(alle);
        l.sort(Comparator.comparingDouble(Gewogen::kg).reversed().thenComparingLong(Gewogen::um));
        return l;
    }

    /** Platz 1, 2, 3 … in der Rangliste, 0 wenn nicht dabei. */
    public static int platz(List<Gewogen> rangliste, UUID spieler) {
        for (int i = 0; i < rangliste.size(); i++) {
            if (rangliste.get(i).spieler().equals(spieler)) return i + 1;
        }
        return 0;
    }
}
