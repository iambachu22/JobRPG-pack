package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 직업 스승 10명. 시작 마을 밖 여기저기 캠프에 있고,
 * 찾아가서 입문 시험(퀘스트)을 통과해야 그 직업이 된다. 직업은 한 번 정하면 바꿀 수 없다.
 */
public class Trainers implements InventoryHolder {

    /** 스승: 직업 줄, 스승 이름, 캠프 x,z, 바닥 블록, 시험 설명, 목표 수, 최소 몹 레벨 */
    public record Trainer(String line, String name, int x, int z, Material floor, Villager.Profession prof,
                          String story, int target) {}

    public static final Map<String, Trainer> ALL = new LinkedHashMap<>();

    private static void add(String line, String name, int x, int z, Material floor, Villager.Profession prof, String story, int target) {
        ALL.put(line, new Trainer(line, name, x, z, floor, prof, story, target));
    }

    static {
        add("warrior", "투사 가르딘", 0, -190, Material.STONE_BRICKS, Villager.Profession.WEAPONSMITH,
                "\"전사는 맞으며 큰다. 몬스터 5마리를 망치질로 쓰러뜨리고 와라.\"", 5);
        add("swordsman", "검객 카이", 230, 45, Material.POLISHED_DEEPSLATE, Villager.Profession.WEAPONSMITH,
                "\"검은 거짓말을 하지 않는다. 몬스터 5마리를 베고 와라.\"", 5);
        add("lancer", "창술사 레온", 140, -150, Material.POLISHED_ANDESITE, Villager.Profession.FLETCHER,
                "\"창끝은 거리를 지배한다. 몬스터 5마리를 처치해 봐라.\"", 5);
        add("tank", "수호기사 브람", 210, -40, Material.COBBLESTONE, Villager.Profession.ARMORER,
                "\"방패는 동료를 위한 것. 몬스터 6마리를 버텨내며 쓰러뜨려라.\"", 6);
        add("assassin", "그림자 카엘", 175, 125, Material.DEEPSLATE_TILES, Villager.Profession.LEATHERWORKER,
                "\"소리 없이, 흔적 없이. 몬스터 5마리를 사냥하고 돌아와.\"", 5);
        add("vampire", "혈작 베라", 60, 220, Material.BLACKSTONE, Villager.Profession.CLERIC,
                "\"피는 힘이다... 몬스터 5마리의 피를 맛보고 와라.\"", 5);
        add("archer", "사냥꾼 핀", -70, 200, Material.SPRUCE_PLANKS, Villager.Profession.FLETCHER,
                "\"바람을 읽어라. 몬스터 5마리를 맞히고 와.\"", 5);
        add("sniper", "명사수 아이라", -200, 110, Material.DARK_OAK_PLANKS, Villager.Profession.CARTOGRAPHER,
                "\"한 발이면 충분하다. 몬스터 4마리를 저격하고 와라.\"", 4);
        add("mage", "마도사 엘린", -215, -50, Material.PURPUR_BLOCK, Villager.Profession.LIBRARIAN,
                "\"마력은 다루는 자를 시험한다. 몬스터 5마리를 마법으로 태워라.\"", 5);
        add("cleric", "사제 루시엘", -150, -160, Material.QUARTZ_BLOCK, Villager.Profession.CLERIC,
                "\"빛은 어둠을 물리친다. 몬스터 5마리를 정화하고 오거라.\"", 5);
        add("prayer", "수도승 무현", -60, -230, Material.SMOOTH_SANDSTONE, Villager.Profession.CLERIC,
                "\"기도는 마법이 아니다. 믿음으로 싸워라. 몬스터 5마리다.\"", 5);
    }

    private static NamespacedKey npcKey() { return new NamespacedKey(JobRPG.get(), "npc"); }

    public static Location location(World w, Trainer t) {
        int y = w.getHighestBlockYAt(t.x(), t.z());
        return new Location(w, t.x() + 0.5, y + 1, t.z() + 0.5);
    }

    // ============================================================ 캠프 짓기
    public static void buildAll(World w) {
        for (Trainer t : ALL.values()) build(w, t);
        JobRPG.get().getLogger().info("직업 스승 캠프 " + ALL.size() + "곳을 지었습니다");
    }

    private static void set(World w, int x, int y, int z, Material m) { w.getBlockAt(x, y, z).setType(m, false); }

    private static void build(World w, Trainer t) {
        int cx = t.x(), cz = t.z();
        int y = w.getHighestBlockYAt(cx, cz);
        // 바닥 9x9 + 위쪽 비우기
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            for (int dy = 1; dy <= 6; dy++) set(w, cx + dx, y + dy, cz + dz, Material.AIR);
            for (int dy = -3; dy <= 0; dy++) set(w, cx + dx, y + dy, cz + dz, dy == 0 ? t.floor() : Material.DIRT);
        }
        // 모서리 기둥 + 랜턴
        for (int[] c : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            set(w, cx + c[0], y + 1, cz + c[1], Material.SPRUCE_FENCE);
            set(w, cx + c[0], y + 2, cz + c[1], Material.SPRUCE_FENCE);
            set(w, cx + c[0], y + 3, cz + c[1], Material.LANTERN);
        }
        // 천막 지붕
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 1; dz++) set(w, cx + dx, y + 4, cz + dz - 1, Material.WHITE_WOOL);
        for (int[] c : new int[][]{{-2, -3}, {2, -3}, {-2, 0}, {2, 0}}) for (int dy = 1; dy <= 3; dy++) set(w, cx + c[0], y + dy, cz + c[1], Material.SPRUCE_FENCE);
        set(w, cx + 2, y + 1, cz + 2, Material.CAMPFIRE);
        set(w, cx - 2, y + 1, cz + 2, Material.BARREL);
        // 간판
        Block b = w.getBlockAt(cx, y + 1, cz + 3);
        b.setType(Material.OAK_SIGN, false);
        if (b.getBlockData() instanceof Rotatable r) { r.setRotation(BlockFace.SOUTH); b.setBlockData(r, false); }
        if (b.getState() instanceof Sign s) {
            Jobs.JobDef j = Jobs.get(t.line());
            String[] text = {"&6&l[직업 스승]", j == null ? t.line() : j.name(), t.name(), "우클릭"};
            for (int i = 0; i < 4; i++) s.getSide(Side.FRONT).line(i, C.t("&0" + text[i]));
            s.setWaxed(true);
            s.update(true, false);
        }
        // NPC
        Location l = new Location(w, cx + 0.5, y + 1, cz - 1 + 0.5);
        l.setYaw(0);
        for (var e : w.getNearbyEntities(l, 6, 6, 6)) if (Quests.npcType(e) != null) e.remove();
        Villager npc = w.spawn(l, Villager.class, v -> {
            v.getPersistentDataContainer().set(npcKey(), PersistentDataType.STRING, "trainer:" + t.line());
            v.setProfession(t.prof());
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            Jobs.JobDef j = Jobs.get(t.line());
            v.customName(C.t("&6&l" + (j == null ? "" : j.name()) + " 스승 &f" + t.name()));
            v.setCustomNameVisible(true);
        });
        Jobs.JobDef jj = Jobs.get(t.line());
        Quests.dress(npc, "trainer_" + t.line(), "&6&l" + (jj == null ? "" : jj.name()) + " 스승\n&f" + t.name());
    }

    // ============================================================ 시험
    public static void onKill(Player p, ActiveMob am) {
        PlayerData d = JobRPG.get().data(p);
        if (d.jobQuest == null || d.job != null) return;
        Trainer t = ALL.get(d.jobQuest);
        if (t == null || d.jobProg >= t.target()) return;
        d.jobProg++;
        if (d.jobProg >= t.target()) {
            p.sendMessage(C.t("&6[입문 시험] &a목표 달성! &f" + t.name() + " &a에게 돌아가세요 &7(/길찾기)"));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.7f);
            Nav.set(p, location(p.getWorld(), t), t.name());
        } else Fx.bar(p, "&6[입문 시험] &f" + d.jobProg + " / " + t.target());
    }

    /** 일지에 보일 입문 시험 아이콘 (없으면 null) */
    public static org.bukkit.inventory.ItemStack questIcon(PlayerData d) {
        Trainer t = d.jobQuest == null ? null : ALL.get(d.jobQuest);
        if (t == null) return null;
        Jobs.JobDef j = Jobs.get(t.line());
        boolean done = d.jobProg >= t.target();
        return C.item(done ? Material.ENCHANTED_BOOK : Material.BOOK, (done ? "&a" : "&e") + "[입문 시험] " + (j == null ? "" : j.name()),
                List.of("&7" + t.story(), "", "&f진행: " + Math.min(d.jobProg, t.target()) + " / " + t.target(),
                        done ? "&a스승 " + t.name() + "에게 돌아가세요" : "&7어디서든 몬스터를 잡으면 올라가요",
                        "&e좌클릭: 스승에게 길찾기", "&c우클릭: 시험 포기"));
    }

    // ============================================================ 창
    private final String line;
    private final Map<Integer, String> act = new java.util.HashMap<>();
    private Inventory inv;

    private Trainers(String line) { this.line = line; }

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p, String line) {
        Trainer t = ALL.get(line);
        if (t == null) return;
        PlayerData d = JobRPG.get().data(p);
        Jobs.JobDef j = Jobs.get(line);
        Trainers g = new Trainers(line);
        g.inv = Bukkit.createInventory(g, 27, C.t("&8" + (j == null ? "" : j.name()) + " 스승 " + t.name()));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, C.item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of()));
        List<String> info = new ArrayList<>(Gui.jobInfo(j));
        g.inv.setItem(11, C.item(Gui.jobIcon(j), "&6&l" + (j == null ? "" : j.name()), info));
        if (d.job != null) {
            Jobs.JobDef mine = Jobs.root(d.job);
            boolean same = mine != null && mine.line().equals(line);
            g.inv.setItem(15, C.item(same ? Material.NETHER_STAR : Material.BARRIER,
                    same ? "&a나의 스승" : "&c직업은 바꿀 수 없어요",
                    same ? List.of("&7\"잘 지내고 있나, 제자여.\"", "&e클릭: 전직 창") : List.of("&7이미 " + (mine == null ? "" : mine.name()) + "의 길을 걷고 있어요")));
            if (same) g.act.put(15, "advance");
        } else if (d.jobQuest == null) {
            g.inv.setItem(15, C.item(Material.WRITABLE_BOOK, "&e&l입문 시험 받기", List.of("&7" + t.story(), "",
                    "&f목표: 몬스터 " + t.target() + "마리 처치", "&f보상: &6" + (j == null ? "" : j.name()) + " 직업 + 직업 무기", "",
                    "&c※ 직업은 한 번 정하면 바꿀 수 없어요!")));
            g.act.put(15, "accept");
        } else if (d.jobQuest.equals(line)) {
            boolean done = d.jobProg >= t.target();
            if (done) {
                g.inv.setItem(15, C.item(Material.ENCHANTED_BOOK, "&a&l시험 통과! 클릭해서 " + (j == null ? "" : j.name()) + " 되기",
                        List.of("&c한 번 정하면 바꿀 수 없어요.", "&f정말 이 직업으로 할까요?", "&e클릭: 확정")));
                g.act.put(15, "finish");
            } else {
                g.inv.setItem(15, C.item(Material.BOOK, "&e입문 시험 진행 중", List.of("&f" + d.jobProg + " / " + t.target(), "", "&c우클릭: 시험 포기")));
                g.act.put(15, "abandon");
            }
        } else {
            Trainer other = ALL.get(d.jobQuest);
            g.inv.setItem(15, C.item(Material.PAPER, "&7다른 스승의 시험 중", List.of("&7지금 " + (other == null ? "?" : other.name()) + "의 시험을 보고 있어요",
                    "", "&c클릭: 그 시험을 포기하고 이 스승의 시험 받기")));
            g.act.put(15, "switch");
        }
        p.openInventory(g.inv);
    }

    /** 입문 시험용 무기: 시험 중에는 직업이 없어도 그 직업 무기를 쓸 수 있음 */
    public static void giveTrialWeapon(Player p) {
        PlayerData d = JobRPG.get().data(p);
        if (d.job != null || d.jobQuest == null) return;
        for (org.bukkit.inventory.ItemStack it : p.getInventory().getContents()) if (Items.canUse(p, it)) return;
        Items.WType t = Items.WType.ofLine(d.jobQuest);
        if (t == null) return;
        p.getInventory().addItem(Items.weapon(t, 0, 1)).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        if (t == Items.WType.BOW || t == Items.WType.SHORTBOW) p.getInventory().addItem(new org.bukkit.inventory.ItemStack(Material.ARROW));
        p.sendMessage(C.t("&6[입문 시험] &f수련용 " + t.label + "&f을(를) 받았어요! 손에 들고 싸우세요 &7(시험 중에는 받는 피해 40% 감소)"));
    }

    public static void abandon(Player p) {
        PlayerData d = JobRPG.get().data(p);
        if (d.jobQuest == null) return;
        p.sendMessage(C.t("&7[입문 시험 포기] 다른 스승을 찾아가 새 시험을 받을 수 있어요"));
        d.jobQuest = null;
        d.jobProg = 0;
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Trainers g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            String a = g.act.get(e.getRawSlot());
            if (a == null) return;
            PlayerData d = JobRPG.get().data(p);
            Trainer t = ALL.get(g.line);
            switch (a) {
                case "advance" -> Gui.openAdvance(p);
                case "accept", "switch" -> {
                    if (d.job != null) return;
                    d.jobQuest = g.line;
                    d.jobProg = 0;
                    giveTrialWeapon(p);
                    p.sendMessage(C.t("&6[입문 시험] &f" + t.name() + " &7" + t.story()));
                    p.sendMessage(C.t("&7몬스터 " + t.target() + "마리를 잡고 돌아오세요. 진행은 메뉴 → 퀘스트에서 볼 수 있어요"));
                    p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
                    open(p, g.line);
                }
                case "abandon" -> { if (e.isRightClick()) { abandon(p); p.closeInventory(); } else Fx.bar(p, "&7포기하려면 우클릭"); }
                case "finish" -> {
                    if (d.job != null || d.jobProg < t.target()) return;
                    p.closeInventory();
                    d.jobQuest = null;
                    d.jobProg = 0;
                    Nav.clear(p, false);
                    JobRPG.get().setJob(p, g.line);
                    Bukkit.broadcast(C.t("&6[직업] &f" + p.getName() + " &7님이 &e" + Jobs.get(g.line).name() + " &7의 길을 걷기 시작했습니다!"));
                }
                default -> {}
            }
        }
    }
}
