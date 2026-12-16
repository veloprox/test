package dev.pfotenhain;

import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Rechnet wie der Java-Client, wo ein Punkt eines Item-Modells in einem Item-Display landet: erst die
 * Drehung der Anzeige (yaw, pitch, Billboard FIXED), dann ihre Transformation; Item-Anzeigen drehen das
 * Modell zusätzlich um 180 Grad um die Hochachse und zeichnen es um seine Mitte (8, 8, 8).
 */
public final class AnzeigeImClient {

    private AnzeigeImClient() {
    }

    /**
     * @param modell Punkt im Modell in Blöcken (Pixel / 16), (0.5, 0.5, 0.5) ist die Mitte
     * @return der Punkt relativ zur Position der Anzeige
     */
    public static Vector3f punkt(Transformation t, float yaw, float pitch, Vector3f modell) {
        Matrix4f pose = new Matrix4f().rotate(new Quaternionf().rotationYXZ(-0.017453292f * yaw, 0.017453292f * pitch, 0));
        pose.translate(t.getTranslation()).rotate(t.getLeftRotation()).scale(t.getScale()).rotate(t.getRightRotation());
        pose.rotate(new Quaternionf().rotationY((float) Math.PI)).translate(-0.5f, -0.5f, -0.5f);
        return pose.transformPosition(new Vector3f(modell));
    }

    /** Eine Richtung im Modell (ohne Verschiebung), so wie der Client sie dreht. */
    public static Vector3f richtung(Transformation t, float yaw, float pitch, Vector3f modell) {
        Vector3f a = punkt(t, yaw, pitch, new Vector3f(0.5f, 0.5f, 0.5f));
        return punkt(t, yaw, pitch, new Vector3f(modell).add(0.5f, 0.5f, 0.5f)).sub(a);
    }
}
