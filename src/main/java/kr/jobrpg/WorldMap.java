package kr.jobrpg;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 오픈월드 지도 (worldmap.png, 1px = 5칸). 시작 마을 = (0,0), 월드 x/z -1500 ~ 1500.
 * 지역마다 바이옴을 정하고, MapGenerator 가 지역마다 지형 높이를 정함.
 */
public class WorldMap extends BiomeProvider {
    public static final int HALF = 1500, SCALE = 5;

    private final BufferedImage img;
    private final Map<Integer, String> regionByColor = new HashMap<>();
    private final Map<String, Biome[]> biomes = new HashMap<>();

    public BufferedImage image() { return img; }

    public WorldMap(InputStream png) throws Exception {
        img = ImageIO.read(png);
        reg(159, 203, 107, "plains", Biome.PLAINS, Biome.PLAINS, Biome.FOREST, Biome.FLOWER_FOREST, Biome.BIRCH_FOREST, Biome.MEADOW);
        reg(232, 217, 168, "coast", Biome.BEACH, Biome.BEACH, Biome.STONY_SHORE, Biome.MUSHROOM_FIELDS);
        reg(111, 168, 208, "sea", Biome.WARM_OCEAN);
        reg(79, 122, 69, "darkwood", Biome.DARK_FOREST, Biome.DARK_FOREST, Biome.OLD_GROWTH_SPRUCE_TAIGA, Biome.TAIGA);
        reg(223, 234, 242, "frost", Biome.SNOWY_PLAINS, Biome.SNOWY_TAIGA, Biome.SNOWY_SLOPES, Biome.GROVE, Biome.ICE_SPIKES);
        reg(227, 194, 122, "desert", Biome.DESERT, Biome.DESERT, Biome.BADLANDS, Biome.SAVANNA);
        reg(110, 125, 74, "swamp", Biome.SWAMP, Biome.SWAMP, Biome.MANGROVE_SWAMP);
        reg(120, 40, 30, "inferno", Biome.BASALT_DELTAS);
        reg(47, 42, 63, "abyss", Biome.DEEP_DARK);
    }

    private void reg(int r, int g, int b, String region, Biome... bs) {
        regionByColor.put((r << 16) | (g << 8) | b, region);
        biomes.put(region, bs);
    }

    /** 지도상 지역 id (plains, coast, sea, darkwood, frost, desert, swamp, inferno, abyss) */
    public String regionAt(int x, int z) {
        int px = Math.max(0, Math.min(img.getWidth() - 1, Math.floorDiv(x + HALF, SCALE)));
        int pz = Math.max(0, Math.min(img.getHeight() - 1, Math.floorDiv(z + HALF, SCALE)));
        String r = regionByColor.get(img.getRGB(px, pz) & 0xFFFFFF);
        return r == null ? "plains" : r;
    }

    private final java.util.Map<String, int[]> entrances = new java.util.HashMap<>();

    /** 마을(0,0)에서 가장 가까운 그 지역 땅 + 안쪽으로 30칸 = 사냥터 입구 (x, z) */
    public synchronized int[] entrance(String region) {
        if (entrances.containsKey(region)) return entrances.get(region);
        int best = Integer.MAX_VALUE, bx = 0, bz = 0;
        int cx = img.getWidth() / 2, cz = img.getHeight() / 2;
        for (int pz = 0; pz < img.getHeight(); pz++) for (int px = 0; px < img.getWidth(); px++) {
            String r = regionByColor.get(img.getRGB(px, pz) & 0xFFFFFF);
            if (!region.equals(r)) continue;
            int dd = (px - cx) * (px - cx) + (pz - cz) * (pz - cz);
            if (dd < best) { best = dd; bx = px; bz = pz; }
        }
        int[] res = null;
        if (best != Integer.MAX_VALUE) {
            double x = bx * SCALE - HALF + SCALE / 2.0, z = bz * SCALE - HALF + SCALE / 2.0;
            double len = Math.max(1, Math.hypot(x, z));
            res = new int[]{(int) (x + x / len * 30), (int) (z + z / len * 30)};
            if (region.equals("plains")) res = new int[]{0, 70};
        }
        entrances.put(region, res);
        return res;
    }

    @Override
    public Biome getBiome(WorldInfo info, int x, int y, int z) {
        String r = regionAt(x, z);
        if (y < -32 && !r.equals("inferno")) return Biome.DEEP_DARK;
        Biome[] bs = biomes.get(r);
        if (bs.length == 1) return bs[0];
        long cx = Math.floorDiv(x, 64), cz = Math.floorDiv(z, 64);
        long h = cx * 73856093L ^ cz * 19349663L ^ info.getSeed();
        h ^= (h >>> 13);
        h *= 0x5bd1e995L;
        h ^= (h >>> 15);
        return bs[(int) Math.floorMod(h, bs.length)];
    }

    @Override
    public List<Biome> getBiomes(WorldInfo info) {
        List<Biome> all = new ArrayList<>();
        for (Biome[] bs : biomes.values()) for (Biome b : bs) if (!all.contains(b)) all.add(b);
        if (!all.contains(Biome.DEEP_DARK)) all.add(Biome.DEEP_DARK);
        return all;
    }
}
