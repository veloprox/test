package dev.pfotenhain.gemeinde;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartaTest {

    @Test
    void diligentHandsMakeProjectsCheaperOthersDoNot() {
        assertEquals(9_000, Charta.preis(10_000, Charta.FLEISS));
        assertEquals(2_250, Charta.preis(2_500, Charta.FLEISS));
        assertEquals(1, Charta.preis(1, Charta.FLEISS), "nie umsonst");
        assertEquals(10_000, Charta.preis(10_000, null));
        for (Charta c : Charta.values()) {
            if (c != Charta.FLEISS) assertEquals(10_000, Charta.preis(10_000, c), c.id());
        }
    }

    @Test
    void rulesAreFoundByTheirId() {
        assertEquals(Optional.of(Charta.FUNDGRUBE), Charta.von(" Fundgrube "));
        assertEquals(Optional.of(Charta.FLEISS), Charta.von("FLEISS"));
        assertEquals(Optional.empty(), Charta.von("fleiß"));
        assertEquals(Optional.empty(), Charta.von(null));
        for (Charta c : Charta.values()) assertEquals(Optional.of(c), Charta.von(c.id()));
    }

    @Test
    void everyRuleHasTextAndAMenuSymbol() {
        assertEquals(Charta.values().length, Arrays.stream(Charta.values()).map(Charta::id).distinct().count());
        for (Charta c : Charta.values()) {
            assertTrue(c.id().matches("[a-z]+"), c.id());
            assertTrue(!c.anzeigename().isBlank() && c.anzeigename().length() <= 24, c.id());
            assertTrue(c.wirkung().endsWith("."), c.id() + ": ein ganzer Satz");
            assertNotNull(Material.matchMaterial(c.symbol()), c.symbol());
        }
        assertTrue(Charta.ANGEL_ZEIT > 0 && Charta.ANGEL_ZEIT < 1);
        assertTrue(Charta.RABATT > 0 && Charta.RABATT < 100);
    }
}
