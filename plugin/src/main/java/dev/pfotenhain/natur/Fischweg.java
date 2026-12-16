package dev.pfotenhain.natur;

/**
 * Der Weg eines Fischs zum Köder, als reine Rechnung: ein sanfter Bogen (quadratische Bézier-Kurve) von
 * seinem Startpunkt im Wasser bis unter den Schwimmer. Er wird langsamer, hält kurz vor dem Ziel inne und
 * schaut, dann schwimmt er das letzte Stück zügig hin.
 */
public final class Fischweg {

    /** Eine Stelle auf dem Weg; gier wie bei Minecraft (0 Süden, 90 Westen), ruht: er hält gerade inne. */
    public record Punkt(double x, double y, double z, float gier, boolean ruht) {
    }

    /** Bis hierhin (Anteil des Wegs) schwimmt er, dann hält er inne. */
    static final double HALT = 0.78;

    private final double x0, y0, z0, kx, ky, kz, x1, y1, z1;
    private final int zuerst, pause, zuletzt;

    /**
     * @param bogen  so weit (Blöcke) biegt der Weg zur Seite aus, mit Vorzeichen
     * @param tempo  Blöcke je Tick, bis er innehält
     * @param pause  so viele Ticks hält er inne
     */
    public Fischweg(double x0, double y0, double z0, double x1, double y1, double z1, double bogen, double tempo, int pause) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.x1 = x1;
        this.y1 = y1;
        this.z1 = z1;
        double dx = x1 - x0, dz = z1 - z0;
        double n = Math.hypot(dx, dz);
        double qx = n > 1e-6 ? -dz / n : 0, qz = n > 1e-6 ? dx / n : 0;
        this.kx = (x0 + x1) / 2 + qx * bogen;
        this.ky = (y0 + y1) / 2;
        this.kz = (z0 + z1) / 2 + qz * bogen;
        double laenge = Math.sqrt(n * n + (y1 - y0) * (y1 - y0)) + Math.abs(bogen) * 0.5;
        double v = Math.max(0.01, tempo);
        // langsamer werdend: im Mittel halb so schnell wie am Anfang
        this.zuerst = Math.max(4, (int) Math.round(laenge * HALT / v * 1.5));
        this.pause = Math.max(0, pause);
        this.zuletzt = Math.max(3, (int) Math.round(laenge * (1 - HALT) / (v * 1.4)));
    }

    /** So viele Ticks dauert der ganze Weg. */
    public int dauer() {
        return zuerst + pause + zuletzt;
    }

    /** Wo er nach so vielen Ticks ist (am Ende: am Ziel). */
    public Punkt bei(int tick) {
        double u;
        boolean ruht = false;
        if (tick <= zuerst) {
            double s = Math.max(0, tick) / (double) zuerst;
            u = HALT * (1 - (1 - s) * (1 - s));
        } else if (tick <= zuerst + pause) {
            u = HALT;
            ruht = true;
        } else {
            double s = Math.min(1, (tick - zuerst - pause) / (double) zuletzt);
            u = HALT + (1 - HALT) * s;
        }
        double a = (1 - u) * (1 - u), b = 2 * (1 - u) * u, c = u * u;
        double x = a * x0 + b * kx + c * x1;
        double y = a * y0 + b * ky + c * y1;
        double z = a * z0 + b * kz + c * z1;
        // Blickrichtung: die Ableitung der Kurve
        double tx = 2 * (1 - u) * (kx - x0) + 2 * u * (x1 - kx);
        double tz = 2 * (1 - u) * (kz - z0) + 2 * u * (z1 - kz);
        float gier = Math.hypot(tx, tz) < 1e-9 ? Insektenbahn.gierZu(x1 - x0, z1 - z0) : Insektenbahn.gierZu(tx, tz);
        return new Punkt(x, y, z, gier, ruht);
    }
}
