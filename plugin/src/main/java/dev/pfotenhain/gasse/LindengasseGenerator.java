package dev.pfotenhain.gasse;

import dev.pfotenhain.sprache.T;
import dev.pfotenhain.stadt.StadtBiome;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

/**
 * Erzeugt die Welt der Lindengasse nach dem {@link LindengasseLayout}: Gelände, Bach, Gasse, Platz,
 * Linden, Laternen und Bänke, außerhalb des Plans sanfte Hügel. Die Häuser baut der
 * {@link LindengasseService} danach aus {@code lindengasse.yml}, damit sie sich ändern lassen.
 */
public final class LindengasseGenerator extends ChunkGenerator {

    private final StadtBiome biome;
    private final Logger log;
    private final LindengasseLayout layout = LindengasseLayout.get();
    private final Map<String, BlockData> bloecke = new HashMap<>();
    private final BlockData grundgestein = Material.BEDROCK.createBlockData();
    private final BlockData stein = Material.STONE.createBlockData();
    private final BlockData wasser = Material.WATER.createBlockData();

    /** Muss im Hauptthread entstehen: hier werden alle BlockData vorbereitet. */
    public LindengasseGenerator(StadtBiome biome, Logger log) {
        this.biome = biome;
        this.log = log;
        for (String id : layout.alleBloecke()) {
            try {
                bloecke.put(id, Bukkit.createBlockData(id));
            } catch (IllegalArgumentException e) {
                log.warning(T.t("Lindengasse: unbekannter Block {0} – wird als Luft gesetzt", id));
                bloecke.put(id, Material.AIR.createBlockData());
            }
        }
    }

    public StadtBiome biome() {
        return biome;
    }

    BlockData block(String id) {
        BlockData b = bloecke.get(id);
        if (b == null) {
            log.warning(T.t("Lindengasse: Block {0} fehlt in LindengasseLayout.alleBloecke()", id));
            return Material.AIR.createBlockData();
        }
        return b;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        int minY = data.getMinHeight();
        int bx = chunkX << 4;
        int bz = chunkZ << 4;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = bx + x;
                int wz = bz + z;
                int h = layout.hoehe(wx, wz);
                data.setBlock(x, minY, z, grundgestein);
                data.setRegion(x, minY + 1, z, x + 1, h - 3, z + 1, stein);
                data.setRegion(x, h - 3, z, x + 1, h, z + 1, block(layout.unter(wx, wz)));
                data.setBlock(x, h, z, block(layout.oben(wx, wz)));
                int w = layout.wasser(wx, wz);
                if (w > h) data.setRegion(x, h + 1, z, x + 1, w + 1, z + 1, wasser);
                for (LindengasseLayout.Stueck s : layout.stuecke(wx, wz)) data.setBlock(x, s.y(), z, block(s.block()));
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return biome;
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new Baeume(layout));
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        double[] a = LindengasseLayout.ankunft();
        return new Location(world, a[0], a[1], a[2], (float) a[3], 0f);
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

    /** Pflanzt die Waldbäume aus dem Plan, jeweils im Chunk ihres Stamms. */
    private static final class Baeume extends BlockPopulator {

        private final LindengasseLayout layout;

        Baeume(LindengasseLayout layout) {
            this.layout = layout;
        }

        @Override
        public void populate(WorldInfo info, Random random, int chunkX, int chunkZ, LimitedRegion region) {
            int bx = chunkX << 4;
            int bz = chunkZ << 4;
            for (LindengasseLayout.Baum b : layout.baeume()) {
                if (b.x() < bx || b.x() >= bx + 16 || b.z() < bz || b.z() >= bz + 16) continue;
                // gleicher Baum bei jedem Neuaufbau: Zufall aus der Stelle, nicht aus dem Chunk
                Random r = new Random(((long) b.x() << 32) ^ b.z() ^ 0x4C696E6465L);
                region.generateTree(new Location(null, b.x(), layout.hoehe(b.x(), b.z()) + 1, b.z()), r,
                        TreeType.valueOf(b.art()));
            }
        }
    }
}
