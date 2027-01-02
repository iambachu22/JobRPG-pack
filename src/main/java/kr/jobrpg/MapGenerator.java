package kr.jobrpg;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.World;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.Random;

/**
 * 오픈월드 지형 생성기. 모든 땅이 이어져 있고(바다는 서쪽 끝에만), 지역마다 높낮이가 다름.
 * 지표(잔디·모래·눈), 동굴, 광석, 나무, 구조물은 마인크래프트 기본 생성을 그대로 씀.
 */
public class MapGenerator extends ChunkGenerator {
    public static final int SEA = 62, VILLAGE_Y = 70;

    private final WorldMap map;
    private SimplexOctaveGenerator hills, detail, ridge;
    private long seedUsed = Long.MIN_VALUE;

    public MapGenerator(WorldMap map) { this.map = map; }

    /** 지역별 [기본 높이, 기복] */
    private static double[] params(String r) {
        return switch (r) {
            case "coast" -> new double[]{64, 4};
            case "sea" -> new double[]{50, 3};
            case "darkwood" -> new double[]{72, 12};
            case "frost" -> new double[]{88, 36};
            case "desert" -> new double[]{68, 7};
            case "swamp" -> new double[]{62, 2};
            case "inferno" -> new double[]{76, 22};
            case "abyss" -> new double[]{64, 14};
            default -> new double[]{68, 6};
        };
    }

    private synchronized void init(long seed) {
        if (seed == seedUsed) return;
        hills = new SimplexOctaveGenerator(seed, 4); hills.setScale(1 / 180.0);
        detail = new SimplexOctaveGenerator(seed + 1, 3); detail.setScale(1 / 40.0);
        ridge = new SimplexOctaveGenerator(seed + 2, 4); ridge.setScale(1 / 120.0);
        seedUsed = seed;
    }

    /** (x, z) 의 땅 높이 */
    public int height(long seed, int x, int z) {
        init(seed);
        // 주변 지역 값을 섞어서 지역 경계가 부드럽게
        double base = 0, amp = 0, frost = 0, n = 0;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            String r = map.regionAt(x + dx * 16, z + dz * 16);
            double[] p = params(r);
            base += p[0]; amp += p[1]; if (r.equals("frost")) frost++;
            n++;
        }
        base /= n; amp /= n; frost /= n;
        double h = base + amp * hills.noise(x, z, 0.5, 0.5, true) + 2.5 * detail.noise(x, z, 0.5, 0.5, true);
        if (frost > 0) h += frost * 40 * Math.pow(1 - Math.abs(ridge.noise(x, z, 0.5, 0.5, true)), 3);
        // 시작 마을은 평평하게
        double d = Math.sqrt((double) x * x + (double) z * z);
        if (d < 85) {
            double t = d < 52 ? 0 : (d - 52) / 33.0;
            h = VILLAGE_Y * (1 - t) + h * t;
        }
        return (int) Math.round(h);
    }

    @Override
    public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
        int min = data.getMinHeight();
        long seed = info.getSeed();
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = cx * 16 + lx, z = cz * 16 + lz;
            int h = Math.min(data.getMaxHeight() - 2, height(seed, x, z));
            String r = map.regionAt(x, z);
            data.setBlock(lx, min, lz, Material.BEDROCK);
            for (int y = min + 1; y <= min + 4; y++) data.setBlock(lx, y, lz, random.nextInt(5) < (min + 5 - y) ? Material.BEDROCK : Material.DEEPSLATE);
            int deep = Math.min(h, 0);
            if (deep > min + 5) data.setRegion(lx, min + 5, lz, lx + 1, deep, lz + 1, Material.DEEPSLATE);
            int from = Math.max(min + 5, 0);
            if (h >= from) data.setRegion(lx, from, lz, lx + 1, h + 1, lz + 1, Material.STONE);
            switch (r) {
                case "inferno" -> {
                    for (int y = Math.max(from, h - 5); y <= h; y++) data.setBlock(lx, y, lz, random.nextInt(4) == 0 ? Material.BASALT : Material.BLACKSTONE);
                    if (random.nextInt(12) == 0) data.setBlock(lx, h, lz, Material.MAGMA_BLOCK);
                    for (int y = h + 1; y <= 66; y++) data.setBlock(lx, y, lz, Material.LAVA);
                }
                case "abyss" -> {
                    for (int y = Math.max(from, h - 6); y <= h; y++) data.setBlock(lx, y, lz, Material.DEEPSLATE);
                    data.setBlock(lx, h, lz, random.nextInt(60) == 0 ? Material.SCULK_CATALYST : Material.SCULK);
                    for (int y = h + 1; y <= SEA; y++) data.setBlock(lx, y, lz, Material.WATER);
                }
                default -> {
                    surface(info, random, data, lx, lz, x, z, h, from);
                    for (int y = h + 1; y <= SEA; y++) data.setBlock(lx, y, lz, Material.WATER);
                }
            }
        }
    }

    /** 바이옴에 맞는 지표 (잔디·모래·눈 등). 마인크래프트 기본 지표 단계 대신 직접 깖 */
    private void surface(WorldInfo info, Random rnd, ChunkData data, int lx, int lz, int x, int z, int h, int from) {
        Biome b = map.getBiome(info, x, Math.max(h, 0), z);
        boolean under = h < SEA;
        Material top, mid, low = null;
        int depth = 3;
        if (b == Biome.DESERT) { top = Material.SAND; mid = Material.SAND; low = Material.SANDSTONE; depth = 4; }
        else if (b == Biome.BEACH) { top = Material.SAND; mid = Material.SAND; low = Material.SANDSTONE; }
        else if (b == Biome.WARM_OCEAN) { top = Material.SAND; mid = Material.SAND; low = Material.SANDSTONE; }
        else if (b == Biome.STONY_SHORE) { top = rnd.nextInt(3) == 0 ? Material.GRAVEL : Material.STONE; mid = Material.STONE; }
        else if (b == Biome.MUSHROOM_FIELDS) { top = Material.MYCELIUM; mid = Material.DIRT; }
        else if (b == Biome.BADLANDS) {
            top = Material.RED_SAND; mid = Material.ORANGE_TERRACOTTA; depth = 6;
            Material[] band = {Material.TERRACOTTA, Material.ORANGE_TERRACOTTA, Material.YELLOW_TERRACOTTA, Material.WHITE_TERRACOTTA, Material.RED_TERRACOTTA, Material.BROWN_TERRACOTTA};
            for (int y = Math.max(from, h - 12); y < h; y++) data.setBlock(lx, y, lz, band[Math.floorMod(y / 2, band.length)]);
        }
        else if (b == Biome.TAIGA || b == Biome.OLD_GROWTH_SPRUCE_TAIGA) { top = rnd.nextInt(3) == 0 ? Material.PODZOL : Material.GRASS_BLOCK; mid = Material.DIRT; }
        else if (b == Biome.SAVANNA) { top = rnd.nextInt(5) == 0 ? Material.COARSE_DIRT : Material.GRASS_BLOCK; mid = Material.DIRT; }
        else if (b == Biome.MANGROVE_SWAMP) { top = Material.MUD; mid = Material.MUD; }
        else if (b == Biome.SNOWY_SLOPES || b == Biome.ICE_SPIKES || h > 118) { top = Material.SNOW_BLOCK; mid = Material.SNOW_BLOCK; low = h > 130 ? Material.PACKED_ICE : Material.STONE; }
        else { top = Material.GRASS_BLOCK; mid = Material.DIRT; }
        if (under && top != Material.MUD) { top = rnd.nextInt(6) == 0 ? Material.GRAVEL : (rnd.nextInt(8) == 0 ? Material.CLAY : Material.SAND); mid = Material.SAND; }
        if (h < from) return;
        data.setBlock(lx, h, lz, top);
        for (int y = h - 1; y >= Math.max(from, h - depth); y--) data.setBlock(lx, y, lz, mid);
        if (low != null) for (int y = h - depth - 1; y >= Math.max(from, h - depth - 3); y--) data.setBlock(lx, y, lz, low);
        boolean snowy = b == Biome.SNOWY_PLAINS || b == Biome.SNOWY_TAIGA || b == Biome.GROVE;
        if (!under && snowy && top == Material.GRASS_BLOCK) data.setBlock(lx, h + 1, lz, Material.SNOW);
    }

    @Override public boolean shouldGenerateNoise() { return false; }
    @Override public boolean shouldGenerateSurface() { return false; }
    @Override public boolean shouldGenerateCaves() { return true; }
    @Override public boolean shouldGenerateDecorations() { return true; }
    @Override public boolean shouldGenerateMobs() { return false; }        // 돼지·소·닭 등 동물 안 생김
    @Override public boolean shouldGenerateStructures() { return false; }  // 바닐라 마을·약탈자 기지 안 생김

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo worldInfo) { return map; }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, height(world.getSeed(), 0, 0) + 1, 0.5);
    }
}
