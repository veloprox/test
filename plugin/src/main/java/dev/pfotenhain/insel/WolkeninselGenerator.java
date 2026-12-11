package dev.pfotenhain.insel;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.logging.Logger;

/**
 * Erzeugt die Welt der Wolkeninseln: über einem Wolkenmeer liegen die Atolle aus dem
 * {@link Inselplan}, eins pro Platz. Alles andere ist Himmel.
 */
public final class WolkeninselGenerator extends ChunkGenerator {

    private final Map<String, BlockData> bloecke = new HashMap<>();
    private final BlockData luft = Material.AIR.createBlockData();
    private final BlockData wasser = Material.WATER.createBlockData();
    private final BlockData wolke;
    private final BiomeProvider biome;

    /** Muss im Hauptthread entstehen: hier werden alle BlockData vorbereitet. */
    public WolkeninselGenerator(Biome biom, Logger log) {
        for (String id : Inselplan.alleBloecke()) {
            try {
                bloecke.put(id, Bukkit.createBlockData(id));
            } catch (IllegalArgumentException e) {
                log.warning(T.t("Wolkeninsel: unbekannter Block {0} – wird als Luft gesetzt", id));
                bloecke.put(id, luft);
            }
        }
        wolke = bloecke.get(Inselplan.WOLKE);
        biome = new EinBiom(biom);
    }

    private BlockData block(String id) {
        BlockData b = bloecke.get(id);
        return b != null ? b : luft;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        int bx = chunkX << 4;
        int bz = chunkZ << 4;
        OptionalInt platz = Inselplan.platzBei(bx + 8, bz + 8);
        Inselplan p = platz.isPresent() ? Inselplan.von(platz.getAsInt()) : null;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = bx + x;
                int wz = bz + z;
                int dicke = Inselplan.wolke(wx, wz);
                if (dicke > 0) data.setRegion(x, Inselplan.WOLKEN, z, x + 1, Inselplan.WOLKEN + dicke, z + 1, wolke);
                if (p == null || !p.nahe(wx, wz, Inselplan.REICHWEITE)) continue;
                Optional<Inselplan.Spalte> sp = p.spalte(wx, wz);
                if (sp.isEmpty()) {
                    // Palmwedel und Ballonhülle ragen über den Rand hinaus
                    for (Inselplan.Stueck s : p.gebaut(wx, wz)) data.setBlock(x, s.y(), z, block(s.block()));
                    continue;
                }
                Inselplan.Spalte s = sp.get();
                for (int y = s.unten(); y < s.oben(); y++) data.setBlock(x, y, z, block(p.gestein(wx, y, wz, s)));
                data.setBlock(x, s.oben(), z, block(s.decke()));
                if (s.nass()) data.setRegion(x, s.oben() + 1, z, x + 1, s.wasser() + 1, z + 1, wasser);
                if (p.wurzeln(wx, wz)) data.setBlock(x, s.unten() - 1, z, block(Inselplan.WURZELN));
                List<Inselplan.Stueck> stuecke = p.stuecke(wx, wz, s);
                for (Inselplan.Stueck st : stuecke) data.setBlock(x, st.y(), z, block(st.block()));
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return biome;
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        Inselplan.Platz a = Inselplan.von(0).ankunft(0);
        return new Location(world, a.x(), a.y(), a.z(), a.yaw(), 0f);
    }

    @Override
    public boolean shouldGenerateNoise() {
        return false;
    }

    @Override
    public boolean shouldGenerateSurface() {
        return false;
    }

    @Override
    public boolean shouldGenerateCaves() {
        return false;
    }

    @Override
    public boolean shouldGenerateDecorations() {
        return false;
    }

    @Override
    public boolean shouldGenerateMobs() {
        return false;
    }

    @Override
    public boolean shouldGenerateStructures() {
        return false;
    }

    /** Überall dasselbe Biom: warm, ohne Regen, türkises Wasser. */
    static final class EinBiom extends BiomeProvider {

        private final Biome biom;

        EinBiom(Biome biom) {
            this.biom = biom;
        }

        @Override
        public Biome getBiome(WorldInfo info, int x, int y, int z) {
            return biom;
        }

        @Override
        public List<Biome> getBiomes(WorldInfo info) {
            return List.of(biom);
        }
    }
}
