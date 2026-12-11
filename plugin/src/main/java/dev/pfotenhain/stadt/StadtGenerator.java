package dev.pfotenhain.stadt;

import dev.pfotenhain.sprache.T;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Erzeugt die Stadtwelt: In jeder Parzelle liegt eine Stadt nach ihrem {@link StadtLayout},
 * dazwischen offenes Meer. Alles Natürliche (Gelände, Wasser, Blumen, Bäume) kommt von hier;
 * Haus und Bahnhofshäuschen baut der StadtService bei der Gründung.
 */
public final class StadtGenerator extends ChunkGenerator {

    /** Meeresboden zwischen den Städten. */
    private static final int MEERESGRUND = 40;

    private final StadtBiome biome;
    private final Logger log;
    private final Map<String, BlockData> bloecke = new HashMap<>();
    private final Map<Schluessel, StadtLayout> cache = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Schluessel, StadtLayout> eldest) {
            return size() > 48;
        }
    };
    /** Gewählte Gegend und Fassung je Zelle (Schlüssel {@link Parzellen.Zelle#key()}); fehlt sie: wie vor 1.1. */
    private final Map<Long, Plan> plaene = new ConcurrentHashMap<>();
    private final BlockData grundgestein = Material.BEDROCK.createBlockData();
    private final BlockData stein = Material.STONE.createBlockData();
    private final BlockData sand = Material.SAND.createBlockData();
    private final BlockData wasser = Material.WATER.createBlockData();

    /** Muss im Hauptthread entstehen: hier werden alle BlockData vorbereitet. */
    public StadtGenerator(StadtBiome biome, Logger log) {
        this.biome = biome;
        this.log = log;
        for (String id : StadtLayout.alleBloecke()) {
            try {
                bloecke.put(id, Bukkit.createBlockData(id));
            } catch (IllegalArgumentException e) {
                log.warning(T.t("Stadtwelt: unbekannter Block {0} – wird als Luft gesetzt", id));
                bloecke.put(id, Material.AIR.createBlockData());
            }
        }
    }

    public StadtBiome biome() {
        return biome;
    }

    /** Welche Gegend einer Zelle gilt und in welcher Fassung ihr Plan entsteht. */
    public record Plan(int variante, int fassung) {
        /** Zellen ohne Eintrag: so, wie Städte bis Version 1.0 entstanden sind. */
        public static final Plan ALT = new Plan(0, StadtLayout.ALTE_FASSUNG);
    }

    private record Schluessel(long weltSeed, long zelle, Plan plan) {
    }

    /**
     * Trägt die Gegend einer Stadt ein. Muss geschehen, bevor der erste Chunk der Zelle entsteht: beim
     * Start für alle Städte (noch vor dem Anlegen der Welt) und bei der Gründung vor dem Bauen.
     */
    public void eintragen(Parzellen.Zelle zelle, int variante, int fassung) {
        plaene.put(zelle.key(), new Plan(variante, fassung));
    }

    public Plan plan(Parzellen.Zelle zelle) {
        return plaene.getOrDefault(zelle.key(), Plan.ALT);
    }

    /** Plan der Stadt in einer Zelle (zwischengespeichert, threadsicher). */
    public StadtLayout layout(long weltSeed, Parzellen.Zelle zelle) {
        return layout(weltSeed, zelle, plan(zelle));
    }

    /** Plan einer Gegend, auch einer, die noch niemand gewählt hat (für die Stadtwahl). */
    public StadtLayout layout(long weltSeed, Parzellen.Zelle zelle, Plan plan) {
        Schluessel key = new Schluessel(weltSeed, zelle.key(), plan);
        synchronized (cache) {
            StadtLayout l = cache.get(key);
            if (l != null) return l;
        }
        StadtLayout neu = StadtLayout.erzeugen(Parzellen.seed(weltSeed, zelle, plan.variante()), plan.fassung());
        synchronized (cache) {
            cache.putIfAbsent(key, neu);
            return cache.get(key);
        }
    }

    private BlockData block(String id) {
        BlockData b = bloecke.get(id);
        if (b == null) {
            log.warning(T.t("Stadtwelt: Block {0} fehlt in StadtLayout.alleBloecke()", id));
            return Material.AIR.createBlockData();
        }
        return b;
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        int minY = data.getMinHeight();
        int bx = chunkX << 4;
        int bz = chunkZ << 4;
        Parzellen.Zelle zelle = Parzellen.zelleBei(bx + 8, bz + 8);
        int mx = zelle.mitteX();
        int mz = zelle.mitteZ();
        boolean nah = Math.abs(bx + 8 - mx) < StadtLayout.R + 16 && Math.abs(bz + 8 - mz) < StadtLayout.R + 16;
        StadtLayout l = nah ? layout(info.getSeed(), zelle) : null;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int lx = bx + x - mx;
                int lz = bz + z - mz;
                data.setBlock(x, minY, z, grundgestein);
                if (l == null || !StadtLayout.imBereich(lx, lz)) {
                    data.setRegion(x, minY + 1, z, x + 1, MEERESGRUND - 2, z + 1, stein);
                    data.setRegion(x, MEERESGRUND - 2, z, x + 1, MEERESGRUND + 1, z + 1, sand);
                    data.setRegion(x, MEERESGRUND + 1, z, x + 1, StadtLayout.WASSER + 1, z + 1, wasser);
                    continue;
                }
                int h = l.hoehe(lx, lz);
                data.setRegion(x, minY + 1, z, x + 1, h - 3, z + 1, stein);
                data.setRegion(x, h - 3, z, x + 1, h, z + 1, block(l.unter(lx, lz).id));
                data.setBlock(x, h, z, block(l.oben(lx, lz).id));
                int w = l.wasser(lx, lz);
                if (w > h) data.setRegion(x, h + 1, z, x + 1, w + 1, z + 1, wasser);
                for (StadtLayout.Stueck s : l.stuecke(lx, lz)) data.setBlock(x, s.y(), z, block(s.block()));
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        return biome;
    }

    @Override
    public List<BlockPopulator> getDefaultPopulators(World world) {
        return List.of(new StadtPopulator(this));
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, StadtLayout.BODEN + 1, 12.5);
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
}
