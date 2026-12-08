package dev.pfotenhain.bewohner;

import dev.pfotenhain.stadt.StadtLayout.Punkt;

import java.util.List;

/** Ein Spaziergang entlang eines Wegs aus Feldmitten, Schritt für Schritt (Stadtkoordinaten). */
public final class Gang {

    private final double[] xs;
    private final double[] zs;
    private int ziel = 1;
    private double x;
    private double z;
    private float blick;

    public Gang(List<Punkt> weg) {
        xs = new double[weg.size()];
        zs = new double[weg.size()];
        for (int i = 0; i < weg.size(); i++) {
            xs[i] = weg.get(i).x() + 0.5;
            zs[i] = weg.get(i).z() + 0.5;
        }
        x = xs.length > 0 ? xs[0] : 0;
        z = zs.length > 0 ? zs[0] : 0;
        if (xs.length > 1) blick = yaw(xs[1] - x, zs[1] - z);
    }

    public boolean fertig() {
        return ziel >= xs.length;
    }

    /** Geht höchstens {@code weite} Blöcke weiter, auch um Ecken. */
    public void schritt(double weite) {
        while (weite > 1e-9 && !fertig()) {
            double dx = xs[ziel] - x;
            double dz = zs[ziel] - z;
            double d = Math.hypot(dx, dz);
            if (d > 1e-9) blick = yaw(dx, dz);
            if (d <= weite) {
                x = xs[ziel];
                z = zs[ziel];
                ziel++;
                weite -= d;
            } else {
                x += dx / d * weite;
                z += dz / d * weite;
                weite = 0;
            }
        }
    }

    /** Wohin es als Nächstes geht, {@code voraus} Blöcke vor der Nase (für Hinderniskontrollen). */
    public double[] voraus(double voraus) {
        if (fertig()) return new double[]{x, z};
        double dx = xs[ziel] - x;
        double dz = zs[ziel] - z;
        double d = Math.hypot(dx, dz);
        if (d < 1e-9) return new double[]{x, z};
        double s = Math.min(voraus, d);
        return new double[]{x + dx / d * s, z + dz / d * s};
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    /** Blickrichtung in Minecraft-Grad (0 = Süden, 90 = Westen). */
    public float blick() {
        return blick;
    }

    public static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }
}
