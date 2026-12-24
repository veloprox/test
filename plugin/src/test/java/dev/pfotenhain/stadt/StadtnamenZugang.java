package dev.pfotenhain.stadt;

import java.util.ArrayList;
import java.util.List;

/** Alle Stadtnamen, die das Plugin vorschlagen kann, für Tests in anderen Paketen. */
public final class StadtnamenZugang {

    private StadtnamenZugang() {
    }

    public static List<String> alle(boolean englisch) {
        List<String> out = new ArrayList<>();
        for (String vorne : englisch ? Stadtnamen.VORNE_EN : Stadtnamen.VORNE_DE) {
            for (String hinten : englisch ? Stadtnamen.HINTEN_EN : Stadtnamen.HINTEN_DE) out.add(vorne + hinten);
        }
        return out;
    }
}
