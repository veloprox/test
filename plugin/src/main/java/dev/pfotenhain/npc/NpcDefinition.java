package dev.pfotenhain.npc;

/**
 * Ein Bewohner oder Spezial-NPC.
 *
 * @param voice     Stimmlage der Brabbelstimme: piepsig, hell, mittel, tief, rau
 * @param pitch     Tonhöhen-Faktor der Stimme (0.5–2.0)
 * @param skin      Skin-Textur im Ressourcenpaket, z. B. "pfotenhain:entity/npc/mira"
 * @param slim      schmale Arme (Alex-Modell)
 * @param dialog    Gesprächs-Präfix; gesucht wird zuerst "<dialog>.<tageszeit>", dann "<dialog>"
 * @param firstMeet Dialog beim allerersten Treffen (oder leer)
 * @param tempo     Sprechtempo (1.0 normal, 0.5 = sehr gemütlich)
 */
public record NpcDefinition(String id, String name, String species, String color, String voice, float pitch,
                            float tempo, String skin, boolean slim, String dialog, String firstMeet,
                            NpcPosition position) {

    public record NpcPosition(String world, double x, double y, double z, float yaw) {
    }

    public NpcDefinition withPosition(NpcPosition p) {
        return new NpcDefinition(id, name, species, color, voice, pitch, tempo, skin, slim, dialog, firstMeet, p);
    }
}
