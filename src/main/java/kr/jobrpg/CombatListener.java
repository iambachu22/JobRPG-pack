package kr.jobrpg;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;

/**
 * 피해 계산.
 * - 플레이어 근접/화살 = 물리피해: 무기 기본 피해 + 물리피해 스탯 (마법사 계열도 칼로 때리면 물리피해)
 * - 스킬 피해는 Fx.damage 에서 따로 계산 (주문력/물리피해/기도위력)
 * - 커스텀 몹: 방어력(물리)·마법저항(마법)으로 감소. 신성 피해는 감소 없음
 */
public class CombatListener implements Listener {
    private final JobRPG pl;

    public CombatListener(JobRPG pl) { this.pl = pl; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent ev) {
        Entity victim = ev.getEntity();
        Entity damager = ev.getDamager();
        MobManager mm = pl.mobs();

        // 커스텀 몹끼리는 싸우지 않음
        LivingEntity srcMob = damager instanceof LivingEntity le ? le
                : damager instanceof Projectile pr && pr.getShooter() instanceof LivingEntity sh ? sh : null;
        if (srcMob != null && mm.isCustom(srcMob) && mm.isCustom(victim)) { ev.setCancelled(true); return; }

        // PvP 설정
        Player attacker = damager instanceof Player p ? p
                : damager instanceof Projectile pr && pr.getShooter() instanceof Player sp ? sp : null;
        if (attacker != null && victim instanceof Player && victim != attacker && !pl.pvp()) { ev.setCancelled(true); return; }

        if (Fx.GUARD) return;   // 스킬/패턴 피해는 이미 계산됨

        // ---------- 플레이어가 때림
        if (attacker != null && victim instanceof LivingEntity target) {
            PlayerData d = pl.data(attacker);
            if (damager instanceof Player) {
                ItemStack hand = attacker.getInventory().getItemInMainHand();
                if (Items.isVanillaWeapon(hand) || (Items.isWeapon(hand) && !Items.canUse(attacker, hand))) {
                    ev.setCancelled(true);
                    Items.WType wt = Items.wtype(hand);
                    Fx.bar(attacker, wt == null ? "&c일반 무기는 쓸 수 없습니다. 몬스터가 떨어뜨린 직업 무기를 쓰세요"
                            : "&c" + Jobs.get(wt.line).name() + " 전용 " + wt.label + "입니다. 내 직업 무기만 쓸 수 있어요");
                    return;
                }
            }
            double ad = pl.stat(attacker, Stat.AD);
            double dmg = ev.getDamage();
            boolean crit = false;
            if (damager instanceof Player) {
                if (ev.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
                    dmg += ad * 0.3;
                } else {
                    double cd = 12;
                    AttributeInstance as = attacker.getAttribute(Attribute.ATTACK_SPEED);
                    if (as != null && as.getValue() > 0) cd = 20.0 / as.getValue();
                    long tick = attacker.getWorld().getFullTime();
                    double charge = Math.min(1.0, (tick - d.lastMeleeTick) / cd);
                    d.lastMeleeTick = tick;
                    crit = ev.isCritical();
                    dmg += ad * (0.2 + 0.8 * charge * charge) * (crit ? 1.5 : 1.0);
                }
                // 검신: 근접 피해 1.5배 + 검기 / 룬 나이트: 룬 추가 피해
                if (d.godUntil > Fx.now()) {
                    dmg *= 1.5;
                    org.bukkit.Location end = Fx.lineEnd(attacker, 7);
                    Fx.beam(attacker.getEyeLocation(), end, org.bukkit.Particle.SWEEP_ATTACK);
                    double wave = 10 + ad * 0.6;
                    Fx.later(1, () -> { for (LivingEntity e2 : Fx.line(attacker, 7, 0.5)) if (e2 != target) Fx.damage(attacker, e2, wave, DmgType.PHYSICAL); });
                }
                if (d.runeUntil > Fx.now() && target.isValid()) {
                    double rune = 15 + ad * 0.8;
                    Fx.later(1, () -> Fx.damage(attacker, target, rune, DmgType.PHYSICAL));
                }
                // 수도승: 기도 중 근접 공격에 신성 피해 추가
                if (d.monkUntil > Fx.now() && target.isValid()) {
                    double holy = 8 + Fx.pw(attacker) * 0.4;
                    Fx.later(1, () -> Fx.damage(attacker, target, holy, DmgType.HOLY));
                }
            } else if (damager instanceof AbstractArrow arrow) {
                dmg += ad * 1.2;
                if ("sniper".equals(Jobs.line(d))) {
                    double headY = target.getLocation().getY() + target.getHeight() * 0.75;
                    if (arrow.getLocation().getY() >= headY) {
                        dmg *= 1.5;
                        crit = true;
                        Fx.bar(attacker, "&6&l헤드샷!");
                    }
                }
            }
            dmg = Fx.reduce(target, dmg, DmgType.PHYSICAL) * Fx.markMult(attacker, target) * (d.powerUntil > Fx.now() ? 1.3 : 1.0);
            ev.setDamage(dmg);
            Fx.indicator(target, dmg, DmgType.PHYSICAL, crit);
            Fx.afterHit(attacker, dmg);
            return;
        }

        // ---------- 커스텀 몹이 플레이어를 때림
        if (victim instanceof Player p && srcMob != null) {
            ActiveMob am = mm.get(srcMob);
            if (am == null) return;
            ev.setDamage(am.atk);
            mm.applyAbilities(am, p, am.atk);
            mm.playSound(am);
        }
    }

    /** 플레이어가 받는 피해 보정 (탱커 패시브·불굴·광폭화·낙하 무시) */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDamaged(EntityDamageEvent ev) {
        if (!(ev.getEntity() instanceof Player p)) return;
        PlayerData d = pl.data(p);
        long now = Fx.now();
        if (ev.getCause() == EntityDamageEvent.DamageCause.FALL && d.noFallUntil > now) { ev.setCancelled(true); return; }
        // 검사 반격 자세: 다음 공격을 흘리고 받아침
        if (d.parryUntil > now && ev instanceof EntityDamageByEntityEvent pe) {
            Entity src = pe.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity s ? s : pe.getDamager();
            if (src instanceof LivingEntity le && le != p) {
                ev.setCancelled(true);
                d.parryUntil = 0;
                double counter = 20 + pl.stat(p, Stat.AD) * 1.5;
                Fx.later(1, () -> Fx.damage(p, le, counter, DmgType.PHYSICAL));
                Fx.sound(p.getLocation(), org.bukkit.Sound.ITEM_SHIELD_BLOCK, 1f, 1.6f);
                Fx.particle(p.getLocation().add(0, 1, 0), org.bukkit.Particle.SWEEP_ATTACK, 3, 0.4, 0);
                Fx.bar(p, "&e&l반격!");
                return;
            }
        }
        double mult = 1;
        if ("tank".equals(Jobs.line(d))) mult *= 1 - (0.10 + 0.05 * Jobs.tier(d));
        if (d.dominateUntil > now) mult *= 0.6;
        if (d.berserkUntil > now) mult *= 1.2;
        if (d.ironWillUntil > now) {
            mult *= 0.3;
            if (ev instanceof EntityDamageByEntityEvent be) {
                Entity src = be.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity s ? s : be.getDamager();
                if (src instanceof LivingEntity le && le != p && Fx.isEnemy(le, p)) {
                    double back = ev.getDamage() * 0.3;
                    Fx.later(1, () -> Fx.damage(p, le, back, DmgType.PHYSICAL));
                }
            }
        }
        if (mult != 1) ev.setDamage(ev.getDamage() * mult);
        if (d.undyingUntil > now && ev.getFinalDamage() >= p.getHealth()) ev.setDamage(Math.max(0, p.getHealth() - 1));
    }
}
