package kr.jobrpg;

import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.WorldInfo;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 오픈월드 지도 (worldmap.png) 대로 바이옴을 까는 바이옴 제공자.
 * 시작 마을 = 월드 (0, 0). 월드 크기 2400 x 2400 (x, z 모두 -1200 ~ 1200), 월드 경계로 제한.
 * 지형 높낮이는 마인크래프트가 만들고, 바이옴(모래·눈·나무·늪 등)만 지도대로 정해집니다.
 * 지하 깊은 곳(y < -32)은 딥다크 = 심연 지역.
 */
public class WorldMap extends BiomeProvider {
    public static final int HALF = 1200;
    /** 지도 그림에서 시작 마을 위치 (그림 좌표) */
    private static final double CX = 300 - 40, CZ = 255 - 30;
    private static final double KX = 1200.0 / 340.0, KZ = 1200.0 / 225.0;

    private final BufferedImage img;
    private final Map<Integer, Biome[]> byColor = new LinkedHashMap<>();
    private final Map<Integer, String> regionByColor = new LinkedHashMap<>();

    public WorldMap(InputStream png) throws Exception {
        img = ImageIO.read(png);
        put(159, 203, 107, "plains", Biome.PLAINS, Biome.PLAINS, Biome.FOREST, Biome.FLOWER_FOREST, Biome.BIRCH_FOREST, Biome.MEADOW);
        put(111, 168, 208, "coast", Biome.OCEAN, Biome.WARM_OCEAN, Biome.LUKEWARM_OCEAN);
        put(232, 217, 168, "coast", Biome.BEACH);
        put(79, 122, 69, "darkwood", Biome.DARK_FOREST, Biome.DARK_FOREST, Biome.OLD_GROWTH_SPRUCE_TAIGA, Biome.TAIGA);
        put(223, 234, 242, "frost", Biome.SNOWY_PLAINS, Biome.SNOWY_TAIGA, Biome.ICE_SPIKES, Biome.GROVE);
        put(227, 194, 122, "desert", Biome.DESERT, Biome.DESERT, Biome.BADLANDS, Biome.SAVANNA);
        put(110, 125, 74, "swamp", Biome.SWAMP, Biome.SWAMP, Biome.MANGROVE_SWAMP);
    }

    private void put(int r, int g, int b, String region, Biome... biomes) {
        int key = (r << 16) | (g << 8) | b;
        byColor.put(key, biomes);
        regionByColor.put(key, region);
    }

    private int colorAt(int x, int z) {
        int px = (int) Math.floor(CX + x / KX), pz = (int) Math.floor(CZ + z / KZ);
        px = Math.max(0, Math.min(img.getWidth() - 1, px));
        pz = Math.max(0, Math.min(img.getHeight() - 1, pz));
        return img.getRGB(px, pz) & 0xFFFFFF;
    }

    /** 지도상 지역 id (없으면 null) */
    public String regionAt(int x, int z) {
        return regionByColor.get(colorAt(x, z));
    }

    @Override
    public Biome getBiome(WorldInfo info, int x, int y, int z) {
        if (y < -32) return Biome.DEEP_DARK;
        Biome[] bs = byColor.get(colorAt(x, z));
        if (bs == null) return Biome.PLAINS;
        if (bs.length == 1) return bs[0];
        // 64칸 단위로 바이옴을 섞어서 단조롭지 않게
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
        for (Biome[] bs : byColor.values()) for (Biome b : bs) if (!all.contains(b)) all.add(b);
        all.add(Biome.DEEP_DARK);
        return all;
    }
}
