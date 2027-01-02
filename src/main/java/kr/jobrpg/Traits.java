package kr.jobrpg;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 무기 고유 효과. 무기 50종마다 하나씩.
 * 기본 공격(칼질·화살)이 맞으면 chance 확률로 발동, 스킬 피해는 절반 확률.
 */
public final class Traits {
    private Traits() {}

    public enum Kind { CRIT, BURN, FROST, POISON, BLEED, LIFESTEAL, CHAIN, KNOCK, STUN, QUAKE, EXECUTE, DOUBLE,
        MANA, HEAL, HOLY, FAITH, SHIELD, STORM, METEOR, SOLAR, BLOODMOON, HALO, TITAN, SHADOW, THUNDER }

    public record Trait(Kind kind, double chance, double power, String name, String desc) {}

    private static Trait t(Kind k, double chance, double power, String name, String desc) { return new Trait(k, chance, power, name, desc); }

    /** [WType.ordinal()][등급] — 순서: BOW, STAFF, SPEAR, DAGGER, AXE, TOME, HAMMER, SHORTBOW, WAND, SCYTHE */
    private static final Trait[][] T = {
            { // 장궁 (저격수)
                    t(Kind.CRIT, 0.12, 0.6, "정조준", "12% 확률로 피해 +60%"),
                    t(Kind.CRIT, 0.18, 0.7, "사냥꾼의 눈", "18% 확률로 피해 +70%"),
                    t(Kind.FROST, 0.25, 0, "질풍 화살", "25% 확률로 3초 둔화II"),
                    t(Kind.EXECUTE, 1.0, 0.8, "매의 일격", "체력 30% 이하 적에게 피해 +80%"),
                    t(Kind.METEOR, 0.15, 1.5, "천공 낙하", "15% 확률로 맞은 곳에 별이 떨어져 반경 4칸 큰 피해"),
                    t(Kind.METEOR, 0.25, 2.4, "유성우", "25% 확률로 별이 떨어져 반경 4칸 큰 피해")},
            { // 지팡이 (성직자)
                    t(Kind.HEAL, 0.15, 6, "작은 축복", "15% 확률로 나와 주변 아군 회복"),
                    t(Kind.MANA, 0.25, 8, "은빛 기도", "25% 확률로 마나 8 회복"),
                    t(Kind.HEAL, 0.25, 12, "빛의 은총", "25% 확률로 나와 주변 아군 크게 회복"),
                    t(Kind.HOLY, 0.25, 0.8, "천벌", "25% 확률로 신성 낙뢰 (방어 무시)"),
                    t(Kind.HALO, 0.2, 1.0, "루미나의 후광", "20% 확률로 주변 적 신성 피해 + 아군 회복"),
                    t(Kind.HALO, 0.3, 1.7, "세라핌의 날개", "30% 확률로 주변 적 신성 피해 + 아군 크게 회복")},
            { // 창 (창술사)
                    t(Kind.CRIT, 0.1, 0.5, "찌르기", "10% 확률로 피해 +50%"),
                    t(Kind.BLEED, 0.2, 0.15, "관통상", "20% 확률로 3초 출혈"),
                    t(Kind.CHAIN, 0.18, 0.5, "뇌명", "18% 확률로 주변 3명에게 번개"),
                    t(Kind.BLEED, 0.3, 0.25, "용의 송곳니", "30% 확률로 깊은 출혈"),
                    t(Kind.EXECUTE, 1.0, 1.0, "게이볼그의 저주", "체력 30% 이하 적에게 피해 +100%"),
                    t(Kind.CHAIN, 0.35, 1.1, "궁니르의 번개", "35% 확률로 주변 3명에게 강한 번개")},
            { // 단검 (암살자)
                    t(Kind.CRIT, 0.15, 0.5, "급소", "15% 확률로 피해 +50%"),
                    t(Kind.DOUBLE, 0.2, 0.6, "쌍수", "20% 확률로 한 번 더 벰"),
                    t(Kind.POISON, 0.3, 0.12, "독니", "30% 확률로 4초 중독"),
                    t(Kind.EXECUTE, 1.0, 0.7, "그림자 처형", "체력 30% 이하 적에게 피해 +70%"),
                    t(Kind.SHADOW, 0.15, 1.2, "녹턴", "15% 확률로 큰 일격 후 1초 투명"),
                    t(Kind.SHADOW, 0.25, 2.0, "공허의 일격", "25% 확률로 피해 +200% 후 1초 투명")},
            { // 도끼 (탱커)
                    t(Kind.KNOCK, 0.2, 0, "밀쳐내기", "20% 확률로 적을 밀쳐냄"),
                    t(Kind.SHIELD, 0.15, 0, "단단함", "15% 확률로 4초 흡수 보호막"),
                    t(Kind.SHIELD, 0.25, 1, "수호", "25% 확률로 4초 흡수 보호막II"),
                    t(Kind.QUAKE, 0.2, 0.6, "성채 붕괴", "20% 확률로 주변에 충격파"),
                    t(Kind.TITAN, 0.15, 1.0, "거신의 일격", "15% 확률로 충격파 + 기절 + 보호막"),
                    t(Kind.TITAN, 0.25, 1.8, "세계수의 분노", "25% 확률로 큰 충격파 + 기절 + 보호막")},
            { // 기도서 (기도술사)
                    t(Kind.FAITH, 1.0, 3, "작은 기도", "때릴 때마다 신앙심 +3"),
                    t(Kind.HEAL, 0.2, 8, "은총", "20% 확률로 나와 주변 아군 회복"),
                    t(Kind.HOLY, 0.2, 0.7, "성자의 벌", "20% 확률로 신성 낙뢰"),
                    t(Kind.FAITH, 1.0, 7, "예언", "때릴 때마다 신앙심 +7"),
                    t(Kind.HALO, 0.25, 1.2, "기적", "25% 확률로 주변 적 신성 피해 + 아군 회복"),
                    t(Kind.HALO, 0.35, 2.0, "계시", "35% 확률로 주변 적 신성 피해 + 아군 회복")},
            { // 망치 (전사)
                    t(Kind.KNOCK, 0.2, 0, "묵직함", "20% 확률로 적을 밀쳐냄"),
                    t(Kind.STUN, 0.1, 0, "강타", "10% 확률로 1초 기절"),
                    t(Kind.QUAKE, 0.2, 0.5, "대지 울림", "20% 확률로 주변에 충격파"),
                    t(Kind.STUN, 0.2, 0, "분쇄", "20% 확률로 1초 기절 + 피해 +30%"),
                    t(Kind.THUNDER, 0.2, 1.2, "묠니르", "20% 확률로 번개가 내리쳐 반경 4칸 피해"),
                    t(Kind.THUNDER, 0.3, 2.0, "라그나로크", "30% 확률로 번개 폭풍, 반경 4칸 큰 피해 + 기절")},
            { // 단궁 (궁수)
                    t(Kind.CRIT, 0.1, 0.5, "빠른 손", "10% 확률로 피해 +50%"),
                    t(Kind.FROST, 0.2, 0, "바람 화살", "20% 확률로 둔화"),
                    t(Kind.DOUBLE, 0.25, 0.6, "연발", "25% 확률로 화살 한 발 더"),
                    t(Kind.CHAIN, 0.2, 0.5, "정령의 힘", "20% 확률로 주변 3명에게 번개"),
                    t(Kind.STORM, 0.15, 0.7, "실피드의 폭풍", "15% 확률로 회오리가 주변 적을 벰"),
                    t(Kind.STORM, 0.3, 1.3, "바람의 왕", "30% 확률로 큰 회오리가 주변 적을 벰")},
            { // 마법봉 (마법사)
                    t(Kind.MANA, 0.3, 5, "마력 흡수", "30% 확률로 마나 5 회복"),
                    t(Kind.BURN, 0.2, 0.1, "불씨", "20% 확률로 3초 화상"),
                    t(Kind.BURN, 0.35, 0.18, "화염", "35% 확률로 강한 화상"),
                    t(Kind.CHAIN, 0.25, 0.6, "비전 연쇄", "25% 확률로 주변 3명에게 마력 번개"),
                    t(Kind.SOLAR, 0.15, 1.5, "태양 폭발", "15% 확률로 반경 4칸 화염 폭발"),
                    t(Kind.SOLAR, 0.25, 2.5, "창세의 빛", "25% 확률로 반경 4칸 대폭발")},
            { // 낫 (뱀파이어)
                    t(Kind.LIFESTEAL, 1.0, 0.03, "피맛", "주는 피해의 3% 추가 흡혈"),
                    t(Kind.LIFESTEAL, 1.0, 0.05, "흡혈", "주는 피해의 5% 추가 흡혈"),
                    t(Kind.BLEED, 0.25, 0.2, "핏빛 상처", "25% 확률로 출혈"),
                    t(Kind.LIFESTEAL, 1.0, 0.09, "밤의 수확", "주는 피해의 9% 추가 흡혈"),
                    t(Kind.BLOODMOON, 0.15, 0.8, "핏빛 달", "15% 확률로 주변 적 피를 빨아 회복"),
                    t(Kind.BLOODMOON, 0.3, 1.5, "종말", "30% 확률로 주변 적 피를 빨아 크게 회복")},
            { // 장검 (검사)
                    t(Kind.CRIT, 0.12, 0.5, "날카로움", "12% 확률로 피해 +50%"),
                    t(Kind.DOUBLE, 0.18, 0.5, "연속 베기", "18% 확률로 한 번 더 벰"),
                    t(Kind.BLEED, 0.25, 0.2, "바람가르기", "25% 확률로 출혈"),
                    t(Kind.EXECUTE, 1.0, 0.8, "용살", "체력 30% 이하 적에게 피해 +80%"),
                    t(Kind.STORM, 0.2, 1.0, "엑스칼리버", "20% 확률로 검기 폭풍이 주변 적을 벰"),
                    t(Kind.STORM, 0.3, 1.5, "천공검", "30% 확률로 큰 검기 폭풍")},
    };

    public static Trait of(Items.WType t, int grade) {
        if (t == null || t.ordinal() >= T.length) return null;
        return T[t.ordinal()][Math.max(0, Math.min(5, grade))];
    }

    public static Trait of(ItemStack it) {
        Items.WType t = Items.wtype(it);
        return t == null ? null : of(t, Items.intTag(it, "grade"));
    }

    private static boolean busy = false;

    /**
     * 맞힌 뒤 호출. 추가 피해는 반환(CRIT·EXECUTE 처럼 같은 타격에 더할 것), 나머지 효과는 바로 실행.
     * @param skill 스킬 피해면 확률 절반
     */
    public static double proc(Player p, LivingEntity target, double dmg, boolean skill) {
        if (busy || target == null || !target.isValid()) return 0;
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!Items.isWeapon(hand) || !Items.canUse(p, hand)) return 0;
        Trait tr = of(hand);
        if (tr == null) return 0;
        double ch = tr.chance() * (skill ? 0.5 : 1);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (tr.chance() < 1 && r.nextDouble() >= ch) return 0;
        JobRPG pl = JobRPG.get();
        double atk = Math.max(pl.stat(p, Stat.AD), pl.stat(p, Stat.AP));
        int grade = Items.intTag(hand, "grade");
        // 같은 타격에 더하는 것
        switch (tr.kind()) {
            case CRIT -> { Fx.particle(target.getLocation().add(0, 1, 0), Particle.CRIT, 12, 0.3, 0.2); return dmg * tr.power(); }
            case EXECUTE -> { return target.getHealth() / Fx.maxHp(target) <= 0.3 ? dmg * tr.power() : 0; }
            case SHADOW -> { Fx.effect(p, PotionEffectType.INVISIBILITY, 20, 0); Fx.particle(p.getLocation().add(0, 1, 0), Particle.LARGE_SMOKE, 20, 0.4, 0.02); return dmg * tr.power(); }
            case STUN -> { Fx.later(1, () -> Fx.stun(target, 20)); return grade == 3 ? dmg * 0.3 : 0; }
            default -> {}
        }
        // 나머지는 한 틱 뒤 (피해 이벤트 안에서 또 피해를 주지 않게)
        Fx.later(1, () -> { if (p.isOnline()) effect(p, target, dmg, tr, atk); });
        return 0;
    }

    private static void effect(Player p, LivingEntity target, double dmg, Trait tr, double atk) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        busy = true;
        try {
            switch (tr.kind()) {
                case BURN -> { target.setFireTicks(60); dot(p, target, 3, 4 + atk * tr.power(), DmgType.MAGIC, Color.fromRGB(255, 120, 40)); }
                case FROST -> { Fx.effect(target, PotionEffectType.SLOWNESS, 60, 1); Fx.dust(target.getLocation().add(0, 1, 0), Color.fromRGB(170, 230, 255), 1.2f, 10, 0.4); }
                case POISON -> dot(p, target, 4, 3 + atk * tr.power(), DmgType.PHYSICAL, Color.fromRGB(80, 200, 60));
                case BLEED -> dot(p, target, 3, 3 + atk * tr.power(), DmgType.PHYSICAL, Color.fromRGB(170, 0, 20));
                case LIFESTEAL -> Fx.heal(p, dmg * tr.power(), false);
                case CHAIN -> chain(p, target, 3, 6 + atk * tr.power());
                case KNOCK -> Fx.push(target, p.getLocation(), 0.9, 0.3);
                case QUAKE -> quake(p, target.getLocation(), 3.5, 8 + atk * tr.power(), false);
                case DOUBLE -> { double v = dmg * tr.power(); Fx.later(4, () -> hit(p, target, v, DmgType.PHYSICAL)); }
                case MANA -> d.mana = Math.min(pl.stat(p, Stat.MP), d.mana + tr.power());
                case HEAL -> { double v = tr.power() + atk * 0.2; for (Player a : Fx.allies(p.getLocation(), 8)) Fx.heal(a, v, true); Fx.ringDust(p.getLocation(), 2, Color.fromRGB(255, 245, 190)); }
                case HOLY -> { target.getWorld().strikeLightningEffect(target.getLocation()); hit(p, target, 8 + Fx.pw(p) * tr.power() + atk * 0.4, DmgType.HOLY); }
                case FAITH -> d.faith = Math.min(100, d.faith + tr.power());
                case SHIELD -> Fx.effect(p, PotionEffectType.ABSORPTION, 80, (int) tr.power());
                case STORM -> { Location c = target.getLocation(); for (int i = 0; i < 3; i++) Fx.ring(c.clone().add(0, i * 0.6, 0), 2.5 - i * 0.5, Particle.SWEEP_ATTACK);
                    for (LivingEntity e : Fx.enemies(c, 4, p)) hit(p, e, 8 + atk * tr.power(), DmgType.PHYSICAL); }
                case METEOR, SOLAR -> { Location c = target.getLocation();
                    Fx.particle(c, Particle.EXPLOSION_EMITTER, 1, 0, 0); Fx.particle(c, Particle.FLAME, 30, 2, 0.05);
                    Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.3f);
                    for (LivingEntity e : Fx.enemies(c, 4, p)) hit(p, e, 15 + atk * tr.power(), tr.kind() == Kind.SOLAR ? DmgType.MAGIC : DmgType.PHYSICAL); }
                case THUNDER -> { Location c = target.getLocation(); c.getWorld().strikeLightningEffect(c);
                    for (LivingEntity e : Fx.enemies(c, 4, p)) { hit(p, e, 15 + atk * tr.power(), DmgType.PHYSICAL); Fx.stun(e, 10); } }
                case HALO -> { Location c = p.getLocation(); Fx.ringDust(c, 5, Color.fromRGB(255, 240, 160));
                    for (LivingEntity e : Fx.enemies(c, 5, p)) hit(p, e, 10 + Fx.pw(p) * tr.power() * 0.6 + atk * 0.5, DmgType.HOLY);
                    for (Player a : Fx.allies(c, 8)) Fx.heal(a, 8 + atk * 0.2, true); }
                case TITAN -> { quake(p, target.getLocation(), 4, 12 + atk * tr.power(), true); Fx.effect(p, PotionEffectType.ABSORPTION, 80, 1); }
                case BLOODMOON -> { double sum = 0;
                    for (LivingEntity e : Fx.enemies(target.getLocation(), 5, p)) { double v = 8 + atk * tr.power(); hit(p, e, v, DmgType.MAGIC); sum += v;
                        Fx.beam(e.getEyeLocation(), p.getEyeLocation(), Particle.CRIT); }
                    Fx.heal(p, sum * 0.3, true); }
                default -> {}
            }
        } finally {
            busy = false;
        }
    }

    /** 스킬이 맞았을 때 */
    public static void onSkillHit(Player p, LivingEntity t, double dealt) {
        if (busy) return;
        double ex = proc(p, t, dealt, true);
        if (ex > 0) Fx.later(1, () -> hit(p, t, ex, DmgType.PHYSICAL));
    }

    private static void hit(Player p, LivingEntity e, double v, DmgType type) {
        boolean was = busy;
        busy = true;
        try { Fx.damage(p, e, v, type); } finally { busy = was; }
    }

    private static void dot(Player p, LivingEntity e, int secs, double perSec, DmgType type, Color c) {
        Fx.repeat(20, secs, i -> { if (e.isValid() && !e.isDead()) { hit(p, e, perSec, type); Fx.dust(e.getLocation().add(0, 1, 0), c, 1f, 5, 0.3); } });
    }

    private static void chain(Player p, LivingEntity first, int n, double v) {
        List<LivingEntity> done = new ArrayList<>();
        done.add(first);
        LivingEntity cur = first;
        for (int i = 0; i < n; i++) {
            LivingEntity next = null;
            double best = 49;
            for (LivingEntity e : Fx.enemies(cur.getLocation(), 7, p)) {
                if (done.contains(e)) continue;
                double ds = e.getLocation().distanceSquared(cur.getLocation());
                if (ds < best) { best = ds; next = e; }
            }
            if (next == null) break;
            Fx.beam(cur.getEyeLocation(), next.getEyeLocation(), Particle.ELECTRIC_SPARK);
            hit(p, next, v, DmgType.MAGIC);
            done.add(next);
            cur = next;
        }
        Fx.sound(first.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.4f, 1.8f);
    }

    private static void quake(Player p, Location c, double r, double v, boolean stun) {
        Fx.ring(c, r, Particle.CLOUD);
        Fx.particle(c, Particle.EXPLOSION, 2, 0.6, 0);
        Fx.sound(c, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 0.8f);
        for (LivingEntity e : Fx.enemies(c, r, p)) { hit(p, e, v, DmgType.PHYSICAL); if (stun) Fx.stun(e, 20); }
    }
}
