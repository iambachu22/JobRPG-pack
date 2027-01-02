package kr.jobrpg;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 장비(무기·갑옷)와 강화석.
 * - 무기: 직업마다 쓰는 종류가 정해져 있음. 다른 직업 무기는 주워도 못 씀 (스탯 X, 공격·스킬 X)
 * - 갑옷: 누구나 착용 가능
 * - 강화: +0 ~ +15, 강화 1단계마다 장비 스탯 +8%
 */
public final class Items {
    private Items() {}

    // ============================================================ 종류·등급
    public enum WType {
        BOW("sniper", "장궁", Stat.AD, 5, null, 0),
        STAFF("cleric", "지팡이", Stat.AP, 6, Stat.MP, 10),
        SPEAR("lancer", "창", Stat.AD, 4, Stat.HP, 4),
        DAGGER("assassin", "단검", Stat.AD, 4.5, Stat.SPEED, 2),
        AXE("tank", "도끼", Stat.AD, 3, Stat.HP, 10),
        TOME("prayer", "기도서", Stat.REGEN, 0.4, Stat.HP, 5),
        HAMMER("warrior", "망치", Stat.AD, 5, Stat.HP, 8),
        SHORTBOW("archer", "단궁", Stat.AD, 4, Stat.SPEED, 2),
        WAND("mage", "마법봉", Stat.AP, 7, Stat.MP, 12),
        SCYTHE("vampire", "낫", Stat.AP, 4, Stat.AD, 2),
        SWORD("swordsman", "장검", Stat.AD, 4.5, Stat.SPEED, 2);

        public final String line, label;
        public final Stat main, sub;
        public final double mainBase, subBase;

        WType(String line, String label, Stat main, double mainBase, Stat sub, double subBase) {
            this.line = line; this.label = label; this.main = main; this.mainBase = mainBase; this.sub = sub; this.subBase = subBase;
        }

        public static WType ofLine(String line) {
            for (WType t : values()) if (t.line.equals(line)) return t;
            return null;
        }
    }

    public static final String[] GRADE = {"일반", "고급", "희귀", "영웅", "전설", "신화"};
    /** 등급별 착용 레벨 */
    public static final int[] REQ_LV = {1, 10, 25, 40, 60, 80};

    public static int reqLevel(ItemStack it) {
        if (!isGear(it)) return 1;
        return REQ_LV[Math.max(0, Math.min(5, intTag(it, "grade")))];
    }

    public static boolean levelOk(Player p, ItemStack it) {
        return JobRPG.get().data(p).level >= reqLevel(it);
    }
    public static final String[] GRADE_COLOR = {"&f", "&a", "&9", "&5", "&6", "&c"};
    private static final double[] GRADE_MUL = {1.0, 1.3, 1.7, 2.2, 3.0, 4.2};

    private static final String[][] WEAPON_NAMES = {
            {"사냥꾼의 활", "참나무 장궁", "질풍의 활", "매의 눈 장궁", "천공궁 아스트라", "별을 쏘는 활"},
            {"견습 지팡이", "은빛 성장", "빛의 홀", "대천사의 지팡이", "신성 지팡이 루미나", "천상의 지팡이 세라핌"},
            {"병사의 창", "강철 장창", "뇌명의 창", "용아창", "천룡창 게이볼그", "궁니르"},
            {"녹슨 단검", "흑철 단검", "독사의 이빨", "그림자 송곳니", "사신의 단검 녹턴", "공허의 송곳니"},
            {"나무꾼의 도끼", "강철 전투도끼", "수호자의 도끼", "성채 파괴자", "거신의 도끼 타이탄", "세계수 절단자"},
            {"낡은 기도서", "은장 기도서", "성자의 기도서", "예언의 성전", "기적의 성전 에덴", "신의 계시록"},
            {"나무 망치", "강철 전투망치", "대지의 망치", "거인의 철퇴", "천둥신의 망치 묠니르", "라그나로크 파쇄추"},
            {"초보 단궁", "자작나무 단궁", "바람의 단궁", "정령의 단궁", "폭풍궁 실피드", "바람의 왕 실피온"},
            {"견습 마법봉", "룬 마법봉", "불꽃의 마법봉", "대마도사의 지팡이", "아르카나의 봉 솔라리스", "창세의 봉"},
            {"녹슨 낫", "흑철 낫", "핏빛 낫", "밤의 수확자", "진조의 낫 크림슨", "종말의 수확자"},
            {"견습 장검", "기사의 장검", "바람가르기", "용살검 발뭉", "검신의 검 엑스칼리버", "천공검 아스트랄"},
    };
    private static final String[] METAL = {"STONE", "IRON", "IRON", "DIAMOND", "NETHERITE", "NETHERITE"};

    public enum Slot { HELMET("투구", 0.6), CHESTPLATE("흉갑", 1.0), LEGGINGS("각반", 0.8), BOOTS("장화", 0.5);
        final String label; final double mul;
        Slot(String label, double mul) { this.label = label; this.mul = mul; }
    }
    /** 갑옷 세트 (gen_armor.py 의 SETS 순서) */
    private static final String[] ARMOR_MAT = {"LEATHER", "CHAINMAIL", "IRON", "DIAMOND", "NETHERITE", "LEATHER", "CHAINMAIL", "IRON", "NETHERITE", "NETHERITE"};
    public static final int[] SET_GRADE = {0, 1, 2, 3, 4, 1, 2, 3, 4, 5};
    /** 지역별 전용 세트 (그 지역 몹이 가끔 떨어뜨림) */
    public static final java.util.Map<String, Integer> REGION_SET = java.util.Map.of("desert", 5, "swamp", 6, "frost", 7, "inferno", 8);
    /** 갑옷 세트 이름 (몬스터 드롭) — gen_armor.py 의 SETS 와 같은 순서 */
    public static final String[] ARMOR_NAME = {"방랑자의", "수비대", "푸른 기사의", "황혼의", "용린", "사막 유목민의", "늪지 사냥꾼의", "서리 감시자의", "화염 기사의", "천공의"};

    public static final String[] STONE_NAME = {"", "강화석", "상급 강화석", "전설 강화석"};
    private static final String[] STONE_COLOR = {"", "&7", "&d", "&6"};

    // ============================================================ 키
    private static NamespacedKey k(String s) { return new NamespacedKey(JobRPG.get(), s); }
    private static final PersistentDataType<String, String> S = PersistentDataType.STRING;
    private static final PersistentDataType<Integer, Integer> I = PersistentDataType.INTEGER;
    private static final PersistentDataType<Double, Double> D = PersistentDataType.DOUBLE;

    private static Material mat(String name, Material fallback) {
        Material m = Material.matchMaterial(name);
        return m == null ? fallback : m;
    }

    private static Material weaponMaterial(WType t, int grade) {
        return switch (t) {
            case BOW -> Material.BOW;
            case STAFF -> Material.BLAZE_ROD;
            case TOME -> Material.BOOK;
            case SPEAR -> mat(METAL[grade] + "_SPEAR", Material.TRIDENT);
            case DAGGER -> mat(METAL[grade] + "_SWORD", Material.IRON_SWORD);
            case AXE -> mat(METAL[grade] + "_AXE", Material.IRON_AXE);
            case HAMMER -> mat("MACE", Material.IRON_AXE);
            case SHORTBOW -> Material.BOW;
            case WAND -> Material.STICK;
            case SCYTHE -> mat(METAL[grade] + "_HOE", Material.IRON_HOE);
            case SWORD -> mat(METAL[grade] + "_SWORD", Material.IRON_SWORD);
        };
    }

    private static double lvMul(int lv) { return 1 + 0.06 * (Math.max(1, lv) - 1); }

    // ============================================================ 생성
    public static ItemStack weapon(WType t, int grade, int lv) {
        ItemStack it = new ItemStack(weaponMaterial(t, grade));
        ItemMeta m = it.getItemMeta();
        PersistentDataContainer pc = m.getPersistentDataContainer();
        pc.set(k("gear"), S, "weapon");
        pc.set(k("wtype"), S, t.name());
        pc.set(k("grade"), I, grade);
        pc.set(k("ilv"), I, lv);
        pc.set(k("enh"), I, 0);
        pc.set(k("name"), S, WEAPON_NAMES[t.ordinal()][grade]);
        double mul = lvMul(lv) * GRADE_MUL[grade];
        pc.set(k("s_" + t.main.name()), D, round(t.mainBase * mul));
        if (t.sub != null) pc.set(k("s_" + t.sub.name()), D, round(t.subBase * mul));
        if (grade >= 2) pc.set(k("s_SPEED"), D, (double) (grade - 1) * 2);
        m.setItemModel(NamespacedKey.fromString("jobrpg:weapon/" + t.name().toLowerCase() + "_" + grade));
        m.setUnbreakable(true);
        if (t == WType.BOW || t == WType.SHORTBOW) m.addEnchant(Enchantment.INFINITY, 1, true);
        if (t == WType.SPEAR && it.getType() == Material.TRIDENT) m.addEnchant(Enchantment.LOYALTY, 3, true);
        it.setItemMeta(m);
        render(it);
        return it;
    }

    /** 등급으로 갑옷 (그 등급 기본 세트) */
    public static ItemStack armor(Slot slot, int grade, int lv) {
        return armorSet(slot, grade >= 5 ? 9 : Math.max(0, grade), lv);
    }

    public static ItemStack armorSet(Slot slot, int set, int lv) {
        int grade = SET_GRADE[set];
        ItemStack it = new ItemStack(mat(ARMOR_MAT[set] + "_" + slot.name(), Material.LEATHER_CHESTPLATE));
        ItemMeta m = it.getItemMeta();
        PersistentDataContainer pc = m.getPersistentDataContainer();
        pc.set(k("gear"), S, "armor");
        pc.set(k("grade"), I, grade);
        pc.set(k("ilv"), I, lv);
        pc.set(k("enh"), I, 0);
        pc.set(k("name"), S, ARMOR_NAME[set] + " " + slot.label);
        pc.set(k("set"), I, set);
        double mul = lvMul(lv) * GRADE_MUL[grade] * slot.mul;
        // 리소스팩 모양: 아이콘 + 입었을 때 모습
        m.setItemModel(NamespacedKey.fromString("jobrpg:armor/" + set + "_" + slot.name().toLowerCase()));
        org.bukkit.inventory.meta.components.EquippableComponent eq = m.getEquippable();
        eq.setSlot(switch (slot) {
            case HELMET -> org.bukkit.inventory.EquipmentSlot.HEAD;
            case CHESTPLATE -> org.bukkit.inventory.EquipmentSlot.CHEST;
            case LEGGINGS -> org.bukkit.inventory.EquipmentSlot.LEGS;
            case BOOTS -> org.bukkit.inventory.EquipmentSlot.FEET;
        });
        eq.setModel(NamespacedKey.fromString("jobrpg:armor_" + set));
        m.setEquippable(eq);
        pc.set(k("s_HP"), D, round(8 * mul));
        pc.set(k("s_DEF"), D, round(6 * mul));
        pc.set(k("s_MR"), D, round(4 * mul));
        if (grade >= 1) pc.set(k("s_REGEN"), D, round(0.15 * mul));
        if (grade >= 3) pc.set(k("s_SPEED"), D, round(2 * slot.mul * (grade - 2)));
        // 세트 특징
        switch (set) {
            case 5 -> pc.set(k("s_SPEED"), D, round(3 * slot.mul));                 // 사막: 빠름
            case 6 -> pc.set(k("s_REGEN"), D, round(0.35 * mul));                  // 늪지: 재생
            case 7 -> pc.set(k("s_MR"), D, round(8 * mul));                        // 서리: 마법방어
            case 8 -> pc.set(k("s_AD"), D, round(2 * mul));                        // 화염: 공격
            case 9 -> { pc.set(k("s_AP"), D, round(2 * mul)); pc.set(k("s_AD"), D, round(2 * mul)); }   // 천공
            default -> {}
        }
        m.setUnbreakable(true);
        it.setItemMeta(m);
        render(it);
        return it;
    }

    /** 처음 접속하면 주는 가장 약한 검 (누구나 사용, 직업 무기 아님) */
    public static ItemStack starterSword() {
        ItemStack it = new ItemStack(Material.WOODEN_SWORD);
        ItemMeta m = it.getItemMeta();
        m.getPersistentDataContainer().set(k("gear"), S, "starter");
        m.displayName(C.t("&f초보자의 목검"));
        List<Component> lore = new ArrayList<>();
        lore.add(C.t("&7가장 약한 검 · 누구나 쓸 수 있어요"));
        lore.add(C.t("&8직업을 얻으면 직업 무기로 바꾸세요"));
        m.lore(lore);
        m.setUnbreakable(true);
        it.setItemMeta(m);
        return it;
    }

    public static ItemStack stone(int tier, int amount) {
        ItemStack it = new ItemStack(Material.AMETHYST_SHARD, amount);
        ItemMeta m = it.getItemMeta();
        m.getPersistentDataContainer().set(k("stone"), I, tier);
        m.setItemModel(NamespacedKey.fromString("jobrpg:stone/tier" + tier));
        m.displayName(C.t(STONE_COLOR[tier] + "&l" + STONE_NAME[tier]));
        List<Component> lore = new ArrayList<>();
        lore.add(C.t("&7장비 강화 재료"));
        lore.add(C.t(tier == 1 ? "&8+0 → +5 강화에 사용" : tier == 2 ? "&8+5 → +10 강화에 사용" : "&8+10 → +15 강화에 사용"));
        lore.add(C.t("&8메뉴 → 강화"));
        m.lore(lore);
        it.setItemMeta(m);
        return it;
    }

    private static double round(double v) { return Math.round(v * 10) / 10.0; }

    // ============================================================ 읽기
    public static boolean isGear(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(k("gear"), S);
    }

    public static boolean isWeapon(ItemStack it) {
        return isGear(it) && "weapon".equals(it.getItemMeta().getPersistentDataContainer().get(k("gear"), S));
    }

    public static WType wtype(ItemStack it) {
        if (!isWeapon(it)) return null;
        try { return WType.valueOf(it.getItemMeta().getPersistentDataContainer().get(k("wtype"), S)); }
        catch (Exception e) { return null; }
    }

    public static int stoneTier(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return 0;
        Integer t = it.getItemMeta().getPersistentDataContainer().get(k("stone"), I);
        return t == null ? 0 : t;
    }

    public static int intTag(ItemStack it, String key) {
        Integer v = it.getItemMeta().getPersistentDataContainer().get(k(key), I);
        return v == null ? 0 : v;
    }

    /** 강화까지 반영된 장비 스탯 */
    public static double stat(ItemStack it, Stat s) {
        Double v = it.getItemMeta().getPersistentDataContainer().get(k("s_" + s.name()), D);
        if (v == null) return 0;
        return v * (1 + 0.08 * intTag(it, "enh"));
    }

    /** 이 무기를 이 플레이어가 쓸 수 있나 */
    public static boolean canUse(Player p, ItemStack it) {
        WType t = wtype(it);
        if (t == null) return false;
        if (!levelOk(p, it)) return false;
        PlayerData d = JobRPG.get().data(p);
        if (d.job == null) return t.line.equals(d.jobQuest);   // 입문 시험 중이면 그 직업 무기 사용 가능
        return t.line.equals(Jobs.line(d));
    }

    /** 바닐라 무기(RPG 장비가 아닌 칼·활 등)인지 */
    public static boolean isVanillaWeapon(ItemStack it) {
        if (it == null || isGear(it)) return false;
        String n = it.getType().name();
        return n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_SPEAR") || n.equals("BOW") || n.equals("CROSSBOW")
                || n.equals("TRIDENT") || n.equals("MACE");
    }

    /** 장착 중인 장비의 스탯 합 (손에 든 무기는 내 직업 것일 때만) */
    public static double[] equipBonus(Player p) {
        double[] b = new double[Stat.values().length];
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (isWeapon(hand) && canUse(p, hand)) for (Stat s : Stat.values()) b[s.ordinal()] += stat(hand, s);
        for (ItemStack a : p.getInventory().getArmorContents()) {
            if (a != null && isGear(a) && !isWeapon(a) && levelOk(p, a)) for (Stat s : Stat.values()) b[s.ordinal()] += stat(a, s);
        }
        return b;
    }

    // ============================================================ 표시
    public static void render(ItemStack it) {
        ItemMeta m = it.getItemMeta();
        PersistentDataContainer pc = m.getPersistentDataContainer();
        int grade = intTag(it, "grade"), enh = intTag(it, "enh"), lv = intTag(it, "ilv");
        String name = pc.get(k("name"), S);
        m.displayName(C.t(GRADE_COLOR[grade] + (enh > 0 ? "&e+" + enh + " " + GRADE_COLOR[grade] : "") + name));
        List<String> l = new ArrayList<>();
        WType t = wtype(it);
        if (t != null) {
            Jobs.JobDef root = Jobs.get(t.line);
            l.add(GRADE_COLOR[grade] + GRADE[grade] + " " + t.label + " &8· " + (root == null ? "" : root.name() + " 전용"));
        } else {
            l.add(GRADE_COLOR[grade] + GRADE[grade] + " 갑옷 &8· 모든 직업 착용 가능");
        }
        l.add("&8아이템 레벨 " + lv + (enh > 0 ? " · 강화 +" + enh + " (스탯 +" + (enh * 8) + "%)" : ""));
        l.add("&e착용 레벨: Lv." + REQ_LV[Math.max(0, Math.min(5, grade))] + " 이상");
        l.add("");
        for (Stat s : Stat.values()) {
            Double v = pc.get(k("s_" + s.name()), D);
            if (v == null) continue;
            l.add(s.color + s.label + " &f+" + C.num(v * (1 + 0.08 * enh)) + s.unit());
        }
        if (t != null) {
            Traits.Trait tr = Traits.of(t, grade);
            if (tr != null) { l.add(""); l.add("&d✦ 고유 효과: &f" + tr.name()); l.add("&7  " + tr.desc()); }
        }
        l.add("&8강화: 메뉴 → 강화 (손에 들고)");
        List<Component> lore = new ArrayList<>();
        for (String s : l) lore.add(C.t(s));
        m.lore(lore);
        m.setEnchantmentGlintOverride(enh >= 10 ? Boolean.TRUE : null);
        it.setItemMeta(m);
    }

    // ============================================================ 드롭
    public static int rollGrade(boolean boss) { return rollGrade(boss, 1); }

    public static int rollGrade(boolean boss, int mobLevel) {
        double r = ThreadLocalRandom.current().nextDouble() * 100;
        if (boss && mobLevel >= 60 && r < 2) return 5;          // 신화: 높은 레벨 보스만, 아주 드물게
        if (boss) return r < 10 ? 4 : r < 40 ? 3 : 2;
        return r < 1 ? 4 : r < 5 ? 3 : r < 15 ? 2 : r < 40 ? 1 : 0;
    }

    public static List<ItemStack> rollDrops(int mobLevel, boolean boss) { return rollDrops(mobLevel, boss, null); }

    public static List<ItemStack> rollDrops(int mobLevel, boolean boss, String region) {
        List<ItemStack> out = new ArrayList<>();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (boss || r.nextDouble() < 0.07) {
            WType t = WType.values()[r.nextInt(WType.values().length)];
            out.add(weapon(t, rollGrade(boss, mobLevel), mobLevel));
        }
        if (boss || r.nextDouble() < 0.06) {
            Slot s = Slot.values()[r.nextInt(Slot.values().length)];
            int g = rollGrade(boss, mobLevel);
            Integer rs = region == null ? null : REGION_SET.get(region);
            // 그 지역 전용 세트: 등급이 맞으면 절반 확률로
            if (rs != null && (SET_GRADE[rs] == g || (boss && r.nextBoolean())) && r.nextBoolean()) out.add(armorSet(s, rs, mobLevel));
            else out.add(armor(s, g, mobLevel));
        }
        if (r.nextDouble() < (boss ? 1 : 0.20)) out.add(stone(1, boss ? 3 + r.nextInt(3) : 1));
        if (mobLevel >= 20 && r.nextDouble() < (boss ? 0.8 : 0.06)) out.add(stone(2, boss ? 1 + r.nextInt(2) : 1));
        if (mobLevel >= 50 && r.nextDouble() < (boss ? 0.4 : 0.015)) out.add(stone(3, 1));
        return out;
    }

    // ============================================================ 강화
    private static final int[] RATE = {100, 95, 90, 85, 80, 70, 60, 50, 45, 40, 35, 30, 25, 20, 15};
    public static final int MAX_ENH = 15;

    public static int rate(int enh) { return enh >= MAX_ENH ? 0 : RATE[enh]; }
    public static int stoneNeed(int enh) { return enh < 5 ? 1 : enh < 10 ? 2 : 3; }
    /** 강화 골드 비용 */
    public static int enhanceCost(ItemStack it) { return (int) (100 * (intTag(it, "enh") + 1) * (intTag(it, "grade") + 1) * (1 + intTag(it, "enh") * 0.15)); }
    public static int stoneCount(int enh) { return enh < 5 ? 1 : enh < 10 ? 2 : 3; }

    public static String failText(int enh) {
        if (enh < 5) return "&a실패해도 강화 단계 유지";
        if (enh < 10) return "&e실패하면 강화 단계 -1";
        return "&c실패하면 강화 단계 -1, 10% 확률로 장비 파괴";
    }

    public static int countStones(Player p, int tier) {
        int n = 0;
        for (ItemStack it : p.getInventory().getContents()) if (stoneTier(it) == tier) n += it.getAmount();
        return n;
    }

    private static void takeStones(Player p, int tier, int amount) {
        ItemStack[] inv = p.getInventory().getContents();
        for (int i = 0; i < inv.length && amount > 0; i++) {
            ItemStack it = inv[i];
            if (stoneTier(it) != tier) continue;
            int take = Math.min(amount, it.getAmount());
            it.setAmount(it.getAmount() - take);
            amount -= take;
            p.getInventory().setItem(i, it.getAmount() <= 0 ? null : it);
        }
    }

    /** 손에 든 장비 강화. 결과 메시지를 돌려줌 */
    /** 강화할 장비 칸: 고른 칸 → 손 → 입은 갑옷·가방의 첫 장비 */
    public static int enhanceSlot(Player p) {
        PlayerData d = JobRPG.get().data(p);
        org.bukkit.inventory.PlayerInventory inv = p.getInventory();
        if (d.enhSlot >= 0 && d.enhSlot < inv.getSize() && isGear(inv.getItem(d.enhSlot))) return d.enhSlot;
        if (isGear(inv.getItemInMainHand())) return inv.getHeldItemSlot();
        for (int i = 0; i < 36; i++) if (isWeapon(inv.getItem(i))) return i;
        for (int i = 0; i < inv.getSize(); i++) if (isGear(inv.getItem(i))) return i;
        return -1;
    }

    public static String enhance(Player p) {
        int slot = enhanceSlot(p);
        ItemStack it = slot < 0 ? null : p.getInventory().getItem(slot);
        if (!isGear(it)) return "&c가방에 강화할 장비가 없어요";
        if ("starter".equals(it.getItemMeta().getPersistentDataContainer().get(k("gear"), S))) return "&c초보자의 목검은 강화할 수 없어요";
        int enh = intTag(it, "enh");
        if (enh >= MAX_ENH) return "&e이미 최대 강화(+15)입니다";
        int tier = stoneNeed(enh), need = stoneCount(enh);
        if (countStones(p, tier) < need) return "&c" + STONE_NAME[tier] + "이(가) 부족합니다 (" + need + "개 필요)";
        int cost = enhanceCost(it);
        PlayerData pd = JobRPG.get().data(p);
        if (pd.gold < cost) return "&c골드가 부족합니다 (" + cost + "G 필요)";
        pd.gold -= cost;
        takeStones(p, tier, need);
        ItemMeta m = it.getItemMeta();
        boolean ok = ThreadLocalRandom.current().nextInt(100) < rate(enh);
        String msg;
        if (ok) {
            m.getPersistentDataContainer().set(k("enh"), I, enh + 1);
            pd.maxEnh = Math.max(pd.maxEnh, enh + 1);
            Village.onEnhance(p);
            msg = "&a&l강화 성공! &e+" + (enh + 1);
        } else if (enh >= 10 && ThreadLocalRandom.current().nextInt(100) < 10) {
            p.getInventory().setItem(slot, null);
            return "&4&l강화 실패... 장비가 파괴되었습니다";
        } else if (enh >= 5) {
            m.getPersistentDataContainer().set(k("enh"), I, enh - 1);
            msg = "&c강화 실패 &7(+" + enh + " → +" + (enh - 1) + ")";
        } else {
            msg = "&c강화 실패 &7(단계 유지)";
        }
        it.setItemMeta(m);
        render(it);
        p.getInventory().setItem(slot, it);
        return msg;
    }
}
