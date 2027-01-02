package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 시작 마을: 대장장이(blacksmith) · 상인(merchant), 골드, 메인 퀘스트.
 * - 대장장이: 강화, 내 직업 무기·갑옷 구매
 * - 상인: 물약·화살·강화석 구매, 전리품 판매, 반복 의뢰(서브 퀘스트)
 * - 메인 퀘스트: 한 단계씩 순서대로. 단계마다 보고할 NPC 가 정해져 있음
 */
public class Village implements InventoryHolder {

    // ============================================================ 메인 퀘스트
    public enum Kind { TALK, JOB, KILL, KILL_LV, BOSS, ENHANCE, LEVEL, TIER }

    /**
     * @param region  KILL/BOSS 대상 지역 (null = 어디든)
     * @param mobLv   KILL_LV/BOSS 최소 몹 레벨
     * @param skill   보상 스킬 접미사 (_q1, _q2) — 내 직업 줄에 붙음
     * @param weapon  보상 내 직업 무기 등급 (-1 = 없음)
     * @param armor   보상 갑옷 세트 등급 (-1 = 없음)
     */
    public record Main(String title, String story, String npc, Kind kind, String region, int mobLv, int target, int minLevel,
                       double xp, int gold, int stoneTier, int stones, String skill, int weapon, int armor, int hpPot) {}

    public static final List<Main> MAIN = new ArrayList<>();

    private static void m(String title, String story, String npc, Kind kind, String region, int mobLv, int target, int minLevel,
                          double xp, int gold, int stoneTier, int stones, String skill, int weapon, int armor, int hpPot) {
        // 메인 퀘스트는 전부 촌장에게 보고 (대장장이·상인은 메인 퀘스트를 안 받음)
        story = story.replace("대장장이: ", "촌장: ").replace("상인: ", "촌장: ");
        if (kind == Kind.BOSS) story += " (보스는 그 지역 보스방에서 봉인 열쇠로 불러내요)";
        MAIN.add(new Main(title, story, "elder", kind, region, mobLv, target, minLevel, xp, gold, stoneTier, stones, skill, weapon, armor, hpPot));
    }

    static {
        m("마을의 새 얼굴", "광장 북쪽의 촌장 할란에게 인사하자. 마을의 모든 일은 촌장이 맡고 있다.", "elder", Kind.TALK, null, 0, 1, 1,
                30, 50, 0, 0, null, -1, -1, 0);
        m("나의 길", "대장장이: \"무기를 만들어 주려면 네 직업부터 알아야지. 마을 밖 곳곳에 직업 스승들이 있다. 찾아가서 시험을 통과해!\" (/직업, /길찾기)", "blacksmith", Kind.JOB, null, 0, 1, 1,
                60, 100, 0, 0, null, -1, 0, 0);
        m("상인 롤프", "대장장이: \"물약이 없으면 평원에서도 죽는다. 상인에게 물약을 사 두고 나에게 다시 와.\"", "merchant", Kind.TALK, null, 0, 1, 1,
                40, 50, 0, 0, null, -1, -1, 5);
        m("첫 사냥", "상인: \"초록 평원의 몬스터 10마리만 잡아 와. 전리품은 내가 사 줄게.\"", "merchant", Kind.KILL, "plains", 0, 10, 1,
                150, 150, 0, 0, null, -1, -1, 0);
        m("강해지는 법", "대장장이: \"강화석을 써서 장비를 한 번 강화해 봐. 메뉴 → 강화, 또는 나에게 말을 걸어.\"", "blacksmith", Kind.ENHANCE, null, 0, 1, 3,
                200, 0, 1, 5, null, -1, -1, 0);
        m("고블린 족장", "상인: \"평원의 고블린 족장 때문에 장사가 안 돼. 혼내 줘!\"", "merchant", Kind.BOSS, "plains", 0, 1, 6,
                500, 300, 0, 0, null, 1, -1, 0);
        m("스승의 시험", "대장장이: \"네 직업의 비기를 배우고 싶다면 Lv.10 이상 몬스터 30마리로 실력을 증명해라.\"", "blacksmith", Kind.KILL_LV, null, 10, 30, 15,
                600, 200, 1, 3, "_q1", -1, -1, 0);
        m("파도 해안 조사", "상인: \"서쪽 해안에서 괴물이 올라온대. 20마리 정리해 줘.\"", "merchant", Kind.KILL, "coast", 0, 20, 10,
                900, 400, 0, 0, null, -1, -1, 5);
        m("어둠의 숲 고목", "대장장이: \"북쪽 숲의 고대 나무정령이 나무꾼을 공격한다.\"", "blacksmith", Kind.BOSS, "darkwood", 0, 1, 18,
                1500, 500, 1, 8, null, -1, 1, 0);
        m("2차 전직", "대장장이: \"Lv.30 이 되면 /전직 으로 다음 길을 골라라. 전직하고 돌아와.\"", "blacksmith", Kind.TIER, null, 0, 2, 25,
                2000, 600, 0, 0, null, 2, -1, 0);
        m("타는 사막", "상인: \"동쪽 사막 상단이 습격당했어. 25마리 처치!\"", "merchant", Kind.KILL, "desert", 0, 25, 25,
                3000, 800, 0, 0, null, -1, -1, 8);
        m("모래의 파라오", "대장장이: \"사막 깊은 곳의 파라오를 쓰러뜨리면 상급 강화석을 주지.\"", "blacksmith", Kind.BOSS, "desert", 0, 1, 32,
                4000, 600, 2, 2, null, -1, -1, 0);
        m("늪의 히드라", "상인: \"독안개 늪의 히드라 비늘은 비싸게 팔려. 잡아 와!\"", "merchant", Kind.BOSS, "swamp", 0, 1, 42,
                5000, 1500, 0, 0, null, -1, 2, 0);
        m("서리 거인", "대장장이: \"서리 고원의 거인을 쓰러뜨리면 영웅 장비를 만들어 주마.\"", "blacksmith", Kind.BOSS, "frost", 0, 1, 52,
                7000, 1000, 2, 2, null, 3, -1, 0);
        m("전설의 시련 I", "대장장이: \"전설의 비기를 원하나? Lv.50 이상 몬스터 100마리다.\"", "blacksmith", Kind.KILL_LV, null, 50, 100, 60,
                9000, 1500, 2, 2, null, -1, -1, 0);
        m("전설의 시련 II", "대장장이: \"마지막이다. Lv.50 이상 보스를 쓰러뜨려라.\"", "blacksmith", Kind.BOSS, null, 50, 1, 60,
                12000, 2000, 3, 1, "_q2", -1, -1, 0);
        m("3차 전직", "대장장이: \"Lv.60 에 /전직 으로 마지막 길을 골라라.\"", "blacksmith", Kind.TIER, null, 0, 3, 60,
                10000, 3000, 0, 0, null, -1, 3, 0);
        m("화염 군주", "상인: \"화염 지옥의 군주가 깨어났어. 세상이 불타기 전에!\"", "merchant", Kind.BOSS, "inferno", 0, 1, 72,
                20000, 5000, 3, 1, null, -1, -1, 10);
        m("심연의 감시자", "대장장이: \"모든 것의 끝, 심연. 감시자를 쓰러뜨리면 내 최고의 작품을 주마.\"", "blacksmith", Kind.BOSS, "abyss", 0, 1, 85,
                40000, 10000, 3, 2, null, 4, 4, 0);
    }

    public static Main current(PlayerData d) { return d.mainStep < MAIN.size() ? MAIN.get(d.mainStep) : null; }

    /** 현재 단계 목표를 채웠나 */
    public static boolean ready(Player p, PlayerData d) {
        Main q = current(d);
        if (q == null) return false;
        return switch (q.kind()) {
            case TALK -> true;
            case JOB -> d.job != null;
            case LEVEL -> d.level >= q.target();
            case TIER -> Jobs.tier(d) >= q.target();
            default -> d.mainProg >= q.target();
        };
    }

    public static String progress(Player p, PlayerData d) {
        Main q = current(d);
        if (q == null) return "&a모든 메인 퀘스트 완료!";
        if (d.level < q.minLevel()) return "&cLv." + q.minLevel() + " 이 되면 진행할 수 있어요";
        if (ready(p, d)) return "&a완료! " + npcShort(q.npc()) + "에게 보고하세요";
        return switch (q.kind()) {
            case TALK -> npcShort(q.npc()) + "에게 말 걸기";
            case JOB -> d.jobQuest != null ? "입문 시험 중 (" + d.jobProg + "마리)" : "직업 스승 찾아가기 (/직업 · /길찾기)";
            case LEVEL -> "Lv." + d.level + " / " + q.target();
            case TIER -> Jobs.tierName(q.target()) + " 전직하기 (/전직)";
            case KILL -> regionName(q.region()) + " 몬스터 " + d.mainProg + " / " + q.target();
            case KILL_LV -> "Lv." + q.mobLv() + " 이상 몬스터 " + d.mainProg + " / " + q.target();
            case BOSS -> (q.region() == null ? "Lv." + q.mobLv() + " 이상 보스" : regionName(q.region()) + " 보스") + " " + d.mainProg + " / " + q.target();
            case ENHANCE -> "장비 강화 성공 " + d.mainProg + " / " + q.target();
        };
    }

    private static String regionName(String id) {
        MobManager.RegionDef r = JobRPG.get().mobs().regions.get(id);
        return r == null ? id : C.strip(r.name());
    }

    public static String npcShort(String npc) {
        return switch (npc) { case "elder" -> "&e촌장"; case "blacksmith" -> "&6대장장이"; default -> "&b상인"; };
    }

    public static String reward(Main q, PlayerData d) {
        StringBuilder b = new StringBuilder("&b경험치 " + C.num(q.xp()));
        if (q.gold() > 0) b.append(" &7· &6").append(q.gold()).append("G");
        if (q.stones() > 0) b.append(" &7· ").append(Items.STONE_NAME[q.stoneTier()]).append(" ").append(q.stones()).append("개");
        if (q.hpPot() > 0) b.append(" &7· 회복 물약 ").append(q.hpPot()).append("개");
        if (q.weapon() >= 0) b.append(" &7· ").append(Items.GRADE_COLOR[q.weapon()]).append(Items.GRADE[q.weapon()]).append(" 직업 무기");
        if (q.armor() >= 0) b.append(" &7· ").append(Items.GRADE_COLOR[q.armor()]).append(Items.GRADE[q.armor()]).append(" 갑옷 세트");
        if (q.skill() != null) {
            String line = Jobs.line(d);
            Skills.Skill s = line == null ? null : Skills.get(line + q.skill());
            b.append(" &7· &d스킬 ").append(s == null ? "(직업 비기)" : s.name());
        }
        return b.toString();
    }

    /** NPC 에게 보고 */
    private static void report(Player p, String npc) {
        PlayerData d = JobRPG.get().data(p);
        Main q = current(d);
        if (q == null) return;
        if (d.level < q.minLevel()) { Fx.bar(p, "&cLv." + q.minLevel() + " 부터 진행할 수 있어요"); return; }
        if (!ready(p, d)) { Fx.bar(p, "&7" + C.strip(progress(p, d))); return; }
        if (q.skill() != null && Jobs.line(d) == null) { Fx.bar(p, "&c직업이 있어야 받을 수 있어요"); return; }
        d.mainStep++;
        d.mainProg = 0;
        p.sendMessage(C.t("&6&l[메인 퀘스트 완료] &f" + q.title()));
        p.sendMessage(C.t("&7보상: " + reward(q, d)));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        give(p, q, d);
        Main next = current(d);
        if (next != null) {
            p.sendMessage(C.t("&e[다음 메인 퀘스트] &f" + next.title() + " &7- " + next.story()));
            Fx.later(40, () -> { if (p.isOnline() && ready(p, d)) p.sendMessage(C.t("&a→ 이미 조건을 채웠어요! " + npcShort(next.npc()) + "&a에게 말을 걸어 보세요")); });
        } else Bukkit.broadcast(C.t("&6&l[전설] &f" + p.getName() + " &e님이 모든 메인 퀘스트를 끝냈습니다!"));
    }

    private static void give(Player p, Main q, PlayerData d) {
        d.gold += q.gold();
        List<ItemStack> items = new ArrayList<>();
        if (q.stones() > 0) items.add(Items.stone(q.stoneTier(), q.stones()));
        if (q.hpPot() > 0) items.add(potion(true, q.hpPot()));
        int lv = Math.max(1, d.level);
        if (q.weapon() >= 0) {
            Items.WType t = Items.WType.ofLine(Jobs.line(d));
            if (t != null) items.add(Items.weapon(t, q.weapon(), lv));
        }
        if (q.armor() >= 0) for (Items.Slot s : Items.Slot.values()) items.add(Items.armor(s, q.armor(), lv));
        for (ItemStack it : items) p.getInventory().addItem(it).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        JobRPG.get().giveXp(p, q.xp());
        if (q.skill() != null && Jobs.line(d) != null) SkillBook.learn(p, Jobs.line(d) + q.skill());
    }

    /** 몹 처치 → 메인 퀘스트 진행 */
    public static void onKill(Player p, ActiveMob am) {
        PlayerData d = JobRPG.get().data(p);
        Main q = current(d);
        if (q == null || d.level < q.minLevel() || d.mainProg >= q.target()) return;
        boolean ok = switch (q.kind()) {
            case KILL -> q.region() == null || q.region().equals(am.regionId);
            case KILL_LV -> am.level >= q.mobLv();
            case BOSS -> am.def.boss() && (q.region() == null || q.region().equals(am.regionId)) && am.level >= q.mobLv();
            default -> false;
        };
        if (!ok) return;
        d.mainProg++;
        if (d.mainProg >= q.target()) {
            p.sendMessage(C.t("&6[메인 퀘스트] &f" + q.title() + " &a목표 달성! " + npcShort(q.npc()) + "&a에게 보고하세요"));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.7f);
        } else if (d.mainProg % 5 == 0 || q.target() <= 5) Fx.bar(p, "&6[메인] &f" + q.title() + " " + d.mainProg + " / " + q.target());
    }

    public static void onEnhance(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Main q = current(d);
        if (q != null && q.kind() == Kind.ENHANCE && d.mainProg < q.target()) {
            d.mainProg++;
            if (d.mainProg >= q.target()) p.sendMessage(C.t("&6[메인 퀘스트] &f" + q.title() + " &a목표 달성! " + npcShort(q.npc()) + "&a에게 보고하세요"));
        }
    }

    public static ItemStack mainIcon(Player p, PlayerData d) {
        Main q = current(d);
        if (q == null) return C.item(Material.NETHER_STAR, "&6&l메인 퀘스트 완료", List.of("&7모든 이야기를 끝냈습니다!", "&7반복 의뢰로 계속 강해지세요"));
        List<String> l = new ArrayList<>(Gui.wrap("&7" + q.story(), 32));
        l.add("");
        l.add("&f목표: " + progress(p, d));
        l.add("&f보고: " + npcShort(q.npc()));
        l.add("&f보상: ");
        l.addAll(Gui.wrap(reward(q, d), 36));
        boolean r = ready(p, d) && d.level >= q.minLevel();
        return C.item(r ? Material.ENCHANTED_BOOK : Material.WRITABLE_BOOK, (r ? "&a&l" : "&6&l") + "[메인 " + (d.mainStep + 1) + "/" + MAIN.size() + "] " + q.title(), l);
    }

    // ============================================================ 골드 · 물건
    private static NamespacedKey key(String s) { return new NamespacedKey(JobRPG.get(), s); }

    public static ItemStack potion(boolean hp, int amount) {
        ItemStack it = new ItemStack(Material.POTION, amount);
        PotionMeta m = (PotionMeta) it.getItemMeta();
        m.setColor(hp ? Color.fromRGB(230, 40, 50) : Color.fromRGB(50, 90, 240));
        m.displayName(C.t(hp ? "&c&l회복 물약" : "&9&l마나 물약"));
        m.lore(List.of(C.t(hp ? "&7마시면 최대 체력의 40% 회복" : "&7마시면 최대 마나의 50% 회복")));
        m.getPersistentDataContainer().set(key("consum"), PersistentDataType.STRING, hp ? "hp" : "mp");
        m.setMaxStackSize(16);
        it.setItemMeta(m);
        return it;
    }

    /** 전리품 판매가 */
    public static int sellPrice(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return 0;
        var pc = it.getItemMeta().getPersistentDataContainer();
        if (Items.isWeapon(it) || "armor".equals(pc.get(key("gear"), PersistentDataType.STRING))) {
            int g = Items.intTag(it, "grade"), e = Items.intTag(it, "enh"), lv = Items.intTag(it, "ilv");
            int[] base = {15, 50, 180, 700, 2500, 9000};
            return (int) (base[Math.max(0, Math.min(5, g))] * (1 + lv * 0.04) * (1 + e * 0.25)) * it.getAmount();
        }
        if (pc.has(key("loot"), PersistentDataType.BYTE)) return 5 * it.getAmount();   // 몬스터 전리품만
        return 0;
    }

    public record Ware(ItemStack item, int price, int souls) {
        public Ware(ItemStack item, int price) { this(item, price, 0); }
    }

    private static List<Ware> soulWares(PlayerData d) {
        List<Ware> l = new ArrayList<>();
        int lv = Math.max(1, d.level);
        Items.WType t = Items.WType.ofLine(Jobs.line(d));
        if (t != null) l.add(new Ware(Items.weapon(t, 5, lv), 20000, 30));
        l.add(new Ware(Items.armorSet(Items.Slot.CHESTPLATE, 9, lv), 12000, 20));
        l.add(new Ware(Items.stone(3, 1), 0, 8));
        l.add(new Ware(Items.stone(2, 3), 0, 3));
        return l;
    }

    private static List<Ware> merchantWares() {
        List<Ware> l = new ArrayList<>();
        l.add(new Ware(potion(true, 1), 30));
        l.add(new Ware(potion(false, 1), 30));
        l.add(new Ware(new ItemStack(Material.ARROW, 64), 20));
        l.add(new Ware(new ItemStack(Material.COOKED_BEEF, 16), 25));
        l.add(new Ware(Items.stone(1, 1), 200));
        l.add(new Ware(Items.stone(2, 1), 1500));
        l.add(new Ware(Items.stone(3, 1), 12000));
        for (int i = 0; i < Dungeons.ALL.size(); i++) l.add(new Ware(Dungeons.keyItem(i), Dungeons.ALL.get(i).keyGold()));
        l.add(new Ware(Market.jobTicket(), (int) Market.JOB_TICKET_PRICE));
        return l;
    }

    private static List<Ware> smithWares(Player p, PlayerData d) {
        List<Ware> l = new ArrayList<>();
        int lv = Math.max(1, d.level);
        Items.WType t = Items.WType.ofLine(Jobs.line(d));
        int[] wPrice = {80, 400, 2000};
        if (t != null) for (int g = 0; g < 3; g++) l.add(new Ware(Items.weapon(t, g, lv), (int) (wPrice[g] * (1 + lv * 0.05))));
        int[] aPrice = {40, 200, 1000};
        for (int g = 0; g < 3; g++) l.add(new Ware(Items.armor(Items.Slot.CHESTPLATE, g, lv), (int) (aPrice[g] * (1 + lv * 0.05))));
        return l;
    }

    // ============================================================ 창
    private final String kind;   // blacksmith / merchant / shop_m / shop_s
    private final Map<Integer, String> act = new HashMap<>();
    private final Map<Integer, Ware> wares = new HashMap<>();
    private Inventory inv;

    private Village(String kind) { this.kind = kind; }

    @Override
    public Inventory getInventory() { return inv; }

    private static ItemStack pane() { return C.item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of()); }

    public static void open(Player p, String npc) {
        PlayerData d = JobRPG.get().data(p);
        Main q = current(d);
        // 말 걸기 퀘스트는 바로 보고
        if (q != null && q.npc().equals(npc) && q.kind() == Kind.TALK && d.level >= q.minLevel()) { report(p, npc); }
        if (npc.equals("elder")) { openElder(p); return; }
        boolean smith = npc.equals("blacksmith");
        Village v = new Village(npc);
        v.inv = Bukkit.createInventory(v, 27, C.t(smith ? "&8⚒ 대장장이 브론" : "&8✦ 상인 롤프"));
        for (int i = 0; i < 27; i++) v.inv.setItem(i, pane());
        v.inv.setItem(4, C.item(Material.GOLD_NUGGET, "&6내 골드: &e" + d.gold + "G", List.of("&7몬스터를 잡거나 전리품을 팔면 모여요")));
        if (q != null) {
            v.inv.setItem(10, C.item(Material.BOOK, "&6[메인 퀘스트]", List.of("&7메인 퀘스트는 광장 북쪽 &e촌장&7이 줘요", "&f" + q.title() + " &7- " + C.strip(progress(p, d)), "", "&e클릭: 여기서 보고하기")));
            v.act.put(10, "main");
        }
        if (!smith) {
            v.inv.setItem(20, C.item(Material.HOPPER, "&e&l장비·전리품 팔기", List.of("&7판매 상자에 넣고 닫으면 팔려요", "&7무기·갑옷·몬스터 재료", "", "&e클릭")));
            v.act.put(20, "sellbox");
        }
        if (smith) {
            v.inv.setItem(12, C.item(Material.ANVIL, "&e&l강화", List.of("&7손에 든 장비를 강화석으로 강화", "&8+0→+5 강화석 · +5→+10 상급 · +10→+15 전설")));
            v.act.put(12, "enhance");
            v.inv.setItem(14, C.item(Material.SMITHING_TABLE, "&6&l장비 구매", List.of("&7내 직업 무기와 갑옷을 골드로 사요")));
            v.act.put(14, "shop");
            v.inv.setItem(16, C.item(Material.NETHER_STAR, "&d&l직업 · 전직", List.of("&7직업이 없으면 스승 찾아가기", "&7직업이 있으면 전직 창")));
            v.act.put(16, "job");
            v.inv.setItem(22, C.item(Material.AMETHYST_CLUSTER, "&c&l신화 제작 &7(영혼석)", List.of("&7영혼석 + 골드로 신화 장비·전설 강화석", "&d내 영혼석: " + d.souls + "개", "", "&e클릭")));
            v.act.put(22, "soul");
        } else {
            v.inv.setItem(12, C.item(Material.EMERALD, "&a&l상점", List.of("&7물약·화살·강화석 구매", "&7전리품·장비 판매")));
            v.act.put(12, "shop");
            v.inv.setItem(14, C.item(Material.WRITABLE_BOOK, "&b&l반복 의뢰 &7(서브 퀘스트)", List.of("&7지역 소탕·보스 토벌", "&7몇 번이고 다시 받을 수 있어요")));
            v.act.put(14, "board");
            v.inv.setItem(16, C.item(Material.CHEST, "&e&l전리품 한 번에 팔기", List.of("&7가방의 몬스터 재료를 전부 팔아요", "&8(장비는 상점 창에서 하나씩)")));
            v.act.put(16, "sellall");
            v.inv.setItem(22, C.item(Material.SADDLE, "&6&l탈것 상점", List.of("&7말 · 해골마 · 서리 늑대 · 화염 사자", "", "&e클릭")));
            v.act.put(22, "mounts");
            v.inv.setItem(24, C.item(Material.ENDER_CHEST, "&b&l플레이어 거래소", List.of("&7다른 플레이어가 올린 물건 사기", "&7내 물건 올리기: 손에 들고 &f/거래소 등록 가격", "", "&e클릭")));
            v.act.put(24, "market");
        }
        p.openInventory(v.inv);
    }

    // ============================================================ 촌장 (메인 퀘스트)
    private static void openElder(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Village v = new Village("elder");
        v.inv = Bukkit.createInventory(v, 27, C.t("&8촌장 할란 — 메인 퀘스트"));
        for (int i = 0; i < 27; i++) v.inv.setItem(i, pane());
        v.inv.setItem(13, mainIcon(p, d)); v.act.put(13, "main");
        v.inv.setItem(11, C.item(Material.FILLED_MAP, "&a&l마을 안내", List.of("&6대장장이 &7강화·장비·신화 제작", "&b상인 &7상점·판매·탈것·반복 의뢰",
                "&c던전 문지기 &7던전 입장", "&6도박사 &7장비 상자", "&b연금술사 &7물약·주문서", "&4투기장 관리인 &7PvP")));
        v.inv.setItem(15, C.item(Material.COMPASS, "&b&l메인 퀘스트 길찾기", List.of("&7목적지로 안내해요", "", "&e클릭"))); v.act.put(15, "nav");
        v.inv.setItem(22, C.item(Material.NAME_TAG, "&6&l칭호", List.of("&7업적을 달성하면 칭호가 열려요", "&7채팅·탭 목록에 보여요", "", "&e클릭"))); v.act.put(22, "titles");
        p.openInventory(v.inv);
    }

    // ============================================================ 판매 상자
    private static void openSellBox(Player p) {
        Village v = new Village("sellbox");
        v.inv = Bukkit.createInventory(v, 36, C.t("&8판매 상자 — 팔 물건을 넣고 닫으세요"));
        p.openInventory(v.inv);
    }

    private static void closeSellBox(Player p, Inventory inv) {
        PlayerData d = JobRPG.get().data(p);
        int total = 0, n = 0;
        for (ItemStack it : inv.getContents()) {
            if (it == null || it.getType() == Material.AIR) continue;
            int pr = sellPrice(it);
            if (pr > 0) { total += pr; n++; }
            else p.getInventory().addItem(it).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        }
        inv.clear();
        if (total > 0) {
            d.gold += total;
            p.sendMessage(C.t("&6[판매] &f" + n + "가지 &7→ &6+" + String.format("%,d", total) + "G &7(보유 " + String.format("%,d", d.gold) + "G)"));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.5f);
        }
    }

    // ============================================================ 도박사: 장비 상자
    private static final int[] BOX_PRICE = {800, 4000, 20000};
    private static final String[] BOX_NAME = {"&f낡은 장비 상자", "&9빛나는 장비 상자", "&6전설의 장비 상자"};

    private static void openGamble(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Village v = new Village("gamble");
        v.inv = Bukkit.createInventory(v, 27, C.t("&8도박사 — 장비 상자 &7(" + d.gold + "G)"));
        for (int i = 0; i < 27; i++) v.inv.setItem(i, pane());
        String[][] odds = {{"&f일반 60%", "&a고급 30%", "&9희귀 10%"}, {"&a고급 50%", "&9희귀 38%", "&5영웅 12%"}, {"&9희귀 45%", "&5영웅 40%", "&6전설 14%", "&c신화 1%"}};
        Material[] ic = {Material.CHEST, Material.ENDER_CHEST, Material.SHULKER_BOX};
        for (int i = 0; i < 3; i++) {
            List<String> l = new ArrayList<>(List.of("&7무작위 무기 또는 갑옷 1개 (내 레벨 기준)", ""));
            for (String o : odds[i]) l.add(o);
            l.add(""); l.add((d.gold >= BOX_PRICE[i] ? "&6" : "&c") + "가격: " + BOX_PRICE[i] + "G"); l.add("&e클릭: 열기");
            v.inv.setItem(11 + i * 2, C.item(ic[i], BOX_NAME[i], l));
            v.act.put(11 + i * 2, "box:" + i);
        }
        p.openInventory(v.inv);
    }

    private static void openBox(Player p, int tier) {
        PlayerData d = JobRPG.get().data(p);
        if (d.gold < BOX_PRICE[tier]) { Fx.bar(p, "&c골드가 부족해요"); return; }
        d.gold -= BOX_PRICE[tier];
        double r = java.util.concurrent.ThreadLocalRandom.current().nextDouble() * 100;
        int g = switch (tier) {
            case 0 -> r < 60 ? 0 : r < 90 ? 1 : 2;
            case 1 -> r < 50 ? 1 : r < 88 ? 2 : 3;
            default -> r < 45 ? 2 : r < 85 ? 3 : r < 99 ? 4 : 5;
        };
        int lv = Math.max(1, d.level);
        java.util.concurrent.ThreadLocalRandom rr = java.util.concurrent.ThreadLocalRandom.current();
        ItemStack it;
        if (rr.nextBoolean()) {
            Items.WType t = Items.WType.ofLine(Jobs.line(d));
            if (t == null || rr.nextDouble() < 0.3) t = Items.WType.values()[rr.nextInt(Items.WType.values().length)];
            it = Items.weapon(t, g, lv);
        } else it = Items.armor(Items.Slot.values()[rr.nextInt(4)], g, lv);
        p.getInventory().addItem(it).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        p.playSound(p.getLocation(), g >= 4 ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_CHEST_OPEN, 1f, 1.2f);
        Fx.particle(p.getLocation().add(0, 1.5, 0), g >= 3 ? org.bukkit.Particle.TOTEM_OF_UNDYING : org.bukkit.Particle.HAPPY_VILLAGER, 20, 0.5, 0.1);
        p.sendMessage(C.t("&6[장비 상자] " + Items.GRADE_COLOR[g] + Items.GRADE[g] + " &f장비가 나왔어요! &7" + C.plain(it.getItemMeta().displayName())));
        if (g >= 4) Bukkit.broadcast(C.t("&6[장비 상자] &f" + p.getName() + " &7님이 " + Items.GRADE_COLOR[g] + Items.GRADE[g] + " 장비&7를 뽑았어요!"));
    }

    // ============================================================ 연금술사: 물약·주문서
    record Buff(String id, String name, String desc, int price, int minutes, Material icon) {}
    static final List<Buff> BUFFS = List.of(
            new Buff("power", "&c힘의 물약", "주는 피해 +20%", 1500, 10, Material.BLAZE_POWDER),
            new Buff("guard", "&9수호의 물약", "받는 피해 -15%", 1500, 10, Material.IRON_NUGGET),
            new Buff("exp", "&a지식의 주문서", "얻는 경험치 +25%", 3000, 30, Material.EXPERIENCE_BOTTLE),
            new Buff("luck", "&e행운의 주문서", "장비·강화석 드롭 +50%", 3000, 30, Material.RABBIT_FOOT),
            new Buff("speed", "&f바람의 물약", "이동속도 +20%", 800, 10, Material.FEATHER));

    public static boolean buff(PlayerData d, String id) { return d.buffs.getOrDefault(id, 0L) > System.currentTimeMillis(); }

    private static void openAlchemy(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Village v = new Village("alchemy");
        v.inv = Bukkit.createInventory(v, 27, C.t("&8연금술사 — 물약·주문서 &7(" + d.gold + "G)"));
        for (int i = 0; i < 27; i++) v.inv.setItem(i, pane());
        for (int i = 0; i < BUFFS.size(); i++) {
            Buff b = BUFFS.get(i);
            long left = d.buffs.getOrDefault(b.id(), 0L) - System.currentTimeMillis();
            v.inv.setItem(10 + i, C.item(b.icon(), b.name(), List.of("&7" + b.desc() + " &8(" + b.minutes() + "분)",
                    left > 0 ? "&a남은 시간 " + (left / 60000 + 1) + "분 (사면 시간 추가)" : "&8효과 없음", "",
                    (d.gold >= b.price() ? "&6" : "&c") + "가격: " + b.price() + "G", "&e클릭: 사서 바로 사용")));
            v.act.put(10 + i, "buff:" + b.id());
        }
        int cost = Math.max(500, d.level * 200);
        v.inv.setItem(16, C.item(Material.ENCHANTED_BOOK, "&d&l스탯 초기화 주문서", List.of("&7투자한 스탯 포인트를 모두 돌려받아요", "",
                (d.gold >= cost ? "&6" : "&c") + "가격: " + cost + "G &8(레벨 x200)", "&e클릭: 사용")));
        v.act.put(16, "statreset");
        p.openInventory(v.inv);
    }

    public static int statResetCost(PlayerData d) { return d.freeResetUsed ? Math.max(500, d.level * 200) : 0; }

    /** 스탯 초기화: 투자한 포인트를 전부 돌려받음 (첫 번째는 무료) */
    public static boolean statReset(Player p) {
        PlayerData d = JobRPG.get().data(p);
        int sum = 0;
        for (int v : d.alloc) sum += v;
        if (sum <= 0) { Fx.bar(p, "&7투자한 스탯 포인트가 없어요"); return false; }
        int cost = statResetCost(d);
        if (d.gold < cost) { Fx.bar(p, "&c골드가 부족해요 (" + cost + "G)"); return false; }
        java.util.Arrays.fill(d.alloc, 0);
        d.gold -= cost;
        d.points += sum;
        d.freeResetUsed = true;
        JobRPG.get().apply(p);
        p.sendMessage(C.t("&d[스탯 초기화] &f스탯 포인트 " + sum + "개를 돌려받았어요" + (cost > 0 ? " &7(-" + cost + "G)" : " &a(첫 번째는 무료)")));
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.5f);
        return true;
    }

    private static void buyBuff(Player p, String id) {
        PlayerData d = JobRPG.get().data(p);
        Buff b = null;
        for (Buff x : BUFFS) if (x.id().equals(id)) b = x;
        if (b == null) return;
        if (d.gold < b.price()) { Fx.bar(p, "&c골드가 부족해요"); return; }
        d.gold -= b.price();
        long base = Math.max(System.currentTimeMillis(), d.buffs.getOrDefault(id, 0L));
        d.buffs.put(id, base + b.minutes() * 60_000L);
        if (id.equals("speed")) JobRPG.get().apply(p);
        p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1f, 1f);
        p.sendMessage(C.t("&b[연금술사] " + b.name() + " &7효과: " + b.desc() + " (" + b.minutes() + "분)"));
    }

    /** 떠돌이 상인 창 */
    public static void openGamblePublic(Player p) { openGamble(p); }
    public static void openAlchemyPublic(Player p) { openAlchemy(p); }

    public static void openWander(Player p) {
        if (Wander.here() == null) { Fx.bar(p, "&7떠돌이 상인이 떠났어요"); return; }
        openShop(p, false, true);
    }

    private static void openShop(Player p, boolean smith) { openShop(p, smith, false); }

    private static void openSoulShop(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Village v = new Village("shop_soul");
        v.inv = Bukkit.createInventory(v, 36, C.t("&4⚒ 신화 제작 &7(영혼석 " + d.souls + " · " + d.gold + "G)"));
        for (int i = 0; i < 36; i++) v.inv.setItem(i, pane());
        List<Ware> ws = soulWares(d);
        int[] pos = {11, 12, 14, 15};
        for (int i = 0; i < ws.size() && i < pos.length; i++) {
            Ware w = ws.get(i);
            ItemStack show = w.item().clone();
            ItemMeta m = show.getItemMeta();
            List<net.kyori.adventure.text.Component> lore = m.lore() == null ? new ArrayList<>() : new ArrayList<>(m.lore());
            lore.add(C.t(""));
            lore.add(C.t((d.souls >= w.souls() ? "&d" : "&c") + "영혼석 " + w.souls() + "개" + (w.price() > 0 ? (d.gold >= w.price() ? " &6+ " : " &c+ ") + w.price() + "G" : "")));
            lore.add(C.t("&7클릭: 제작"));
            m.lore(lore);
            show.setItemMeta(m);
            v.inv.setItem(pos[i], show);
            v.wares.put(pos[i], w);
        }
        if (Jobs.line(d) == null) v.inv.setItem(13, C.item(Material.BARRIER, "&7직업이 있어야 신화 무기를 만들 수 있어요", List.of()));
        v.inv.setItem(31, C.item(Material.ARROW, "&f← 돌아가기", List.of()));
        v.act.put(31, "back_s");
        p.openInventory(v.inv);
    }

    private static void openShop(Player p, boolean smith, boolean wander) {
        PlayerData d = JobRPG.get().data(p);
        Village v = new Village(wander ? "shop_w" : smith ? "shop_s" : "shop_m");
        v.inv = Bukkit.createInventory(v, 36, C.t(wander ? "&5✦ 떠돌이 상인 &7(" + Wander.leftText() + " · " + d.gold + "G)"
                : smith ? "&8⚒ 장비 구매 &7(내 골드 " + d.gold + "G)" : "&8✦ 상점 &7(내 골드 " + d.gold + "G)"));
        for (int i = 0; i < 36; i++) v.inv.setItem(i, pane());
        List<Ware> ws = wander ? Wander.STOCK : smith ? smithWares(p, d) : merchantWares();
        int[] pos = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 32, 33, 34};
        for (int i = 0; i < ws.size() && i < pos.length; i++) {
            Ware w = ws.get(i);
            ItemStack show = w.item().clone();
            ItemMeta m = show.getItemMeta();
            List<net.kyori.adventure.text.Component> lore = m.lore() == null ? new ArrayList<>() : new ArrayList<>(m.lore());
            lore.add(C.t(""));
            lore.add(C.t((d.gold >= w.price() ? "&6" : "&c") + "가격: " + w.price() + "G"));
            lore.add(C.t(wander ? "&7클릭: 사기 &8(하나뿐!)" : "&7클릭: 1개 사기" + (smith ? "" : " · 쉬프트+클릭: 5개")));
            m.lore(lore);
            show.setItemMeta(m);
            v.inv.setItem(pos[i], show);
            v.wares.put(pos[i], w);
        }
        if (!wander) {
            v.inv.setItem(31, C.item(Material.ARROW, "&f← 돌아가기", List.of()));
            v.act.put(31, smith ? "back_s" : "back_m");
        } else if (ws.isEmpty()) v.inv.setItem(13, C.item(Material.BARRIER, "&7다 팔렸어요!", List.of("&7다음 방문을 기다려 주세요")));
        if (!smith) v.inv.setItem(35, C.item(Material.HOPPER, "&e팔기", List.of("&7아래 내 가방에서 장비·전리품을 클릭하면 팔려요", "&8강화석·물약은 팔 수 없어요")));
        p.openInventory(v.inv);
    }

    private static int sellAll(Player p) {
        int total = 0;
        ItemStack[] cont = p.getInventory().getStorageContents();
        for (int i = 0; i < cont.length; i++) {
            ItemStack it = cont[i];
            if (it == null || Items.isGear(it)) continue;
            int pr = sellPrice(it);
            if (pr > 0) { total += pr; p.getInventory().setItem(i, null); }
        }
        return total;
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Village v)) return;
            if (v.kind.equals("sellbox")) return;   // 판매 상자는 자유롭게 넣고 빼기
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p)) return;
            PlayerData d = JobRPG.get().data(p);
            // 상점: 내 가방 클릭 = 팔기
            if (e.getClickedInventory() != null && e.getClickedInventory() != v.inv) {
                if (!v.kind.equals("shop_m")) return;
                ItemStack it = e.getCurrentItem();
                int pr = sellPrice(it);
                if (pr <= 0) { Fx.bar(p, "&7이건 팔 수 없어요"); return; }
                String nm = it.hasItemMeta() && it.getItemMeta().hasDisplayName() ? C.plain(it.getItemMeta().displayName()) : it.getType().name();
                e.setCurrentItem(null);
                d.gold += pr;
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.5f);
                p.sendMessage(C.t("&6[판매] &f" + nm + " &7→ &6+" + pr + "G &7(보유 " + d.gold + "G)"));
                openShop(p, false);
                return;
            }
            int slot = e.getRawSlot();
            Ware w = v.wares.get(slot);
            if (w != null && v.kind.equals("shop_soul")) {
                if (d.souls < w.souls() || d.gold < w.price()) { Fx.bar(p, "&c영혼석이나 골드가 부족해요"); p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f); return; }
                d.souls -= w.souls();
                d.gold -= w.price();
                ItemStack give = w.item().clone();
                if (Items.isGear(give) && !Items.isWeapon(give))
                    give = Items.armorSet(Items.Slot.values()[java.util.concurrent.ThreadLocalRandom.current().nextInt(4)], 9, Math.max(1, d.level));
                p.getInventory().addItem(give).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
                p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 0.8f);
                if (Items.isGear(give) && Items.intTag(give, "grade") >= 5)
                    Bukkit.broadcast(C.t("&c&l[신화] &f" + p.getName() + " &7님이 " + C.plain(give.getItemMeta().displayName()) + " &7을(를) 만들었습니다!"));
                openSoulShop(p);
                return;
            }
            if (w != null) {
                boolean wander = v.kind.equals("shop_w");
                if (wander && (Wander.here() == null || !Wander.STOCK.contains(w))) { Fx.bar(p, "&7이미 팔렸거나 상인이 떠났어요"); p.closeInventory(); return; }
                int n = (!v.kind.equals("shop_s") && !wander && e.isShiftClick()) ? 5 : 1;
                int cost = w.price() * n;
                if (d.gold < cost) { Fx.bar(p, "&c골드가 부족해요 (" + d.gold + " / " + cost + "G)"); p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f); return; }
                d.gold -= cost;
                for (int i = 0; i < n; i++) {
                    ItemStack give = w.item().clone();
                    if (wander) Wander.STOCK.remove(w);
                    if (v.kind.equals("shop_s") && Items.isGear(give) && !Items.isWeapon(give)) {
                        // 갑옷은 흉갑 대신 무작위 부위
                        give = Items.armor(Items.Slot.values()[java.util.concurrent.ThreadLocalRandom.current().nextInt(4)], Items.intTag(give, "grade"), Items.intTag(give, "ilv"));
                    }
                    p.getInventory().addItem(give).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
                }
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 1f, 1f);
                Fx.bar(p, "&a구매 완료 &6-" + cost + "G &7(남은 골드 " + d.gold + "G)");
                openShop(p, v.kind.equals("shop_s"), wander);
                return;
            }
            String a = v.act.get(slot);
            if (a == null) return;
            if (a.startsWith("box:")) { openBox(p, Integer.parseInt(a.substring(4))); openGamble(p); return; }
            if (a.startsWith("buff:")) { buyBuff(p, a.substring(5)); openAlchemy(p); return; }
            if (a.equals("statreset")) {
                statReset(p);
                openAlchemy(p);
                return;
            }
            if (a.equals("sellbox")) { openSellBox(p); return; }
            if (v.kind.equals("elder")) {
                if (a.equals("main")) { report(p, "elder"); openElder(p); }
                if (a.equals("titles")) { Titles.open(p); return; }
                else if (a.equals("nav")) Nav.open(p);
                return;
            }
            boolean smith = v.kind.equals("blacksmith");
            switch (a) {
                case "main" -> { report(p, smith ? "blacksmith" : "merchant"); open(p, v.kind); }
                case "enhance" -> Gui.openEnhance(p);
                case "soul" -> openSoulShop(p);
                case "mounts" -> Mounts.open(p, true);
                case "market" -> Market.open(p, 0, false);
                case "shop" -> openShop(p, smith);
                case "job" -> { if (d.job == null) Gui.openJob(p); else Gui.openAdvance(p); }
                case "board" -> Gui.openQuests(p, "board");
                case "sellall" -> {
                    int g = sellAll(p);
                    if (g <= 0) Fx.bar(p, "&7팔 전리품이 없어요");
                    else { d.gold += g; p.sendMessage(C.t("&6[판매] &f전리품 전부 &7→ &6+" + g + "G &7(보유 " + d.gold + "G)")); p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.5f); }
                    open(p, "merchant");
                }
                case "back_s" -> open(p, "blacksmith");
                case "back_m" -> open(p, "merchant");
                default -> {}
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof Village v && !v.kind.equals("sellbox")) e.setCancelled(true);
        }

        @EventHandler
        public void onClose(org.bukkit.event.inventory.InventoryCloseEvent e) {
            if (e.getInventory().getHolder() instanceof Village v && v.kind.equals("sellbox") && e.getPlayer() instanceof Player p)
                closeSellBox(p, e.getInventory());
        }

        /** 배고픔 없음 (배고픔 칸은 숨김) */
        @EventHandler
        public void onFood(org.bukkit.event.entity.FoodLevelChangeEvent e) {
            e.setCancelled(true);
            if (e.getEntity() instanceof Player p) { p.setFoodLevel(20); p.setSaturation(5); }
        }

        /** 경험치 바는 RPG 레벨 표시용 → 바닐라 경험치·마법부여 막기 */
        @EventHandler
        public void onExp(org.bukkit.event.player.PlayerExpChangeEvent e) { e.setAmount(0); }

        @EventHandler
        public void onEnchant(org.bukkit.event.enchantment.EnchantItemEvent e) {
            e.setCancelled(true);
            e.getEnchanter().sendMessage(C.t("&c이 서버에선 마법부여 대신 강화를 써요 (대장장이)"));
        }

        @EventHandler
        public void onDrink(PlayerItemConsumeEvent e) {
            ItemStack it = e.getItem();
            if (!it.hasItemMeta()) return;
            String c = it.getItemMeta().getPersistentDataContainer().get(key("consum"), PersistentDataType.STRING);
            if (c == null) return;
            Player p = e.getPlayer();
            PlayerData d = JobRPG.get().data(p);
            if (c.equals("hp")) {
                Fx.heal(p, Fx.maxHp(p) * 0.4, true);
            } else {
                double max = JobRPG.get().stat(p, Stat.MP);
                d.mana = Math.min(max, d.mana + max * 0.5);
                Fx.bar(p, "&9마나 회복");
            }
            Fx.later(1, () -> p.getInventory().remove(Material.GLASS_BOTTLE));
        }
    }
}
