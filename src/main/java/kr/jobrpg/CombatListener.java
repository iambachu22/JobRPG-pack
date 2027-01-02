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

    /** 확률 치명타: 기본 15%, 암살자 25%, 검사 20% (행운 물약 +5%) */
    static double critChance(PlayerData d) {
        String line = Jobs.line(d);
        double c = "assassin".equals(line) ? 0.25 : "swordsman".equals(line) ? 0.20 : 0.15;
        if (Village.buff(d, "luck")) c += 0.05;
        return c;
    }

    /** 플레이어 화살 궤적 */
    @EventHandler(ignoreCancelled = true)
    public void onShoot(org.bukkit.event.entity.ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow ar) || !(ar.getShooter() instanceof Player p)) return;
        String line = Jobs.line(pl.data(p));
        org.bukkit.Color c = "sniper".equals(line) ? org.bukkit.Color.fromRGB(80, 230, 170) : "archer".equals(line) ? org.bukkit.Color.fromRGB(130, 240, 100) : org.bukkit.Color.WHITE;
        org.bukkit.Particle.DustTransition dt = new org.bukkit.Particle.DustTransition(org.bukkit.Color.WHITE, c, 1.1f);
        Fx.repeat(1, 40, i -> {
            if (!ar.isValid() || ar.isOnGround()) return;
            ar.getWorld().spawnParticle(org.bukkit.Particle.DUST_COLOR_TRANSITION, ar.getLocation(), 2, 0.03, 0.03, 0.03, 0, dt);
            if (i % 3 == 0) ar.getWorld().spawnParticle(org.bukkit.Particle.END_ROD, ar.getLocation(), 1, 0, 0, 0, 0);
        });
    }

    /** 헛손질 보정: 빗나간 평타도 조준선 근처 몬스터에 맞게 (넓은 판정) */
    @EventHandler(ignoreCancelled = false)
    public void onWhiff(org.bukkit.event.player.PlayerInteractEvent e) {
        if (e.getAction() != org.bukkit.event.block.Action.LEFT_CLICK_AIR && e.getAction() != org.bukkit.event.block.Action.LEFT_CLICK_BLOCK) return;
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (Gui.isMenuItem(hand)) return;
        Items.WType wt = Items.wtype(hand);
        if (wt == Items.WType.BOW || wt == Items.WType.SHORTBOW) return;
        MobManager mm = pl.mobs();
        double reach = 4.6;
        org.bukkit.Location eye = p.getEyeLocation();
        LivingEntity best = null;
        double bestD = 1e9;
        for (Entity en : p.getNearbyEntities(reach + 2, reach + 2, reach + 2)) {
            if (!(en instanceof LivingEntity le) || !mm.isCustom(le) || le.isDead()) continue;
            ActiveMob am = mm.get(le);
            double pad = 0.55 + (am == null ? 0.3 : am.modelScale * 0.35);
            org.bukkit.util.BoundingBox box = le.getBoundingBox().clone().expand(pad);
            org.bukkit.util.RayTraceResult r = box.rayTrace(eye.toVector(), eye.getDirection(), reach);
            if (r == null) continue;
            double dd = r.getHitPosition().distanceSquared(eye.toVector());
            if (dd < bestD) { bestD = dd; best = le; }
        }
        if (best == null) {
            if (Items.isWeapon(hand) ? Items.canUse(p, hand) : e.getAction() == org.bukkit.event.block.Action.LEFT_CLICK_AIR) Motion.whiff(p, wt);
            return;
        }
        // 블록에 가려지면 안 됨
        org.bukkit.util.RayTraceResult block = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), Math.sqrt(bestD), org.bukkit.FluidCollisionMode.NEVER, true);
        if (block != null && block.getHitBlock() != null) return;
        if (e.getAction() == org.bukkit.event.block.Action.LEFT_CLICK_BLOCK) e.setCancelled(true);
        p.attack(best);
    }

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
        if (attacker != null && victim instanceof Player vp && victim != attacker && !Arena.allowed(attacker, vp)) { ev.setCancelled(true); return; }

        if (Fx.GUARD) return;   // 스킬/패턴 피해는 이미 계산됨

        // ---------- 플레이어가 때림
        if (attacker != null && victim instanceof LivingEntity target) {
            PlayerData d = pl.data(attacker);
            if (damager instanceof Player) {
                ItemStack hand = attacker.getInventory().getItemInMainHand();
                if (Items.isVanillaWeapon(hand) || (Items.isWeapon(hand) && !Items.canUse(attacker, hand))) {
                    ev.setCancelled(true);
                    Items.WType wt = Items.wtype(hand);
                    if (wt != null && !Items.levelOk(attacker, hand)) { Fx.bar(attacker, "&c이 무기는 Lv." + Items.reqLevel(hand) + " 부터 쓸 수 있어요"); return; }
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
                    if (ev.isCritical()) dmg /= 1.5;   // 점프 크리티컬 없앰
                    crit = charge > 0.7 && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < critChance(d);
                    dmg += ad * (0.2 + 0.8 * charge * charge);
                    if (crit) dmg *= 1.6;
                }
                // 암살자: 등 뒤에서 때리면 1.3배 / 독 바르기
                if ("assassin".equals(Jobs.line(d))) {
                    org.bukkit.util.Vector tf = target.getLocation().getDirection().setY(0), af = attacker.getLocation().getDirection().setY(0);
                    if (tf.lengthSquared() > 0 && af.lengthSquared() > 0 && tf.normalize().dot(af.normalize()) > 0.4) { dmg *= 1.3; crit = true; }
                }
                if (d.poisonUntil > Fx.now() && target.isValid()) {
                    double tick = 6 + ad * 0.3;
                    Fx.repeat(20, 3, i -> { if (target.isValid()) { Fx.damage(attacker, target, tick, DmgType.PHYSICAL); Fx.dust(target.getLocation().add(0, 1, 0), org.bukkit.Color.fromRGB(80, 200, 60), 1f, 4, 0.3); } });
                }
                // 수도승: 기도 중 근접 공격에 신성 피해 추가
                if (d.monkUntil > Fx.now() && target.isValid()) {
                    double holy = 8 + Fx.pw(attacker) * 0.4;
                    Fx.later(1, () -> Fx.damage(attacker, target, holy, DmgType.HOLY));
                }
            } else if (damager instanceof AbstractArrow arrow) {
                dmg += ad * 1.2;
                dmg *= Fx.jobBuff(attacker);
                if (java.util.concurrent.ThreadLocalRandom.current().nextDouble() < critChance(d)) { dmg *= 1.5; crit = true; }
                if ("sniper".equals(Jobs.line(d))) {
                    double headY = target.getLocation().getY() + target.getHeight() * 0.75;
                    if (arrow.getLocation().getY() >= headY) {
                        dmg *= 1.5;
                        crit = true;
                        Fx.bar(attacker, "&6&l헤드샷!");
                    }
                }
            }
            dmg += Traits.proc(attacker, target, dmg, false);
            if (Village.buff(d, "power")) dmg *= 1.2;
            if (damager instanceof Player) dmg *= Fx.nerf(attacker);
            { ActiveMob tm = pl.mobs().get(target); dmg *= Titles.dmgMult(d, tm != null && tm.def.boss()); }
            if (d.job == null) dmg = (dmg + 4 + pl.stat(attacker, Stat.AP) * 0.6) * 1.5;   // 초보 보호 (직업 얻기 전, 마법 무기도 잘 맞게)
            dmg = Fx.reduce(target, dmg, DmgType.PHYSICAL) * Fx.markMult(attacker, target) * (d.powerUntil > Fx.now() ? 1.3 : 1.0);
            ev.setDamage(dmg);
            if (damager instanceof Player && ev.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK)
                Motion.swing(attacker, target, Items.wtype(attacker.getInventory().getItemInMainHand()), crit);
            if (damager instanceof AbstractArrow) Motion.impact(attacker, target, crit);
            Fx.indicator(target, dmg, DmgType.PHYSICAL, crit);
            Fx.afterHit(attacker, dmg);
            return;
        }

        // ---------- 커스텀 몹이 플레이어를 때림
        if (victim instanceof Player p && srcMob != null) {
            ActiveMob am = mm.get(srcMob);
            if (am == null) return;
            ev.setDamage(Fx.reduce(p, am.atk, mm.isMagic(am) ? DmgType.MAGIC : DmgType.PHYSICAL));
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
        double mult = 1;
        if (d.job == null) mult *= 0.6;   // 초보 보호 (직업 얻기 전)
        if (Village.buff(d, "guard")) mult *= 0.85;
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
