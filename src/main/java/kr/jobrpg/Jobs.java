package kr.jobrpg;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 직업 트리. 1차(6개) → 2차(각 2갈래) → 3차(각 2갈래).
 * 각 노드는 스탯 보너스 1세트와 스킬 1개를 가진다. 전직하면 이전 단계 보너스·스킬도 그대로 유지.
 */
public final class Jobs {

    public record JobDef(String id, String name, String line, int tier, String parent, DmgType type,
                         Material weapon, double ap, double ad, double spd, double hp, double regen, String desc) {
        public double bonus(Stat s) {
            return switch (s) {
                case AP -> ap;
                case AD -> ad;
                case SPEED -> spd;
                case HP -> hp;
                case REGEN -> regen;
                default -> 0;
            };
        }
    }

    public static final int TIER2_LEVEL = 30;
    public static final int TIER3_LEVEL = 60;
    public static final int MAX_LEVEL = 100;

    private static final Map<String, JobDef> ALL = new LinkedHashMap<>();

    private Jobs() {}

    private static void add(String id, String name, String line, int tier, String parent, DmgType type, Material weapon,
                            double ap, double ad, double spd, double hp, double regen, String desc) {
        ALL.put(id, new JobDef(id, name, line, tier, parent, type, weapon, ap, ad, spd, hp, regen, desc));
    }

    static {
        // ================= 저격수 (물리) =================
        add("sniper", "저격수", "sniper", 1, null, DmgType.PHYSICAL, Material.BOW, 0, 6, 5, 6, 0.2,
                "장궁으로 아주 먼 곳의 적을 꿰뚫는다. 한 방이 강하고 헤드샷(1.5배)");
        add("sniper_marksman", "명사수", "sniper", 2, "sniper", DmgType.PHYSICAL, null, 0, 12, 5, 10, 0.2,
                "한 발 한 발에 모든 것을 거는 정밀 사격");
        add("sniper_hawkeye", "매의 눈", "sniper", 3, "sniper_marksman", DmgType.PHYSICAL, null, 0, 20, 5, 20, 0.3,
                "표식을 새긴 적은 도망칠 수 없다");
        add("sniper_flash", "섬광 사수", "sniper", 3, "sniper_marksman", DmgType.PHYSICAL, null, 0, 16, 10, 20, 0.3,
                "하늘을 뒤덮는 화살비");
        add("sniper_assassin", "잠복 사수", "sniper", 2, "sniper", DmgType.PHYSICAL, null, 0, 10, 10, 8, 0.2,
                "숨어서 기회를 노리는 전술 저격");
        add("sniper_shadow", "그림자 저격수", "sniper", 3, "sniper_assassin", DmgType.PHYSICAL, null, 0, 18, 12, 15, 0.3,
                "빈사 상태의 적을 처형한다");
        add("sniper_bomber", "폭약 전문가", "sniper", 3, "sniper_assassin", DmgType.PHYSICAL, null, 0, 18, 6, 25, 0.3,
                "화살 끝에 화약을 묶었다");

        // ================= 성직자 (마법/주문력) =================
        add("cleric", "성직자", "cleric", 1, null, DmgType.MAGIC, Material.BLAZE_ROD, 10, 0, 0, 10, 0.5,
                "성스러운 마법으로 아군을 치유하고 적을 벌한다 (주문력 계열)");
        add("cleric_priest", "사제", "cleric", 2, "cleric", DmgType.MAGIC, null, 16, 0, 0, 15, 0.8,
                "회복과 축복의 달인");
        add("cleric_archpriest", "대사제", "cleric", 3, "cleric_priest", DmgType.MAGIC, null, 25, 0, 0, 25, 1.2,
                "천상의 은총으로 모두를 일으킨다");
        add("cleric_lightguard", "빛의 수호자", "cleric", 3, "cleric_priest", DmgType.MAGIC, null, 20, 0, 0, 40, 1.0,
                "빛의 방패로 아군을 지킨다");
        add("cleric_judge", "심판관", "cleric", 2, "cleric", DmgType.MAGIC, null, 20, 0, 3, 10, 0.5,
                "빛을 무기로 삼은 전투 성직자");
        add("cleric_inquisitor", "이단심문관", "cleric", 3, "cleric_judge", DmgType.MAGIC, null, 30, 0, 3, 20, 0.6,
                "정화의 불꽃으로 모든 것을 태운다");
        add("cleric_executor", "천벌의 집행자", "cleric", 3, "cleric_judge", DmgType.MAGIC, null, 34, 0, 3, 15, 0.6,
                "하늘의 번개를 내리꽂는다");

        // ================= 창술사 (물리) =================
        add("lancer", "창술사", "lancer", 1, null, DmgType.PHYSICAL, Material.TRIDENT, 0, 5, 3, 12, 0.3,
                "긴 창으로 남들보다 한 칸 멀리서 공격한다 (공격 사거리 +1)");
        add("lancer_dragoon", "용기사", "lancer", 2, "lancer", DmgType.PHYSICAL, null, 0, 10, 5, 18, 0.3,
                "하늘 높이 뛰어올라 내리꽂는다");
        add("lancer_dragonknight", "드래곤 나이트", "lancer", 3, "lancer_dragoon", DmgType.PHYSICAL, null, 0, 16, 5, 30, 0.4,
                "용의 숨결을 창에 담았다");
        add("lancer_skylancer", "천공 창기사", "lancer", 3, "lancer_dragoon", DmgType.PHYSICAL, null, 0, 20, 8, 20, 0.4,
                "구름 위에서 낙뢰처럼 창을 던진다");
        add("lancer_dancer", "창검무사", "lancer", 2, "lancer", DmgType.PHYSICAL, null, 0, 9, 8, 14, 0.3,
                "춤추듯 쉴 새 없이 찌른다");
        add("lancer_thunder", "뇌창", "lancer", 3, "lancer_dancer", DmgType.PHYSICAL, null, 0, 17, 10, 20, 0.4,
                "번개가 적에서 적으로 튄다");
        add("lancer_thousand", "천창무신", "lancer", 3, "lancer_dancer", DmgType.PHYSICAL, null, 0, 15, 12, 28, 0.5,
                "천 개의 창이 소용돌이친다");

        // ================= 뱀파이어 (마법/주문력, 흡혈) =================
        add("vampire", "뱀파이어", "vampire", 1, null, DmgType.MAGIC, Material.IRON_HOE, 8, 2, 4, 8, 0.0,
                "피의 마법을 다룬다. 모든 피해의 10%를 흡혈 (스킬은 주문력, 칼질은 물리피해)");
        add("vampire_bloodmage", "혈마법사", "vampire", 2, "vampire", DmgType.MAGIC, null, 16, 0, 4, 12, 0.0,
                "자신의 피를 대가로 폭발적인 마법을 쓴다");
        add("vampire_lord", "핏빛 군주", "vampire", 3, "vampire_bloodmage", DmgType.MAGIC, null, 28, 0, 4, 20, 0.0,
                "주변의 생명을 빨아들이는 피의 군림");
        add("vampire_chain", "혈사술사", "vampire", 3, "vampire_bloodmage", DmgType.MAGIC, null, 24, 0, 6, 25, 0.0,
                "핏빛 사슬로 적을 묶어 끌어온다");
        add("vampire_blade", "혈귀검사", "vampire", 2, "vampire", DmgType.PHYSICAL, null, 0, 10, 8, 14, 0.0,
                "마법 대신 칼을 택한 뱀파이어 (이 갈래부터 스킬이 물리피해)");
        add("vampire_progenitor", "진조", "vampire", 3, "vampire_blade", DmgType.PHYSICAL, null, 0, 18, 10, 25, 0.0,
                "박쥐 떼로 흩어졌다가 다시 나타난다");
        add("vampire_hunter", "밤의 사냥꾼", "vampire", 3, "vampire_blade", DmgType.PHYSICAL, null, 0, 20, 12, 18, 0.0,
                "사냥감에게 달려들어 난도질한다");

        // ================= 탱커 (물리) =================
        add("tank", "탱커", "tank", 1, null, DmgType.PHYSICAL, Material.IRON_AXE, 0, 3, 0, 30, 0.6,
                "받는 피해 15% 감소 (전직마다 +5%). 방패와 도끼로 전선을 지킨다");
        add("tank_guardian", "수호기사", "tank", 2, "tank", DmgType.PHYSICAL, null, 0, 5, 0, 50, 0.8,
                "적의 시선을 끌고 버틴다");
        add("tank_fortress", "철벽의 성채", "tank", 3, "tank_guardian", DmgType.PHYSICAL, null, 0, 6, 0, 90, 1.2,
                "움직이는 성벽");
        add("tank_paladin", "성기사", "tank", 3, "tank_guardian", DmgType.PHYSICAL, null, 0, 10, 0, 70, 1.0,
                "신성한 망치로 적을 부수고 아군을 지킨다");
        add("tank_berserker", "광전사", "tank", 2, "tank", DmgType.PHYSICAL, null, 0, 10, 4, 35, 0.6,
                "분노를 힘으로 바꾼다");
        add("tank_fury", "분노의 화신", "tank", 3, "tank_berserker", DmgType.PHYSICAL, null, 0, 16, 6, 50, 0.8,
                "피의 회오리");
        add("tank_quake", "대지 파괴자", "tank", 3, "tank_berserker", DmgType.PHYSICAL, null, 0, 18, 2, 55, 0.8,
                "땅을 갈라 적을 날려버린다");

        // ================= 기도술사 (기도: 신앙심, 신성 피해) =================
        add("prayer", "기도술사", "prayer", 1, null, DmgType.HOLY, Material.BOOK, 0, 0, 2, 15, 1.0,
                "마법이 아니라 기도로 신의 응답을 받는다. 웅크리고 가만히 있으면 신앙심이 차오르고, 기도는 신앙심을 바쳐 영창한 뒤 발동. 신성 피해는 방어를 무시");
        add("prayer_monk", "수도승", "prayer", 2, "prayer", DmgType.HOLY, null, 0, 4, 6, 25, 1.5,
                "몸을 단련하는 기도. 맨손·무기 공격에 신성 피해가 실린다");
        add("prayer_pilgrim", "순례자", "prayer", 3, "prayer_monk", DmgType.HOLY, null, 0, 6, 12, 35, 2.0,
                "멈추지 않는 순례의 발걸음");
        add("prayer_ascetic", "고행자", "prayer", 3, "prayer_monk", DmgType.HOLY, null, 0, 8, 4, 50, 2.5,
                "스스로를 바쳐 기적을 얻는다");
        add("prayer_prophet", "예언자", "prayer", 2, "prayer", DmgType.HOLY, null, 0, 0, 3, 20, 2.0,
                "신탁으로 적의 운명을 정한다");
        add("prayer_oracle", "신탁자", "prayer", 3, "prayer_prophet", DmgType.HOLY, null, 0, 0, 4, 30, 2.5,
                "피할 수 없는 운명의 예언");
        add("prayer_miracle", "기적행자", "prayer", 3, "prayer_prophet", DmgType.HOLY, null, 0, 0, 4, 40, 3.0,
                "간절한 기도 끝에 기적이 내린다");
    }

    static {
        // ================= 암살자 (물리, 단검 · 순간 폭딜) =================
        add("assassin", "암살자", "assassin", 1, null, DmgType.PHYSICAL, Material.IRON_SWORD, 0, 7, 10, 4, 0.2,
                "단검으로 적의 등 뒤를 노린다. 뒤에서 때리면 피해 1.3배");
        add("assassin_shadow", "그림자", "assassin", 2, "assassin", DmgType.PHYSICAL, null, 0, 13, 14, 8, 0.2,
                "그림자 속을 걷는 자");
        add("assassin_ninja", "닌자", "assassin", 3, "assassin_shadow", DmgType.PHYSICAL, null, 0, 20, 20, 12, 0.3,
                "분신과 표창으로 전장을 휘젓는다");
        add("assassin_reaper", "사신", "assassin", 3, "assassin_shadow", DmgType.PHYSICAL, null, 0, 26, 12, 10, 0.2,
                "목숨을 거두는 일격");
        add("assassin_poison", "독술사", "assassin", 2, "assassin", DmgType.PHYSICAL, null, 0, 11, 10, 12, 0.3,
                "칼날에 독을 바른다");
        add("assassin_venom", "맹독술사", "assassin", 3, "assassin_poison", DmgType.PHYSICAL, null, 0, 18, 12, 20, 0.4,
                "한 번 중독되면 빠져나갈 수 없다");
        add("assassin_mist", "독안개 암살자", "assassin", 3, "assassin_poison", DmgType.PHYSICAL, null, 0, 16, 14, 22, 0.4,
                "독안개로 무리를 한꺼번에 녹인다");

        // ================= 궁수 (물리, 단궁 · 빠른 연사와 기동) =================
        add("archer", "궁수", "archer", 1, null, DmgType.PHYSICAL, Material.BOW, 0, 5, 8, 8, 0.3,
                "가벼운 단궁으로 움직이며 쏜다. 저격수보다 약하지만 빠르고 많이 쏜다");
        add("archer_rapid", "연사수", "archer", 2, "archer", DmgType.PHYSICAL, null, 0, 10, 10, 12, 0.3,
                "쉬지 않고 쏟아지는 화살");
        add("archer_storm", "폭풍 궁수", "archer", 3, "archer_rapid", DmgType.PHYSICAL, null, 0, 16, 14, 18, 0.4,
                "바람을 실은 화살 폭풍");
        add("archer_element", "정령 궁수", "archer", 3, "archer_rapid", DmgType.PHYSICAL, null, 0, 16, 10, 20, 0.4,
                "불·얼음·번개 화살을 번갈아 쏜다");
        add("archer_ranger", "레인저", "archer", 2, "archer", DmgType.PHYSICAL, null, 0, 9, 12, 14, 0.4,
                "숲을 누비는 사냥꾼, 덫과 함정의 달인");
        add("archer_beast", "야수 사냥꾼", "archer", 3, "archer_ranger", DmgType.PHYSICAL, null, 0, 15, 14, 24, 0.5,
                "늑대와 함께 사냥한다");
        add("archer_trapper", "덫 사냥꾼", "archer", 3, "archer_ranger", DmgType.PHYSICAL, null, 0, 17, 12, 20, 0.4,
                "덫과 폭탄 화살로 길목을 지킨다");

        // ================= 마법사 (마법/주문력 · 원소 광역) =================
        add("mage", "마법사", "mage", 1, null, DmgType.MAGIC, Material.STICK, 12, 0, 2, 6, 0.3,
                "마법봉으로 원소 마법을 쓴다. 약하지만 광역 피해가 가장 강하다");
        add("mage_fire", "화염술사", "mage", 2, "mage", DmgType.MAGIC, null, 22, 0, 2, 10, 0.3,
                "모든 것을 태우는 불꽃");
        add("mage_meteor", "대마도사", "mage", 3, "mage_fire", DmgType.MAGIC, null, 36, 0, 2, 15, 0.4,
                "하늘에서 별을 떨어뜨린다");
        add("mage_inferno", "업화의 마녀", "mage", 3, "mage_fire", DmgType.MAGIC, null, 32, 0, 4, 18, 0.4,
                "지나간 자리는 불바다가 된다");
        add("mage_frost", "빙결술사", "mage", 2, "mage", DmgType.MAGIC, null, 18, 0, 2, 16, 0.4,
                "얼음으로 적을 묶는다");
        add("mage_blizzard", "눈보라의 현자", "mage", 3, "mage_frost", DmgType.MAGIC, null, 30, 0, 2, 24, 0.5,
                "끝없는 눈보라");
        add("mage_time", "시공술사", "mage", 3, "mage_frost", DmgType.MAGIC, null, 28, 0, 6, 20, 0.5,
                "시간을 멈추고 공간을 접는다");

        // ================= 검사 (물리, 장검 · 빠른 베기와 반격) =================
        add("swordsman", "검사", "swordsman", 1, null, DmgType.PHYSICAL, Material.IRON_SWORD, 0, 7, 7, 9, 0.3,
                "장검으로 빠르게 베고 받아친다. 균형 잡힌 근접 직업");
        add("swordsman_saint", "검성", "swordsman", 2, "swordsman", DmgType.PHYSICAL, null, 0, 13, 9, 14, 0.3,
                "검 하나로 모든 것을 베는 정통 검술");
        add("swordsman_god", "검신", "swordsman", 3, "swordsman_saint", DmgType.PHYSICAL, null, 0, 21, 11, 20, 0.4,
                "검의 경지에 오른 자. 베기마다 검기가 날아간다");
        add("swordsman_iai", "발도술사", "swordsman", 3, "swordsman_saint", DmgType.PHYSICAL, null, 0, 25, 8, 16, 0.3,
                "칼집에서 뽑는 한순간에 모든 것을 끝낸다");
        add("swordsman_magic", "마검사", "swordsman", 2, "swordsman", DmgType.PHYSICAL, null, 0, 11, 7, 18, 0.4,
                "검에 기운을 실어 날린다");
        add("swordsman_dark", "어둠의 마검사", "swordsman", 3, "swordsman_magic", DmgType.PHYSICAL, null, 0, 19, 7, 24, 0.4,
                "어둠을 두른 검, 베면 생명을 빼앗는다");
        add("swordsman_rune", "룬 나이트", "swordsman", 3, "swordsman_magic", DmgType.PHYSICAL, null, 0, 17, 7, 36, 0.6,
                "검에 룬을 새겨 공격과 방어를 함께 올린다");

        // ================= 전사 (물리, 양손 망치 · 강인함과 광역) =================
        add("warrior", "전사", "warrior", 1, null, DmgType.PHYSICAL, Material.IRON_AXE, 0, 6, 0, 20, 0.4,
                "거대한 망치로 땅을 내려찍고 함성으로 동료를 북돋는다");
        add("warrior_gladiator", "투사", "warrior", 2, "warrior", DmgType.PHYSICAL, null, 0, 11, 2, 30, 0.5,
                "투기장에서 살아남은 싸움꾼");
        add("warrior_champion", "챔피언", "warrior", 3, "warrior_gladiator", DmgType.PHYSICAL, null, 0, 18, 2, 45, 0.6,
                "한 명을 지목해 끝까지 쓰러뜨린다");
        add("warrior_warlord", "전쟁군주", "warrior", 3, "warrior_gladiator", DmgType.PHYSICAL, null, 0, 14, 4, 50, 0.8,
                "군대를 이끄는 자. 동료 모두가 강해진다");
        add("warrior_barbarian", "바바리안", "warrior", 2, "warrior", DmgType.PHYSICAL, null, 0, 13, 4, 25, 0.4,
                "분노로 싸우는 야만 전사");
        add("warrior_king", "야만왕", "warrior", 3, "warrior_barbarian", DmgType.PHYSICAL, null, 0, 22, 4, 35, 0.5,
                "모든 것을 쓸어버리는 학살자");
        add("warrior_thunder", "천둥전사", "warrior", 3, "warrior_barbarian", DmgType.PHYSICAL, null, 0, 20, 6, 35, 0.5,
                "망치에 천둥을 담아 던진다");
    }

    /** 모든 직업 id (등록 순서 = 리소스팩 직업 이름 글자 순서) */
    public static List<String> ids() { return new ArrayList<>(ALL.keySet()); }

    public static JobDef get(String id) {
        return id == null ? null : ALL.get(id);
    }

    /** 직업 선택 화면에 보이는 순서 */
    public static final List<String> ORDER = List.of("warrior", "swordsman", "lancer", "tank", "assassin", "vampire",
            "archer", "sniper", "mage", "cleric", "prayer");

    public static List<JobDef> roots() {
        List<JobDef> l = new ArrayList<>();
        for (String id : ORDER) { JobDef d = ALL.get(id); if (d != null) l.add(d); }
        return l;
    }

    public static List<JobDef> children(String id) {
        List<JobDef> l = new ArrayList<>();
        for (JobDef d : ALL.values()) if (id.equals(d.parent())) l.add(d);
        return l;
    }

    /** 1차부터 현재 직업까지의 경로 */
    public static List<JobDef> chain(String id) {
        List<JobDef> l = new ArrayList<>();
        JobDef d = get(id);
        while (d != null) {
            l.add(0, d);
            d = get(d.parent());
        }
        return l;
    }

    public static JobDef root(String id) {
        List<JobDef> c = chain(id);
        return c.isEmpty() ? null : c.get(0);
    }

    public static String line(PlayerData d) {
        JobDef j = get(d.job);
        return j == null ? null : j.line();
    }

    public static int tier(PlayerData d) {
        JobDef j = get(d.job);
        return j == null ? 0 : j.tier();
    }

    public static boolean has(PlayerData d, String nodeId) {
        for (JobDef j : chain(d.job)) if (j.id().equals(nodeId)) return true;
        return false;
    }

    public static String tierName(int t) {
        return t == 1 ? "1차" : t == 2 ? "2차" : "3차";
    }
}
