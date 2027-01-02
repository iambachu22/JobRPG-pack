package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 던전 3종. 마을 던전 문지기에게 열쇠를 내면 파티 전체(10칸 안)가 던전으로 이동.
 * 웨이브 3번 → 보스 → 보상 후 마을로. 죽을 만큼 맞으면 죽지 않고 탈락(마을로).
 * 열쇠: 상인·떠돌이 상인에게서 사거나 몬스터가 아주 가끔 떨어뜨림.
 */
public class Dungeons implements InventoryHolder {

    public record Def(String id, String name, int level, int minLevel, String[] mobs, String boss, int keyGold,
                      int x, int y, int z, Material floor, Material wall, Material light, long gold, int souls) {}

    public static final List<Def> ALL = List.of(
            new Def("goblin", "&a고블린 소굴", 15, 10, new String[]{"goblin_scout", "field_bandit", "moss_wolf"}, "goblin_chief", 1200,
                    -1300, 230, -1300, Material.MOSSY_COBBLESTONE, Material.COBBLESTONE_WALL, Material.LANTERN, 1300, 2),
            new Def("tomb", "&6파라오의 무덤", 40, 30, new String[]{"mummy_warrior", "sand_scorpion", "desert_nomad"}, "sand_pharaoh", 6000,
                    -1300, 230, -1200, Material.CUT_SANDSTONE, Material.SANDSTONE_WALL, Material.SOUL_LANTERN, 5000, 5),
            new Def("abyss", "&5심연의 균열", 75, 60, new String[]{"shadow_knight", "void_wraith", "abyss_spider"}, "abyss_watcher", 22000,
                    -1300, 230, -1100, Material.DEEPSLATE_TILES, Material.DEEPSLATE_TILE_WALL, Material.SOUL_LANTERN, 16000, 13));

    private static final String[] TIER = {"&a초급", "&6중급", "&5상급"};
    private static final int HALF = 14;

    private static final class Run {
        Def def;
        final Set<UUID> players = new HashSet<>();
        final List<ActiveMob> mobs = new ArrayList<>();
        int wave = 0;          // 1~3 웨이브, 4 = 보스
        boolean done;
        long startedAt;
    }

    private static final Run[] RUNS = new Run[3];

    private static NamespacedKey key() { return new NamespacedKey(JobRPG.get(), "dungeonkey"); }

    public static ItemStack keyItem(int tier) {
        Def d = ALL.get(tier);
        ItemStack it = new ItemStack(Material.OMINOUS_TRIAL_KEY);
        ItemMeta m = it.getItemMeta();
        m.displayName(C.t(TIER[tier] + " 던전 열쇠 &7- " + d.name()));
        m.lore(List.of(C.t("&7마을 &c던전 문지기&7에게 가져가세요"), C.t("&7권장 Lv." + d.minLevel() + " 이상 · 파티 가능")));
        m.getPersistentDataContainer().set(key(), PersistentDataType.INTEGER, tier);
        it.setItemMeta(m);
        return it;
    }

    public static int keyTier(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return -1;
        Integer t = it.getItemMeta().getPersistentDataContainer().get(key(), PersistentDataType.INTEGER);
        return t == null ? -1 : t;
    }

    public static boolean inDungeon(Location l) {
        for (Def d : ALL) {
            if (Math.abs(l.getX() - d.x()) <= HALF + 6 && Math.abs(l.getZ() - d.z()) <= HALF + 6 && Math.abs(l.getY() - d.y()) < 30) return true;
        }
        return false;
    }

    // ============================================================ 짓기 (하늘 위 경기장)
    public static void buildAll(World w) {
        for (Def d : ALL) build(w, d);
        JobRPG.get().getLogger().info("던전 " + ALL.size() + "곳을 지었습니다");
    }

    private static void build(World w, Def d) {
        for (int x = -HALF - 1; x <= HALF + 1; x++) for (int z = -HALF - 1; z <= HALF + 1; z++) {
            boolean edge = Math.abs(x) == HALF + 1 || Math.abs(z) == HALF + 1;
            w.getBlockAt(d.x() + x, d.y() - 1, d.z() + z).setType(Material.BEDROCK, false);
            w.getBlockAt(d.x() + x, d.y(), d.z() + z).setType((x + z) % 4 == 0 ? d.wall() == Material.COBBLESTONE_WALL ? Material.COBBLESTONE : d.floor() : d.floor(), false);
            for (int dy = 1; dy <= 8; dy++) {
                Material m = Material.AIR;
                if (edge) m = dy <= 6 ? Material.POLISHED_BLACKSTONE_BRICKS : Material.BARRIER;
                w.getBlockAt(d.x() + x, d.y() + dy, d.z() + z).setType(m, false);
            }
            w.getBlockAt(d.x() + x, d.y() + 9, d.z() + z).setType(Material.BARRIER, false);
        }
        for (int[] c : new int[][]{{-10, -10}, {10, -10}, {-10, 10}, {10, 10}, {0, -12}, {0, 12}, {-12, 0}, {12, 0}}) {
            for (int dy = 1; dy <= 4; dy++) w.getBlockAt(d.x() + c[0], d.y() + dy, d.z() + c[1]).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
            w.getBlockAt(d.x() + c[0], d.y() + 5, d.z() + c[1]).setType(d.light(), false);
        }
    }

    // ============================================================ 입장
    public static void enter(Player leader, int tier) {
        Def d = ALL.get(tier);
        if (RUNS[tier] != null && !RUNS[tier].done) { leader.sendMessage(C.t("&c다른 파티가 " + C.strip(d.name()) + "에 들어가 있어요. 잠시 뒤에 다시 와 주세요")); return; }
        Party.P party = Party.of(leader);
        if (party != null && !party.leader.equals(leader.getUniqueId())) { leader.sendMessage(C.t("&c파티장만 던전을 열 수 있어요")); return; }
        ItemStack keyStack = null;
        for (ItemStack it : leader.getInventory().getContents()) if (keyTier(it) == tier) { keyStack = it; break; }
        if (keyStack == null) { leader.sendMessage(C.t("&c" + TIER[tier] + " 던전 열쇠&c가 필요해요 &7(상인·떠돌이 상인·몬스터 드롭)")); return; }
        keyStack.setAmount(keyStack.getAmount() - 1);
        Run run = new Run();
        run.def = d;
        run.startedAt = System.currentTimeMillis();
        World w = JobRPG.get().mapWorld();
        Location in = new Location(w, d.x() + 0.5, d.y() + 1, d.z() - HALF + 2.5, 0, 0);
        for (Player p : Party.near(leader, 10)) {
            run.players.add(p.getUniqueId());
            Mounts.dismiss(p);
            p.teleport(in);
            p.showTitle(net.kyori.adventure.title.Title.title(C.t(d.name()), C.t("&7" + TIER[tier] + " 던전 · 웨이브 3번 + 보스")));
            p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.2f);
        }
        RUNS[tier] = run;
        Fx.later(80, () -> nextWave(tier));
    }

    private static List<Player> players(Run run) {
        List<Player> out = new ArrayList<>();
        for (UUID u : run.players) { Player p = Bukkit.getPlayer(u); if (p != null && inDungeon(p.getLocation())) out.add(p); }
        return out;
    }

    private static void nextWave(int tier) {
        Run run = RUNS[tier];
        if (run == null || run.done) return;
        List<Player> ps = players(run);
        if (ps.isEmpty()) { end(tier, false); return; }
        run.wave++;
        MobManager mm = JobRPG.get().mobs();
        World w = JobRPG.get().mapWorld();
        Def d = run.def;
        if (run.wave <= 3) {
            int n = 3 + run.wave + ps.size() * 2;
            for (Player p : ps) p.showTitle(net.kyori.adventure.title.Title.title(C.t("&c웨이브 " + run.wave + " / 3"), C.t("&7몬스터 " + n + "마리")));
            for (int i = 0; i < n; i++) {
                MobManager.MobDef md = mm.mobs.get(d.mobs()[ThreadLocalRandom.current().nextInt(d.mobs().length)]);
                if (md == null) continue;
                Location l = new Location(w, d.x() + ThreadLocalRandom.current().nextInt(-10, 11) + 0.5, d.y() + 1, d.z() + ThreadLocalRandom.current().nextInt(0, 11) + 0.5);
                ActiveMob am = mm.spawn(md, l, d.level() + run.wave, "dungeon");
                if (am != null) run.mobs.add(am);
            }
        } else if (run.wave == 4) {
            MobManager.MobDef b = mm.mobs.get(d.boss());
            for (Player p : ps) p.showTitle(net.kyori.adventure.title.Title.title(C.t("&4&l보스 등장!"), C.t(b == null ? "" : b.display())));
            if (b != null) {
                ActiveMob am = mm.spawn(b, new Location(w, d.x() + 0.5, d.y() + 1, d.z() + 6.5), d.level() + 5, "dungeon");
                if (am != null) run.mobs.add(am);
            }
        }
    }

    /** 1초마다: 웨이브가 끝났나 확인 */
    public static void tick() {
        for (int t = 0; t < RUNS.length; t++) {
            Run run = RUNS[t];
            if (run == null || run.done) continue;
            if (players(run).isEmpty() && System.currentTimeMillis() - run.startedAt > 5000) { end(t, false); continue; }
            run.mobs.removeIf(am -> !am.entity.isValid() || am.entity.isDead());
            if (run.wave >= 1 && run.mobs.isEmpty()) {
                if (run.wave >= 4) end(t, true);
                else waitNext(run);
            }
        }
    }

    private static final Set<Run> WAITING = new HashSet<>();

    private static void waitNext(Run run) {
        if (!WAITING.add(run)) return;
        for (Player p : players(run)) Fx.bar(p, "&a웨이브 클리어! &73초 뒤 다음 웨이브");
        int tier = ALL.indexOf(run.def);
        Fx.later(60, () -> { WAITING.remove(run); nextWave(tier); });
    }

    private static void end(int tier, boolean win) {
        Run run = RUNS[tier];
        if (run == null || run.done) return;
        run.done = true;
        for (ActiveMob am : run.mobs) if (am != null) JobRPG.get().mobs().remove(am, true);
        Def d = run.def;
        for (Player p : players(run)) {
            if (win) {
                PlayerData pd = JobRPG.get().data(p);
                pd.gold += d.gold();
                pd.dungeonClears++;
                pd.souls += d.souls();
                JobRPG.get().giveXp(p, d.level() * 40);
                for (ItemStack it : Items.rollDrops(d.level() + 2, true, null)) p.getInventory().addItem(it).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
                p.showTitle(net.kyori.adventure.title.Title.title(C.t("&6&l던전 클리어!"), C.t("&6+" + d.gold() + "G &d+" + d.souls() + " 영혼석 &7+ 장비")));
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            } else p.sendMessage(C.t("&c[던전] 실패했어요"));
            Fx.later(win ? 100 : 20, () -> { if (p.isOnline() && inDungeon(p.getLocation())) p.teleport(villageSpot()); });
        }
        if (win) Bukkit.broadcast(C.t("&6[던전] &f" + d.name() + " &7을(를) 파티가 클리어했어요!"));
        Fx.later(120, () -> { if (RUNS[tier] == run) RUNS[tier] = null; });
    }

    private static Location villageSpot() {
        World w = JobRPG.get().mapWorld();
        Location l = VillageBuilder.spot(w, "dungeon");
        return l == null ? w.getSpawnLocation() : l.clone().add(2, 0, 0);
    }

    // ============================================================ 문지기 창
    private Inventory inv;

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p) {
        PlayerData pd = JobRPG.get().data(p);
        Dungeons g = new Dungeons();
        g.inv = Bukkit.createInventory(g, 27, C.t("&8던전 문지기"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));
        Material[] ic = {Material.MOSSY_COBBLESTONE, Material.CHISELED_SANDSTONE, Material.SCULK};
        for (int i = 0; i < ALL.size(); i++) {
            Def d = ALL.get(i);
            int have = 0;
            for (ItemStack it : p.getInventory().getContents()) if (keyTier(it) == i) have += it.getAmount();
            boolean busy = RUNS[i] != null && !RUNS[i].done;
            MobManager.MobDef b = JobRPG.get().mobs().mobs.get(d.boss());
            List<String> l = new ArrayList<>(List.of("&7" + TIER[i] + " 던전 · 권장 Lv." + d.minLevel() + " 이상 (몬스터 Lv." + d.level() + ")",
                    "&7웨이브 3번 + 보스 " + (b == null ? "" : b.display()), "&7보상: &6" + d.gold() + "G &d영혼석 " + d.souls() + " &7+ 장비 + 경험치", "",
                    "&f가진 열쇠: " + (have > 0 ? "&a" + have + "개" : "&c없음 &8(상인에게서 " + d.keyGold() + "G)"),
                    busy ? "&c다른 파티가 진행 중" : have > 0 ? "&e클릭: 입장 (10칸 안 파티원 함께)" : "&8열쇠가 있어야 들어가요"));
            if (pd.level < d.minLevel()) l.add("&c※ 아직 레벨이 낮아요 (위험)");
            g.inv.setItem(11 + i * 2, C.item(ic[i], d.name(), l));
        }
        p.openInventory(g.inv);
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Dungeons g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            int s = e.getRawSlot();
            if (s == 11 || s == 13 || s == 15) { p.closeInventory(); enter(p, (s - 11) / 2); }
        }

        /** 던전에서 쓰러질 만큼 맞으면 탈락 (죽지 않음) */
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onLethal(EntityDamageEvent e) {
            if (!(e.getEntity() instanceof Player p) || e.getFinalDamage() < p.getHealth()) return;
            if (!inDungeon(p.getLocation())) return;
            e.setCancelled(true);
            p.setHealth(Fx.maxHp(p));
            p.setFireTicks(0);
            p.teleport(villageSpot());
            p.sendMessage(C.t("&c[던전] 쓰러져서 마을로 돌아왔어요"));
            Fx.particle(p.getLocation().add(0, 1, 0), Particle.POOF, 20, 0.5, 0.05);
        }
    }
}
