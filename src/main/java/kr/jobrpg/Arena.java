package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * PvP
 *  - 투기장: 마을 동쪽 밖 원형 경기장. 안에 있는 두 사람은 서로 공격 가능
 *  - 결투: /결투 닉네임 → 상대가 /결투 수락. 어디서든 둘이서만 싸움
 *  - 어느 쪽이든 쓰러질 만큼 맞으면 죽지 않고 '패배' 처리 (아이템 안 떨어짐)
 */
public class Arena implements InventoryHolder {
    public static final int CX = 90, CZ = 35, R = 13;

    private static final Map<UUID, UUID> DUEL = new HashMap<>();
    private static final Map<UUID, UUID> DUEL_REQ = new HashMap<>();
    private static final Map<UUID, Long> DUEL_REQ_AT = new HashMap<>();

    public static Location center(World w) { return new Location(w, CX + 0.5, w.getHighestBlockYAt(CX, CZ) + 1, CZ + 0.5); }

    public static boolean inArena(Location l) {
        JobRPG pl = JobRPG.get();
        if (pl.mapWorld() == null || l.getWorld() != pl.mapWorld()) return false;
        double dx = l.getX() - (CX + 0.5), dz = l.getZ() - (CZ + 0.5);
        return dx * dx + dz * dz <= (R - 0.5) * (R - 0.5);
    }

    /** a 가 b 를 공격할 수 있나 */
    public static boolean allowed(Player a, Player b) {
        if (a == b) return false;
        if (Party.same(a, b)) return false;
        if (b.equals(Bukkit.getPlayer(DUEL.getOrDefault(a.getUniqueId(), new UUID(0, 0))))) return true;
        if (inArena(a.getLocation()) && inArena(b.getLocation())) return true;
        return JobRPG.get().pvp();
    }

    // ============================================================ 짓기
    public static void build(World w) {
        int y = w.getHighestBlockYAt(CX, CZ);
        for (int x = -R - 2; x <= R + 2; x++) for (int z = -R - 2; z <= R + 2; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > R + 1.5) continue;
            for (int dy = 1; dy <= 10; dy++) w.getBlockAt(CX + x, y + dy, CZ + z).setType(Material.AIR, false);
            for (int dy = -2; dy <= 0; dy++) w.getBlockAt(CX + x, y + dy, CZ + z).setType(Material.STONE, false);
            Material floor = d > R - 0.5 ? Material.POLISHED_BLACKSTONE_BRICKS : ((int) d % 4 == 0 ? Material.RED_SANDSTONE : Material.SMOOTH_SANDSTONE);
            w.getBlockAt(CX + x, y, CZ + z).setType(floor, false);
            if (d > R - 0.5 && d <= R + 1.5) {
                boolean gate = Math.abs(z) <= 1 && x < 0;
                if (!gate) { w.getBlockAt(CX + x, y + 1, CZ + z).setType(Material.POLISHED_BLACKSTONE_BRICK_WALL, false); }
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            int x = (int) Math.round(Math.cos(a) * (R + 1)), z = (int) Math.round(Math.sin(a) * (R + 1));
            for (int dy = 1; dy <= 3; dy++) w.getBlockAt(CX + x, y + dy, CZ + z).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
            w.getBlockAt(CX + x, y + 4, CZ + z).setType(Material.SOUL_LANTERN, false);
        }
        w.getBlockAt(CX, y, CZ).setType(Material.REDSTONE_BLOCK, false);
        Block b = w.getBlockAt(CX - R - 2, y + 1, CZ + 2);
        b.setType(Material.OAK_SIGN, false);
        if (b.getBlockData() instanceof Rotatable r) { r.setRotation(BlockFace.WEST); b.setBlockData(r, false); }
        if (b.getState() instanceof Sign s) {
            String[] t = {"&4&l투기장", "안에서는 PvP", "쓰러져도", "아이템 안 떨어짐"};
            for (int i = 0; i < 4; i++) s.getSide(Side.FRONT).line(i, C.t("&0" + t[i]));
            s.setWaxed(true); s.update(true, false);
        }
    }

    // ============================================================ 결투
    public static void duelCommand(Player p, String[] a) {
        if (a.length == 0) { p.sendMessage(C.t("&c/결투 닉네임 &7· &f/결투 수락 &7· &f/결투 거절")); return; }
        if (a[0].equals("수락")) {
            UUID from = DUEL_REQ.remove(p.getUniqueId());
            Long at = DUEL_REQ_AT.remove(p.getUniqueId());
            Player o = from == null ? null : Bukkit.getPlayer(from);
            if (o == null || at == null || System.currentTimeMillis() - at > 60000) { p.sendMessage(C.t("&c받은 결투 신청이 없어요")); return; }
            if (o.getLocation().distanceSquared(p.getLocation()) > 30 * 30 || o.getWorld() != p.getWorld()) { p.sendMessage(C.t("&c상대가 너무 멀리 있어요 (30칸 안)")); return; }
            DUEL.put(p.getUniqueId(), o.getUniqueId());
            DUEL.put(o.getUniqueId(), p.getUniqueId());
            for (Player x : List.of(p, o)) {
                x.showTitle(net.kyori.adventure.title.Title.title(C.t("&4&l결투 시작!"), C.t("&f" + p.getName() + " &7vs &f" + o.getName())));
                x.playSound(x.getLocation(), Sound.EVENT_RAID_HORN, 0.8f, 1.2f);
            }
            return;
        }
        if (a[0].equals("거절")) { DUEL_REQ.remove(p.getUniqueId()); p.sendMessage(C.t("&7결투를 거절했어요")); return; }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null || t == p) { p.sendMessage(C.t("&c접속 중인 다른 플레이어를 적어 주세요")); return; }
        if (DUEL.containsKey(p.getUniqueId()) || DUEL.containsKey(t.getUniqueId())) { p.sendMessage(C.t("&c이미 결투 중이에요")); return; }
        DUEL_REQ.put(t.getUniqueId(), p.getUniqueId());
        DUEL_REQ_AT.put(t.getUniqueId(), System.currentTimeMillis());
        p.sendMessage(C.t("&4[결투] &f" + t.getName() + " &7님에게 결투를 신청했어요"));
        t.sendMessage(C.t("&4[결투] &f" + p.getName() + " &7님이 결투를 신청했어요. &e/결투 수락 &7또는 &c/결투 거절 &8(60초)"));
    }

    private static void endDuel(Player loser) {
        UUID w = DUEL.remove(loser.getUniqueId());
        if (w != null) DUEL.remove(w);
        Player winner = w == null ? null : Bukkit.getPlayer(w);
        finish(loser, winner, "결투");
    }

    private static void finish(Player loser, Player winner, String what) {
        loser.setHealth(Fx.maxHp(loser));
        loser.setFireTicks(0);
        if (winner != null) {
            winner.setHealth(Fx.maxHp(winner));
            PlayerData wd = JobRPG.get().data(winner);
            wd.pvpWins++;
            winner.showTitle(net.kyori.adventure.title.Title.title(C.t("&6&l승리!"), C.t("&7" + what + " 승리 · 누적 " + wd.pvpWins + "승")));
            winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
        JobRPG.get().data(loser).pvpLosses++;
        loser.showTitle(net.kyori.adventure.title.Title.title(C.t("&c&l패배"), C.t("&7" + what)));
        Bukkit.broadcast(C.t("&4[" + what + "] &f" + (winner == null ? "?" : winner.getName()) + " &7님이 &f" + loser.getName() + " &7님을 이겼어요!"));
    }

    public static class Listen implements Listener {
        /** PvP 로 쓰러질 만큼 맞으면 죽지 않고 패배 처리 */
        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onLethal(EntityDamageEvent e) {
            if (!(e.getEntity() instanceof Player p) || e.getFinalDamage() < p.getHealth()) return;
            Player attacker = null;
            if (e instanceof org.bukkit.event.entity.EntityDamageByEntityEvent be) {
                if (be.getDamager() instanceof Player ap) attacker = ap;
                else if (be.getDamager() instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Player ap) attacker = ap;
            }
            boolean duel = DUEL.containsKey(p.getUniqueId());
            boolean arena = attacker != null && inArena(p.getLocation());
            if (!duel && !arena) return;
            e.setCancelled(true);
            if (duel) endDuel(p);
            else {
                finish(p, attacker, "투기장");
                Location out = center(p.getWorld()).add(-R - 4, 0, 0);
                out.setY(p.getWorld().getHighestBlockYAt(out.getBlockX(), out.getBlockZ()) + 1);
                p.teleport(out);
            }
        }

        @EventHandler
        public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
            if (DUEL.containsKey(e.getPlayer().getUniqueId())) endDuel(e.getPlayer());
        }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Arena g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            if (e.getRawSlot() == 11) { p.closeInventory(); Nav.set(p, center(p.getWorld()), "투기장"); }
        }
    }

    // ============================================================ 관리인 창
    private Inventory inv;

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Arena g = new Arena();
        g.inv = Bukkit.createInventory(g, 27, C.t("&8투기장 관리인"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));
        g.inv.setItem(11, C.item(Material.COMPASS, "&4&l투기장으로 가기", List.of("&7마을 동쪽 밖 원형 경기장", "&7안에 있는 사람끼리 PvP", "&7쓰러져도 아이템이 안 떨어져요", "", "&e클릭: 길찾기")));
        g.inv.setItem(13, C.item(Material.IRON_SWORD, "&c&l결투", List.of("&f/결투 닉네임 &7으로 신청", "&f/결투 수락 &7으로 받기", "&7어디서든 둘이서만 싸워요")));
        List<String> rank = new ArrayList<>();
        rank.add("&7내 전적: &a" + d.pvpWins + "승 &c" + d.pvpLosses + "패");
        g.inv.setItem(15, C.item(Material.GOLDEN_HELMET, "&6&lPvP 전적", rank));
        p.openInventory(g.inv);
    }
}
