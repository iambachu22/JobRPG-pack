package kr.jobrpg;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.sign.Side;

/**
 * 시작 마을 (월드 0,0). 광장 + 분수 + 4방향 길 + 집 4채 + 지역 표지판 + NPC 자리.
 * 반지름 RADIUS 안은 관리자 말고는 부수거나 지을 수 없음.
 */
public final class VillageBuilder {
    public static final int RADIUS = 50;

    private VillageBuilder() {}

    private static void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
    }

    private static void set(World w, int x, int y, int z, BlockData d) {
        w.getBlockAt(x, y, z).setBlockData(d, false);
    }

    /** 마을을 짓고, NPC 를 세울 자리 2곳을 돌려줌 [스승, 의뢰인] */
    public static Location[] build(World w) {
        int Y = MapGenerator.VILLAGE_Y;
        for (int cx = -5; cx <= 4; cx++) for (int cz = -5; cz <= 4; cz++) w.getChunkAt(cx, cz).load();

        // 1) 땅 고르기: 마을 안은 평평하게, 위쪽은 비우기
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > RADIUS) continue;
            for (int y = Y - 3; y < Y; y++) set(w, x, y, z, Material.DIRT);
            set(w, x, Y, z, Material.GRASS_BLOCK);
            for (int y = Y + 1; y <= Y + 24; y++) if (!w.getBlockAt(x, y, z).getType().isAir()) set(w, x, y, z, Material.AIR);
        }

        // 2) 광장 (반지름 14) + 테두리
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 14.5) continue;
            Material m = d > 13.2 ? Material.POLISHED_ANDESITE : ((x + z) % 2 == 0 ? Material.STONE_BRICKS : Material.POLISHED_ANDESITE);
            if (d < 13.2 && Math.abs(x) % 6 == 0 && Math.abs(z) % 6 == 0) m = Material.CHISELED_STONE_BRICKS;
            set(w, x, Y, z, m);
        }

        // 3) 분수
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 4.5) continue;
            if (d > 3.5) { set(w, x, Y + 1, z, Material.QUARTZ_BLOCK); }
            else { set(w, x, Y, z, Material.PRISMARINE_BRICKS); set(w, x, Y + 1, z, Material.WATER); }
        }
        for (int y = Y + 1; y <= Y + 3; y++) set(w, 0, y, 0, Material.QUARTZ_PILLAR);
        set(w, 0, Y + 4, 0, Material.SEA_LANTERN);
        set(w, 0, Y + 5, 0, Material.WATER);

        // 4) 4방향 길 (광장 ~ 마을 끝) + 가로등
        int[][] dirs = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int[] dv : dirs) {
            for (int s = 14; s <= RADIUS + 20; s++) for (int o = -2; o <= 2; o++) {
                int x = dv[0] * s + (dv[1] != 0 ? o : 0), z = dv[1] * s + (dv[0] != 0 ? o : 0);
                if (s > RADIUS) {
                    int gy = w.getHighestBlockYAt(x, z);
                    if (Math.abs(gy - Y) < 6 && !w.getBlockAt(x, gy, z).isLiquid()) set(w, x, gy, z, Math.abs(o) == 2 ? Material.COARSE_DIRT : Material.DIRT_PATH);
                } else set(w, x, Y, z, Math.abs(o) == 2 ? Material.COBBLESTONE : Material.DIRT_PATH);
            }
            for (int s = 18; s <= RADIUS; s += 8) for (int side : new int[]{-3, 3}) {
                int x = dv[0] * s + (dv[1] != 0 ? side : 0), z = dv[1] * s + (dv[0] != 0 ? side : 0);
                set(w, x, Y + 1, z, Material.SPRUCE_FENCE);
                set(w, x, Y + 2, z, Material.SPRUCE_FENCE);
                set(w, x, Y + 3, z, Material.LANTERN);
            }
        }

        // 5) 집 4채 (광장 대각선 방향)
        house(w, 22, Y, -22, BlockFace.WEST);
        house(w, -22, Y, -22, BlockFace.EAST);
        house(w, 22, Y, 22, BlockFace.WEST);
        house(w, -22, Y, 22, BlockFace.EAST);

        // 6) 지역 표지판 (길 끝)
        signpost(w, 0, Y, -(RADIUS - 2), new String[]{"&l↑ 북쪽", "어둠의 숲", "Lv.10~22", "서리 고원 (북동)"});
        signpost(w, RADIUS - 2, Y, 0, new String[]{"&l→ 동쪽", "타는 사막", "Lv.20~35", "화염 지옥 (남동)"});
        signpost(w, 0, Y, RADIUS - 2, new String[]{"&l↓ 남쪽", "초록 평원", "독안개 늪 (남서)", "Lv.30~45"});
        signpost(w, -(RADIUS - 2), Y, 0, new String[]{"&l← 서쪽", "파도 해안", "Lv.8~20", ""});

        // 환영 간판
        sign(w, 0, Y + 1, -6, BlockFace.SOUTH, new String[]{"&6&lJobRPG", "시작 마을", "나침반 우클릭", "= RPG 메뉴"});
        return stands(w);
    }

    /** 추가 NPC: 종류 → (x, z, 바라보는 방향 yaw, 표시 블록, 간판 글) */
    public static final Object[][] EXTRA = {
            {"elder", 0, -11, 0f, Material.GOLD_BLOCK, new String[]{"&e&l촌장", "메인 퀘스트", "마을 안내", "우클릭"}},
            {"dungeon", -11, 0, -90f, Material.CRYING_OBSIDIAN, new String[]{"&c&l던전 문지기", "열쇠로 입장", "파티 가능", "우클릭"}},
            {"arena", 11, 0, 90f, Material.REDSTONE_BLOCK, new String[]{"&4&l투기장", "PvP · 결투", "", "우클릭"}},
            {"gambler", -8, 8, -135f, Material.EMERALD_BLOCK, new String[]{"&6&l도박사", "장비 상자", "", "우클릭"}},
            {"alchemist", 8, 8, 135f, Material.AMETHYST_BLOCK, new String[]{"&b&l연금술사", "물약·주문서", "스탯 초기화", "우클릭"}},
            {"guard", 4, -46, 180f, null, null}, {"guard", -4, 46, 0f, null, null}, {"guard", 46, 4, -90f, null, null}, {"guard", -46, -4, 90f, null, null}};

    /** 추가 NPC 단 짓고 위치 돌려주기 */
    public static Location[] buildExtra(World w) {
        int Y = MapGenerator.VILLAGE_Y;
        Location[] out = new Location[EXTRA.length];
        for (int i = 0; i < EXTRA.length; i++) {
            Object[] e = EXTRA[i];
            int x = (int) e[1], z = (int) e[2];
            float yaw = (float) e[3];
            if (e[4] != null) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(w, x + dx, Y, z + dz, Material.SMOOTH_STONE);
                set(w, x, Y, z, (Material) e[4]);
                int sx = x, sz = z;
                BlockFace face = BlockFace.SOUTH;
                if (yaw == -90f) { sx = x + 2; face = BlockFace.EAST; }
                else if (yaw == 90f) { sx = x - 2; face = BlockFace.WEST; }
                else if (yaw == 0f) { sz = z + 2; }
                else { sz = z - 2; face = BlockFace.NORTH; }
                sign(w, sx, Y + 1, sz, face, (String[]) e[5]);
            }
            Location l = new Location(w, x + 0.5, Y + 1, z + 0.5);
            l.setYaw(yaw);
            out[i] = l;
        }
        return out;
    }

    public static Location spot(World w, String type) {
        for (Object[] e : EXTRA) if (e[0].equals(type)) return new Location(w, (int) e[1] + 0.5, MapGenerator.VILLAGE_Y + 1, (int) e[2] + 0.5);
        return null;
    }

    /** 대장장이·상인 서 있는 곳 (짓지 않고 위치만) */
    public static Location[] standSpots(World w) {
        int Y = MapGenerator.VILLAGE_Y;
        return new Location[]{new Location(w, -6.5, Y + 1, -8.5), new Location(w, 7.5, Y + 1, -8.5)};
    }

    /** NPC 자리: 분수 북쪽 양옆, 작은 단 + 간판. [0]=대장장이 [1]=상인 */
    public static Location[] stands(World w) {
        int Y = MapGenerator.VILLAGE_Y;
        Location smith = stand(w, -7, Y, -9, Material.ANVIL, new String[]{"&6&l대장장이", "강화·장비", "신화 제작", "우클릭"});
        Location shop = stand(w, 7, Y, -9, Material.EMERALD_BLOCK, new String[]{"&b&l상인", "상점·판매", "탈것·의뢰", "우클릭"});
        return new Location[]{smith, shop};
    }

    private static Location stand(World w, int x, int Y, int z, Material mark, String[] text) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(w, x + dx, Y, z + dz, Material.SMOOTH_STONE);
        set(w, x, Y, z, mark);
        sign(w, x, Y + 1, z + 2, BlockFace.SOUTH, text);
        Location l = new Location(w, x + 0.5, Y + 1, z + 0.5);
        l.setYaw(0);
        return l;
    }

    private static void signpost(World w, int x, int Y, int z, String[] text) {
        set(w, x, Y + 1, z, Material.SPRUCE_FENCE);
        BlockFace face = x > 0 ? BlockFace.WEST : x < 0 ? BlockFace.EAST : z > 0 ? BlockFace.NORTH : BlockFace.SOUTH;
        sign(w, x, Y + 2, z, face, text);
    }

    /** 서 있는 표지판 (face = 글씨가 보이는 쪽) */
    private static void sign(World w, int x, int y, int z, BlockFace face, String[] text) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.OAK_SIGN, false);
        if (b.getBlockData() instanceof Rotatable r) { r.setRotation(face); b.setBlockData(r, false); }
        if (b.getState() instanceof Sign s) {
            for (int i = 0; i < 4 && i < text.length; i++) s.getSide(Side.FRONT).line(i, C.t("&0" + text[i]));
            s.setWaxed(true);
            s.update(true, false);
        }
    }

    /** 7x7 집. door = 문이 있는 쪽 */
    private static void house(World w, int cx, int Y, int cz, BlockFace door) {
        int r = 3;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            set(w, cx + x, Y, cz + z, Material.SPRUCE_PLANKS);
            boolean edge = Math.abs(x) == r || Math.abs(z) == r, corner = Math.abs(x) == r && Math.abs(z) == r;
            for (int y = Y + 1; y <= Y + 4; y++) {
                if (corner) set(w, cx + x, y, cz + z, Material.SPRUCE_LOG);
                else if (edge) set(w, cx + x, y, cz + z, (y == Y + 2 && (x == 0 || z == 0)) ? Material.GLASS_PANE : Material.OAK_PLANKS);
                else set(w, cx + x, y, cz + z, Material.AIR);
            }
        }
        // 지붕: 계단 피라미드
        for (int layer = 0; layer <= r + 1; layer++) {
            int rr = r + 1 - layer, y = Y + 5 + layer;
            for (int x = -rr; x <= rr; x++) for (int z = -rr; z <= rr; z++) {
                boolean edge = Math.abs(x) == rr || Math.abs(z) == rr;
                if (rr == 0) { set(w, cx, y, cz, Material.DARK_OAK_PLANKS); continue; }
                if (!edge) { if (layer == 0) set(w, cx + x, y, cz + z, Material.DARK_OAK_PLANKS); continue; }
                BlockFace f = Math.abs(x) >= Math.abs(z) ? (x > 0 ? BlockFace.WEST : BlockFace.EAST) : (z > 0 ? BlockFace.NORTH : BlockFace.SOUTH);
                BlockData bd = Material.DARK_OAK_STAIRS.createBlockData();
                if (bd instanceof Stairs st) st.setFacing(f);
                set(w, cx + x, y, cz + z, bd);
            }
        }
        // 문 + 안쪽 조명/가구
        int dx = door == BlockFace.WEST ? -r : door == BlockFace.EAST ? r : 0, dz = door == BlockFace.NORTH ? -r : door == BlockFace.SOUTH ? r : 0;
        set(w, cx + dx, Y + 1, cz + dz, Material.AIR);
        set(w, cx + dx, Y + 2, cz + dz, Material.AIR);
        set(w, cx, Y + 4, cz, Material.GLOWSTONE);
        set(w, cx - 1, Y + 1, cz - 2, Material.CRAFTING_TABLE);
        set(w, cx, Y + 1, cz - 2, Material.CHEST);
        set(w, cx + 1, Y + 1, cz - 2, Material.FURNACE);
        set(w, cx, Y + 1, cz + 2, Material.BARREL);
    }

    /** 마을 보호: 관리자 말고는 부수기·설치 금지 */
    public static class Protect implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(ignoreCancelled = true)
        public void onBreak(org.bukkit.event.block.BlockBreakEvent e) {
            if (!e.getPlayer().isOp() && inVillage(e.getBlock().getLocation(), JobRPG.get().mapWorld())) { e.setCancelled(true); Fx.bar(e.getPlayer(), "&c시작 마을은 부술 수 없어요"); }
        }
        @org.bukkit.event.EventHandler(ignoreCancelled = true)
        public void onPlace(org.bukkit.event.block.BlockPlaceEvent e) {
            if (!e.getPlayer().isOp() && inVillage(e.getBlock().getLocation(), JobRPG.get().mapWorld())) { e.setCancelled(true); Fx.bar(e.getPlayer(), "&c시작 마을에는 지을 수 없어요"); }
        }
    }

    /** 마을 보호 범위 안인지 */
    public static boolean inVillage(Location l, World mapWorld) {
        if (mapWorld == null || !l.getWorld().equals(mapWorld)) return false;
        return l.getX() * l.getX() + l.getZ() * l.getZ() <= (double) RADIUS * RADIUS;
    }
}
