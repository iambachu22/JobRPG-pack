package kr.jobrpg;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapCursorCollection;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 게임 안 지도 아이템 2장.
 *  - 세계 지도: 월드 전체, 지역 이름·적정 레벨 표시
 *  - 스승 지도: 시작 마을 주변 ±320칸, 직업 스승 캠프 표시
 * 표시 이름은 지도 마커 이름(한글 가능)으로 보여 줌.
 */
public final class WorldMaps {
    private WorldMaps() {}

    /** 지역 이름표 위치 (gen_worldguide.py 와 같음) */
    private static final Object[][] LABELS = {
            {"plains", 0, 60}, {"coast", -930, -1050}, {"darkwood", 0, -1025}, {"desert", 990, 295},
            {"swamp", -170, 800}, {"frost", 1100, -605}, {"inferno", 1100, 1150}, {"abyss", 1050, -1255}};

    private static MapView world, local;

    public static void init(JobRPG pl) {
        World w = pl.mapWorld();
        if (w == null || pl.worldMap() == null) return;
        File f = new File(pl.getDataFolder(), "maps.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        world = view(w, y.getInt("world", -1), WorldMap.HALF, true);
        local = view(w, y.getInt("local", -1), 320, false);
        y.set("world", world.getId());
        y.set("local", local.getId());
        try { y.save(f); } catch (Exception ignored) {}
    }

    @SuppressWarnings("deprecation")
    private static MapView view(World w, int id, int half, boolean worldMap) {
        MapView v = id >= 0 ? Bukkit.getMap(id) : null;
        if (v == null) v = Bukkit.createMap(w);
        for (MapRenderer r : new java.util.ArrayList<>(v.getRenderers())) v.removeRenderer(r);
        v.setTrackingPosition(false);
        v.setUnlimitedTracking(false);
        v.addRenderer(new Render(half, worldMap));
        return v;
    }

    public static void give(Player p) {
        if (world == null) { Fx.bar(p, "&c지도를 아직 만들지 못했어요"); return; }
        p.getInventory().addItem(item(world, "&6&l세계 지도", "&7지역 이름과 적정 레벨"),
                item(local, "&e&l스승 지도", "&7시작 마을 주변 직업 스승 캠프")).values()
                .forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        p.sendMessage(C.t("&6[지도] &f세계 지도와 스승 지도를 받았어요. 손에 들고 보세요!"));
    }

    private static ItemStack item(MapView v, String name, String lore) {
        ItemStack it = new ItemStack(Material.FILLED_MAP);
        MapMeta m = (MapMeta) it.getItemMeta();
        m.setMapView(v);
        m.displayName(C.t(name));
        m.lore(java.util.List.of(C.t(lore), C.t("&8빨간 화살표 = 나")));
        it.setItemMeta(m);
        return it;
    }

    static class Render extends MapRenderer {
        final int half;
        final boolean worldMap;
        final Set<UUID> drawn = new HashSet<>();
        BufferedImage img;

        Render(int half, boolean worldMap) {
            super(true);
            this.half = half;
            this.worldMap = worldMap;
        }

        private BufferedImage build() {
            BufferedImage src = JobRPG.get().worldMap().image();
            BufferedImage out = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
            for (int py = 0; py < 128; py++) for (int px = 0; px < 128; px++) {
                double wx = -half + (px + 0.5) * half * 2 / 128.0, wz = -half + (py + 0.5) * half * 2 / 128.0;
                int sx = (int) Math.max(0, Math.min(src.getWidth() - 1, (wx + WorldMap.HALF) / WorldMap.SCALE));
                int sz = (int) Math.max(0, Math.min(src.getHeight() - 1, (wz + WorldMap.HALF) / WorldMap.SCALE));
                out.setRGB(px, py, src.getRGB(sx, sz));
            }
            Graphics2D g = out.createGraphics();
            // 시작 마을 (원)
            double r = Math.max(2, VillageBuilder.RADIUS * 64.0 / half);
            g.setColor(new Color(200, 170, 120));
            g.fillOval((int) (64 - r), (int) (64 - r), (int) (r * 2), (int) (r * 2));
            g.setColor(new Color(60, 40, 20));
            g.drawOval((int) (64 - r), (int) (64 - r), (int) (r * 2), (int) (r * 2));
            // 테두리
            g.setColor(new Color(60, 40, 20));
            g.drawRect(0, 0, 127, 127);
            g.dispose();
            return out;
        }

        private byte pos(double world) {
            double v = world / half * 128;
            return (byte) Math.max(-128, Math.min(127, Math.round(v)));
        }

        @Override
        @SuppressWarnings("deprecation")
        public void render(MapView view, MapCanvas canvas, Player player) {
            if (img == null) img = build();
            if (drawn.add(player.getUniqueId())) canvas.drawImage(0, 0, img);
            MapCursorCollection cs = new MapCursorCollection();
            JobRPG pl = JobRPG.get();
            if (worldMap) {
                for (Object[] lab : LABELS) {
                    MobManager.RegionDef reg = pl.mobs().regions.get((String) lab[0]);
                    if (reg == null) continue;
                    cs.addCursor(new MapCursor(pos((int) lab[1]), pos((int) lab[2]), (byte) 0, MapCursor.Type.BANNER_WHITE, true,
                            C.t(reg.name() + " &eLv." + reg.min() + "~" + reg.max())));
                }
                cs.addCursor(new MapCursor((byte) 0, (byte) 0, (byte) 0, MapCursor.Type.BANNER_YELLOW, true, C.t("&f시작 마을")));
            } else {
                cs.addCursor(new MapCursor((byte) 0, (byte) 0, (byte) 0, MapCursor.Type.BANNER_WHITE, true, C.t("&f시작 마을")));
                for (Trainers.Trainer t : Trainers.ALL.values()) {
                    Jobs.JobDef j = Jobs.get(t.line());
                    cs.addCursor(new MapCursor(pos(t.x()), pos(t.z()), (byte) 0, MapCursor.Type.BANNER_YELLOW, true,
                            C.t("&6" + (j == null ? "" : j.name()) + " 스승")));
                }
                Component lvl = C.t("&a초록 평원 Lv.1~10");
                cs.addCursor(new MapCursor((byte) 0, (byte) 110, (byte) 0, MapCursor.Type.BANNER_GREEN, true, lvl));
            }
            // 나
            if (player.getWorld().equals(pl.mapWorld())) {
                double px = player.getLocation().getX(), pz = player.getLocation().getZ();
                boolean inside = Math.abs(px) < half && Math.abs(pz) < half;
                float yaw = (player.getLocation().getYaw() % 360 + 360) % 360;
                byte dir = (byte) (Math.round(yaw / 22.5) & 15);
                cs.addCursor(new MapCursor(pos(px), pos(pz), dir, inside ? MapCursor.Type.PLAYER : MapCursor.Type.PLAYER_OFF_MAP, true));
            }
            canvas.setCursors(cs);
        }
    }
}
