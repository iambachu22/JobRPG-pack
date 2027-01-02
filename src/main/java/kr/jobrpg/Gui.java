package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 직업 선택 / 전직 / 스탯 창 */
public class Gui implements InventoryHolder {
    public enum Type { JOB, ADVANCE, STAT, MAIN, SKILLS, REGIONS, SETTINGS, ENHANCE, QUEST, JOURNAL }

    /** 스킬 창에서 고른 스킬 (키 칸에 넣기 전) */
    private static final Map<java.util.UUID, String> SELECT = new HashMap<>();
    public String npc;

    public final Type type;
    public final Map<Integer, String> slots = new HashMap<>();
    private Inventory inv;

    private Gui(Type type) { this.type = type; }

    @Override
    public Inventory getInventory() { return inv; }

    private static ItemStack filler() {
        return C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
    }

    public static List<String> jobInfo(Jobs.JobDef j) { return j == null ? new ArrayList<>() : jobLore(j); }
    public static Material jobIcon(Jobs.JobDef j) { return j == null ? Material.BOOK : icon(j); }
    public static Material regionIconOf(String id) { return regionIcon(id); }

    private static List<String> jobLore(Jobs.JobDef j) {
        List<String> l = new ArrayList<>();
        l.add("&8" + Jobs.tierName(j.tier()) + " 직업 · 피해 종류: " + j.type().color + j.type().label);
        for (String part : wrap(j.desc(), 26)) l.add("&7" + part);
        l.add("");
        StringBuilder b = new StringBuilder("&f보너스: ");
        for (Stat s : Stat.values()) if (j.bonus(s) != 0) b.append(s.color).append(s.label).append(" +").append(C.num(j.bonus(s))).append(s.unit()).append(" ");
        l.add(b.toString());
        Skills.Skill sk = Skills.get(j.id());
        if (sk != null) {
            l.add("");
            l.add("&a스킬 &f" + sk.name() + " &8(" + (j.tier() == 1 ? "Lv.1" : j.tier() == 2 ? "Lv.40" : "Lv.70") + "에 자동 습득 · 재사용 " + sk.cooldown() + "초)");
            for (String part : wrap(sk.desc(), 28)) l.add("&7" + part);
        }
        return l;
    }

    static List<String> wrap(String s, int w) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : s.split(" ")) {
            if (cur.length() + word.length() > w && cur.length() > 0) { out.add(cur.toString()); cur = new StringBuilder(); }
            if (cur.length() > 0) cur.append(' ');
            cur.append(word);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    private static Material icon(Jobs.JobDef j) {
        return switch (j.line()) {
            case "cleric" -> Material.BLAZE_ROD;
            case "lancer" -> Material.TRIDENT;
            case "vampire" -> Material.REDSTONE;
            case "tank" -> Material.SHIELD;
            case "warrior" -> Material.MACE;
            case "swordsman" -> Material.DIAMOND_SWORD;
            case "assassin" -> Material.IRON_SWORD;
            case "archer" -> Material.BOW;
            case "sniper" -> Material.CROSSBOW;
            case "mage" -> Material.BLAZE_POWDER;
            default -> Material.BOOK;
        };
    }

    // ------------------------------------------------------------ 직업 선택
    public static void openJob(Player p) {
        Gui g = new Gui(Type.JOB);
        g.inv = Bukkit.createInventory(g, 36, C.t("&8직업 스승 찾아가기 (한 번 정하면 못 바꿔요)"));
        for (int i = 0; i < 36; i++) g.inv.setItem(i, filler());
        int[] pos = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};
        List<Jobs.JobDef> roots = Jobs.roots();
        for (int i = 0; i < roots.size() && i < pos.length; i++) {
            Jobs.JobDef j = roots.get(i);
            List<String> lore = jobLore(j);
            lore.add("");
            Trainers.Trainer tr = Trainers.ALL.get(j.line());
            if (tr != null) {
                lore.add("&6스승: &f" + tr.name() + " &7(좌표 " + tr.x() + ", " + tr.z() + ")");
                lore.add("&7스승을 찾아가 입문 시험을 통과하면 이 직업이 돼요");
            }
            lore.add("&e클릭: 스승에게 길찾기");
            g.inv.setItem(pos[i], C.item(icon(j), "&6&l" + j.name(), lore));
            g.slots.put(pos[i], j.id());
        }
        p.openInventory(g.inv);
    }

    // ------------------------------------------------------------ 전직
    public static void openAdvance(Player p) {
        PlayerData d = JobRPG.get().data(p);
        int t = Jobs.tier(d);
        if (t == 0) { openJob(p); return; }
        if (t >= 3) { p.sendMessage(C.t("&7이미 3차 전직을 마쳤습니다.")); return; }
        int need = t == 1 ? Jobs.TIER2_LEVEL : Jobs.TIER3_LEVEL;
        if (d.level < need) { p.sendMessage(C.t("&c" + Jobs.tierName(t + 1) + " 전직은 Lv." + need + "부터 가능합니다. &7(현재 Lv." + d.level + ")")); return; }
        List<Jobs.JobDef> ch = Jobs.children(d.job);
        Gui g = new Gui(Type.ADVANCE);
        g.inv = Bukkit.createInventory(g, 27, C.t("&8" + Jobs.tierName(t + 1) + " 전직 - 둘 중 하나!"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, filler());
        int[] pos = {11, 15};
        for (int i = 0; i < ch.size() && i < 2; i++) {
            Jobs.JobDef j = ch.get(i);
            List<String> lore = jobLore(j);
            if (j.tier() == 2) {
                lore.add("");
                lore.add("&8이어지는 3차 직업:");
                for (Jobs.JobDef c3 : Jobs.children(j.id())) lore.add("&8 - " + c3.name());
            }
            lore.add("");
            lore.add("&c한 번 고르면 되돌릴 수 없습니다");
            lore.add("&e클릭해서 전직");
            g.inv.setItem(pos[i], C.item(i == 0 ? Material.ORANGE_BANNER : Material.LIGHT_BLUE_BANNER, "&6&l" + j.name(), lore));
            g.slots.put(pos[i], j.id());
        }
        g.inv.setItem(13, C.item(Material.NETHER_STAR, "&e현재: " + Jobs.get(d.job).name(), List.of("&7왼쪽 또는 오른쪽 중 하나를 고르세요")));
        p.openInventory(g.inv);
    }

    // ------------------------------------------------------------ 스탯
    public static void openStat(Player p) {
        Gui g = new Gui(Type.STAT);
        g.inv = Bukkit.createInventory(g, 27, C.t("&8스탯 분배"));
        fillStat(p, g);
        p.openInventory(g.inv);
    }

    private static void fillStat(Player p, Gui g) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        for (int i = 0; i < 27; i++) g.inv.setItem(i, filler());
        g.put(22, back(), "back");
        Jobs.JobDef j = Jobs.get(d.job);
        g.inv.setItem(4, C.item(Material.NETHER_STAR, "&6남은 포인트: &e" + d.points, List.of(
                "&7Lv." + d.level + " " + (j == null ? "무직" : j.name()),
                "&7경험치 " + C.num(d.xp) + " / " + C.num(PlayerData.xpNeed(d.level)),
                "", "&f좌클릭 +1  ·  쉬프트+클릭 +10")));
        int slot = 10;
        for (Stat s : Stat.values()) {
            List<String> lore = new ArrayList<>();
            lore.add("&7" + s.desc);
            lore.add("");
            lore.add("&f현재: " + s.color + C.num(pl.stat(p, s)) + s.unit());
            double eqv = pl.stat(p, s) - pl.stat(d, s);
            if (Math.abs(eqv) > 0.05) lore.add("&8(장비 +" + C.num(eqv) + s.unit() + " 포함)");
            lore.add("&8투자 " + d.alloc[s.ordinal()] + "포인트 (1포인트당 +" + C.num(s.perPoint) + s.unit() + ")");
            if (s == Stat.AP && j != null && j.type() != DmgType.MAGIC && !"vampire".equals(j.line()))
                lore.add("&c※ 지금 직업의 스킬은 주문력을 쓰지 않습니다");
            if (s == Stat.AD && j != null && j.type() == DmgType.MAGIC)
                lore.add("&8※ 스킬은 주문력. 물리피해는 무기로 때릴 때만");
            if (s == Stat.REGEN && j != null && "prayer".equals(j.line()))
                lore.add("&e※ 기도술사: 체력재생이 기도 위력을 올려줍니다");
            g.inv.setItem(slot, C.item(s.icon, s.color + "&l" + s.label, lore));
            g.slots.put(slot, s.name());
            slot++;
        }
        int rc = Village.statResetCost(d);
        g.put(18, C.item(Material.HEART_OF_THE_SEA, "&d&l스탯 초기화", List.of("&7투자한 포인트를 전부 돌려받아요",
                "&7비용: " + (rc == 0 ? "&a무료 (첫 번째)" : "&6" + rc + "G"), "", "&e클릭 두 번: 초기화", "&8/스탯 초기화 로도 할 수 있어요")), "reset");
        if (j != null && "prayer".equals(j.line())) {
            g.inv.setItem(26, C.item(Material.BELL, "&e기도 위력: " + C.num(Fx.pw(p)), List.of("&7= 10 + 레벨x1.5 + 체력재생x4", "&7주문력·물리피해와 관계없음")));
        }
    }


    // ------------------------------------------------------------ 메인 메뉴
    private void put(int slot, ItemStack it, String action) {
        inv.setItem(slot, it);
        slots.put(slot, action);
    }

    private static ItemStack back() { return C.item(Material.ARROW, "&f← 메인 메뉴로", List.of()); }

    /** 그림 메뉴 (리소스팩) */
    public static void openMain(Player p) { Menu.open(p, 0); }

    /** 예전 글자 메뉴 */
    public static void openClassicMain(Player p) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        Jobs.JobDef j = Jobs.get(d.job);
        Gui g = new Gui(Type.MAIN);
        g.inv = Bukkit.createInventory(g, 45, C.t("&8✦ RPG 메뉴 ✦"));
        for (int i = 0; i < 45; i++) g.inv.setItem(i, filler());

        // 내 정보 (플레이어 머리)
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(p);
        head.setItemMeta(sm);
        List<String> info = new ArrayList<>();
        StringBuilder path = new StringBuilder();
        for (Jobs.JobDef c : Jobs.chain(d.job)) path.append(path.length() == 0 ? "&e" : " &7→ &e").append(c.name());
        info.add("&f직업: " + (path.length() == 0 ? "&8없음" : path.toString()));
        info.add("&fLv." + d.level + " &7(" + C.num(d.xp) + " / " + C.num(PlayerData.xpNeed(d.level)) + ")");
        info.add("&6골드 " + d.gold + "G &7· &9마나 " + (int) d.mana + "/" + (int) pl.stat(p, Stat.MP));
        info.add("");
        for (Stat s : Stat.values()) info.add(s.color + s.label + " &f" + C.num(pl.stat(p, s)) + s.unit());
        if (j != null && "prayer".equals(j.line())) info.add("&e신앙심 &f" + (int) d.faith + "/100 &7· 기도 위력 " + C.num(Fx.pw(p)));
        MobManager.RegionDef reg = pl.mobs().regionAt(p.getLocation());
        info.add("");
        info.add("&f현재 지역: " + (reg == null ? "&8-" : reg.name() + " &7(Lv." + reg.min() + "~" + reg.max() + ")"));
        ItemStack hi = head.clone();
        var hm = hi.getItemMeta();
        hm.displayName(C.t("&6&l" + p.getName()));
        List<net.kyori.adventure.text.Component> hl = new ArrayList<>();
        for (String x : info) hl.add(C.t(x));
        hm.lore(hl);
        hi.setItemMeta(hm);
        g.put(4, hi, "info");

        // 직업 / 전직
        if (j == null) {
            g.put(20, C.item(Material.NETHER_STAR, "&6&l직업 선택", List.of("&7아직 직업이 없습니다", "", "&e클릭해서 직업 고르기")), "job");
        } else {
            int t = j.tier();
            int need = t == 1 ? Jobs.TIER2_LEVEL : Jobs.TIER3_LEVEL;
            List<String> l = new ArrayList<>();
            l.add("&7현재: &e" + j.name() + " &8(" + Jobs.tierName(t) + ")");
            if (t >= 3) l.add("&a최종 전직 완료!");
            else if (d.level >= need) { l.add("&a" + Jobs.tierName(t + 1) + " 전직 가능!"); l.add(""); l.add("&e클릭해서 전직하기"); }
            else l.add("&7" + Jobs.tierName(t + 1) + " 전직: &fLv." + need + " &8(앞으로 " + (need - d.level) + "레벨)");
            g.put(20, C.item(t < 3 && d.level >= need ? Material.BEACON : icon(j), "&6&l직업 · 전직", l), "job");
        }
        g.put(21, C.item(Material.EXPERIENCE_BOTTLE, "&b&l스탯", List.of("&7남은 포인트: " + (d.points > 0 ? "&6" : "&f") + d.points, "", "&e클릭해서 스탯 올리기")), "stat");
        g.put(22, C.item(Material.ENCHANTED_BOOK, "&d&l스킬", List.of("&7배운 스킬 " + d.skills.size() + " / 6", "&7스킬을 키에 넣기 · 습득 조건 보기")), "skill");
        g.put(23, C.item(Material.FILLED_MAP, "&a&l지역 도감", List.of("&7지역별 레벨·몬스터·보스 정보")), "region");
        org.bukkit.Location here = p.getLocation();
        double dist = Math.sqrt(here.getX() * here.getX() + here.getZ() * here.getZ());
        g.put(24, C.item(Material.COMPASS, "&b&l위치 · 지도", List.of(
                "&7좌표 &fX " + here.getBlockX() + " · Y " + here.getBlockY() + " · Z " + here.getBlockZ(),
                "&7현재 지역: " + (reg == null ? "&8-" : reg.name()),
                "&7시작 마을(0,0)까지 &f" + (int) dist + "칸 &7(" + dirTo(-here.getX(), -here.getZ()) + "쪽)",
                "", "&e클릭: 지역 방향 안내")), "where");
        g.put(29, C.item(Material.WRITABLE_BOOK, "&6&l퀘스트", List.of("&6메인: &f" + (Village.current(d) == null ? "완료" : Village.current(d).title()), "&7반복 의뢰 진행 중 " + d.quests.size() + "개", "&7메인 퀘스트는 대장장이·상인, 반복 의뢰는 상인")), "journal");
        g.put(30, C.item(Material.OAK_SIGN, "&f&l조작법", List.of("&7스킬 키: Q · F · 웅크리기+Q · 웅크리기+F", "&7메뉴 → 스킬에서 키에 스킬을 넣음", "&7직업 무기를 들고 있어야 발동", "&7기도술사: 웅크리고 가만히 = 신앙심 충전")), "help");
        g.put(31, C.item(Material.ANVIL, "&e&l강화", List.of("&7가방 속 무기·갑옷을 골라 강화석으로 강화", "&7+15까지 · 강화 1단계마다 스탯 +8%")), "enhance");
        g.put(32, C.item(Material.COMPARATOR, "&7&l설정", List.of("&7HUD · 피해 숫자 표시 켜고 끄기")), "settings");
        g.put(40, C.item(Material.BARRIER, "&c닫기", List.of()), "close");
        p.openInventory(g.inv);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
    }

    public static void openSkills(Player p) {
        PlayerData d = JobRPG.get().data(p);
        SkillBook.checkAuto(p);
        Gui g = new Gui(Type.SKILLS);
        g.inv = Bukkit.createInventory(g, 54, C.t("&8스킬 · 키 설정"));
        for (int i = 0; i < 54; i++) g.inv.setItem(i, filler());
        String sel = SELECT.get(p.getUniqueId());
        Skills.Skill selS = sel == null ? null : Skills.get(sel);
        g.inv.setItem(4, C.item(Material.KNOWLEDGE_BOOK, "&b&l스킬 키 설정", List.of(
                "&71. 아래에서 배운 스킬을 클릭", "&72. 위의 키 칸을 클릭하면 그 키에 들어감", "&7키 칸만 클릭하면 비우기",
                "", selS == null ? "&8고른 스킬 없음" : "&e고른 스킬: " + selS.name())));
        int[] slotPos = {19, 21, 23, 25};
        Material[] slotMat = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.COPPER_INGOT, Material.DIAMOND};
        for (int i = 0; i < 4; i++) {
            String id = d.slots[i];
            Skills.Skill sk = id == null ? null : Skills.get(id);
            if (sk == null) g.put(slotPos[i], C.item(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "&7[" + Keys.label(p, JobRPG.get().data(p), i) + "] 빈 칸", List.of("&8스킬을 골라서 넣으세요")), "slot" + i);
            else g.put(slotPos[i], C.item(slotMat[i], "&a[" + Keys.label(p, JobRPG.get().data(p), i) + "] &f" + sk.name(), List.of("&8재사용 " + sk.cooldown() + "초" + (Skills.manaCost(sk) > 0 ? " · &9마나 " + (int) Skills.manaCost(sk) : ""), "&7클릭: " + (sel != null ? "고른 스킬로 바꾸기" : "비우기"))), "slot" + i);
        }
        List<SkillBook.Entry> es = SkillBook.entries(d);
        int[] pos = {37, 38, 39, 41, 42, 43};
        for (int i = 0; i < es.size() && i < pos.length; i++) {
            SkillBook.Entry e = es.get(i);
            Skills.Skill sk = e.skill() == null ? null : Skills.get(e.skill());
            boolean have = e.skill() != null && d.skills.contains(e.skill());
            List<String> l = new ArrayList<>();
            l.add("&8습득: " + e.label());
            if (sk != null) {
                for (String part : wrap(sk.desc(), 28)) l.add("&7" + part);
                l.add("&8재사용 " + sk.cooldown() + "초" + (Skills.manaCost(sk) > 0 ? " · &9마나 " + (int) Skills.manaCost(sk) : ""));
            } else l.add("&7갈래를 고르면 정해지는 스킬");
            l.add("");
            if (have) {
                int k = -1;
                for (int x = 0; x < 4; x++) if (e.skill().equals(d.slots[x])) k = x;
                l.add(k >= 0 ? "&a[" + Keys.label(p, JobRPG.get().data(p), k) + "] 에 장착 중" : "&e클릭해서 고르기");
                g.put(pos[i], C.item(e.skill().equals(sel) ? Material.GLOWSTONE_DUST : e.quest() ? Material.WRITTEN_BOOK : Material.ENCHANTED_BOOK,
                        (e.skill().equals(sel) ? "&e▶ " : "&b") + sk.name(), l), "sk:" + e.skill());
            } else {
                l.add(e.quest() ? "&c직업 스승 NPC의 퀘스트로 배웁니다" : "&c조건을 채우면 자동으로 배웁니다");
                g.inv.setItem(pos[i], C.item(Material.GRAY_DYE, "&8" + (sk == null ? "???" : sk.name()), l));
            }
        }
        if (d.job == null) g.inv.setItem(40, C.item(Material.BARRIER, "&c직업이 없습니다", List.of("&7메뉴에서 직업을 먼저 고르세요")));
        g.put(49, back(), "back");
        p.openInventory(g.inv);
    }

    // ------------------------------------------------------------ 퀘스트 (NPC) · 퀘스트 목록 (메뉴)
    public static void openQuests(Player p, String npc) {
        PlayerData d = JobRPG.get().data(p);
        Gui g = new Gui(Type.QUEST);
        g.npc = npc;
        g.inv = Bukkit.createInventory(g, 36, C.t(Quests.npcName(npc)));
        for (int i = 0; i < 36; i++) g.inv.setItem(i, filler());
        int[] pos = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int i = 0;
        for (Quests.Quest q : Quests.forNpc(npc, d)) {
            if (i >= pos.length) break;
            g.put(pos[i++], Quests.icon(d, q), "q:" + q.id());
        }
        g.inv.setItem(31, C.item(Material.PAPER, "&7진행 중 " + d.quests.size() + " / " + Quests.MAX_ACTIVE, List.of("&8메뉴 → 퀘스트 에서도 확인 가능")));
        p.openInventory(g.inv);
    }

    public static void openJournal(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Gui g = new Gui(Type.JOURNAL);
        g.inv = Bukkit.createInventory(g, 27, C.t("&8진행 중인 퀘스트"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, filler());
        g.inv.setItem(4, Village.mainIcon(p, d));
        org.bukkit.inventory.ItemStack jq = Trainers.questIcon(d);
        if (jq != null) g.put(20, jq, "jobq");
        g.put(24, C.item(Material.COMPASS, "&b&l길찾기", List.of("&7메인 퀘스트·스승·사냥터로 안내")), "nav");
        int[] pos = {11, 12, 13, 14, 15};
        int i = 0;
        for (String id : d.quests.keySet()) {
            Quests.Quest q = Quests.ALL.get(id);
            if (q == null || i >= pos.length) continue;
            g.put(pos[i++], Quests.icon(d, q), "q:" + id);
        }
        if (d.quests.isEmpty()) g.inv.setItem(13, C.item(Material.MAP, "&7진행 중인 퀘스트가 없습니다", List.of("&7반복 의뢰는 마을 &b상인&7에게 받아요")));
        g.put(22, back(), "back");
        p.openInventory(g.inv);
    }

    private static Material regionIcon(String id) {
        return switch (id) {
            case "plains" -> Material.GRASS_BLOCK;
            case "coast" -> Material.PRISMARINE;
            case "darkwood" -> Material.DARK_OAK_LOG;
            case "desert" -> Material.SAND;
            case "swamp" -> Material.MUD;
            case "frost" -> Material.PACKED_ICE;
            case "inferno" -> Material.NETHERRACK;
            case "abyss" -> Material.SCULK;
            default -> Material.MAP;
        };
    }

    public static void openRegions(Player p) {
        MobManager mm = JobRPG.get().mobs();
        Gui g = new Gui(Type.REGIONS);
        g.inv = Bukkit.createInventory(g, 36, C.t("&8지역 도감"));
        for (int i = 0; i < 36; i++) g.inv.setItem(i, filler());
        MobManager.RegionDef here = mm.regionAt(p.getLocation());
        int[] pos = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int i = 0;
        for (MobManager.RegionDef r : mm.regions.values()) {
            if (i >= pos.length) break;
            List<String> l = new ArrayList<>();
            l.add("&7추천 레벨 &fLv." + r.min() + " ~ " + r.max());
            l.add("");
            l.add("&f몬스터");
            for (String id : r.mobs()) { MobManager.MobDef md = mm.mobs.get(id); if (md != null) l.add("&8 - " + md.display()); }
            MobManager.MobDef boss = r.boss() == null ? null : mm.mobs.get(r.boss());
            if (boss != null) { l.add(""); l.add("&4☠ 보스 &f" + C.strip(boss.name())); }
            if (here != null && here.id().equals(r.id())) { l.add(""); l.add("&a▶ 지금 이 지역에 있습니다"); }
            g.inv.setItem(pos[i++], C.item(regionIcon(r.id()), r.name() + (here != null && here.id().equals(r.id()) ? " &a(현재)" : ""), l));
        }
        g.put(31, back(), "back");
        p.openInventory(g.inv);
    }

    public static void openSettings(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Gui g = new Gui(Type.SETTINGS);
        g.inv = Bukkit.createInventory(g, 27, C.t("&8설정"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, filler());
        g.put(11, C.item(d.showHud ? Material.LIME_DYE : Material.GRAY_DYE, "&f하단 정보 표시(HUD): " + (d.showHud ? "&a켜짐" : "&c꺼짐"), List.of("&7체력·레벨·스킬 쿨타임 표시", "&e클릭해서 바꾸기")), "hud");
        g.put(15, C.item(d.showDamage ? Material.LIME_DYE : Material.GRAY_DYE, "&f피해 숫자 표시: " + (d.showDamage ? "&a켜짐" : "&c꺼짐"), List.of("&7때릴 때 뜨는 숫자", "&e클릭해서 바꾸기")), "dmg");
        g.put(13, C.item(Material.LEAD, "&f키 설정", List.of("&7스킬 4칸과 탈것 키를 마음대로", "&e클릭")), "keys");
        g.put(4, C.item(d.showSide ? Material.LIME_DYE : Material.GRAY_DYE, "&f오른쪽 정보판: " + (d.showSide ? "&a켜짐" : "&c꺼짐"), List.of("&7레벨·골드·지역·퀘스트 표시", "&e클릭해서 바꾸기")), "side");
        g.put(22, back(), "back");
        p.openInventory(g.inv);
    }

    /** 방향 이름 (x+ = 동, z+ = 남) */
    static String dirTo(double dx, double dz) {
        if (Math.abs(dx) < 1 && Math.abs(dz) < 1) return "여기";
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        if (a < 0) a += 360;
        String[] n = {"북", "북동", "동", "남동", "남", "남서", "서", "북서"};
        return n[(int) Math.round(a / 45) % 8];
    }

    /** 지역 방향 안내 (시작 마을 기준) */
    public static void whereGuide(Player p) {
        org.bukkit.Location l = p.getLocation();
        p.sendMessage(C.t("&6&m        &r &6&l지도 &6&m        &r &7내 위치 X " + l.getBlockX() + " Z " + l.getBlockZ()));
        String[][] list = {{"&a초록 평원", "0", "0", "1~10"}, {"&3파도 해안", "-900", "0", "8~20"}, {"&2어둠의 숲", "-100", "-800", "10~22"},
                {"&6타는 사막", "900", "300", "20~35"}, {"&5독안개 늪", "-380", "900", "30~45"}, {"&b서리 고원", "800", "-700", "40~55"},
                {"&c화염 지옥", "1150", "1150", "60~80"}, {"&5심연", "1150", "-1250", "75~95"}};
        for (String[] e : list) {
            double dx = Double.parseDouble(e[1]) - l.getX(), dz = Double.parseDouble(e[2]) - l.getZ();
            p.sendMessage(C.t(" " + e[0] + " &7Lv." + e[3] + " &8- &f" + dirTo(dx, dz) + "쪽 " + (int) Math.sqrt(dx * dx + dz * dz) + "칸"));
        }
        p.sendMessage(C.t("&8시작 마을은 X 0, Z 0 · 월드 끝은 ±1500 (F3 으로 좌표 확인)"));
    }

    // ------------------------------------------------------------ 강화
    public static void openEnhance(Player p) {
        Gui g = new Gui(Type.ENHANCE);
        g.inv = Bukkit.createInventory(g, 27, C.t("&8장비 강화"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, filler());
        int es = Items.enhanceSlot(p);
        ItemStack hand = es < 0 ? null : p.getInventory().getItem(es);
        g.inv.setItem(4, C.item(Material.HOPPER, "&e강화할 장비 고르기", List.of("&7아래 내 가방(입은 갑옷 포함)에서", "&7장비를 클릭하면 그 장비를 강화해요", "&8손에 안 들어도 돼요")));
        if (!Items.isGear(hand)) {
            g.inv.setItem(13, C.item(Material.BARRIER, "&c강화할 장비가 없어요", List.of("&7무기나 갑옷을 가방에 넣고", "&7아래 가방에서 클릭해 주세요")));
        } else {
            int enh = Items.intTag(hand, "enh");
            ItemStack show = hand.clone();
            var sm = show.getItemMeta();
            List<net.kyori.adventure.text.Component> sl = sm.lore() == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(sm.lore());
            sl.add(0, C.t("&a▶ 강화할 장비"));
            sm.lore(sl); show.setItemMeta(sm);
            g.inv.setItem(13, show);
            if (enh >= Items.MAX_ENH) {
                g.inv.setItem(15, C.item(Material.NETHER_STAR, "&6&l최대 강화 완료", List.of("&7+15 입니다")));
            } else {
                int tier = Items.stoneNeed(enh), need = Items.stoneCount(enh), have = Items.countStones(p, tier);
                g.inv.setItem(11, C.item(Material.PAPER, "&f+" + enh + " → +" + (enh + 1), List.of(
                        "&7성공 확률 &e" + Items.rate(enh) + "%",
                        "&7필요: " + Items.STONE_NAME[tier] + " " + need + "개 " + (have >= need ? "&a(보유 " + have + ")" : "&c(보유 " + have + ")"),
                        "&7비용: &6" + Items.enhanceCost(hand) + "G &8(보유 " + JobRPG.get().data(p).gold + "G)",
                        Items.failText(enh))));
                g.put(15, C.item(have >= need ? Material.ANVIL : Material.CHIPPED_ANVIL, have >= need ? "&a&l강화하기" : "&c강화석 부족",
                        List.of("&7클릭하면 강화석이 소모됩니다")), "do");
            }
        }
        g.put(22, back(), "back");
        p.openInventory(g.inv);
    }

    // ------------------------------------------------------------ 메뉴 아이템 (나침반)
    public static ItemStack menuItem() {
        ItemStack it = C.item(Material.COMPASS, "&6&lRPG 메뉴 &7(우클릭)", List.of("&7직업 · 스탯 · 스킬 · 지역 도감 · 귀환", "&8/메뉴 로도 열 수 있습니다"));
        var m = it.getItemMeta();
        m.getPersistentDataContainer().set(JobRPG.get().MENU_KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    public static boolean isMenuItem(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(JobRPG.get().MENU_KEY, org.bukkit.persistence.PersistentDataType.BYTE);
    }

    public static void giveMenuItem(Player p) {
        for (ItemStack it : p.getInventory().getContents()) if (isMenuItem(it)) return;
        if (p.getInventory().getItem(8) == null) p.getInventory().setItem(8, menuItem());
        else p.getInventory().addItem(menuItem());
    }

    // ------------------------------------------------------------ 클릭 처리
    public static class Listen implements Listener {
        private final JobRPG pl;

        public Listen(JobRPG pl) { this.pl = pl; }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof Gui) e.setCancelled(true);
        }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Gui g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p)) return;
            if (g.type == Type.ENHANCE && e.getClickedInventory() == p.getInventory()) {
                if (Items.isGear(e.getCurrentItem())) {
                    pl.data(p).enhSlot = e.getSlot();
                    p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
                    openEnhance(p);
                }
                return;
            }
            if (e.getClickedInventory() != e.getInventory()) return;
            String key = g.slots.get(e.getRawSlot());
            if (key == null) return;
            PlayerData d = pl.data(p);
            switch (g.type) {
                case JOB -> {
                    if (d.job != null) { p.closeInventory(); p.sendMessage(C.t("&7이미 직업이 있어요. 직업은 바꿀 수 없어요.")); return; }
                    p.closeInventory();
                    Trainers.Trainer tr = Trainers.ALL.get(key);
                    if (tr != null) Nav.set(p, Trainers.location(p.getWorld(), tr), tr.name() + " (" + Jobs.get(key).name() + " 스승)");
                }
                case ADVANCE -> {
                    Jobs.JobDef j = Jobs.get(key);
                    if (j == null || !key.equals(j.id()) || !d.job.equals(j.parent())) { p.closeInventory(); return; }
                    int need = j.tier() == 2 ? Jobs.TIER2_LEVEL : Jobs.TIER3_LEVEL;
                    if (d.level < need) { p.closeInventory(); return; }
                    p.closeInventory();
                    pl.setJob(p, key);
                }
                case MAIN -> {
                    switch (key) {
                        case "job" -> { if (d.job == null) openJob(p); else openAdvance(p); }
                        case "stat" -> openStat(p);
                        case "skill" -> openSkills(p);
                        case "region" -> openRegions(p);
                        case "settings" -> openSettings(p);
                        case "where" -> Nav.open(p);
                        case "enhance" -> openEnhance(p);
                        case "help" -> { p.closeInventory(); p.performCommand("스킬"); }
                        case "journal" -> openJournal(p);
                        case "close" -> p.closeInventory();
                        default -> {}
                    }
                }
                case REGIONS -> { if (key.equals("back")) openMain(p); }
                case SKILLS -> {
                    if (key.equals("back")) { SELECT.remove(p.getUniqueId()); openMain(p); return; }
                    if (key.startsWith("sk:")) { SELECT.put(p.getUniqueId(), key.substring(3)); p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.5f); openSkills(p); return; }
                    if (key.startsWith("slot")) {
                        int i = key.charAt(4) - '0';
                        String sel = SELECT.remove(p.getUniqueId());
                        if (sel != null && d.skills.contains(sel)) {
                            for (int x = 0; x < 4; x++) if (sel.equals(d.slots[x])) d.slots[x] = null;
                            d.slots[i] = sel;
                        } else d.slots[i] = null;
                        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.1f);
                        openSkills(p);
                    }
                }
                case QUEST -> {
                    if (key.startsWith("q:")) { Quests.click(p, key.substring(2), e.isShiftClick() || e.isRightClick(), true); openQuests(p, g.npc); }
                }
                case JOURNAL -> {
                    if (key.equals("back")) { openMain(p); return; }
                    if (key.equals("nav")) { Nav.open(p); return; }
                    if (key.equals("jobq")) {
                        if (e.isRightClick()) { Trainers.abandon(p); openJournal(p); }
                        else { Trainers.Trainer tr = Trainers.ALL.get(d.jobQuest); if (tr != null) { p.closeInventory(); Nav.set(p, Trainers.location(p.getWorld(), tr), tr.name()); } }
                        return;
                    }
                    if (key.startsWith("q:")) { Quests.click(p, key.substring(2), e.isShiftClick() || e.isRightClick(), false); openJournal(p); }
                }
                case ENHANCE -> {
                    if (key.equals("back")) { openMain(p); return; }
                    if (key.equals("do")) {
                        String msg = Items.enhance(p);
                        boolean ok = msg.contains("성공");
                        p.playSound(p.getLocation(), ok ? Sound.BLOCK_ANVIL_USE : Sound.BLOCK_ANVIL_LAND, 1f, ok ? 1.2f : 0.6f);
                        if (ok) Fx.particle(p.getLocation().add(0, 1.2, 0), Particle.TOTEM_OF_UNDYING, 25, 0.4, 0.2);
                        p.sendMessage(C.t("&6[강화] " + msg));
                        openEnhance(p);
                    }
                }
                case SETTINGS -> {
                    if (key.equals("back")) { openMain(p); return; }
                    if (key.equals("keys")) { Keys.open(p); return; }
                    if (key.equals("side")) { d.showSide = !d.showSide; Sidebar.update(p); }
                    if (key.equals("hud")) d.showHud = !d.showHud;
                    if (key.equals("dmg")) d.showDamage = !d.showDamage;
                    p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
                    openSettings(p);
                }
                case STAT -> {
                    if (key.equals("back")) { openMain(p); return; }
                    if (key.equals("reset")) {
                        if (System.currentTimeMillis() - d.resetAskAt > 4000) {
                            d.resetAskAt = System.currentTimeMillis();
                            Fx.bar(p, "&e한 번 더 클릭하면 스탯이 초기화돼요");
                            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 1f);
                            return;
                        }
                        d.resetAskAt = 0;
                        Village.statReset(p);
                        fillStat(p, g);
                        return;
                    }
                    Stat s = Stat.valueOf(key);
                    int want = e.isShiftClick() ? 10 : 1;
                    if (s == Stat.SPEED) {
                        double room = (80 - pl.stat(p, Stat.SPEED)) / s.perPoint;
                        want = (int) Math.min(want, Math.max(0, Math.floor(room)));
                    }
                    int n = Math.min(want, d.points);
                    if (n <= 0) { p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f); return; }
                    d.points -= n;
                    d.alloc[s.ordinal()] += n;
                    pl.apply(p);
                    p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
                    fillStat(p, g);
                }
            }
        }
    }
}
