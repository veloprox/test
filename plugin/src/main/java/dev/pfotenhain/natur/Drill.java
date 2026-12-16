package dev.pfotenhain.natur;

import java.util.random.RandomGenerator;

/**
 * Der Drill, als reine Rechnung ohne Server: Ein Fisch hat angebissen und will nicht so recht. Mal ruht er,
 * dann holt jeder Klick ihn ein Stück näher. Mal zieht er (kurz vorher zuckt er, das ist die Warnung), dann
 * heißt es locker lassen: Wer jetzt einholt, spannt die Schnur, und erst eine überspannte Schnur reißt. Mit
 * jedem Zug wird er müder, seine Ruhepausen werden länger. Seltene und große Fische sind kräftiger.
 * Gemütlich gedacht: Wer in Ruhe einholt und beim Ziehen wartet, verliert keinen Fisch.
 */
public final class Drill {

    public enum Phase { RUHIG, WARNT, ZIEHT }

    public enum Stand { LAEUFT, GEFANGEN, ENTKOMMEN }

    /** So viele Ticks zuckt er, bevor er zieht. */
    static final int WARNZEIT = 9;
    /** Klicks zählen höchstens alle so viele Ticks (sonst gewinnt, wer am schnellsten klickt). */
    static final int KLICK_ABSTAND = 3;
    /** Nach so vielen Ticks hat er sich losgerissen, wenn niemand einholt (45 Sekunden). */
    static final int ZEIT_GRENZE = 900;

    private final double staerke;
    private double abstand = 1.0;
    private double spannung;
    private double ausdauer = 1.0;
    private Phase phase = Phase.RUHIG;
    private int rest;
    private int dauer;
    private int letzterKlick = -KLICK_ABSTAND;
    private int zuege;
    private Stand stand = Stand.LAEUFT;

    /** @param staerke 0 (ein kleiner, häufiger Fisch) bis 1 (ein großer, seltener) */
    public Drill(double staerke, RandomGenerator r) {
        this.staerke = Math.max(0, Math.min(1, staerke));
        this.rest = r.nextInt(10, 17);   // anfangs nur kurz Ruhe: Fast jeder Fisch zieht mindestens einmal
    }

    /** Wie kräftig ein Fisch dieser Größe ist: seltene und große ziehen stärker. */
    public static double staerke(Kreatur k, int cm) {
        double selten = 1 - Math.max(1, Math.min(100, k.seltenheit())) / 100.0;
        double gross = k.maxCm() > k.minCm() ? (cm - k.minCm()) / (double) (k.maxCm() - k.minCm()) : 0.5;
        return Math.max(0, Math.min(1, 0.6 * selten + 0.4 * Math.max(0, Math.min(1, gross))));
    }

    public Phase phase() {
        return phase;
    }

    public Stand stand() {
        return stand;
    }

    /** 1 = noch so weit draußen wie beim Biss, 0 = am Ufer. */
    public double abstand() {
        return abstand;
    }

    /** 0 = locker, 1 = die Schnur reißt. */
    public double spannung() {
        return spannung;
    }

    public double staerke() {
        return staerke;
    }

    /** Wie oft er schon gezogen hat. */
    public int zuege() {
        return zuege;
    }

    /** So viele Klicks in Ruhe holen ihn ganz heran (7 bei den leichtesten, 16 bei den kräftigsten). */
    public int klicks() {
        return (int) Math.ceil(1 / schritt() - 1e-9);
    }

    private double schritt() {
        return 1.0 / (7 + 9 * staerke);
    }

    /** Ein Tick. */
    public void tick(RandomGenerator r) {
        if (stand != Stand.LAEUFT) return;
        dauer++;
        switch (phase) {
            case RUHIG -> spannung = Math.max(0, spannung - 0.025);
            case WARNT -> spannung = Math.max(0, spannung - 0.015);
            case ZIEHT -> {
                spannung = Math.max(0, spannung - 0.008);
                abstand = Math.min(1, abstand + 0.0035 * (0.5 + staerke) * ausdauer);
            }
        }
        if (--rest <= 0) wechseln(r);
        if (dauer >= ZEIT_GRENZE) stand = Stand.ENTKOMMEN;
    }

    private void wechseln(RandomGenerator r) {
        switch (phase) {
            case RUHIG -> {
                phase = Phase.WARNT;
                rest = WARNZEIT;
            }
            case WARNT -> {
                phase = Phase.ZIEHT;
                zuege++;
                rest = Math.max(6, (int) Math.round(r.nextInt(14, 30) * (0.6 + 0.4 * ausdauer) * (0.7 + 0.6 * staerke)));
            }
            case ZIEHT -> {
                phase = Phase.RUHIG;
                ausdauer = Math.max(0.25, ausdauer - 0.2);
                rest = Math.max(12, (int) Math.round(r.nextInt(18, 36) * (1.3 - 0.4 * staerke) * (1.6 - 0.6 * ausdauer)));
            }
        }
    }

    /**
     * Die Angel einholen (ein Rechtsklick). In Ruhe kommt er näher, beim Ziehen spannt sich die Schnur.
     *
     * @return false, wenn der Klick nicht zählte (zu schnell nach dem letzten oder der Drill ist vorbei)
     */
    public boolean einholen() {
        if (stand != Stand.LAEUFT || dauer - letzterKlick < KLICK_ABSTAND) return false;
        letzterKlick = dauer;
        if (phase == Phase.ZIEHT) {
            spannung += 0.2 + 0.1 * staerke;
            abstand -= schritt() * 0.15;
        } else {
            spannung = Math.min(1, spannung + 0.06);
            abstand -= schritt();
        }
        if (spannung >= 1) {
            spannung = 1;
            stand = Stand.ENTKOMMEN;
        } else if (abstand <= 1e-9) {
            abstand = 0;
            stand = Stand.GEFANGEN;
        }
        return true;
    }
}
