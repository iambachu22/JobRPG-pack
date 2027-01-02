package kr.jobrpg;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static kr.jobrpg.Fx.*;

/**
 * 모든 직업 스킬. 스킬 id = 직업 노드 id.
 * Q = 1차 스킬, F = 2차 스킬, 웅크리기+F = 3차 스킬 (직업 무기를 들고 있을 때)
 */
public final class Skills {

    @FunctionalInterface
    public interface Fn { boolean cast(Player p, PlayerData d); }

    public record Skill(String id, String name, String desc, int cooldown, int faith, int channel, Fn fn) {}

    private static final Map<String, Skill> ALL = new HashMap<>();

    private Skills() {}

    public static Skill get(String id) { return ALL.get(id); }

    /** 스킬 마나 소모량. 기도술사(신앙심 사용)는 0 */
    public static double manaCost(Skill s) {
        if (s == null || s.faith > 0 || s.id.startsWith("prayer")) return 0;
        return Math.round(8 + s.cooldown * 2.2);
    }

    private static void reg(String id, String name, String desc, int cd, Fn fn) { reg(id, name, desc, cd, 0, 0, fn); }

    private static void reg(String id, String name, String desc, int cd, int faith, int channel, Fn fn) {
        ALL.put(id, new Skill(id, name, desc, cd, faith, channel, fn));
    }

    private static final Color BLOOD = Color.fromRGB(150, 0, 20);
    private static final Color GOLD = Color.fromRGB(255, 215, 90);
    private static final Color HOLY = Color.fromRGB(255, 245, 190);

    /** 스킬 키 칸(0=Q, 1=F, 2=웅크리기+Q, 3=웅크리기+F)에 넣은 스킬 시전 */
    public static void cast(Player p, PlayerData d, int slot) {
        String id = d.slots[slot];
        if (id == null || !d.skills.contains(id)) {
            Fx.bar(p, "&7[" + Keys.label(p, d, slot) + "] 에 넣은 스킬이 없습니다 &8· 메뉴 → 스킬");
            return;
        }
        if (d.channeling) return;
        Skill s = ALL.get(id);
        if (s == null) return;
        long left = d.cooldowns.getOrDefault(s.id, 0L) - now();
        if (left > 0) {
            Fx.bar(p, "&c" + s.name + " &7재사용 대기 " + C.num(left / 1000.0) + "초");
            return;
        }
        double cost = manaCost(s);
        if (cost > 0 && d.mana < cost) {
            Fx.bar(p, "&9마나가 부족합니다 &7(" + (int) d.mana + "/" + (int) cost + ")");
            return;
        }
        if (s.faith > 0 && d.faith < s.faith) {
            Fx.bar(p, "&e신앙심이 부족합니다 &7(" + (int) d.faith + "/" + s.faith + ") &8- 웅크리고 가만히 기도하세요");
            return;
        }
        if (s.channel > 0) { channel(p, d, s); return; }
        fire(p, d, s);
    }

    private static void fire(Player p, PlayerData d, Skill s) {
        boolean ok = s.fn.cast(p, d);
        if (!ok && System.currentTimeMillis() - d.lastAirCast > 900) {   // 대상이 없어도 이펙트는 나가게
            d.lastAirCast = System.currentTimeMillis();
            Motion.cast(p);
        }
        if (ok) {
            Motion.cast(p);
            d.cooldowns.put(s.id, now() + s.cooldown * 1000L);
            d.faith = Math.max(0, d.faith - s.faith);
            d.mana = Math.max(0, d.mana - manaCost(s));
            Fx.bar(p, "&a▶ " + s.name);
        }
    }

    /** 기도 영창: 움직이면 끊긴다 */
    private static void channel(Player p, PlayerData d, Skill s) {
        d.channeling = true;
        Location start = p.getLocation();
        effect(p, PotionEffectType.SLOWNESS, s.channel, 2);
        sound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.6f, 1.6f);
        repeat(2, s.channel / 2 + 1, i -> {
            if (!d.channeling) return;
            if (!p.isOnline() || p.isDead()) { d.channeling = false; return; }
            if (p.getLocation().getWorld() != start.getWorld() || p.getLocation().distanceSquared(start) > 2.25) {
                d.channeling = false;
                p.removePotionEffect(PotionEffectType.SLOWNESS);
                Fx.bar(p, "prayer".equals(Jobs.line(d)) ? "&c기도가 끊겼습니다" : "&c영창이 끊겼습니다");
                sound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.6f, 1.4f);
                return;
            }
            int done = Math.min(10, (i * 2 * 10) / Math.max(1, s.channel));
            Fx.bar(p, "&e" + s.name + ("prayer".equals(Jobs.line(d)) ? " 기도 중 &6" : " 영창 중 &6") + "■".repeat(done) + "&8" + "■".repeat(10 - done));
            ringDust(p.getLocation(), 1.2, HOLY);
            if (i * 2 >= s.channel) {
                d.channeling = false;
                fire(p, d, s);
            }
        });
    }

    // ==================================================================================
    static {
        // ------------------------------------------------------------ 저격수
        reg("sniper", "관통 사격", "시선 방향으로 모든 적을 꿰뚫는 화살. 20 + 물리피해x1.6", 6, (p, d) -> {
            Location end = lineEnd(p, 32);
            beam(p.getEyeLocation(), end, Particle.CRIT);
            sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 0.6f);
            for (LivingEntity e : line(p, 32, 0.4)) damage(p, e, 20 + ad(p) * 1.6, DmgType.PHYSICAL);
            return true;
        });
        reg("sniper_marksman", "집중 저격", "1.2초 조준 후 거대한 한 발. 45 + 물리피해x3.0 (관통)", 12, (p, d) -> {
            effect(p, PotionEffectType.SLOWNESS, 24, 3);
            sound(p.getLocation(), Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1f, 0.5f);
            repeat(4, 6, i -> dust(p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.5)), Color.RED, 1f, 3, 0.05));
            later(24, () -> {
                if (!p.isOnline()) return;
                Location end = lineEnd(p, 48);
                beamDust(p.getEyeLocation(), end, Color.fromRGB(255, 80, 60), 1.3f);
                particle(end, Particle.EXPLOSION, 1, 0, 0);
                sound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.2f, 0.6f);
                for (LivingEntity e : line(p, 48, 0.6)) damage(p, e, 45 + ad(p) * 3.0, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("sniper_hawkeye", "매의 표식", "반경 25칸 적 모두에게 8초간 표식(내 피해 +30%)과 15 + 물리피해x1.0", 20, (p, d) -> {
            List<LivingEntity> es = enemies(p.getLocation(), 25, p);
            if (es.isEmpty()) { Fx.bar(p, "&7주변에 적이 없습니다"); return false; }
            sound(p.getLocation(), Sound.ENTITY_PARROT_IMITATE_PHANTOM, 1f, 1.5f);
            for (LivingEntity e : es) {
                mark(p, e, 8000, 1.3);
                beam(p.getEyeLocation(), e.getEyeLocation(), Particle.ENCHANTED_HIT);
                damage(p, e, 15 + ad(p), DmgType.PHYSICAL);
            }
            return true;
        });
        reg("sniper_flash", "화살비", "조준한 지점 반경 5칸에 2초간 화살비. 8회 x (8 + 물리피해x0.6)", 18, (p, d) -> {
            Location c = ground(p, 35);
            sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.4f);
            repeat(5, 8, i -> {
                for (int k = 0; k < 10; k++) {
                    Location t = c.clone().add(Math.random() * 10 - 5, 6, Math.random() * 10 - 5);
                    beam(t, t.clone().subtract(0, 6, 0), Particle.CRIT);
                }
                sound(c, Sound.ENTITY_ARROW_HIT, 1f, 1.2f);
                for (LivingEntity e : enemies(c, 5, p)) damage(p, e, 8 + ad(p) * 0.6, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("sniper_assassin", "그림자 도약", "뒤로 도약하며 연막. 원래 자리 적에게 10 + 물리피해x0.8, 실명. 3초 투명", 10, (p, d) -> {
            Location old = p.getLocation();
            particle(old.clone().add(0, 1, 0), Particle.LARGE_SMOKE, 60, 1.2, 0.02);
            for (LivingEntity e : enemies(old, 3.5, p)) {
                damage(p, e, 10 + ad(p) * 0.8, DmgType.PHYSICAL);
                effect(e, PotionEffectType.BLINDNESS, 60, 0);
                effect(e, PotionEffectType.SLOWNESS, 60, 1);
            }
            Vector back = p.getLocation().getDirection().setY(0).normalize().multiply(-1.6).setY(0.45);
            p.setVelocity(back);
            d.noFallUntil = now() + 3000;
            effect(p, PotionEffectType.INVISIBILITY, 60, 0);
            sound(old, Sound.ENTITY_BAT_TAKEOFF, 1f, 0.8f);
            return true;
        });
        reg("sniper_shadow", "처형", "조준한 적 뒤로 순간이동해 30 + 물리피해x2.2. 체력 30% 이하면 2배", 16, (p, d) -> {
            LivingEntity t = target(p, 18);
            if (t == null) { Fx.bar(p, "&7조준한 적이 없습니다"); return false; }
            Location behind = t.getLocation().add(t.getLocation().getDirection().setY(0).normalize().multiply(-1.2));
            behind.setDirection(t.getLocation().toVector().subtract(behind.toVector()));
            if (!behind.getBlock().isPassable()) behind = t.getLocation();
            particle(p.getLocation().add(0, 1, 0), Particle.SMOKE, 30, 0.4, 0.02);
            p.teleport(behind);
            double dmg = 30 + ad(p) * 2.2;
            boolean exec = t.getHealth() / maxHp(t) <= 0.3;
            if (exec) dmg *= 2;
            damage(p, t, dmg, DmgType.PHYSICAL);
            particle(t.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 3, 0.3, 0);
            sound(t.getLocation(), exec ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
            return true;
        });
        reg("sniper_bomber", "폭발 화살", "닿으면 반경 4칸 폭발하는 화살. 35 + 물리피해x2.0, 넉백", 14, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 0.8f, 1.6f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.6, 40, 0.5,
                    l -> particle(l, Particle.FLAME, 2, 0.02, 0),
                    e -> true,
                    l -> {
                        particle(l, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1f);
                        for (LivingEntity e : enemies(l, 4, p)) {
                            damage(p, e, 35 + ad(p) * 2.0, DmgType.PHYSICAL);
                            push(e, l, 1.0, 0.5);
                        }
                    });
            return true;
        });

        // ------------------------------------------------------------ 성직자 (주문력)
        reg("cleric", "성스러운 빛", "반경 8칸 아군 회복 8 + 주문력x0.6, 반경 5칸 적에게 10 + 주문력x0.8 마법 피해", 8, (p, d) -> {
            ring(p.getLocation(), 5, Particle.END_ROD);
            particle(p.getLocation().add(0, 1, 0), Particle.END_ROD, 40, 1.5, 0.05);
            sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f);
            for (Player a : allies(p.getLocation(), 8)) heal(a, 8 + ap(p) * 0.6, true);
            for (LivingEntity e : enemies(p.getLocation(), 5, p)) damage(p, e, 10 + ap(p) * 0.8, DmgType.MAGIC);
            return true;
        });
        reg("cleric_priest", "축복", "반경 10칸 아군 15 + 주문력x1.0 회복, 6초간 재생II·저항I", 14, (p, d) -> {
            sound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
            for (Player a : allies(p.getLocation(), 10)) {
                heal(a, 15 + ap(p), true);
                effect(a, PotionEffectType.REGENERATION, 120, 1);
                effect(a, PotionEffectType.RESISTANCE, 120, 0);
                particle(a.getLocation().add(0, 1, 0), Particle.HEART, 5, 0.5, 0);
            }
            return true;
        });
        reg("cleric_archpriest", "천상의 은총", "반경 15칸 아군 40 + 주문력x2.0 회복 + 해로운 효과 제거", 25, (p, d) -> {
            sound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.5f);
            for (Player a : allies(p.getLocation(), 15)) {
                heal(a, 40 + ap(p) * 2, true);
                for (PotionEffectType t : new PotionEffectType[]{PotionEffectType.POISON, PotionEffectType.WITHER, PotionEffectType.SLOWNESS,
                        PotionEffectType.WEAKNESS, PotionEffectType.BLINDNESS, PotionEffectType.NAUSEA, PotionEffectType.DARKNESS}) a.removePotionEffect(t);
                a.setFireTicks(0);
                a.setFreezeTicks(0);
                particle(a.getLocation().add(0, 1, 0), Particle.TOTEM_OF_UNDYING, 30, 0.6, 0.2);
            }
            return true;
        });
        reg("cleric_lightguard", "빛의 보호막", "반경 10칸 아군 10초 흡수II. 주변 적에게 20 + 주문력x1.2 마법 피해", 20, (p, d) -> {
            sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
            for (Player a : allies(p.getLocation(), 10)) {
                effect(a, PotionEffectType.ABSORPTION, 200, 1);
                ringDust(a.getLocation().add(0, 1, 0), 0.8, GOLD);
            }
            ringDust(p.getLocation(), 6, GOLD);
            for (LivingEntity e : enemies(p.getLocation(), 6, p)) { damage(p, e, 20 + ap(p) * 1.2, DmgType.MAGIC); push(e, p.getLocation(), 0.8, 0.3); }
            return true;
        });
        reg("cleric_judge", "심판의 빛줄기", "시선 방향 빛줄기. 관통 25 + 주문력x1.8 마법 피해", 8, (p, d) -> {
            Location end = lineEnd(p, 28);
            beamDust(p.getEyeLocation(), end, GOLD, 1.6f);
            beam(p.getEyeLocation(), end, Particle.END_ROD);
            sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 1.5f);
            for (LivingEntity e : line(p, 28, 0.6)) damage(p, e, 25 + ap(p) * 1.8, DmgType.MAGIC);
            return true;
        });
        reg("cleric_inquisitor", "정화의 불꽃", "앞쪽 8칸 부채꼴 불꽃. 30 + 주문력x2.0 마법 피해 + 화상 4초", 14, (p, d) -> {
            Vector dir = p.getLocation().getDirection().setY(0).normalize();
            for (double r = 1; r <= 8; r += 1) for (int a = -3; a <= 3; a++) {
                Vector v = dir.clone().rotateAroundY(Math.toRadians(a * 12)).multiply(r);
                particle(p.getLocation().add(v).add(0, 1, 0), Particle.SOUL_FIRE_FLAME, 2, 0.15, 0.01);
            }
            sound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1f, 0.8f);
            for (LivingEntity e : cone(p, 8, 90)) { damage(p, e, 30 + ap(p) * 2, DmgType.MAGIC); e.setFireTicks(80); }
            return true;
        });
        reg("cleric_executor", "천벌", "반경 16칸 적 최대 5명에게 번개. 45 + 주문력x2.5 마법 피해", 20, (p, d) -> {
            List<LivingEntity> es = enemies(p.getLocation(), 16, p);
            if (es.isEmpty()) { Fx.bar(p, "&7주변에 적이 없습니다"); return false; }
            int n = 0;
            for (LivingEntity e : es) {
                if (n++ >= 5) break;
                int delay = n * 4;
                later(delay, () -> {
                    if (!e.isValid()) return;
                    e.getWorld().strikeLightningEffect(e.getLocation());
                    damage(p, e, 45 + ap(p) * 2.5, DmgType.MAGIC);
                });
            }
            return true;
        });

        // ------------------------------------------------------------ 창술사
        reg("lancer", "돌진 찌르기", "앞으로 돌진하며 경로의 적에게 18 + 물리피해x1.4", 7, (p, d) -> {
            dash(p, 1.8, 0.15);
            sound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 1f, 1.2f);
            List<LivingEntity> hit = new ArrayList<>();
            repeat(2, 6, i -> {
                particle(p.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 1, 0.2, 0);
                for (LivingEntity e : enemies(p.getLocation(), 2.2, p)) {
                    if (hit.contains(e)) continue;
                    hit.add(e);
                    damage(p, e, 18 + ad(p) * 1.4, DmgType.PHYSICAL);
                }
            });
            return true;
        });
        reg("lancer_dragoon", "도약 낙하", "높이 뛰어올라 1초 뒤 내리꽂음. 반경 4칸 30 + 물리피해x1.8, 띄우기", 12, (p, d) -> {
            p.setVelocity(p.getLocation().getDirection().setY(0).normalize().multiply(0.6).setY(1.4));
            d.noFallUntil = now() + 4000;
            sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 0.8f);
            later(16, () -> p.setVelocity(new Vector(0, -2.5, 0)));
            later(26, () -> {
                Location l = p.getLocation();
                particle(l, Particle.EXPLOSION, 3, 1.5, 0);
                ring(l, 4, Particle.CLOUD);
                sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.4f);
                for (LivingEntity e : enemies(l, 4, p)) { damage(p, e, 30 + ad(p) * 1.8, DmgType.PHYSICAL); push(e, l, 0.3, 0.8); }
            });
            return true;
        });
        reg("lancer_dragonknight", "용의 숨결", "앞쪽 10칸 부채꼴 화염. 40 + 물리피해x2.2 + 화상", 16, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 1.3f);
            Vector dir = p.getLocation().getDirection().setY(0).normalize();
            repeat(2, 6, i -> {
                for (int a = -4; a <= 4; a++) {
                    Vector v = dir.clone().rotateAroundY(Math.toRadians(a * 10)).multiply(1.5 + i * 1.5);
                    particle(p.getLocation().add(v).add(0, 1.2, 0), Particle.FLAME, 3, 0.2, 0.02);
                }
            });
            for (LivingEntity e : cone(p, 10, 80)) { damage(p, e, 40 + ad(p) * 2.2, DmgType.PHYSICAL); e.setFireTicks(100); }
            return true;
        });
        reg("lancer_skylancer", "천공 낙뢰창", "하늘로 솟구쳐 조준 지점에 창을 던짐. 반경 5칸 55 + 물리피해x2.8", 20, (p, d) -> {
            Location c = ground(p, 35);
            p.setVelocity(new Vector(0, 1.5, 0));
            d.noFallUntil = now() + 5000;
            sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1f, 0.6f);
            ringDust(c, 5, Color.fromRGB(120, 200, 255));
            later(18, () -> {
                beam(p.getLocation(), c, Particle.ELECTRIC_SPARK);
                c.getWorld().strikeLightningEffect(c);
                sound(c, Sound.ITEM_TRIDENT_THUNDER, 1.2f, 1f);
                for (LivingEntity e : enemies(c, 5, p)) { damage(p, e, 55 + ad(p) * 2.8, DmgType.PHYSICAL); stun(e, 30); }
            });
            return true;
        });
        reg("lancer_dancer", "연환창", "1초 동안 앞쪽으로 5연속 찌르기. 회당 7 + 물리피해x0.6", 9, (p, d) -> {
            repeat(4, 5, i -> {
                sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1f, 1.2f + i * 0.1f);
                Location tip = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(3));
                beam(p.getEyeLocation(), tip, Particle.CRIT);
                for (LivingEntity e : cone(p, 4.5, 60)) damage(p, e, 7 + ad(p) * 0.6, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("lancer_thunder", "뇌전 창격", "조준한 적에서 시작해 최대 5명에게 튀는 번개. 30 + 물리피해x1.8", 14, (p, d) -> {
            LivingEntity first = target(p, 16);
            if (first == null) { Fx.bar(p, "&7조준한 적이 없습니다"); return false; }
            List<LivingEntity> chain = new ArrayList<>();
            LivingEntity cur = first;
            Location from = p.getEyeLocation();
            for (int i = 0; i < 5 && cur != null; i++) {
                chain.add(cur);
                beam(from, cur.getEyeLocation(), Particle.ELECTRIC_SPARK);
                from = cur.getEyeLocation();
                LivingEntity next = null;
                double best = 64;
                for (LivingEntity e : enemies(cur.getLocation(), 7, p)) {
                    if (chain.contains(e)) continue;
                    double ds = e.getLocation().distanceSquared(cur.getLocation());
                    if (ds < best) { best = ds; next = e; }
                }
                cur = next;
            }
            sound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.8f, 1.6f);
            for (LivingEntity e : chain) damage(p, e, 30 + ad(p) * 1.8, DmgType.PHYSICAL);
            return true;
        });
        reg("lancer_thousand", "천 개의 창", "3초 동안 회전하며 반경 4칸에 반복 공격(12회 x 10 + 물리피해x0.7). 이동속도 증가", 18, (p, d) -> {
            effect(p, PotionEffectType.SPEED, 60, 1);
            repeat(5, 12, i -> {
                Location l = p.getLocation().add(0, 1, 0);
                for (int k = 0; k < 6; k++) {
                    double a = i * 0.9 + k * Math.PI / 3;
                    particle(l.clone().add(Math.cos(a) * 3, 0, Math.sin(a) * 3), Particle.SWEEP_ATTACK, 1, 0, 0);
                }
                sound(l, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.3f);
                for (LivingEntity e : enemies(l, 4, p)) damage(p, e, 10 + ad(p) * 0.7, DmgType.PHYSICAL);
            });
            return true;
        });

        // ------------------------------------------------------------ 뱀파이어
        reg("vampire", "피의 창", "피의 탄환. 18 + 주문력x1.3 마법 피해, 피해의 30% 회복", 6, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.6f, 1.6f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.4, 28, 0.5,
                    l -> dust(l, BLOOD, 1.5f, 3, 0.05),
                    e -> {
                        double dmg = 18 + ap(p) * 1.3;
                        damage(p, e, dmg, DmgType.MAGIC);
                        heal(p, reduce(e, dmg, DmgType.MAGIC) * 0.3, true);
                        return true;
                    }, null);
            return true;
        });
        reg("vampire_bloodmage", "핏빛 폭발", "현재 체력 10%를 바쳐 반경 6칸 폭발. 30 + 주문력x2.0 마법 피해", 10, (p, d) -> {
            p.setHealth(Math.max(1, p.getHealth() * 0.9));
            sound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.6f);
            ringDust(p.getLocation(), 3, BLOOD);
            ringDust(p.getLocation(), 6, BLOOD);
            dust(p.getLocation().add(0, 1, 0), BLOOD, 2f, 80, 2.5);
            for (LivingEntity e : enemies(p.getLocation(), 6, p)) damage(p, e, 30 + ap(p) * 2, DmgType.MAGIC);
            return true;
        });
        reg("vampire_lord", "피의 군림", "5초간 반경 7칸 적에게서 매초 10 + 주문력x0.8 흡수해 회복", 22, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.8f);
            repeat(20, 5, i -> {
                ringDust(p.getLocation(), 7, BLOOD);
                for (LivingEntity e : enemies(p.getLocation(), 7, p)) {
                    double dmg = 10 + ap(p) * 0.8;
                    damage(p, e, dmg, DmgType.MAGIC);
                    beamDust(e.getEyeLocation(), p.getEyeLocation(), BLOOD, 0.9f);
                    heal(p, reduce(e, dmg, DmgType.MAGIC) * 0.5, true);
                }
            });
            return true;
        });
        reg("vampire_chain", "혈사슬", "반경 12칸 적 최대 4명을 사슬로 묶어 끌어옴. 25 + 주문력x1.5, 둔화", 15, (p, d) -> {
            List<LivingEntity> es = enemies(p.getLocation(), 12, p);
            if (es.isEmpty()) { Fx.bar(p, "&7주변에 적이 없습니다"); return false; }
            sound(p.getLocation(), Sound.BLOCK_CHAIN_BREAK, 1.2f, 0.7f);
            for (int i = 0; i < Math.min(4, es.size()); i++) {
                LivingEntity e = es.get(i);
                beamDust(p.getEyeLocation(), e.getEyeLocation(), BLOOD, 1.1f);
                damage(p, e, 25 + ap(p) * 1.5, DmgType.MAGIC);
                pull(e, p.getLocation(), 1.1);
                effect(e, PotionEffectType.SLOWNESS, 60, 2);
            }
            return true;
        });
        reg("vampire_blade", "흡혈 베기", "앞쪽 부채꼴 베기. 20 + 물리피해x1.6 물리 피해, 피해의 50% 회복", 8, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
            particle(p.getLocation().add(p.getLocation().getDirection().setY(0).multiply(2)).add(0, 1, 0), Particle.SWEEP_ATTACK, 4, 0.8, 0);
            for (LivingEntity e : cone(p, 4.5, 110)) {
                double dmg = 20 + ad(p) * 1.6;
                damage(p, e, dmg, DmgType.PHYSICAL);
                heal(p, reduce(e, dmg, DmgType.PHYSICAL) * 0.5, true);
            }
            return true;
        });
        reg("vampire_progenitor", "박쥐 분신", "박쥐 떼로 흩어져 3초간 투명·신속III. 다시 나타나며 반경 5칸 40 + 물리피해x2.0", 18, (p, d) -> {
            effect(p, PotionEffectType.INVISIBILITY, 60, 0);
            effect(p, PotionEffectType.SPEED, 60, 2);
            sound(p.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1.2f, 0.8f);
            repeat(5, 12, i -> dust(p.getLocation().add(0, 1, 0), Color.fromRGB(40, 20, 30), 1.5f, 8, 0.6));
            later(60, () -> {
                if (!p.isOnline()) return;
                Location l = p.getLocation();
                dust(l.clone().add(0, 1, 0), BLOOD, 2f, 60, 2.5);
                sound(l, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.5f);
                for (LivingEntity e : enemies(l, 5, p)) damage(p, e, 40 + ad(p) * 2, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("vampire_hunter", "사냥 개시", "조준한 적에게 달려들어 3연속 베기(회당 18 + 물리피해x1.2) + 표식", 14, (p, d) -> {
            LivingEntity t = target(p, 16);
            if (t == null) { Fx.bar(p, "&7조준한 적이 없습니다"); return false; }
            Vector v = t.getLocation().toVector().subtract(p.getLocation().toVector());
            p.setVelocity(v.multiply(0.22).setY(0.3));
            mark(p, t, 5000, 1.2);
            repeat(5, 3, i -> later(8, () -> {
                if (!t.isValid()) return;
                particle(t.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 2, 0.3, 0);
                sound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1f + i * 0.2f);
                damage(p, t, 18 + ad(p) * 1.2, DmgType.PHYSICAL);
            }));
            return true;
        });

        // ------------------------------------------------------------ 탱커
        reg("tank", "방패 강타", "앞쪽 적에게 12 + 물리피해x1.0, 1.5초 기절, 넉백", 8, (p, d) -> {
            sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.2f, 0.6f);
            particle(p.getLocation().add(p.getLocation().getDirection().setY(0).multiply(1.5)).add(0, 1, 0), Particle.CLOUD, 15, 0.5, 0.05);
            for (LivingEntity e : cone(p, 4, 100)) {
                damage(p, e, 12 + ad(p), DmgType.PHYSICAL);
                stun(e, 30);
                push(e, p.getLocation(), 1.0, 0.3);
            }
            return true;
        });
        reg("tank_guardian", "도발", "반경 10칸 적들이 나를 노림. 5초간 저항II", 14, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1.2f);
            ring(p.getLocation(), 10, Particle.ANGRY_VILLAGER);
            effect(p, PotionEffectType.RESISTANCE, 100, 1);
            for (LivingEntity e : enemies(p.getLocation(), 10, p)) if (e instanceof Mob m) m.setTarget(p);
            return true;
        });
        reg("tank_fortress", "불굴", "6초간 받는 피해 70% 감소, 받은 피해의 30% 반사", 30, (p, d) -> {
            d.ironWillUntil = now() + 6000;
            sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 1f, 0.6f);
            repeat(10, 12, i -> ringDust(p.getLocation().add(0, 1, 0), 1.1, Color.fromRGB(180, 180, 200)));
            return true;
        });
        reg("tank_paladin", "신성한 망치", "반경 5칸 강타 35 + 물리피해x2.0, 반경 8칸 아군 최대체력 10% 회복", 16, (p, d) -> {
            Location l = p.getLocation();
            l.getWorld().strikeLightningEffect(l.clone().add(p.getLocation().getDirection().setY(0).normalize().multiply(2)));
            ringDust(l, 5, GOLD);
            sound(l, Sound.BLOCK_ANVIL_LAND, 1f, 1.2f);
            for (LivingEntity e : enemies(l, 5, p)) damage(p, e, 35 + ad(p) * 2, DmgType.PHYSICAL);
            for (Player a : allies(l, 8)) heal(a, maxHp(a) * 0.1, true);
            return true;
        });
        reg("tank_berserker", "광폭화", "8초간 힘II·신속I, 흡혈 15%. 대신 받는 피해 20% 증가", 18, (p, d) -> {
            d.berserkUntil = now() + 8000;
            effect(p, PotionEffectType.STRENGTH, 160, 1);
            effect(p, PotionEffectType.SPEED, 160, 0);
            sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 0.8f);
            dust(p.getLocation().add(0, 1, 0), Color.RED, 2f, 40, 0.8);
            return true;
        });
        reg("tank_fury", "피의 회오리", "3초간 회전하며 반경 4칸 반복 공격(12회 x 12 + 물리피해x0.9)", 16, (p, d) -> {
            repeat(5, 12, i -> {
                Location l = p.getLocation().add(0, 1, 0);
                for (int k = 0; k < 4; k++) {
                    double a = i * 1.2 + k * Math.PI / 2;
                    dust(l.clone().add(Math.cos(a) * 2.5, 0, Math.sin(a) * 2.5), Color.RED, 1.6f, 3, 0.1);
                }
                sound(l, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 0.8f);
                for (LivingEntity e : enemies(l, 4, p)) damage(p, e, 12 + ad(p) * 0.9, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("tank_quake", "지진", "앞으로 12칸 땅을 가름. 닿은 적 45 + 물리피해x2.4, 띄우기", 18, (p, d) -> {
            Vector dir = p.getLocation().getDirection().setY(0).normalize();
            Location base = p.getLocation();
            List<LivingEntity> hit = new ArrayList<>();
            repeat(2, 12, i -> {
                Location l = base.clone().add(dir.clone().multiply(i + 1));
                Material under = l.clone().subtract(0, 1, 0).getBlock().getType();
                l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 0.3, 0), 25, 0.6, 0.2, 0.6, 0,
                        (under.isSolid() ? under : Material.DIRT).createBlockData());
                sound(l, Sound.BLOCK_GRAVEL_BREAK, 1f, 0.6f);
                for (LivingEntity e : enemies(l, 2, p)) {
                    if (hit.contains(e)) continue;
                    hit.add(e);
                    damage(p, e, 45 + ad(p) * 2.4, DmgType.PHYSICAL);
                    e.setVelocity(new Vector(0, 1.0, 0));
                }
            });
            return true;
        });

        // ------------------------------------------------------------ 기도술사 (신앙심 소모 + 영창)
        reg("prayer", "수호의 기도", "[신앙 25 · 영창 0.8초] 자신 15 + 기도위력 회복·저항I, 주변 적 밀쳐내며 10 + 기도위력x0.5 신성 피해", 4, 25, 16, (p, d) -> {
            heal(p, 15 + pw(p), true);
            effect(p, PotionEffectType.RESISTANCE, 100, 0);
            ringDust(p.getLocation(), 4, HOLY);
            sound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.2f);
            for (LivingEntity e : enemies(p.getLocation(), 4, p)) { damage(p, e, 10 + pw(p) * 0.5, DmgType.HOLY); push(e, p.getLocation(), 1.0, 0.35); }
            return true;
        });
        reg("prayer_monk", "금강의 기도", "[신앙 40 · 영창 1초] 10초간 신속II·저항II, 근접 공격마다 8 + 기도위력x0.4 신성 추가 피해", 12, 40, 20, (p, d) -> {
            d.monkUntil = now() + 10000;
            effect(p, PotionEffectType.SPEED, 200, 1);
            effect(p, PotionEffectType.RESISTANCE, 200, 1);
            particle(p.getLocation().add(0, 1, 0), Particle.TOTEM_OF_UNDYING, 30, 0.5, 0.15);
            sound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 0.8f);
            return true;
        });
        reg("prayer_pilgrim", "순례의 길", "[신앙 50 · 영창 0.5초] 앞으로 10칸 돌진하며 신성한 길. 닿은 적 30 + 기도위력x1.2, 길 위 아군 신속", 12, 50, 10, (p, d) -> {
            dash(p, 2.2, 0.2);
            List<LivingEntity> hit = new ArrayList<>();
            repeat(2, 8, i -> {
                Location l = p.getLocation();
                dust(l.clone().add(0, 0.2, 0), HOLY, 1.8f, 6, 0.4);
                for (Player a : allies(l, 3)) effect(a, PotionEffectType.SPEED, 100, 1);
                for (LivingEntity e : enemies(l, 2.5, p)) {
                    if (hit.contains(e)) continue;
                    hit.add(e);
                    damage(p, e, 30 + pw(p) * 1.2, DmgType.HOLY);
                }
            });
            sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.8f);
            return true;
        });
        reg("prayer_ascetic", "고행", "[신앙 0 · 영창 0.5초] 체력 30%를 바쳐 반경 6칸 50 + 기도위력x2.0 신성 피해, 신앙심 가득, 재생II", 20, 0, 10, (p, d) -> {
            p.setHealth(Math.max(1, p.getHealth() - maxHp(p) * 0.3));
            d.faith = 100;
            effect(p, PotionEffectType.REGENERATION, 100, 1);
            ringDust(p.getLocation(), 6, HOLY);
            particle(p.getLocation().add(0, 1, 0), Particle.END_ROD, 60, 2, 0.1);
            sound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 1.2f, 0.6f);
            for (LivingEntity e : enemies(p.getLocation(), 6, p)) damage(p, e, 50 + pw(p) * 2, DmgType.HOLY);
            return true;
        });
        reg("prayer_prophet", "신탁의 빛", "[신앙 40 · 영창 1.2초] 조준 지점에 예고 후 빛기둥. 반경 4칸 45 + 기도위력x1.8 신성 피해", 8, 40, 24, (p, d) -> {
            Location c = ground(p, 28);
            repeat(4, 5, i -> ringDust(c, 4, GOLD));
            later(20, () -> {
                for (double y = 0; y < 12; y += 0.5) particle(c.clone().add(0, y, 0), Particle.END_ROD, 3, 0.3, 0.01);
                sound(c, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.8f);
                for (LivingEntity e : enemies(c, 4, p)) damage(p, e, 45 + pw(p) * 1.8, DmgType.HOLY);
            });
            return true;
        });
        reg("prayer_oracle", "운명의 예언", "[신앙 60 · 영창 1.5초] 반경 15칸 모든 적에게 운명 선고. 3초 뒤 60 + 기도위력x2.5 신성 피해", 20, 60, 30, (p, d) -> {
            List<LivingEntity> es = enemies(p.getLocation(), 15, p);
            if (es.isEmpty()) { Fx.bar(p, "&7주변에 적이 없습니다"); return false; }
            sound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 1.6f);
            for (LivingEntity e : es) effect(e, PotionEffectType.GLOWING, 60, 0);
            repeat(10, 6, i -> { for (LivingEntity e : es) if (e.isValid()) ringDust(e.getLocation().add(0, e.getHeight() + 0.5, 0), 0.6, GOLD); });
            later(60, () -> {
                for (LivingEntity e : es) {
                    if (!e.isValid()) continue;
                    particle(e.getLocation().add(0, 1, 0), Particle.END_ROD, 25, 0.4, 0.15);
                    damage(p, e, 60 + pw(p) * 2.5, DmgType.HOLY);
                }
                sound(p.getLocation(), Sound.BLOCK_BELL_USE, 1.5f, 0.5f);
            });
            return true;
        });
        reg("prayer_miracle", "기적", "[신앙 100 · 영창 2초] 반경 15칸 아군 완전 회복·해로운 효과 제거, 반경 10칸 적 80 + 기도위력x3.0 신성 피해", 40, 100, 40, (p, d) -> {
            sound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.8f);
            for (Player a : allies(p.getLocation(), 15)) {
                heal(a, maxHp(a), true);
                for (PotionEffect pe : a.getActivePotionEffects()) {
                    PotionEffectType t = pe.getType();
                    if (t.equals(PotionEffectType.POISON) || t.equals(PotionEffectType.WITHER) || t.equals(PotionEffectType.SLOWNESS)
                            || t.equals(PotionEffectType.WEAKNESS) || t.equals(PotionEffectType.BLINDNESS) || t.equals(PotionEffectType.DARKNESS)) a.removePotionEffect(t);
                }
                particle(a.getLocation().add(0, 1, 0), Particle.TOTEM_OF_UNDYING, 50, 0.8, 0.3);
            }
            for (double r = 2; r <= 10; r += 2) ringDust(p.getLocation(), r, HOLY);
            for (LivingEntity e : enemies(p.getLocation(), 10, p)) damage(p, e, 80 + pw(p) * 3, DmgType.HOLY);
            return true;
        });
    }

    // ==================================================================================
    // 레벨·퀘스트로 배우는 직업 공용 스킬 (_l2 = Lv.10, _q1 = 스승의 시험, _q2 = 전설의 시련)
    static {
        // ---------------- 저격수
        reg("sniper_l2", "후퇴 사격", "뒤로 뛰며 부채꼴로 화살 3발. 발당 12 + 물리피해x0.8", 8, (p, d) -> {
            p.setVelocity(p.getLocation().getDirection().setY(0).normalize().multiply(-1.2).setY(0.4));
            d.noFallUntil = now() + 2500;
            sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.3f);
            for (int a = -1; a <= 1; a++) {
                Vector dir = p.getEyeLocation().getDirection().rotateAroundY(Math.toRadians(a * 12));
                projectile(p, p.getEyeLocation(), dir, 1.8, 26, 0.4, l -> particle(l, Particle.CRIT, 1, 0, 0),
                        e -> { damage(p, e, 12 + ad(p) * 0.8, DmgType.PHYSICAL); return true; }, null);
            }
            return true;
        });
        reg("sniper_q1", "연사", "1초 동안 화살 5발을 연달아 쏨. 발당 관통 8 + 물리피해x0.6", 10, (p, d) -> {
            repeat(4, 5, i -> {
                Location end = lineEnd(p, 30);
                beam(p.getEyeLocation(), end, Particle.CRIT);
                sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8f, 1.5f + i * 0.1f);
                for (LivingEntity e : line(p, 30, 0.4)) damage(p, e, 8 + ad(p) * 0.6, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("sniper_q2", "유성 사격", "1.5초 조준 후 하늘을 가르는 한 발. 관통 80 + 물리피해x4.0, 끝에서 반경 3칸 폭발", 30, (p, d) -> {
            effect(p, PotionEffectType.SLOWNESS, 30, 4);
            repeat(5, 6, i -> ringDust(p.getLocation().add(0, 0.1, 0), 1.5 - i * 0.2, Color.fromRGB(255, 150, 60)));
            later(30, () -> {
                if (!p.isOnline()) return;
                Location end = lineEnd(p, 60);
                beamDust(p.getEyeLocation(), end, Color.fromRGB(255, 170, 60), 2f);
                sound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.5f, 0.5f);
                for (LivingEntity e : line(p, 60, 0.8)) damage(p, e, 80 + ad(p) * 4, DmgType.PHYSICAL);
                particle(end, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                for (LivingEntity e : enemies(end, 3, p)) damage(p, e, 40 + ad(p) * 2, DmgType.PHYSICAL);
            });
            return true;
        });

        // ---------------- 성직자
        reg("cleric_l2", "빛의 화살", "빛의 탄환 발사. 14 + 주문력x1.0 마법 피해", 4, (p, d) -> {
            sound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.6f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.5, 28, 0.5,
                    l -> dust(l, GOLD, 1.3f, 2, 0.05), e -> { damage(p, e, 14 + ap(p), DmgType.MAGIC); return true; }, null);
            return true;
        });
        reg("cleric_q1", "성역", "6초 동안 반경 5칸 성역. 아군 매초 4 + 주문력x0.25 회복, 적은 둔화", 20, (p, d) -> {
            Location c = p.getLocation();
            sound(c, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
            repeat(20, 6, i -> {
                ringDust(c, 5, GOLD);
                for (Player a : allies(c, 5)) heal(a, 4 + ap(p) * 0.25, true);
                for (LivingEntity e : enemies(c, 5, p)) effect(e, PotionEffectType.SLOWNESS, 30, 1);
            });
            return true;
        });
        reg("cleric_q2", "심판의 날", "3초 동안 3번, 반경 12칸 모든 적에게 30 + 주문력x1.5 마법 피해", 35, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 1.3f);
            repeat(20, 3, i -> {
                for (double r = 3; r <= 12; r += 3) ringDust(p.getLocation(), r, GOLD);
                for (LivingEntity e : enemies(p.getLocation(), 12, p)) {
                    e.getWorld().strikeLightningEffect(e.getLocation());
                    damage(p, e, 30 + ap(p) * 1.5, DmgType.MAGIC);
                }
            });
            return true;
        });

        // ---------------- 창술사
        reg("lancer_l2", "휩쓸기", "창을 크게 휘둘러 주변 3.5칸 적에게 12 + 물리피해x1.0, 밀쳐냄", 6, (p, d) -> {
            ring(p.getLocation().add(0, 1, 0), 3, Particle.SWEEP_ATTACK);
            sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.8f);
            for (LivingEntity e : enemies(p.getLocation(), 3.5, p)) { damage(p, e, 12 + ad(p), DmgType.PHYSICAL); push(e, p.getLocation(), 0.9, 0.3); }
            return true;
        });
        reg("lancer_q1", "창 투척", "기운으로 만든 창을 던짐. 관통 25 + 물리피해x1.5", 9, (p, d) -> {
            sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1f, 1f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 2.0, 34, 0.5,
                    l -> particle(l, Particle.ELECTRIC_SPARK, 2, 0.05, 0), e -> { damage(p, e, 25 + ad(p) * 1.5, DmgType.PHYSICAL); return false; }, null);
            return true;
        });
        reg("lancer_q2", "천공 난무", "조준 지점으로 뛰어들어 8연속 회전 베기(회당 12 + 물리피해x0.8), 마지막 일격 40 + 물리피해x2.0", 32, (p, d) -> {
            Location c = ground(p, 20);
            Vector v = c.toVector().subtract(p.getLocation().toVector());
            p.setVelocity(v.multiply(0.18).setY(0.9));
            d.noFallUntil = now() + 5000;
            later(14, () -> repeat(3, 8, i -> {
                Location l = p.getLocation().add(0, 1, 0);
                ring(l, 3, Particle.SWEEP_ATTACK);
                sound(l, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 1.2f + i * 0.05f);
                for (LivingEntity e : enemies(l, 4, p)) damage(p, e, 12 + ad(p) * 0.8, DmgType.PHYSICAL);
                if (i == 7) {
                    particle(l, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                    for (LivingEntity e : enemies(l, 4.5, p)) damage(p, e, 40 + ad(p) * 2, DmgType.PHYSICAL);
                }
            }));
            return true;
        });

        // ---------------- 뱀파이어
        reg("vampire_l2", "피의 갈증", "6초 동안 흡혈 +20%, 신속I", 14, (p, d) -> {
            d.thirstUntil = now() + 6000;
            effect(p, PotionEffectType.SPEED, 120, 0);
            sound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.2f, 1.2f);
            dust(p.getLocation().add(0, 1, 0), BLOOD, 1.6f, 30, 0.6);
            return true;
        });
        reg("vampire_q1", "피의 계약", "체력 15%를 바쳐 8초 동안 주는 피해 +30%", 22, (p, d) -> {
            p.setHealth(Math.max(1, p.getHealth() - maxHp(p) * 0.15));
            d.powerUntil = now() + 8000;
            sound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.8f);
            ringDust(p.getLocation(), 1.5, BLOOD);
            return true;
        });
        reg("vampire_q2", "핏빛 달", "8초 동안 흡혈 +30%, 매초 반경 8칸 적에게서 8 + 주문력x0.6 흡수", 40, (p, d) -> {
            d.moonUntil = now() + 8000;
            sound(p.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1f, 0.6f);
            repeat(20, 8, i -> {
                ringDust(p.getLocation(), 8, BLOOD);
                for (LivingEntity e : enemies(p.getLocation(), 8, p)) {
                    damage(p, e, 8 + ap(p) * 0.6, DmgType.MAGIC);
                    beamDust(e.getEyeLocation(), p.getEyeLocation(), BLOOD, 0.8f);
                }
            });
            return true;
        });

        // ---------------- 탱커
        reg("tank_l2", "방패 돌진", "앞으로 돌진해 부딪힌 적에게 14 + 물리피해x1.0, 1초 기절", 9, (p, d) -> {
            dash(p, 1.6, 0.1);
            sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 0.8f);
            List<LivingEntity> hit = new ArrayList<>();
            repeat(2, 6, i -> {
                for (LivingEntity e : enemies(p.getLocation(), 2.2, p)) {
                    if (hit.contains(e)) continue;
                    hit.add(e);
                    damage(p, e, 14 + ad(p), DmgType.PHYSICAL);
                    stun(e, 20);
                }
            });
            return true;
        });
        reg("tank_q1", "대지 강타", "땅을 내리쳐 반경 4칸 20 + 물리피해x1.2, 3초 둔화", 12, (p, d) -> {
            particle(p.getLocation(), Particle.EXPLOSION, 3, 1.5, 0);
            ring(p.getLocation(), 4, Particle.CLOUD);
            sound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.5f);
            for (LivingEntity e : enemies(p.getLocation(), 4, p)) { damage(p, e, 20 + ad(p) * 1.2, DmgType.PHYSICAL); effect(e, PotionEffectType.SLOWNESS, 60, 2); }
            return true;
        });
        reg("tank_q2", "불멸의 의지", "5초 동안 죽지 않음(체력 1 아래로 안 떨어짐) + 저항III, 반경 12칸 적 도발", 60, (p, d) -> {
            d.undyingUntil = now() + 5000;
            effect(p, PotionEffectType.RESISTANCE, 100, 2);
            sound(p.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.2f);
            for (LivingEntity e : enemies(p.getLocation(), 12, p)) if (e instanceof Mob m) m.setTarget(p);
            repeat(10, 10, i -> ringDust(p.getLocation().add(0, 1, 0), 1.2, GOLD));
            return true;
        });

        // ---------------- 기도술사
        reg("prayer_l2", "치유의 기도", "[신앙 30 · 영창 1초] 반경 8칸 아군 20 + 기도위력 회복", 6, 30, 20, (p, d) -> {
            sound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.5f);
            for (Player a : allies(p.getLocation(), 8)) heal(a, 20 + pw(p), true);
            ringDust(p.getLocation(), 8, HOLY);
            return true;
        });
        reg("prayer_q1", "속죄의 빛", "[신앙 40 · 영창 1.2초] 시선 방향 빛줄기. 관통 35 + 기도위력x1.5 신성 피해", 8, 40, 24, (p, d) -> {
            Location end = lineEnd(p, 30);
            beamDust(p.getEyeLocation(), end, HOLY, 1.8f);
            sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.8f);
            for (LivingEntity e : line(p, 30, 0.6)) damage(p, e, 35 + pw(p) * 1.5, DmgType.HOLY);
            return true;
        });
        reg("prayer_q2", "대기도", "[신앙 100 · 영창 3초] 반경 15칸 아군 완전 회복·저항II 10초, 적에게 120 + 기도위력x4.0 신성 피해", 60, 100, 60, (p, d) -> {
            sound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 0.6f);
            for (Player a : allies(p.getLocation(), 15)) { heal(a, maxHp(a), true); effect(a, PotionEffectType.RESISTANCE, 200, 1); }
            for (double y = 0; y < 20; y += 0.5) particle(p.getLocation().add(0, y, 0), Particle.END_ROD, 4, 0.4, 0.01);
            for (LivingEntity e : enemies(p.getLocation(), 15, p)) damage(p, e, 120 + pw(p) * 4, DmgType.HOLY);
            return true;
        });
    }

    // ==================================================================================
    // 전사
    static {
        // ---------------- 전사
        reg("warrior", "내려찍기", "망치로 앞쪽 땅을 내려찍음. 반경 3.5칸 18 + 물리피해x1.4, 둔화", 7, (p, d) -> {
            Location c = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(2));
            particle(c, Particle.EXPLOSION, 2, 0.8, 0);
            sound(c, Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.7f);
            for (LivingEntity e : enemies(c, 3.5, p)) { damage(p, e, 18 + ad(p) * 1.4, DmgType.PHYSICAL); effect(e, PotionEffectType.SLOWNESS, 40, 1); }
            return true;
        });
        reg("warrior_l2", "전투 함성", "반경 10칸 아군 8초 힘I, 나는 저항I", 18, (p, d) -> {
            sound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.6f, 1.2f);
            for (Player a : allies(p.getLocation(), 10)) effect(a, PotionEffectType.STRENGTH, 160, 0);
            effect(p, PotionEffectType.RESISTANCE, 160, 0);
            ring(p.getLocation(), 10, Particle.CLOUD);
            return true;
        });
        reg("warrior_q1", "대지 분쇄", "뛰어올라 내리찍음. 반경 5칸 30 + 물리피해x1.8, 띄우기", 14, (p, d) -> {
            p.setVelocity(new Vector(0, 1.0, 0));
            d.noFallUntil = now() + 3000;
            later(12, () -> p.setVelocity(new Vector(0, -2, 0)));
            later(20, () -> {
                Location l = p.getLocation();
                particle(l, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
                for (LivingEntity e : enemies(l, 5, p)) { damage(p, e, 30 + ad(p) * 1.8, DmgType.PHYSICAL); e.setVelocity(new Vector(0, 0.9, 0)); }
            });
            return true;
        });
        reg("warrior_q2", "전장의 지배자", "6초 동안 받는 피해 40% 감소, 매초 반경 5칸 20 + 물리피해x1.2", 45, (p, d) -> {
            d.dominateUntil = now() + 6000;
            sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.2f, 0.7f);
            repeat(20, 6, i -> {
                ringDust(p.getLocation(), 5, Color.fromRGB(200, 60, 40));
                for (LivingEntity e : enemies(p.getLocation(), 5, p)) damage(p, e, 20 + ad(p) * 1.2, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("warrior_gladiator", "회전 강타", "2초 동안 망치를 휘두르며 회전. 반경 4칸 8회 x 10 + 물리피해x0.8", 12, (p, d) -> {
            repeat(5, 8, i -> {
                ring(p.getLocation().add(0, 1, 0), 3, Particle.SWEEP_ATTACK);
                sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 0.7f);
                for (LivingEntity e : enemies(p.getLocation(), 4, p)) damage(p, e, 10 + ad(p) * 0.8, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("warrior_champion", "결투 선언", "조준한 적을 끌어오고 10초 표식(내 피해 +40%), 나는 저항II", 20, (p, d) -> {
            LivingEntity t = target(p, 16);
            if (t == null) { Fx.bar(p, "&7조준한 적이 없습니다"); return false; }
            pull(t, p.getLocation(), 1.2);
            mark(p, t, 10000, 1.4);
            effect(p, PotionEffectType.RESISTANCE, 200, 1);
            sound(p.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1f, 1f);
            beamDust(p.getEyeLocation(), t.getEyeLocation(), Color.fromRGB(255, 200, 60), 1.2f);
            return true;
        });
        reg("warrior_warlord", "진군의 나팔", "반경 15칸 아군 10초 신속II·힘II, 최대체력 15% 회복", 35, (p, d) -> {
            sound(p.getLocation(), Sound.EVENT_RAID_HORN, 1f, 0.9f);
            for (Player a : allies(p.getLocation(), 15)) {
                effect(a, PotionEffectType.SPEED, 200, 1);
                effect(a, PotionEffectType.STRENGTH, 200, 1);
                heal(a, maxHp(a) * 0.15, true);
            }
            return true;
        });
        reg("warrior_barbarian", "피의 분노", "체력 10%를 바쳐 8초 동안 주는 피해 +30%, 신속I", 18, (p, d) -> {
            p.setHealth(Math.max(1, p.getHealth() - maxHp(p) * 0.1));
            d.powerUntil = now() + 8000;
            effect(p, PotionEffectType.SPEED, 160, 0);
            sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1f);
            dust(p.getLocation().add(0, 1, 0), Color.RED, 2f, 40, 0.8);
            return true;
        });
        reg("warrior_king", "대학살", "앞쪽 8칸 부채꼴을 쓸어버림. 70 + 물리피해x3.0, 출혈", 18, (p, d) -> {
            Vector dir = p.getLocation().getDirection().setY(0).normalize();
            for (double r = 1.5; r <= 8; r += 1.5) for (int a = -4; a <= 4; a++)
                dust(p.getLocation().add(dir.clone().rotateAroundY(Math.toRadians(a * 12)).multiply(r)).add(0, 1, 0), Color.RED, 1.5f, 2, 0.1);
            sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 0.5f);
            for (LivingEntity e : cone(p, 8, 100)) {
                damage(p, e, 70 + ad(p) * 3, DmgType.PHYSICAL);
                repeat(20, 3, i -> { if (e.isValid()) damage(p, e, 6 + ad(p) * 0.3, DmgType.PHYSICAL); });
            }
            return true;
        });
        reg("warrior_thunder", "천둥 망치", "조준 지점에 망치를 던져 번개. 반경 4칸 60 + 물리피해x2.8, 1.5초 기절", 16, (p, d) -> {
            Location c = ground(p, 25);
            sound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 1f, 0.5f);
            beam(p.getEyeLocation(), c, Particle.ELECTRIC_SPARK);
            later(8, () -> {
                c.getWorld().strikeLightningEffect(c);
                sound(c, Sound.ITEM_TRIDENT_THUNDER, 1.2f, 0.9f);
                for (LivingEntity e : enemies(c, 4, p)) { damage(p, e, 60 + ad(p) * 2.8, DmgType.PHYSICAL); stun(e, 30); }
            });
            return true;
        });

    }

    // ==================================================================================
    // 암살자 · 궁수 · 마법사
    private static void arrow(Player p, Vector dir, double dmg, boolean pierce, Color col) {
        projectile(p, p.getEyeLocation(), dir, 2.0, 34, 0.5,
                l -> dust(l, col, 0.8f, 1, 0),
                e -> { damage(p, e, dmg, DmgType.PHYSICAL); return !pierce; }, null);
    }

    static {
        // ---------------- 암살자
        reg("assassin", "급소 찌르기", "앞으로 순식간에 파고들어 찌름. 22 + 물리피해x1.5, 뒤에서 맞추면 2배", 6, (p, d) -> {
            LivingEntity t = target(p, 8);
            if (t != null) {
                Location to = t.getLocation().subtract(p.getLocation().getDirection().setY(0).normalize().multiply(1.0));
                to.setDirection(p.getLocation().getDirection());
                if (to.getBlock().isPassable()) p.teleport(to);
                boolean back = t.getLocation().getDirection().setY(0).normalize().dot(p.getLocation().getDirection().setY(0).normalize()) > 0.3;
                double dmg = (22 + ad(p) * 1.5) * (back ? 2 : 1);
                damage(p, t, dmg, DmgType.PHYSICAL);
                particle(t.getLocation().add(0, 1, 0), back ? Particle.CRIT : Particle.SWEEP_ATTACK, back ? 20 : 1, 0.3, 0.1);
            } else dash(p, 1.2, 0.1);
            sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 1.4f);
            return true;
        });
        reg("assassin_l2", "은신", "4초 동안 투명·신속II. 은신 중 첫 공격 피해 +50%", 16, (p, d) -> {
            effect(p, PotionEffectType.INVISIBILITY, 80, 0);
            effect(p, PotionEffectType.SPEED, 80, 1);
            d.powerUntil = now() + 4000;
            particle(p.getLocation().add(0, 1, 0), Particle.LARGE_SMOKE, 40, 0.6, 0.02);
            sound(p.getLocation(), Sound.ENTITY_BAT_TAKEOFF, 1f, 1.2f);
            return true;
        });
        reg("assassin_q1", "표창 난사", "부채꼴로 표창 5개. 개당 12 + 물리피해x0.8", 9, (p, d) -> {
            Vector dir = p.getEyeLocation().getDirection();
            for (int a = -2; a <= 2; a++) {
                Vector v = dir.clone().rotateAroundY(Math.toRadians(a * 10));
                projectile(p, p.getEyeLocation(), v, 1.8, 20, 0.5, l -> particle(l, Particle.CRIT, 1, 0, 0),
                        e -> { damage(p, e, 12 + ad(p) * 0.8, DmgType.PHYSICAL); return true; }, null);
            }
            sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.8f);
            return true;
        });
        reg("assassin_q2", "천 번의 칼날", "2초 동안 주변 적 사이를 순간이동하며 10회 베기. 회당 15 + 물리피해x1.0", 38, (p, d) -> {
            effect(p, PotionEffectType.RESISTANCE, 50, 2);
            repeat(4, 10, i -> {
                List<LivingEntity> es = enemies(p.getLocation(), 8, p);
                if (es.isEmpty()) return;
                LivingEntity t = es.get((int) (Math.random() * es.size()));
                Location to = t.getLocation().add(Math.random() * 2 - 1, 0, Math.random() * 2 - 1);
                to.setDirection(t.getLocation().toVector().subtract(to.toVector()));
                if (to.getBlock().isPassable()) p.teleport(to);
                particle(t.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 2, 0.3, 0);
                sound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.5f);
                damage(p, t, 15 + ad(p), DmgType.PHYSICAL);
            });
            return true;
        });
        reg("assassin_shadow", "그림자 걸음", "조준한 적 뒤로 순간이동, 35 + 물리피해x2.0 + 2초 기절", 12, (p, d) -> {
            LivingEntity t = target(p, 18);
            if (t == null) { Fx.bar(p, "&7조준한 적이 없습니다"); return false; }
            Location behind = t.getLocation().add(t.getLocation().getDirection().setY(0).normalize().multiply(-1.2));
            behind.setDirection(t.getLocation().toVector().subtract(behind.toVector()));
            if (!behind.getBlock().isPassable()) behind = t.getLocation();
            particle(p.getLocation().add(0, 1, 0), Particle.LARGE_SMOKE, 30, 0.4, 0.02);
            p.teleport(behind);
            damage(p, t, 35 + ad(p) * 2.0, DmgType.PHYSICAL);
            stun(t, 40);
            sound(t.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.8f);
            return true;
        });
        reg("assassin_ninja", "분신술", "분신 3개가 주변 적을 베어 냄. 3초 동안 매 0.5초 반경 6칸 14 + 물리피해x0.9", 20, (p, d) -> {
            effect(p, PotionEffectType.SPEED, 60, 2);
            sound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 1.4f);
            repeat(10, 6, i -> {
                for (int k = 0; k < 3; k++) {
                    double a = i * 0.8 + k * Math.PI * 2 / 3;
                    Location l = p.getLocation().add(Math.cos(a) * 2.5, 1, Math.sin(a) * 2.5);
                    particle(l, Particle.LARGE_SMOKE, 6, 0.2, 0.01);
                    particle(l, Particle.SWEEP_ATTACK, 1, 0, 0);
                }
                for (LivingEntity e : enemies(p.getLocation(), 6, p)) damage(p, e, 14 + ad(p) * 0.9, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("assassin_reaper", "사신의 낫질", "앞쪽 반원 6칸. 60 + 물리피해x3.0, 체력 40% 이하 적은 즉시 처형(보스 제외 2.5배)", 18, (p, d) -> {
            Vector dir = p.getLocation().getDirection().setY(0).normalize();
            for (int a = -6; a <= 6; a++) dust(p.getLocation().add(dir.clone().rotateAroundY(Math.toRadians(a * 15)).multiply(3)).add(0, 1, 0), Color.fromRGB(60, 0, 80), 1.5f, 3, 0.2);
            sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 1f, 0.5f);
            for (LivingEntity e : cone(p, 6, 180)) {
                double dmg = 60 + ad(p) * 3;
                if (e.getHealth() / maxHp(e) <= 0.4) dmg *= 2.5;
                damage(p, e, dmg, DmgType.PHYSICAL);
            }
            return true;
        });
        reg("assassin_poison", "독 바르기", "10초 동안 근접 공격마다 독(3초 동안 초당 6 + 물리피해x0.3)", 16, (p, d) -> {
            d.poisonUntil = now() + 10000;
            effect(p, PotionEffectType.SPEED, 200, 0);
            dust(p.getLocation().add(0, 1, 0), Color.fromRGB(80, 200, 60), 1.2f, 30, 0.5);
            sound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.6f);
            return true;
        });
        reg("assassin_venom", "맹독 폭발", "반경 7칸 적에게 맹독. 5초 동안 초당 12 + 물리피해x0.6, 둔화", 18, (p, d) -> {
            dust(p.getLocation().add(0, 1, 0), Color.fromRGB(60, 180, 40), 2f, 80, 3);
            sound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.8f);
            for (LivingEntity e : enemies(p.getLocation(), 7, p)) {
                effect(e, PotionEffectType.SLOWNESS, 100, 1);
                repeat(20, 5, i -> { if (e.isValid()) { damage(p, e, 12 + ad(p) * 0.6, DmgType.PHYSICAL); dust(e.getLocation().add(0, 1, 0), Color.fromRGB(80, 200, 60), 1f, 5, 0.3); } });
            }
            return true;
        });
        reg("assassin_mist", "독안개", "조준 지점에 6초짜리 독안개(반경 5칸, 매 0.5초 8 + 물리피해x0.5, 실명)", 20, (p, d) -> {
            Location c = ground(p, 25);
            sound(c, Sound.ENTITY_WITHER_AMBIENT, 0.6f, 1.6f);
            repeat(10, 12, i -> {
                dust(c.clone().add(0, 1, 0), Color.fromRGB(90, 160, 70), 2.5f, 40, 2.5);
                for (LivingEntity e : enemies(c, 5, p)) { damage(p, e, 8 + ad(p) * 0.5, DmgType.PHYSICAL); effect(e, PotionEffectType.BLINDNESS, 30, 0); }
            });
            return true;
        });

        // ---------------- 궁수
        reg("archer", "속사", "화살 3발을 빠르게 연달아 쏨. 발당 14 + 물리피해x0.9", 5, (p, d) -> {
            repeat(3, 3, i -> { sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1.3f + i * 0.1f); arrow(p, p.getEyeLocation().getDirection(), 14 + ad(p) * 0.9, false, Color.fromRGB(220, 200, 120)); });
            return true;
        });
        reg("archer_l2", "구르기 사격", "옆으로 구르며 화살 2발. 발당 12 + 물리피해x0.8, 2초 신속II", 8, (p, d) -> {
            Vector side = p.getLocation().getDirection().setY(0).normalize().rotateAroundY(Math.toRadians(p.isSneaking() ? -90 : 90)).multiply(1.2).setY(0.25);
            p.setVelocity(side);
            effect(p, PotionEffectType.SPEED, 40, 1);
            later(4, () -> { arrow(p, p.getEyeLocation().getDirection(), 12 + ad(p) * 0.8, false, Color.fromRGB(255, 255, 255)); });
            later(8, () -> arrow(p, p.getEyeLocation().getDirection(), 12 + ad(p) * 0.8, false, Color.fromRGB(255, 255, 255)));
            sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1f, 1.5f);
            return true;
        });
        reg("archer_q1", "산탄 화살", "부채꼴로 화살 7발. 발당 10 + 물리피해x0.7, 넉백", 10, (p, d) -> {
            for (int a = -3; a <= 3; a++) {
                Vector v = p.getEyeLocation().getDirection().rotateAroundY(Math.toRadians(a * 8));
                projectile(p, p.getEyeLocation(), v, 2.0, 18, 0.5, l -> particle(l, Particle.CRIT, 1, 0, 0),
                        e -> { damage(p, e, 10 + ad(p) * 0.7, DmgType.PHYSICAL); push(e, p.getLocation(), 0.6, 0.2); return true; }, null);
            }
            sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.2f, 0.9f);
            return true;
        });
        reg("archer_q2", "천궁 난무", "3초 동안 하늘로 화살을 쏘아 조준 지점 반경 7칸에 15회 x (12 + 물리피해x0.8)", 36, (p, d) -> {
            Location c = ground(p, 35);
            sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.2f, 0.6f);
            ringDust(c, 7, Color.fromRGB(255, 220, 120));
            repeat(4, 15, i -> {
                for (int k = 0; k < 12; k++) {
                    Location t = c.clone().add(Math.random() * 14 - 7, 7, Math.random() * 14 - 7);
                    beam(t, t.clone().subtract(0, 7, 0), Particle.CRIT);
                }
                sound(c, Sound.ENTITY_ARROW_HIT, 1f, 1.3f);
                for (LivingEntity e : enemies(c, 7, p)) damage(p, e, 12 + ad(p) * 0.8, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("archer_rapid", "집중 연사", "2초 동안 화살 10발. 발당 관통 9 + 물리피해x0.6", 12, (p, d) -> {
            effect(p, PotionEffectType.SLOWNESS, 40, 0);
            repeat(4, 10, i -> { sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.8f, 1.6f); arrow(p, p.getEyeLocation().getDirection(), 9 + ad(p) * 0.6, true, Color.fromRGB(255, 240, 160)); });
            return true;
        });
        reg("archer_storm", "폭풍 화살", "회오리를 두른 화살. 관통하며 닿는 적 45 + 물리피해x2.4, 끌어당김", 16, (p, d) -> {
            sound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 1f, 1.3f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.2, 30, 1.6,
                    l -> { particle(l, Particle.CLOUD, 6, 0.6, 0.02); particle(l, Particle.SWEEP_ATTACK, 1, 0.3, 0); },
                    e -> { damage(p, e, 45 + ad(p) * 2.4, DmgType.PHYSICAL); return false; }, null);
            return true;
        });
        reg("archer_element", "원소 화살", "불(화상)·얼음(둔화)·번개(기절) 화살 3발. 발당 30 + 물리피해x1.6", 14, (p, d) -> {
            Color[] cs = {Color.fromRGB(255, 100, 30), Color.fromRGB(140, 220, 255), Color.fromRGB(255, 255, 120)};
            repeat(4, 3, i -> {
                final int kind = i;
                projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 2.0, 34, 0.6, l -> dust(l, cs[kind], 1.2f, 2, 0.05),
                        e -> {
                            damage(p, e, 30 + ad(p) * 1.6, DmgType.PHYSICAL);
                            if (kind == 0) e.setFireTicks(80);
                            else if (kind == 1) effect(e, PotionEffectType.SLOWNESS, 60, 2);
                            else { stun(e, 20); e.getWorld().strikeLightningEffect(e.getLocation()); }
                            return true;
                        }, null);
                sound(p.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1f, 1f + kind * 0.3f);
            });
            return true;
        });
        reg("archer_ranger", "덫 설치", "발밑에 덫. 적이 밟으면 35 + 물리피해x1.8, 3초 속박 (20초 유지)", 12, (p, d) -> {
            Location c = p.getLocation().getBlock().getLocation().add(0.5, 0.1, 0.5);
            sound(c, Sound.BLOCK_CHAIN_BREAK, 1f, 1.2f);
            final boolean[] done = {false};
            repeat(5, 80, i -> {
                if (done[0]) return;
                ringDust(c, 1.2, Color.fromRGB(150, 110, 60));
                List<LivingEntity> es = enemies(c, 1.6, p);
                if (!es.isEmpty()) {
                    done[0] = true;
                    sound(c, Sound.BLOCK_ANVIL_LAND, 0.8f, 1.6f);
                    for (LivingEntity e : enemies(c, 3, p)) { damage(p, e, 35 + ad(p) * 1.8, DmgType.PHYSICAL); stun(e, 60); }
                }
            });
            return true;
        });
        reg("archer_beast", "늑대 소환", "늑대 3마리가 10초 동안 주변 적을 물어뜯음 (매초 반경 8칸 적 하나에 15 + 물리피해x0.8)", 24, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 0.6f, 1.8f);
            repeat(20, 10, i -> {
                List<LivingEntity> es = enemies(p.getLocation(), 8, p);
                for (int k = 0; k < 3 && !es.isEmpty(); k++) {
                    LivingEntity t = es.get((int) (Math.random() * es.size()));
                    particle(t.getLocation().add(0, 0.6, 0), Particle.SWEEP_ATTACK, 1, 0.2, 0);
                    dust(t.getLocation().add(0, 0.5, 0), Color.fromRGB(160, 160, 160), 1.5f, 6, 0.4);
                    damage(p, t, 15 + ad(p) * 0.8, DmgType.PHYSICAL);
                }
            });
            return true;
        });
        reg("archer_trapper", "폭탄 화살", "닿으면 반경 5칸 폭발 50 + 물리피해x2.4, 불바다 3초", 16, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 0.8f, 1.6f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.8, 40, 0.5,
                    l -> particle(l, Particle.FLAME, 2, 0.02, 0), e -> true,
                    l -> {
                        particle(l, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1f);
                        for (LivingEntity e : enemies(l, 5, p)) { damage(p, e, 50 + ad(p) * 2.4, DmgType.PHYSICAL); e.setFireTicks(60); }
                        repeat(10, 6, i -> { particle(l, Particle.FLAME, 20, 2.5, 0.01); for (LivingEntity e : enemies(l, 5, p)) damage(p, e, 6 + ad(p) * 0.3, DmgType.PHYSICAL); });
                    });
            return true;
        });

        // ---------------- 마법사
        reg("mage", "화염구", "닿으면 반경 3칸 폭발하는 화염구. 22 + 주문력x1.5 마법 피해", 5, (p, d) -> {
            sound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1f, 1f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.3, 30, 0.6,
                    l -> particle(l, Particle.FLAME, 4, 0.1, 0.01), e -> true,
                    l -> {
                        particle(l, Particle.EXPLOSION, 1, 0, 0);
                        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.5f);
                        for (LivingEntity e : enemies(l, 3, p)) { damage(p, e, 22 + ap(p) * 1.5, DmgType.MAGIC); e.setFireTicks(40); }
                    });
            return true;
        });
        reg("mage_l2", "순간이동", "바라보는 방향으로 8칸 순간이동, 원래 자리에 마력 폭발 15 + 주문력x0.8", 9, (p, d) -> {
            Location old = p.getLocation();
            Location to = lineEnd(p, 8);
            to.setDirection(p.getLocation().getDirection());
            if (!to.getBlock().isPassable()) return false;
            particle(old.clone().add(0, 1, 0), Particle.PORTAL, 60, 0.5, 0.5);
            for (LivingEntity e : enemies(old, 3, p)) damage(p, e, 15 + ap(p) * 0.8, DmgType.MAGIC);
            p.teleport(to);
            sound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
            return true;
        });
        reg("mage_q1", "연쇄 번개", "조준한 적에서 최대 6명에게 튀는 번개. 28 + 주문력x1.6", 10, (p, d) -> {
            LivingEntity cur = target(p, 20);
            if (cur == null) { Fx.bar(p, "&7조준한 적이 없습니다"); return false; }
            List<LivingEntity> chain = new ArrayList<>();
            Location from = p.getEyeLocation();
            for (int i = 0; i < 6 && cur != null; i++) {
                chain.add(cur);
                beam(from, cur.getEyeLocation(), Particle.ELECTRIC_SPARK);
                from = cur.getEyeLocation();
                LivingEntity next = null; double best = 64;
                for (LivingEntity e : enemies(cur.getLocation(), 8, p)) {
                    if (chain.contains(e)) continue;
                    double ds = e.getLocation().distanceSquared(cur.getLocation());
                    if (ds < best) { best = ds; next = e; }
                }
                cur = next;
            }
            sound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.7f, 1.8f);
            for (LivingEntity e : chain) damage(p, e, 28 + ap(p) * 1.6, DmgType.MAGIC);
            return true;
        });
        reg("mage_q2", "아르카나 폭주", "3초 영창 후 반경 10칸 대폭발. 120 + 주문력x5.0 마법 피해", 45, 0, 60, (p, d) -> {
            Location c = p.getLocation();
            particle(c, Particle.EXPLOSION_EMITTER, 3, 3, 0);
            ringDust(c, 10, Color.fromRGB(180, 120, 255));
            sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
            for (LivingEntity e : enemies(c, 10, p)) { damage(p, e, 120 + ap(p) * 5, DmgType.MAGIC); push(e, c, 1.2, 0.6); }
            return true;
        });
        reg("mage_fire", "화염 기둥", "조준 지점에 화염 기둥 3초. 반경 3.5칸 6회 x (14 + 주문력x0.9), 화상", 12, (p, d) -> {
            Location c = ground(p, 28);
            sound(c, Sound.ITEM_FIRECHARGE_USE, 1.2f, 0.6f);
            repeat(10, 6, i -> {
                for (double y = 0; y < 5; y += 0.5) particle(c.clone().add(0, y, 0), Particle.FLAME, 6, 1.0, 0.02);
                for (LivingEntity e : enemies(c, 3.5, p)) { damage(p, e, 14 + ap(p) * 0.9, DmgType.MAGIC); e.setFireTicks(40); }
            });
            return true;
        });
        reg("mage_meteor", "메테오", "1.5초 뒤 조준 지점에 운석. 반경 6칸 110 + 주문력x4.5 마법 피해", 22, (p, d) -> {
            Location c = ground(p, 35);
            ringDust(c, 6, Color.fromRGB(255, 80, 20));
            sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 0.6f);
            Location sky = c.clone().add(-6, 18, -6);
            repeat(2, 15, i -> particle(sky.clone().add(i * 0.4, -i * 1.2, i * 0.4), Particle.FLAME, 30, 0.8, 0.02));
            later(30, () -> {
                particle(c, Particle.EXPLOSION_EMITTER, 4, 3, 0);
                sound(c, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.5f);
                for (LivingEntity e : enemies(c, 6, p)) { damage(p, e, 110 + ap(p) * 4.5, DmgType.MAGIC); e.setFireTicks(100); push(e, c, 1.0, 0.7); }
            });
            return true;
        });
        reg("mage_inferno", "업화", "6초 동안 내 주변 반경 6칸이 불바다. 매 0.5초 12 + 주문력x0.7", 24, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.4f, 1.6f);
            repeat(10, 12, i -> {
                ring(p.getLocation().add(0, 0.2, 0), 6, Particle.FLAME);
                particle(p.getLocation(), Particle.FLAME, 30, 4, 0.02);
                for (LivingEntity e : enemies(p.getLocation(), 6, p)) { damage(p, e, 12 + ap(p) * 0.7, DmgType.MAGIC); e.setFireTicks(40); }
            });
            return true;
        });
        reg("mage_frost", "얼음 창", "관통하는 얼음 창. 32 + 주문력x1.8, 3초 둔화III", 9, (p, d) -> {
            sound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.4f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.6, 30, 0.7,
                    l -> dust(l, Color.fromRGB(170, 230, 255), 1.4f, 3, 0.1),
                    e -> { damage(p, e, 32 + ap(p) * 1.8, DmgType.MAGIC); effect(e, PotionEffectType.SLOWNESS, 60, 2); return false; }, null);
            return true;
        });
        reg("mage_blizzard", "눈보라", "조준 지점 반경 7칸에 5초 눈보라. 매 0.5초 10 + 주문력x0.6, 둔화, 마지막에 2초 빙결", 24, (p, d) -> {
            Location c = ground(p, 30);
            sound(c, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 0.6f);
            repeat(10, 10, i -> {
                dust(c.clone().add(0, 3, 0), Color.fromRGB(230, 245, 255), 1.5f, 60, 3.5);
                for (LivingEntity e : enemies(c, 7, p)) {
                    damage(p, e, 10 + ap(p) * 0.6, DmgType.MAGIC);
                    effect(e, PotionEffectType.SLOWNESS, 20, 2);
                    if (i == 9) stun(e, 40);
                }
            });
            return true;
        });
        reg("mage_time", "시간 정지", "반경 10칸 적의 시간을 3초 멈추고, 풀릴 때 50 + 주문력x2.5", 30, (p, d) -> {
            List<LivingEntity> es = enemies(p.getLocation(), 10, p);
            if (es.isEmpty()) { Fx.bar(p, "&7주변에 적이 없습니다"); return false; }
            sound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.5f);
            ringDust(p.getLocation(), 10, Color.fromRGB(200, 200, 255));
            for (LivingEntity e : es) stun(e, 60);
            later(60, () -> { for (LivingEntity e : es) if (e.isValid()) { damage(p, e, 50 + ap(p) * 2.5, DmgType.MAGIC); particle(e.getLocation().add(0, 1, 0), Particle.END_ROD, 20, 0.4, 0.1); } });
            return true;
        });
    }

    // ==================================================================================
    // 검사
    static {
        reg("swordsman", "질풍 베기", "앞으로 파고들며 부채꼴 베기. 18 + 물리피해x1.4", 6, (p, d) -> {
            dash(p, 1.0, 0.1);
            later(4, () -> {
                particle(p.getLocation().add(p.getLocation().getDirection().setY(0).multiply(1.5)).add(0, 1, 0), Particle.SWEEP_ATTACK, 3, 0.6, 0);
                sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.3f);
                for (LivingEntity e : cone(p, 4, 100)) damage(p, e, 18 + ad(p) * 1.4, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("swordsman_l2", "반격 자세", "2초 동안 받는 피해 80% 감소, 끝나면 주변 4칸 반격 25 + 물리피해x1.8", 10, (p, d) -> {
            effect(p, PotionEffectType.RESISTANCE, 40, 3);
            effect(p, PotionEffectType.SLOWNESS, 40, 1);
            sound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1.4f);
            repeat(5, 8, i -> ringDust(p.getLocation().add(0, 1, 0), 0.9, Color.fromRGB(230, 230, 255)));
            later(40, () -> {
                if (!p.isOnline()) return;
                particle(p.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 6, 1.2, 0);
                sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.8f);
                for (LivingEntity e : enemies(p.getLocation(), 4, p)) damage(p, e, 25 + ad(p) * 1.8, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("swordsman_q1", "삼연격", "빠르게 3번 베기. 회당 11 + 물리피해x1.0", 8, (p, d) -> {
            repeat(5, 3, i -> {
                sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.2f + i * 0.2f);
                particle(p.getLocation().add(p.getLocation().getDirection().setY(0).multiply(1.5)).add(0, 1, 0), Particle.SWEEP_ATTACK, 2, 0.5, 0);
                for (LivingEntity e : cone(p, 4.5, 90)) damage(p, e, 11 + ad(p), DmgType.PHYSICAL);
            });
            return true;
        });
        reg("swordsman_q2", "만검귀종", "2초 동안 주변 6칸에 검의 비(10회 x 12 + 물리피해x0.9), 마지막에 55 + 물리피해x2.6", 35, (p, d) -> {
            Location c = p.getLocation();
            sound(c, Sound.ITEM_TRIDENT_RIPTIDE_1, 1.2f, 0.8f);
            repeat(4, 11, i -> {
                for (int k = 0; k < 6; k++) {
                    Location t = c.clone().add(Math.random() * 12 - 6, 5, Math.random() * 12 - 6);
                    beam(t, t.clone().subtract(0, 5, 0), Particle.END_ROD);
                }
                if (i < 10) { for (LivingEntity e : enemies(c, 6, p)) damage(p, e, 12 + ad(p) * 0.9, DmgType.PHYSICAL); }
                else {
                    particle(c, Particle.EXPLOSION_EMITTER, 1, 0, 0);
                    sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.4f);
                    for (LivingEntity e : enemies(c, 6, p)) damage(p, e, 55 + ad(p) * 2.6, DmgType.PHYSICAL);
                }
            });
            return true;
        });
        reg("swordsman_saint", "일섬", "앞으로 10칸을 순식간에 지나가며 경로의 모든 적에게 38 + 물리피해x2.3", 10, (p, d) -> {
            List<LivingEntity> hit = line(p, 10, 1.0);
            Location end = lineEnd(p, 10);
            end.setDirection(p.getLocation().getDirection());
            if (!end.getBlock().isPassable()) end = p.getLocation();
            beamDust(p.getEyeLocation(), end.clone().add(0, 1.5, 0), Color.fromRGB(255, 255, 255), 1.2f);
            Vector back = p.getLocation().getDirection().normalize().multiply(0.6);
            p.teleport(end.clone().subtract(back.getX(), back.getY(), back.getZ()));
            sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 1.8f);
            for (LivingEntity e : hit) damage(p, e, 38 + ad(p) * 2.3, DmgType.PHYSICAL);
            return true;
        });
        reg("swordsman_god", "검신강림", "8초 동안 주는 피해 +30%, 힘II, 매초 앞쪽으로 검기 (15 + 물리피해x0.8)", 40, (p, d) -> {
            d.powerUntil = now() + 8000;
            effect(p, PotionEffectType.STRENGTH, 160, 1);
            sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
            repeat(20, 8, i -> {
                particle(p.getLocation().add(0, 2.2, 0), Particle.END_ROD, 6, 0.3, 0.02);
                Location end = lineEnd(p, 8);
                beam(p.getEyeLocation(), end, Particle.SWEEP_ATTACK);
                for (LivingEntity e : line(p, 8, 0.8)) damage(p, e, 15 + ad(p) * 0.8, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("swordsman_iai", "발도", "1초 동안 자세를 잡은 뒤 앞쪽 12칸을 한 번에 벰. 85 + 물리피해x3.6", 18, (p, d) -> {
            effect(p, PotionEffectType.SLOWNESS, 20, 5);
            sound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1f, 0.6f);
            later(20, () -> {
                if (!p.isOnline()) return;
                Vector dir = p.getLocation().getDirection().setY(0).normalize();
                for (double r = 2; r <= 12; r += 1.5) for (int a = -3; a <= 3; a++)
                    particle(p.getLocation().add(dir.clone().rotateAroundY(Math.toRadians(a * 8)).multiply(r)).add(0, 1, 0), Particle.SWEEP_ATTACK, 1, 0, 0);
                sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.5f, 0.6f);
                for (LivingEntity e : cone(p, 12, 60)) damage(p, e, 85 + ad(p) * 3.6, DmgType.PHYSICAL);
            });
            return true;
        });
        reg("swordsman_magic", "마검 참격", "검기를 날림. 관통 32 + 물리피해x1.9", 9, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.6f);
            projectile(p, p.getEyeLocation(), p.getEyeLocation().getDirection(), 1.6, 26, 0.8,
                    l -> dust(l, Color.fromRGB(150, 90, 255), 1.6f, 4, 0.2), e -> { damage(p, e, 32 + ad(p) * 1.9, DmgType.PHYSICAL); return false; }, null);
            return true;
        });
        reg("swordsman_dark", "암흑 폭주", "반경 6칸 어둠 폭발. 48 + 물리피해x2.3, 시듦, 피해의 30% 회복", 18, (p, d) -> {
            sound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 1f, 0.6f);
            dust(p.getLocation().add(0, 1, 0), Color.fromRGB(40, 0, 60), 2f, 80, 2.5);
            for (LivingEntity e : enemies(p.getLocation(), 6, p)) {
                double dmg = 48 + ad(p) * 2.3;
                damage(p, e, dmg, DmgType.PHYSICAL);
                effect(e, PotionEffectType.WITHER, 80, 1);
                heal(p, reduce(e, dmg, DmgType.PHYSICAL) * 0.3, true);
            }
            return true;
        });
        reg("swordsman_rune", "룬 각인", "10초 동안 주는 피해 +30%, 흡수III, 저항I", 25, (p, d) -> {
            d.powerUntil = now() + 10000;
            effect(p, PotionEffectType.ABSORPTION, 200, 2);
            effect(p, PotionEffectType.RESISTANCE, 200, 0);
            sound(p.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f);
            repeat(10, 20, i -> ringDust(p.getLocation().add(0, 0.2, 0), 1.2, Color.fromRGB(90, 200, 255)));
            return true;
        });
    }
}
