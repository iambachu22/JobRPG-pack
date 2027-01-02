package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 길찾기: 목적지를 고르면 땅 위에 빛나는 길 표시 + 화면에 방향·거리 + 나침반이 그쪽을 가리킴.
 * /길찾기 또는 메뉴 → 위치·길찾기.
 */
public class Nav implements InventoryHolder {

    public static void set(Player p, Location to, String name) {
        PlayerData d = JobRPG.get().data(p);
        d.navLoc = to.clone();
        d.navName = C.strip(name);
        p.setCompassTarget(to);
        p.sendMessage(C.t("&b[길찾기] &f" + C.strip(name) + " &7까지 안내합니다. 땅 위 빛을 따라가세요 &8(/길찾기 에서 끄기)"));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.4f);
    }

    public static void clear(Player p, boolean msg) {
        PlayerData d = JobRPG.get().data(p);
        if (d.navLoc == null) return;
        d.navLoc = null;
        d.navName = null;
        if (msg) p.sendMessage(C.t("&7[길찾기] 안내를 껐습니다"));
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** HUD 글줄에 붙일 안내 (없으면 null) */
    public static String hudText(Player p, PlayerData d) {
        if (d.navLoc == null || d.navLoc.getWorld() != p.getWorld()) return null;
        Location l = p.getLocation();
        double dx = d.navLoc.getX() - l.getX(), dz = d.navLoc.getZ() - l.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double target = Math.toDegrees(Math.atan2(-dx, dz));           // 마크 yaw 기준 방향
        double rel = ((target - l.getYaw()) % 360 + 540) % 360 - 180;   // -180~180 (0 = 정면)
        int idx = (int) Math.round(((rel + 360) % 360) / 45.0) % 8;
        return "&b" + ARROWS[idx] + " &f" + d.navName + " &7" + (int) dist + "m";
    }

    /** 0.5초마다: 빛나는 길 + 도착 확인 */
    public static void tick(Player p, PlayerData d) {
        if (d.navLoc == null) return;
        if (d.navLoc.getWorld() != p.getWorld()) return;
        Location l = p.getLocation();
        Vector dir = d.navLoc.toVector().subtract(l.toVector()).setY(0);
        double dist = dir.length();
        if (dist < 5) {
            p.sendMessage(C.t("&b[길찾기] &a" + d.navName + " &a에 도착했어요!"));
            p.playSound(l, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
            clear(p, false);
            return;
        }
        dir.normalize();
        World w = p.getWorld();
        for (int i = 2; i <= Math.min(14, (int) dist); i += 2) {
            Location pt = l.clone().add(dir.clone().multiply(i));
            int y = w.getHighestBlockYAt(pt.getBlockX(), pt.getBlockZ());
            if (Math.abs(y - l.getY()) > 8) y = l.getBlockY() - 1;
            pt.setY(y + 1.15);
            float t = i / 14f;
            p.spawnParticle(Particle.DUST, pt, 2, 0.05, 0.02, 0.05, 0,
                    new Particle.DustOptions(Color.fromRGB((int) (90 + 100 * t), (int) (220 - 60 * t), 255), 1.3f));
        }
        // 목적지 빛기둥 (가까우면)
        if (dist < 48) {
            Location c = d.navLoc.clone();
            for (int k = 0; k < 10; k++) p.spawnParticle(Particle.END_ROD, c.clone().add(0, k * 0.8, 0), 1, 0.05, 0.05, 0.05, 0);
        }
    }

    // ============================================================ 목적지 목록
    public record Dest(String name, Material icon, Location loc, List<String> lore) {}

    public static List<Dest> destinations(Player p) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        World w = pl.mapWorld() != null ? pl.mapWorld() : p.getWorld();
        List<Dest> out = new ArrayList<>();
        int vy = MapGenerator.VILLAGE_Y + 1;
        // 지금 할 일
        Village.Main mq = Village.current(d);
        if (d.job == null && d.jobQuest != null) {
            Trainers.Trainer t = Trainers.ALL.get(d.jobQuest);
            if (t != null) out.add(new Dest("&e[입문 시험] " + t.name(), Material.ENCHANTED_BOOK, Trainers.location(w, t), List.of("&7진행 중인 직업 시험의 스승")));
        }
        if (mq != null) {
            Location ml = questTarget(p, d, mq, w);
            if (ml != null) out.add(new Dest("&6[메인] " + mq.title(), Material.WRITABLE_BOOK, ml, List.of("&7" + C.strip(Village.progress(p, d)))));
        }
        out.add(new Dest("&a시작 마을", Material.BELL, new Location(w, 0.5, vy, 7.5), List.of("&7분수 광장")));
        Location[] st = VillageBuilder.standSpots(w);
        out.add(new Dest("&6대장장이", Material.ANVIL, st[0], List.of("&7강화·장비·신화 제작")));
        out.add(new Dest("&b상인", Material.EMERALD, st[1], List.of("&7상점·판매·탈것·반복 의뢰")));
        out.add(new Dest("&e촌장", Material.GOLD_BLOCK, VillageBuilder.spot(w, "elder"), List.of("&7메인 퀘스트")));
        out.add(new Dest("&c던전 문지기", Material.CRYING_OBSIDIAN, VillageBuilder.spot(w, "dungeon"), List.of("&7던전 입장")));
        if (Wander.here() != null) out.add(new Dest("&d떠돌이 상인", Material.CHEST, Wander.here(), List.of("&7" + Wander.leftText())));
        // 직업 스승
        if (d.job == null) {
            for (Trainers.Trainer t : Trainers.ALL.values()) {
                Jobs.JobDef j = Jobs.get(t.line());
                out.add(new Dest("&e" + (j == null ? "" : j.name()) + " 스승 " + t.name(), Gui.jobIcon(j), Trainers.location(w, t),
                        List.of("&7찾아가서 입문 시험을 받으면 " + (j == null ? "" : j.name()) + "이(가) 될 수 있어요")));
            }
        } else {
            Jobs.JobDef r = Jobs.root(d.job);
            Trainers.Trainer t = r == null ? null : Trainers.ALL.get(r.line());
            if (t != null) out.add(new Dest("&e나의 스승 " + t.name(), Gui.jobIcon(r), Trainers.location(w, t), List.of("&7전직 상담")));
        }
        // 보스방
        for (BossRooms.Room rm : BossRooms.ROOMS.values()) {
            MobManager.RegionDef reg = pl.mobs().regions.get(rm.region());
            if (reg == null) continue;
            MobManager.MobDef boss = reg.boss() == null ? null : pl.mobs().mobs.get(reg.boss());
            out.add(new Dest("&4보스방 &f" + C.strip(reg.name()), Material.TRIAL_KEY, BossRooms.location(w, rm.region()),
                    List.of("&7보스: " + (boss == null ? "?" : boss.display()) + " &7Lv." + reg.max(), "&7봉인 열쇠를 들고 제단 우클릭")));
        }
        out.add(new Dest("&4투기장", Material.IRON_SWORD, Arena.center(w), List.of("&7PvP 경기장")));
        // 사냥터 입구
        for (MobManager.RegionDef reg : pl.mobs().regions.values()) {
            int[] e = pl.worldMap() == null ? null : pl.worldMap().entrance(reg.id());
            if (e == null) continue;
            int y = w.getHighestBlockYAt(e[0], e[1]) + 1;
            out.add(new Dest(reg.name() + " &7Lv." + reg.min() + "~" + reg.max(), Gui.regionIconOf(reg.id()), new Location(w, e[0] + 0.5, y, e[1] + 0.5),
                    List.of("&7사냥터 입구 (마을에서 가장 가까운 곳)")));
        }
        return out;
    }

    /** 메인 퀘스트 목적지: 보고할 NPC(조건 달성 시) 또는 사냥터 */
    private static Location questTarget(Player p, PlayerData d, Village.Main q, World w) {
        Location[] st = VillageBuilder.standSpots(w);
        Location npc = q.npc().equals("elder") ? VillageBuilder.spot(w, "elder") : q.npc().equals("blacksmith") ? st[0] : st[1];
        if (Village.ready(p, d) || q.kind() == Village.Kind.TALK) return npc;
        if (q.kind() == Village.Kind.JOB) return null;
        if (q.kind() == Village.Kind.BOSS && q.region() != null) return BossRooms.location(w, q.region());
        if (q.region() != null && JobRPG.get().worldMap() != null) {
            int[] e = JobRPG.get().worldMap().entrance(q.region());
            if (e != null) return new Location(w, e[0] + 0.5, w.getHighestBlockYAt(e[0], e[1]) + 1, e[1] + 0.5);
        }
        return null;
    }

    // ============================================================ 창
    private final Map<Integer, Dest> slots = new HashMap<>();
    private Inventory inv;

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Nav g = new Nav();
        g.inv = Bukkit.createInventory(g, 54, C.t("&8길찾기 — 어디로 갈까요?"));
        for (int i = 0; i < 54; i++) g.inv.setItem(i, C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));
        List<Dest> ds = destinations(p);
        int slot = 0;
        for (Dest de : ds) {
            if (slot >= 45) break;
            List<String> l = new ArrayList<>(de.lore());
            Location pl = p.getLocation();
            if (de.loc().getWorld() == pl.getWorld())
                l.add("&8거리 " + (int) Math.hypot(de.loc().getX() - pl.getX(), de.loc().getZ() - pl.getZ()) + "m · 좌표 " + de.loc().getBlockX() + ", " + de.loc().getBlockZ());
            l.add("&e클릭: 여기로 안내");
            g.inv.setItem(slot, C.item(de.icon(), de.name(), l));
            g.slots.put(slot, de);
            slot++;
        }
        g.inv.setItem(49, C.item(d.navLoc == null ? Material.COMPASS : Material.BARRIER, d.navLoc == null ? "&7안내 중인 곳 없음" : "&c안내 끄기 &7(" + d.navName + ")", List.of()));
        p.openInventory(g.inv);
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Nav g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            if (e.getRawSlot() == 49) { clear(p, true); p.closeInventory(); return; }
            Dest de = g.slots.get(e.getRawSlot());
            if (de == null) return;
            p.closeInventory();
            set(p, de.loc(), de.name());
        }
    }
}
