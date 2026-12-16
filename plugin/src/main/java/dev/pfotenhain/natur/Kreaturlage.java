package dev.pfotenhain.natur;

import dev.pfotenhain.item.ItemFactory;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Wie ein Tiermodell in der Welt liegt: die linke Drehung einer Item-Display-Transformation, die rechte ist
 * {@link ItemFactory#wieGezeichnet()}. Zuerst dreht {@code vorne} (aus kreatur-modelle.json) den Kopf nach +z,
 * dann kommt die Lage dazu. Die Anzeige selbst bleibt ungedreht (Blickrichtung Süden), der Ankerpunkt des
 * Modells liegt auf ihrer Position.
 */
public final class Kreaturlage {

    private Kreaturlage() {
    }

    /**
     * Frei im Raum oder am Boden.
     *
     * @param gier Blickrichtung wie bei Minecraft: 0 Süden, 90 Westen, 180 Norden, 270 Osten
     * @param nick Kopf hoch (positiv) oder runter, in Grad
     * @param roll zur Seite geneigt: positiv hebt die linke Seite (Kurve nach rechts)
     */
    public static Quaternionf frei(float gier, float nick, float roll, int vorne) {
        return new Quaternionf()
                .rotateY(rad(-gier))
                .rotateX(rad(-nick))
                .rotateZ(rad(roll))
                .rotateY(rad(vorne));
    }

    /**
     * Am Stamm: Bauch zur Rinde, der Rücken zeigt in Richtung der Außenseite (nx, nz). Von der Seite
     * gezeichnete Tiere ({@code seite}) kehren stattdessen ihre gezeichnete Seite nach außen, sonst sähe man
     * von vorn nur ihre schmale Kante; ihr Rücken zeigt dann entlang der Rinde.
     *
     * @param kopf Richtung auf der Rinde: 0 Kopf nach oben, 180 nach unten, 90 entlang {@link #tangente}
     */
    public static Quaternionf stamm(double nx, double nz, float kopf, int vorne, boolean seite) {
        float beta = (float) Math.atan2(-nx, -nz);
        Quaternionf q = new Quaternionf()
                .rotateY(beta)
                .rotateX(rad(-90))
                .rotateY(rad(kopf));
        if (seite) q.rotateZ(rad(90));
        return q.rotateY(rad(vorne));
    }

    /** Waagerechte Richtung auf der Rinde, in die {@code kopf = 90} zeigt: (x, z). */
    public static double[] tangente(double nx, double nz) {
        return new double[]{-nz, nx};
    }

    /** Die ganze Transformation: Lage, gleichmäßige Größe, Ankerpunkt auf der Position der Anzeige. */
    public static Transformation transformation(Quaternionf lage, float skala) {
        return new Transformation(new Vector3f(), lage, new Vector3f(skala, skala, skala), ItemFactory.wieGezeichnet());
    }

    private static float rad(double grad) {
        return (float) Math.toRadians(grad);
    }
}
