package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 떠돌이 상인: 30분마다 시작 마을 광장에 10분 동안 찾아와 귀한 무기·갑옷·재료를 판다.
 * 물건은 올 때마다 바뀜.
 */
public final class Wander {
    private Wander() {}

    public static final long EVERY_MS = 30 * 60 * 1000L, STAY_MS = 10 * 60 * 1000L;
    private static long nextAt = 0, leaveAt = 0;
    private static Entity npc;
    public static final List<Village.Ware> STOCK = new ArrayList<>();

    public static Location here() { return npc != null && npc.isValid() ? npc.getLocation() : null; }

    public static String leftText() {
        long now = System.currentTimeMillis();
        if (here() != null) return "떠나기까지 " + Math.max(1, (leaveAt - now) / 60000) + "분";
        return "다음 방문까지 " + Math.max(1, (nextAt - now) / 60000) + "분";
    }

    public static void start(JobRPG pl) {
        nextAt = System.currentTimeMillis() + EVERY_MS;
        Bukkit.getScheduler().runTaskTimer(pl, Wander::tick, 200, 200);
    }

    private static void tick() {
        long now = System.currentTimeMillis();
        if (npc != null) {
            if (!npc.isValid() || now >= leaveAt) leave();
            else {
                long min = Math.max(1, (leaveAt - now) / 60000);
                for (Entity e : npc.getNearbyEntities(1, 3, 1))
                    if (e instanceof org.bukkit.entity.TextDisplay td) td.text(C.t("&d&l떠돌이 상인\n&7(" + min + "분 남음)"));
                if (leaveAt - now < 61_000 && leaveAt - now > 50_000)
                    Bukkit.broadcast(C.t("&d[떠돌이 상인] &7곧 떠납니다! (1분)"));
            }
        } else if (now >= nextAt) arrive();
    }

    public static void arrive() {
        JobRPG pl = JobRPG.get();
        World w = pl.mapWorld();
        if (w == null) return;
        if (npc != null) leave();
        restock();
        Location l = new Location(w, 0.5, MapGenerator.VILLAGE_Y + 1, 13.5);
        l.setYaw(180);
        WanderingTrader wt = w.spawn(l, WanderingTrader.class, t -> {
            t.getPersistentDataContainer().set(new NamespacedKey(pl, "npc"), PersistentDataType.STRING, "wander");
            t.setAI(false);
            t.setInvulnerable(true);
            t.setSilent(true);
            t.setPersistent(false);
            t.setDespawnDelay(0);
            t.customName(C.t("&d&l떠돌이 상인"));
            t.setCustomNameVisible(true);
        });
        npc = wt;
        Quests.dress(wt, "wander", "&d&l떠돌이 상인\n&7(10분 동안)");
        leaveAt = System.currentTimeMillis() + STAY_MS;
        nextAt = System.currentTimeMillis() + EVERY_MS;
        Bukkit.broadcast(C.t("&d&l[떠돌이 상인] &f시작 마을 광장에 떠돌이 상인이 왔어요! &7(10분 동안 · /길찾기)"));
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.ENTITY_WANDERING_TRADER_YES, 1f, 1f);
    }

    public static void leave() {
        if (npc != null && npc.isValid()) { Quests.removeNpcNear(npc.getLocation(), 3); npc.remove(); }
        if (npc != null) Bukkit.broadcast(C.t("&d[떠돌이 상인] &7떠돌이 상인이 떠났어요. 다음에 또 만나요 (30분 뒤)"));
        npc = null;
    }

    private static void restock() {
        STOCK.clear();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Items.WType[] types = Items.WType.values();
        // 무기 5개 (고급~영웅, 가끔 전설)
        for (int i = 0; i < 5; i++) {
            int g = r.nextDouble() < 0.06 ? 4 : r.nextDouble() < 0.3 ? 3 : r.nextDouble() < 0.6 ? 2 : 1;
            int lv = 5 + r.nextInt(40);
            int[] price = {0, 500, 2500, 9000, 40000};
            STOCK.add(new Village.Ware(Items.weapon(types[r.nextInt(types.length)], g, lv), (int) (price[g] * (1 + lv * 0.03))));
        }
        // 갑옷 4개
        for (int i = 0; i < 4; i++) {
            int g = r.nextDouble() < 0.05 ? 4 : r.nextDouble() < 0.3 ? 3 : r.nextDouble() < 0.6 ? 2 : 1;
            int lv = 5 + r.nextInt(40);
            int[] price = {0, 300, 1500, 6000, 25000};
            STOCK.add(new Village.Ware(Items.armor(Items.Slot.values()[r.nextInt(4)], g, lv), (int) (price[g] * (1 + lv * 0.03))));
        }
        // 재료·물약
        STOCK.add(new Village.Ware(Items.stone(2, 1), 1200));
        if (r.nextBoolean()) STOCK.add(new Village.Ware(Items.stone(3, 1), 9000));
        STOCK.add(new Village.Ware(Village.potion(true, 5), 120));
        STOCK.add(new Village.Ware(Village.potion(false, 5), 120));
        // 던전 열쇠 (조금 싸게) + 가끔 봉인 열쇠
        int kt = r.nextInt(Dungeons.ALL.size());
        STOCK.add(new Village.Ware(Dungeons.keyItem(kt), (int) (Dungeons.ALL.get(kt).keyGold() * 0.8)));
        if (r.nextDouble() < 0.5) {
            java.util.List<String> regs = new java.util.ArrayList<>(BossRooms.ROOMS.keySet());
            STOCK.add(new Village.Ware(BossRooms.keyItem(regs.get(r.nextInt(regs.size()))), 6000 + r.nextInt(6000)));
        }
    }

    public static boolean isWander(Entity e) { return "wander".equals(Quests.npcType(e)); }

    /** 재시작 등으로 남은 떠돌이 상인 정리 */
    public static void cleanup(Entity e) {
        if (isWander(e) && e != npc) e.remove();
    }

    public static ItemStack[] none() { return new ItemStack[0]; }
}
