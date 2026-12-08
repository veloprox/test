package dev.pfotenhain.stadt;

import org.bukkit.Location;
import org.bukkit.TreeType;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.Random;

/** Pflanzt die Bäume aus dem Stadtplan, jeweils im Chunk ihres Stamms. */
final class StadtPopulator extends BlockPopulator {

    private final StadtGenerator generator;

    StadtPopulator(StadtGenerator generator) {
        this.generator = generator;
    }

    @Override
    public void populate(WorldInfo info, Random random, int chunkX, int chunkZ, LimitedRegion region) {
        int bx = chunkX << 4;
        int bz = chunkZ << 4;
        Parzellen.Zelle zelle = Parzellen.zelleBei(bx + 8, bz + 8);
        int mx = zelle.mitteX();
        int mz = zelle.mitteZ();
        if (Math.abs(bx + 8 - mx) >= StadtLayout.R + 16 || Math.abs(bz + 8 - mz) >= StadtLayout.R + 16) return;
        StadtLayout l = generator.layout(info.getSeed(), zelle);
        for (StadtLayout.Baum b : l.baeume()) {
            int wx = b.x() + mx;
            int wz = b.z() + mz;
            if (wx < bx || wx >= bx + 16 || wz < bz || wz >= bz + 16) continue;
            Location ort = new Location(null, wx, l.hoehe(b.x(), b.z()) + 1, wz);
            region.generateTree(ort, random, TreeType.valueOf(b.art().treeType));
        }
    }
}
