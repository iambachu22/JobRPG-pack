package kr.jobrpg;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 플레이어 한 명의 RPG 정보 */
public class PlayerData {
    public final UUID uuid;
    /** 현재 직업 노드 id (1차/2차/3차 중 가장 최근). 없으면 null */
    public String job;
    public int level = 1;
    public double xp = 0;
    public int points = 0;
    /** 투자한 스탯 포인트. Stat.ordinal() 순서 */
    public final int[] alloc = new int[Stat.values().length];
    public double faith = 0;
    /** 현재 마나 (최대치는 Stat.MP) */
    public double mana = 50;
    public long gold = 0;
    /** 두 번째 화폐: 영혼석 (보스·강한 몬스터) */
    public long souls = 0;
    public int pvpWins = 0, pvpLosses = 0;
    /** 칭호·기록 */
    public int kills, bossKills, dungeonClears, maxEnh, marketSales;
    public final java.util.Set<String> titles = new java.util.LinkedHashSet<>();
    public String title;
    public transient String appliedName;
    public boolean freeResetUsed;
    public transient long resetAskAt;
    /** 메인 퀘스트 단계(0부터)와 현재 단계 진행도 */
    public int mainStep = 0, mainProg = 0;
    /** 직업 입문 시험 중인 직업 줄 (null = 없음) */
    public String jobQuest;
    public int jobProg = 0;
    /** 스킬 키 방식 0=Q·F 1=숫자키 2=클릭 콤보 */
    public int keyMode = 0;
    /** 키 설정: [0..3] 스킬 칸, [4] 탈것 — Keys.TRIG 의 id */
    public final String[] binds = {"Q", "F", "SQ", "SF", "DS"};
    public long lastSneakAt;
    /** 가진 탈것 (Mounts.Type 이름), 키로 부를 탈것 */
    public final java.util.Set<String> mounts = new java.util.LinkedHashSet<>();
    public String mount;
    public long mountAt, hurtAt;
    public boolean starterGiven;
    /** 연금술사 버프 id → 끝나는 시각 */
    public final Map<String, Long> buffs = new HashMap<>();
    public boolean speedBuffOn;
    public boolean lastJump;
    public final StringBuilder combo = new StringBuilder();
    public long comboAt, rightTick;
    public int swingN;
    public int enhSlot = -1;
    public long lastWhiff, lastAirCast;
    /** 길찾기 목적지 */
    public org.bukkit.Location navLoc;
    public String navName;
    public boolean showHud = true, showDamage = true, showSide = true;
    /** 배운 스킬 id */
    public final java.util.Set<String> skills = new java.util.LinkedHashSet<>();
    /** 스킬 키 4칸: 0=Q, 1=F, 2=웅크리기+Q, 3=웅크리기+F */
    public final String[] slots = new String[4];
    /** 진행 중인 퀘스트 id → 진행도 */
    public final Map<String, Integer> quests = new java.util.LinkedHashMap<>();
    /** 끝낸 퀘스트 id → 끝낸 횟수 */
    public final Map<String, Integer> questsDone = new HashMap<>();

    // ---- 저장하지 않는 전투 상태
    public final Map<String, Long> cooldowns = new HashMap<>();
    public long noFallUntil, ironWillUntil, berserkUntil, monkUntil, thirstUntil, powerUntil, undyingUntil, moonUntil, dominateUntil, poisonUntil;
    public boolean channeling;
    public long lastMeleeTick;
    public long invDropTick = -1;
    public long hudMuteUntil, homeCooldown;
    public String hudMsg;
    public boolean homing;
    public double lastX, lastZ;
    public String lastRegion;
    public double[] equip;
    public long equipTick;
    public int equipSig;

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public static double xpNeed(int level) {
        return Math.round(30 + 12 * level + 0.9 * level * level);
    }
}
