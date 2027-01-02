package kr.jobrpg;

import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/** 스킬 제작용 공용 도구: 피해 처리, 범위 탐색, 투사체, 파티클 */
public final class Fx {
    /** 스킬 피해가 들어가는 중이면 true (전투 리스너가 물리피해를 또 더하지 않게) */
    public static boolean GUARD = false;

    /** 표식: 대상 UUID → (시전자, 만료, 배율) */
    public record Mark(UUID owner, long until, double mult) {}
    public static final Map<UUID, Mark> MARKS = new HashMap<>();

    private Fx() {}

    static JobRPG pl() { return JobRPG.get(); }

    public static long now() { return System.currentTimeMillis(); }

    /** 액션바 메시지 (잠깐 HUD 를 가림) */
    public static void bar(Player p, String msg) {
        PlayerData d = pl().data(p);
        d.hudMsg = msg;
        d.hudMuteUntil = now() + 1500;
        pl().render(p, d);
    }

    public static double ap(Player p) { return pl().stat(p, Stat.AP); }
    public static double ad(Player p) { return pl().stat(p, Stat.AD); }
    /** 기도 위력: 주문력/물리피해와 무관. 레벨 + 체력재생(은총)에 비례 */
    public static double pw(Player p) {
        PlayerData d = pl().data(p);
        return (10 + d.level * 1.5 + pl().stat(p, Stat.REGEN) * 4) * 1.2;
    }

    // ------------------------------------------------------------ 피해/회복
    public static double reduce(LivingEntity t, double amount, DmgType type) {
        if (t instanceof Player pp) {
            if (type == DmgType.PHYSICAL) return amount * 100.0 / (100.0 + Math.max(0, pl().stat(pp, Stat.DEF)));
            if (type == DmgType.MAGIC) return amount * 100.0 / (100.0 + Math.max(0, pl().stat(pp, Stat.MR)));
            return amount;
        }
        ActiveMob m = pl().mobs().get(t);
        if (m != null) {
            if (type == DmgType.PHYSICAL) amount *= 100.0 / (100.0 + m.armor);
            else if (type == DmgType.MAGIC) amount *= 100.0 / (100.0 + m.mr);
        }
        return amount;
    }

    public static double markMult(Player src, Entity t) {
        Mark mk = MARKS.get(t.getUniqueId());
        if (mk == null) return 1;
        if (mk.until < now()) { MARKS.remove(t.getUniqueId()); return 1; }
        return mk.owner.equals(src.getUniqueId()) ? mk.mult : 1 + (mk.mult - 1) / 2;
    }

    /** 직업 보정 (약했던 직업 강화) */
    public static double jobBuff(Player p) {
        return switch (String.valueOf(Jobs.line(pl().data(p)))) {
            case "prayer" -> 1.55;
            case "sniper", "archer" -> 1.5;
            default -> 1.0;
        } * nerf(p) * (Village.buff(pl().data(p), "power") ? 1.2 : 1.0);
    }

    /** 전체 딜 하향: 모든 직업 60% (직업 없는 초보 제외) */
    public static double nerf(Player p) {
        String line = Jobs.line(pl().data(p));
        if (line == null) return 1.0;          // 직업 없는 초보는 그대로
        return 0.6;                              // 모든 직업 (궁수·저격수 포함)
    }

    /** 스킬 피해. amount 는 감소 전 수치 */
    public static void damage(Player src, LivingEntity t, double amount, DmgType type) {
        if (t == null || t == src || !t.isValid() || t.isDead()) return;
        if (t instanceof Player tp && !Arena.allowed(src, tp)) return;
        boolean crit = amount >= 3 && java.util.concurrent.ThreadLocalRandom.current().nextDouble() < CombatListener.critChance(pl().data(src));
        ActiveMob tam = pl().mobs().get(t);
        amount *= Titles.dmgMult(pl().data(src), tam != null && tam.def.boss());
        double fin = reduce(t, amount, type) * markMult(src, t) * (pl().data(src).powerUntil > now() ? 1.3 : 1.0) * jobBuff(src) * (crit ? 1.5 : 1.0);
        t.setNoDamageTicks(0);
        GUARD = true;
        try {
            t.damage(fin, src);
        } finally {
            GUARD = false;
        }
        indicator(t, fin, type, crit);
        afterHit(src, fin);
        Traits.onSkillHit(src, t, fin);
    }

    /** 흡혈 등 피해를 준 뒤 처리 */
    public static void afterHit(Player src, double dealt) {
        PlayerData d = pl().data(src);
        double steal = 0;
        if ("vampire".equals(Jobs.line(d))) steal += Jobs.has(d, "vampire_blade") ? 0.15 : 0.10;
        if (d.berserkUntil > now()) steal += 0.15;
        if (d.thirstUntil > now()) steal += 0.20;
        if (d.moonUntil > now()) steal += 0.30;
        if (steal > 0) heal(src, dealt * steal, false);
    }

    public static void heal(Player p, double amt, boolean show) {
        if (p.isDead()) return;
        double max = maxHp(p);
        double before = p.getHealth();
        p.setHealth(Math.min(max, before + amt));
        if (show && p.getHealth() - before > 0.5) indicatorText(p.getLocation().add(0, 2.1, 0), "&a+" + C.num(p.getHealth() - before));
    }

    public static double maxHp(LivingEntity e) {
        AttributeInstance a = e.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20 : a.getValue();
    }

    public static void indicator(LivingEntity t, double amt, DmgType type, boolean crit) {
        String s = type.color + (crit ? "&l" : "") + "-" + C.num(amt) + (crit ? "!" : "");
        indicatorText(t.getLocation().add(0, t.getHeight() + 0.3, 0), s);
    }

    public static void indicatorText(Location at, String text) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location l = at.clone().add(r.nextDouble(-0.4, 0.4), r.nextDouble(0, 0.3), r.nextDouble(-0.4, 0.4));
        TextDisplay td = l.getWorld().spawn(l, TextDisplay.class, d -> {
            d.text(C.t(text));
            d.setBillboard(Display.Billboard.CENTER);
            d.setPersistent(false);
            d.setShadowed(true);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setTeleportDuration(14);
        });
        for (Player o : l.getWorld().getPlayers()) if (!pl().data(o).showDamage) o.hideEntity(pl(), td);
        later(1, () -> { if (td.isValid()) td.teleport(td.getLocation().add(0, 0.9, 0)); });
        later(16, td::remove);
    }

    // ------------------------------------------------------------ 대상 찾기
    public static boolean isEnemy(Entity e, Player src) {
        if (!(e instanceof LivingEntity le) || e == src || !le.isValid() || le.isDead()) return false;
        if (e instanceof ArmorStand) return false;
        if (e instanceof Player op) {
            return Arena.allowed(src, op) && (op.getGameMode() == GameMode.SURVIVAL || op.getGameMode() == GameMode.ADVENTURE);
        }
        return pl().mobs().isCustom(e) || e instanceof Enemy;
    }

    public static List<LivingEntity> enemies(Location c, double r, Player src) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : c.getWorld().getNearbyEntities(c, r, r, r)) {
            if (isEnemy(e, src) && e.getLocation().distanceSquared(c) <= r * r) out.add((LivingEntity) e);
        }
        return out;
    }

    public static List<Player> allies(Location c, double r) {
        List<Player> out = new ArrayList<>();
        for (Player p : c.getWorld().getPlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.isDead()) continue;
            if (p.getLocation().distanceSquared(c) <= r * r) out.add(p);
        }
        return out;
    }

    public static List<LivingEntity> cone(Player p, double range, double angleDeg) {
        List<LivingEntity> out = new ArrayList<>();
        Vector dir = p.getLocation().getDirection().setY(0).normalize();
        double cos = Math.cos(Math.toRadians(angleDeg / 2));
        for (LivingEntity e : enemies(p.getLocation(), range, p)) {
            Vector to = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (to.lengthSquared() < 1.0 || to.normalize().dot(dir) >= cos) out.add(e);
        }
        return out;
    }

    /** 시선 방향 직선 위의 적들 (벽에서 멈춤) */
    public static List<LivingEntity> line(Player p, double range, double width) {
        List<LivingEntity> out = new ArrayList<>();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        for (double d = 0; d < range; d += 0.5) {
            Location pt = eye.clone().add(dir.clone().multiply(d));
            if (pt.getBlock().getType().isSolid()) break;
            for (LivingEntity e : enemies(pt, width + 1.5, p)) {
                if (!out.contains(e) && e.getBoundingBox().expand(width).contains(pt.toVector())) out.add(e);
            }
        }
        return out;
    }

    public static Location lineEnd(Player p, double range) {
        RayTraceResult r = p.rayTraceBlocks(range, FluidCollisionMode.NEVER);
        if (r != null) return r.getHitPosition().toLocation(p.getWorld());
        return p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(range));
    }

    /** 조준한 적 (없으면 null) */
    public static LivingEntity target(Player p, double range) {
        RayTraceResult r = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), range,
                FluidCollisionMode.NEVER, true, 0.8, e -> isEnemy(e, p));
        if (r != null && r.getHitEntity() instanceof LivingEntity le) return le;
        return null;
    }

    /** 조준한 땅 위치 */
    public static Location ground(Player p, double range) {
        Location l = lineEnd(p, range);
        World w = l.getWorld();
        for (int i = 0; i < 12 && !l.clone().subtract(0, 0.5, 0).getBlock().getType().isSolid() && l.getY() > w.getMinHeight(); i++) {
            l.subtract(0, 1, 0);
        }
        return l;
    }

    // ------------------------------------------------------------ 투사체
    /**
     * 파티클 투사체. onHit 가 true 를 돌려주면 그 자리에서 멈춤.
     */
    public static void projectile(Player p, Location start, Vector dir, double speed, double range, double radius,
                                  Consumer<Location> trail, Predicate<LivingEntity> onHit, Consumer<Location> onEnd) {
        Vector step = dir.clone().normalize().multiply(speed);
        new BukkitRunnable() {
            final Location cur = start.clone();
            final List<LivingEntity> hit = new ArrayList<>();
            double gone = 0;

            @Override
            public void run() {
                for (int sub = 0; sub < 2; sub++) {
                    cur.add(step.clone().multiply(0.5));
                    gone += speed * 0.5;
                    if (trail != null) trail.accept(cur);
                    if (cur.getBlock().getType().isSolid() || gone >= range) {
                        if (onEnd != null) onEnd.accept(cur);
                        cancel();
                        return;
                    }
                    for (LivingEntity e : enemies(cur, radius + 1.5, p)) {
                        if (hit.contains(e) || !e.getBoundingBox().expand(radius).contains(cur.toVector())) continue;
                        hit.add(e);
                        if (onHit.test(e)) {
                            if (onEnd != null) onEnd.accept(cur);
                            cancel();
                            return;
                        }
                    }
                }
            }
        }.runTaskTimer(pl(), 0, 1);
    }

    // ------------------------------------------------------------ 타이머
    public static void later(long ticks, Runnable r) {
        pl().getServer().getScheduler().runTaskLater(pl(), r, ticks);
    }

    /** period 틱마다 times 번 실행. step 에 0부터의 회차가 들어감 */
    public static void repeat(long period, int times, IntConsumer step) {
        new BukkitRunnable() {
            int i = 0;
            @Override
            public void run() {
                if (i >= times) { cancel(); return; }
                step.accept(i++);
            }
        }.runTaskTimer(pl(), 0, period);
    }

    // ------------------------------------------------------------ 상태이상/이동
    public static void effect(LivingEntity e, PotionEffectType t, int ticks, int amp) {
        e.addPotionEffect(new PotionEffect(t, ticks, amp, false, true));
    }

    public static void stun(LivingEntity e, int ticks) {
        effect(e, PotionEffectType.SLOWNESS, ticks, 9);
        effect(e, PotionEffectType.WEAKNESS, ticks, 4);
        particle(e.getLocation().add(0, e.getHeight() + 0.2, 0), Particle.CRIT, 8, 0.3, 0);
    }

    public static void push(LivingEntity e, Location from, double power, double up) {
        Vector v = e.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 0.01) v = new Vector(0, 0, 0);
        else v.normalize().multiply(power);
        v.setY(up);
        e.setVelocity(v);
    }

    public static void pull(LivingEntity e, Location to, double power) {
        Vector v = to.toVector().subtract(e.getLocation().toVector());
        if (v.lengthSquared() < 0.01) return;
        e.setVelocity(v.normalize().multiply(power).setY(0.3));
    }

    public static void dash(Player p, double power, double up) {
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() < 0.01) v = new Vector(0, 0, 1);
        p.setVelocity(v.normalize().multiply(power).setY(up));
    }

    // ------------------------------------------------------------ 연출
    public static void particle(Location l, Particle p, int count, double spread, double speed) {
        l.getWorld().spawnParticle(p, l, count, spread, spread, spread, speed);
    }

    public static void dust(Location l, Color c, float size, int count, double spread) {
        l.getWorld().spawnParticle(Particle.DUST, l, count, spread, spread, spread, 0, new Particle.DustOptions(c, size));
    }

    public static void ring(Location c, double r, Particle p) {
        int n = (int) Math.max(12, r * 10);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            c.getWorld().spawnParticle(p, c.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0, 0, 0);
        }
    }

    public static void ringDust(Location c, double r, Color col) {
        int n = (int) Math.max(12, r * 10);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            dust(c.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), col, 1.4f, 1, 0);
        }
    }

    public static void beam(Location a, Location b, Particle p) {
        Vector v = b.toVector().subtract(a.toVector());
        double len = v.length();
        if (len < 0.01) return;
        v.normalize();
        for (double d = 0; d < len; d += 0.35) a.getWorld().spawnParticle(p, a.clone().add(v.clone().multiply(d)), 1, 0.02, 0.02, 0.02, 0);
    }

    public static void beamDust(Location a, Location b, Color c, float size) {
        Vector v = b.toVector().subtract(a.toVector());
        double len = v.length();
        if (len < 0.01) return;
        v.normalize();
        for (double d = 0; d < len; d += 0.3) dust(a.clone().add(v.clone().multiply(d)), c, size, 1, 0.03);
    }

    public static void sound(Location l, Sound s, float vol, float pitch) {
        l.getWorld().playSound(l, s, vol, pitch);
    }

    public static void mark(Player src, LivingEntity t, long ms, double mult) {
        MARKS.put(t.getUniqueId(), new Mark(src.getUniqueId(), now() + ms, mult));
        effect(t, PotionEffectType.GLOWING, (int) (ms / 50), 0);
    }
}
