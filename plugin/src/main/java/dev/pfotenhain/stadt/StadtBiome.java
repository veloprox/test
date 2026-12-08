package dev.pfotenhain.stadt;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import java.util.List;

/**
 * Ein einziges Biom für die ganze Stadtwelt: das der aktuellen Jahreszeit. Neue Chunks entstehen
 * gleich in der richtigen Farbe, alte färbt der {@code SeasonPainter} nach und nach um.
 */
public final class StadtBiome extends BiomeProvider {

    private final List<Biome> alle;
    private volatile Biome aktuell;

    public StadtBiome(Biome start, List<Biome> alle) {
        this.aktuell = start;
        this.alle = List.copyOf(alle);
    }

    public void setzen(Biome biom) {
        if (biom != null && alle.contains(biom)) aktuell = biom;
    }

    public Biome aktuell() {
        return aktuell;
    }

    @Override
    public Biome getBiome(WorldInfo info, int x, int y, int z) {
        return aktuell;
    }

    @Override
    public List<Biome> getBiomes(WorldInfo info) {
        return alle;
    }
}
