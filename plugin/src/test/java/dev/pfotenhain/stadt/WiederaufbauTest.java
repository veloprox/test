package dev.pfotenhain.stadt;

import dev.pfotenhain.stadt.Wiederaufbau.Stelle;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Was als fehlend gilt, wenn die Welt nach einem Absturz oder einer Löschung Lücken hat. */
class WiederaufbauTest {

    private static final long WESTEN = Chunk.getChunkKey(0, 0);
    private static final long OSTEN = Chunk.getChunkKey(1, 0);

    /** Eine Reihe Blöcke von x1 bis x2; ab x = 16 liegt sie im nächsten Chunk. */
    private static List<Stelle> reihe(int x1, int x2) {
        List<Stelle> out = new ArrayList<>();
        for (int x = x1; x <= x2; x++) out.add(new Stelle(x, 65, 3, Material.SPRUCE_PLANKS));
        return out;
    }

    @Test
    void nothingIsMissingWhileEverythingStands() {
        assertEquals(Set.of(), Wiederaufbau.fehlend(reihe(10, 20), st -> true));
        assertEquals(Set.of(), Wiederaufbau.fehlend(List.of(), st -> false));
    }

    @Test
    void aBuildingThatWasChangedIsLeftAlone() {
        // Von zwanzig Blöcken steht in jedem Chunk noch einer: umgebaut, aber da
        assertEquals(Set.of(), Wiederaufbau.fehlend(reihe(6, 25), st -> st.x() == 7 || st.x() == 22));
    }

    @Test
    void aLostChunkIsFoundOnItsOwn() {
        assertEquals(Set.of(OSTEN), Wiederaufbau.fehlend(reihe(10, 20), st -> st.x() < 16));
        assertEquals(Set.of(WESTEN), Wiederaufbau.fehlend(reihe(10, 20), st -> st.x() >= 16));
        assertEquals(Set.of(WESTEN, OSTEN), Wiederaufbau.fehlend(reihe(10, 20), st -> false));
    }

    @Test
    void aSingleBlockInTheNextChunkOnlyCountsWithTheRest() {
        assertEquals(Set.of(), Wiederaufbau.fehlend(reihe(10, 16), st -> st.x() < 16));
        assertEquals(Set.of(WESTEN, OSTEN), Wiederaufbau.fehlend(reihe(10, 16), st -> false));
        assertEquals(Set.of(WESTEN), Wiederaufbau.fehlend(reihe(5, 5), st -> false));
    }

    @Test
    void plansCountWithoutAirAndPlainGround() {
        Bauplan plan = new Bauplan("probe", Map.of('g', "minecraft:grass_block", 'P', "minecraft:{wand}_planks", 't', "minecraft:oak_stairs[facing=north]"),
                List.of(List.of("gPg"), List.of("P. "), List.of(" t ")));
        assertEquals(List.of(new Stelle(11, 64, 5, Material.BIRCH_PLANKS), new Stelle(10, 65, 5, Material.BIRCH_PLANKS),
                new Stelle(11, 66, 5, Material.OAK_STAIRS)), Wiederaufbau.stellen(plan, 10, 64, 5, Map.of("wand", "birch")));
        assertFalse(Wiederaufbau.zaehlt(Material.AIR));
        assertFalse(Wiederaufbau.zaehlt(null));
        assertTrue(Wiederaufbau.zaehlt(Material.OAK_LEAVES));
    }

    @Test
    void woodAndLeavesOfATreeCountSeparately() {
        List<Stelle> baum = List.of(new Stelle(0, 65, 0, Material.OAK_LOG), new Stelle(0, 66, 0, Material.OAK_LEAVES),
                new Stelle(1, 66, 0, Material.OAK_LEAVES));
        List<Integer> teile = Wiederaufbau.baum("Baum", baum, f -> { }).stream().map(b -> b.stellen().size()).sorted().toList();
        assertEquals(List.of(1, 2), teile);
        List<Stelle> setzling = List.of(new Stelle(0, 65, 0, Material.OAK_SAPLING));
        assertEquals(1, Wiederaufbau.baum("Baum", setzling, f -> { }).size());
    }

    /** Jeder eingebaute Bau muss Blöcke haben, an denen man ihn erkennt; sonst würde sein Fehlen nie auffallen. */
    @Test
    void everyBuiltInPlanCanBeRecognised() {
        Map<String, String> werte = Map.of("dach", "cherry", "wand", "birch", "farbe", "pink", "hobby", "minecraft:air");
        List<Bauplan> plaene = new ArrayList<>(List.of(Bauplan.bahnhof(), Bauplan.bewohnerHaus(), Bauplan.nachbarZimmer(), Bauplan.tafel(),
                dev.pfotenhain.gemeinde.Rathaus.plan(0)));
        plaene.addAll(dev.pfotenhain.haus.Fassade.alle());
        for (Bauplan p : plaene) {
            assertTrue(Wiederaufbau.stellen(p, 0, 64, 0, werte).size() >= Wiederaufbau.GENUG, p.name());
        }
    }
}
