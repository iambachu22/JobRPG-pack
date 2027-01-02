package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 필드 보스방: 지역마다 지도 위 한 곳에 지어진 원형 제단.
 * 그 지역 몬스터가 가끔 떨어뜨리는 '봉인 열쇠'를 들고 제단(자석석)을 우클릭하면 보스가 나타남.
 * 보스는 저절로 나오지 않음. /길찾기 로 보스방을 찾을 수 있음.
 */
public final class BossRooms {
    private BossRooms() {}

    public record Room(String region, int x, int z, Material floor, Material accent) {}

    public static final Map<String, Room> ROOMS = new java.util.LinkedHashMap<>();
    static {
        r("plains", 130, 300, Material.STONE_BRICKS, Material.MOSSY_COBBLESTONE);
        r("coast", -930, -1050, Material.PRISMARINE_BRICKS, Material.DARK_PRISMARINE);
        r("darkwood", 0, -1025, Material.MOSSY_STONE_BRICKS, Material.DARK_OAK_LOG);
        r("desert", 990, 295, Material.CUT_SANDSTONE, Material.CHISELED_SANDSTONE);
        r("swamp", -170, 800, Material.MUD_BRICKS, Material.MANGROVE_LOG);
        r("frost", 1100, -605, Material.PACKED_ICE, Material.BLUE_ICE);
        r("inferno", 1100, 1150, Material.NETHER_BRICKS, Material.MAGMA_BLOCK);
        r("abyss", 1050, -1255, Material.DEEPSLATE_TILES, Material.SCULK);
    }
    private static void r(String id, int x, int z, Material f, Material a) { ROOMS.put(id, new Room(id, x, z, f, a)); }

    public static final int R = 14;
    /** 지역 → 살아 있는 보스 */
    private static final Map<String, ActiveMob> ALIVE = new HashMap<>();

    public static Location location(World w, String region) {
        Room rm = ROOMS.get(region);
        if (rm == null || w == null) return null;
        return new Location(w, rm.x() + 0.5, w.getHighestBlockYAt(rm.x(), rm.z()) + 1, rm.z() + 0.5);
    }

    private static NamespacedKey key() { return new NamespacedKey(JobRPG.get(), "bosskey"); }

    /** 봉인 열쇠 아이템 */
    public static ItemStack keyItem(String region) {
        MobManager.RegionDef reg = JobRPG.get().mobs().regions.get(region);
        ItemStack it = new ItemStack(Material.TRIAL_KEY);
        ItemMeta m = it.getItemMeta();
        m.displayName(C.t("&6&l봉인 열쇠 &7- " + (reg == null ? region : reg.name())));
        MobManager.MobDef boss = reg == null || reg.boss() == null ? null : JobRPG.get().mobs().mobs.get(reg.boss());
        m.lore(List.of(C.t("&7" + (reg == null ? "" : C.strip(reg.name())) + " 보스방 제단에서 우클릭"),
                C.t("&7보스: " + (boss == null ? "?" : boss.display())), C.t("&8/길찾기 → 보스방")));
        m.getPersistentDataContainer().set(key(), PersistentDataType.STRING, region);
        m.setEnchantmentGlintOverride(true);
        it.setItemMeta(m);
        return it;
    }

    public static String keyRegion(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key(), PersistentDataType.STRING);
    }

    // ============================================================ 짓기
    public static void buildAll(World w) {
        for (Room rm : ROOMS.values()) build(w, rm);
        JobRPG.get().getLogger().info("필드 보스방 " + ROOMS.size() + "곳을 지었습니다");
    }

    private static void build(World w, Room rm) {
        int cx = rm.x(), cz = rm.z();
        int y = w.getHighestBlockYAt(cx, cz);
        for (int x = -R - 2; x <= R + 2; x++) for (int z = -R - 2; z <= R + 2; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > R + 2) continue;
            for (int dy = 1; dy <= 14; dy++) w.getBlockAt(cx + x, y + dy, cz + z).setType(Material.AIR, false);
            for (int dy = -3; dy < 0; dy++) w.getBlockAt(cx + x, y + dy, cz + z).setType(Material.STONE, false);
            Material f = d > R ? rm.accent() : ((int) (d * 1.3) % 5 == 0 ? rm.accent() : rm.floor());
            w.getBlockAt(cx + x, y, cz + z).setType(f, false);
        }
        // 기둥 8개 + 불
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * (R - 1)), z = (int) Math.round(Math.sin(a) * (R - 1));
            for (int dy = 1; dy <= 5; dy++) w.getBlockAt(cx + x, y + dy, cz + z).setType(rm.floor(), false);
            w.getBlockAt(cx + x, y + 6, cz + z).setType(Material.SOUL_CAMPFIRE, false);
        }
        // 제단
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) w.getBlockAt(cx + x, y, cz + z).setType(Material.POLISHED_BLACKSTONE, false);
        w.getBlockAt(cx, y + 1, cz).setType(Material.LODESTONE, false);
        for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            w.getBlockAt(cx + c[0], y + 1, cz + c[1]).setType(Material.POLISHED_BLACKSTONE_WALL, false);
            w.getBlockAt(cx + c[0], y + 2, cz + c[1]).setType(Material.SOUL_LANTERN, false);
        }
        MobManager.RegionDef reg = JobRPG.get().mobs().regions.get(rm.region());
        Block b = w.getBlockAt(cx, y + 1, cz + 3);
        b.setType(Material.OAK_SIGN, false);
        if (b.getBlockData() instanceof Rotatable r) { r.setRotation(BlockFace.SOUTH); b.setBlockData(r, false); }
        if (b.getState() instanceof Sign s) {
            String[] t = {"&4&l보스방", reg == null ? rm.region() : C.strip(reg.name()), "봉인 열쇠를 들고", "제단 우클릭"};
            for (int i = 0; i < 4; i++) s.getSide(Side.FRONT).line(i, C.t("&0" + t[i]));
            s.setWaxed(true); s.update(true, false);
        }
    }

    // ============================================================ 소환
    public static class Listen implements Listener {
        @EventHandler
        public void onAltar(PlayerInteractEvent e) {
            if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
            Block b = e.getClickedBlock();
            if (b == null || b.getType() != Material.LODESTONE) return;
            Room room = null;
            for (Room rm : ROOMS.values()) if (Math.abs(b.getX() - rm.x()) <= 1 && Math.abs(b.getZ() - rm.z()) <= 1) room = rm;
            if (room == null) return;
            e.setCancelled(true);
            Player p = e.getPlayer();
            MobManager mm = JobRPG.get().mobs();
            MobManager.RegionDef reg = mm.regions.get(room.region());
            if (reg == null || reg.boss() == null) return;
            ActiveMob alive = ALIVE.get(room.region());
            if (alive != null && alive.entity.isValid() && !alive.entity.isDead()) { Fx.bar(p, "&c보스가 이미 깨어나 있어요!"); return; }
            ItemStack hand = p.getInventory().getItemInMainHand();
            String kr = keyRegion(hand);
            if (!room.region().equals(kr)) {
                p.sendMessage(C.t("&7[보스방] &f" + reg.name() + " &7의 &6봉인 열쇠&7가 필요해요. &8(이 지역 몬스터가 가끔 떨어뜨려요)"));
                return;
            }
            hand.setAmount(hand.getAmount() - 1);
            MobManager.MobDef boss = mm.mobs.get(reg.boss());
            Location c = b.getLocation().add(0.5, 1, 6.5);
            b.getWorld().strikeLightningEffect(b.getLocation().add(0.5, 1, 0.5));
            Fx.particle(c, Particle.EXPLOSION_EMITTER, 2, 1, 0);
            Fx.sound(c, Sound.ENTITY_WITHER_SPAWN, 1f, 0.8f);
            ActiveMob am = mm.spawn(boss, c, reg.max(), reg.id());
            if (am != null) ALIVE.put(room.region(), am);
            for (Player o : b.getWorld().getPlayers())
                if (o.getLocation().distanceSquared(c) < 100 * 100) o.showTitle(net.kyori.adventure.title.Title.title(C.t("&4&l☠ " + C.strip(boss.name())), C.t("&7봉인이 풀렸습니다!")));
            Bukkit.broadcast(C.t("&4&l[보스] &f" + p.getName() + " &7님이 " + boss.display() + " &7의 봉인을 풀었습니다! &8(" + C.strip(reg.name()) + " 보스방)"));
        }
    }
}
