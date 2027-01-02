package kr.jobrpg;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * 평타·스킬 이펙트.
 * - 평타: 무기별 궤적이 2~3틱에 걸쳐 그려지는 잔상 베기 + 직업 고유 입자 + 타격 충격파
 * - 치명타: 섬광, 십자 균열, 음파, 묵직한 소리
 * - 스킬: 발밑에서 반대로 도는 2중 마법진 + 육망성 → 빛기둥 → 퍼지는 고리
 */
public final class Motion {
    private Motion() {}

    private record Style(Color main, Color sub, Particle spark, Sound hit) {}

    private static Style style(String line) {
        if (line == null) return new Style(Color.fromRGB(235, 235, 235), Color.fromRGB(150, 150, 160), Particle.CRIT, Sound.ENTITY_PLAYER_ATTACK_STRONG);
        return switch (line) {
            case "warrior" -> new Style(Color.fromRGB(255, 90, 30), Color.fromRGB(255, 210, 80), Particle.FLAME, Sound.ENTITY_BLAZE_HURT);
            case "swordsman" -> new Style(Color.fromRGB(110, 210, 255), Color.fromRGB(235, 250, 255), Particle.END_ROD, Sound.ITEM_TRIDENT_HIT);
            case "lancer" -> new Style(Color.fromRGB(255, 215, 60), Color.fromRGB(255, 255, 210), Particle.ELECTRIC_SPARK, Sound.ITEM_TRIDENT_HIT);
            case "tank" -> new Style(Color.fromRGB(150, 170, 210), Color.fromRGB(240, 240, 255), Particle.WAX_OFF, Sound.ITEM_SHIELD_BLOCK);
            case "assassin" -> new Style(Color.fromRGB(160, 60, 240), Color.fromRGB(40, 10, 60), Particle.REVERSE_PORTAL, Sound.ENTITY_PHANTOM_BITE);
            case "vampire" -> new Style(Color.fromRGB(200, 0, 30), Color.fromRGB(60, 0, 10), Particle.DAMAGE_INDICATOR, Sound.ENTITY_EVOKER_FANGS_ATTACK);
            case "archer" -> new Style(Color.fromRGB(110, 230, 90), Color.fromRGB(230, 255, 200), Particle.HAPPY_VILLAGER, Sound.ENTITY_ARROW_HIT);
            case "sniper" -> new Style(Color.fromRGB(70, 200, 150), Color.fromRGB(210, 255, 240), Particle.GLOW, Sound.ENTITY_ARROW_HIT);
            case "mage" -> new Style(Color.fromRGB(90, 120, 255), Color.fromRGB(200, 120, 255), Particle.SOUL_FIRE_FLAME, Sound.ENTITY_ILLUSIONER_CAST_SPELL);
            case "cleric" -> new Style(Color.fromRGB(255, 240, 150), Color.fromRGB(255, 255, 255), Particle.END_ROD, Sound.BLOCK_AMETHYST_BLOCK_CHIME);
            case "prayer" -> new Style(Color.fromRGB(255, 170, 60), Color.fromRGB(255, 240, 190), Particle.WAX_ON, Sound.BLOCK_BELL_USE);
            default -> new Style(Color.WHITE, Color.GRAY, Particle.CRIT, Sound.ENTITY_PLAYER_ATTACK_STRONG);
        };
    }

    private static void dust(World w, Location l, Color from, Color to, float size) {
        w.spawnParticle(Particle.DUST_COLOR_TRANSITION, l, 1, 0, 0, 0, 0, new Particle.DustTransition(from, to, size));
    }

    // ================================================================= 평타
    public static void swing(Player p, LivingEntity target, Items.WType wt, boolean crit) {
        PlayerData d = JobRPG.get().data(p);
        Style st = style(Jobs.line(d));
        World w = p.getWorld();
        Location eye = p.getEyeLocation();
        Vector f = eye.getDirection().setY(0);
        if (f.lengthSquared() < 1e-4) f = new Vector(0, 0, 1);
        f.normalize();
        final Vector fwd = f;
        final Vector right = new Vector(-f.getZ(), 0, f.getX());
        final boolean flip = (d.swingN++ & 1) == 1;
        final Location origin = eye.clone().add(0, -0.4, 0);
        final float size = crit ? 1.6f : 1.15f;
        String kind = wt == null ? "SWORD" : wt.name();

        switch (kind) {
            case "SPEAR" -> {   // 창: 나선 회오리 찌르기
                Fx.repeat(1, 3, step -> {
                    for (int i = step * 6; i < step * 6 + 6; i++) {
                        double t = i * 0.18, a = i * 0.9;
                        Vector off = right.clone().multiply(Math.cos(a) * 0.25).add(new Vector(0, Math.sin(a) * 0.25, 0));
                        dust(w, origin.clone().add(fwd.clone().multiply(0.6 + t)).add(off), st.main(), st.sub(), size);
                        dust(w, origin.clone().add(fwd.clone().multiply(0.6 + t)), Color.WHITE, st.main(), size * 0.7f);
                    }
                });
                Location tip = origin.clone().add(fwd.clone().multiply(3.4));
                w.spawnParticle(Particle.CRIT, tip, 10, 0.1, 0.1, 0.1, 0.5);
                w.spawnParticle(Particle.SMALL_GUST, tip, 1, 0, 0, 0, 0);
                w.playSound(p.getLocation(), Sound.ITEM_TRIDENT_THROW, 0.7f, 1.4f);
            }
            case "DAGGER" -> {   // 단검: X자 2연격
                for (int s = 0; s < 2; s++) {
                    final int sign = s == 0 ? 1 : -1;
                    Fx.later(s * 2L + 1, () -> {
                        for (int i = -7; i <= 7; i++) {
                            double t = i / 7.0;
                            Location l = origin.clone().add(fwd.clone().multiply(1.2)).add(right.clone().multiply(t * 0.9)).add(0, sign * t * 0.9, 0);
                            dust(w, l, Color.WHITE, st.main(), size * (1 - (float) Math.abs(t) * 0.5f));
                        }
                        w.spawnParticle(st.spark(), origin.clone().add(fwd.clone().multiply(1.2)), 6, 0.3, 0.3, 0.3, 0.05);
                        w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.5f, 1.8f);
                    });
                }
            }
            case "AXE", "HAMMER", "SCYTHE" -> {   // 묵직한 내려찍기 + 지면 파열
                Fx.repeat(1, 3, step -> {
                    for (int i = step * 6; i < step * 6 + 6; i++) {
                        double a = Math.PI * 0.6 - i * Math.PI * 0.8 / 17;
                        for (double r = 1.2; r <= 2.0; r += 0.4) {
                            Location l = origin.clone().add(fwd.clone().multiply(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0)
                                    .add(right.clone().multiply(flip ? 0.2 : -0.2));
                            dust(w, l, r > 1.7 ? Color.WHITE : st.main(), st.sub(), size * (r > 1.7 ? 0.8f : 1.2f));
                        }
                    }
                });
                Fx.later(3, () -> {
                    if (!target.isValid()) return;
                    Location g = target.getLocation();
                    w.spawnParticle(Particle.BLOCK, g, 25, 0.6, 0.1, 0.6, 0.1, g.clone().add(0, -0.5, 0).getBlock().getBlockData());
                    ring(w, g.clone().add(0, 0.15, 0), 1.3, 20, st.main(), st.sub(), 1.2f);
                    w.spawnParticle(Particle.EXPLOSION, g.clone().add(0, 0.3, 0), 1, 0, 0, 0, 0);
                    w.playSound(g, Sound.ENTITY_GENERIC_EXPLODE, 0.35f, 1.6f);
                });
            }
            default -> {   // 검: 3겹 잔상 초승달 (좌우 번갈아)
                Fx.repeat(1, 3, step -> {
                    for (int i = step * 7; i < step * 7 + 7; i++) {
                        double a = -1.2 + i * 2.4 / 20;
                        double tilt = (flip ? -1 : 1) * a * 0.35;
                        for (int layer = 0; layer < 3; layer++) {
                            double r = 1.5 + layer * 0.3;
                            Location l = origin.clone().add(fwd.clone().multiply(Math.cos(a) * r))
                                    .add(right.clone().multiply(Math.sin(a) * r * (flip ? -1 : 1))).add(0, tilt, 0);
                            Color c = layer == 2 ? Color.WHITE : layer == 1 ? st.main() : st.sub();
                            dust(w, l, c, st.main(), size * (layer == 2 ? 0.75f : 1.1f));
                        }
                    }
                });
                w.spawnParticle(Particle.SWEEP_ATTACK, origin.clone().add(fwd.clone().multiply(1.6)), 1, 0, 0, 0, 0);
                w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.6f, 1.3f);
            }
        }
        impact(p, target, st, crit);
    }

    /** 맞은 자리: 파편·세로 고리, 치명타면 섬광·십자 균열·음파 */
    private static void impact(Player p, LivingEntity target, Style st, boolean crit) {
        World w = target.getWorld();
        Location c = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        w.spawnParticle(st.spark(), c, crit ? 18 : 8, 0.3, 0.35, 0.3, 0.06);
        w.spawnParticle(Particle.ENCHANTED_HIT, c, crit ? 14 : 6, 0.25, 0.3, 0.25, 0.3);
        Vector toP = p.getLocation().toVector().subtract(target.getLocation().toVector()).setY(0);
        if (toP.lengthSquared() < 1e-4) toP = new Vector(1, 0, 0);
        Vector side = new Vector(-toP.getZ(), 0, toP.getX()).normalize();
        double rr = crit ? 0.9 : 0.6;
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI * 2 / 18;
            dust(w, c.clone().add(side.clone().multiply(Math.cos(a) * rr)).add(0, Math.sin(a) * rr, 0), st.sub(), st.main(), 0.9f);
        }
        w.playSound(c, st.hit(), 0.45f, 1.3f);
        if (crit) {
            w.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.WHITE);
            for (int k = 0; k < 4; k++) {
                double a = k * Math.PI / 2 + Math.PI / 4;
                for (double r = 0.2; r < 1.6; r += 0.12)
                    dust(w, c.clone().add(side.clone().multiply(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0), Color.WHITE, st.main(), (float) (1.4 - r * 0.6));
            }
            w.spawnParticle(Particle.SONIC_BOOM, c, 1, 0, 0, 0, 0);
            w.playSound(c, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 0.8f);
            w.playSound(c, Sound.BLOCK_ANVIL_LAND, 0.25f, 1.9f);
        }
    }

    private static void ring(World w, Location c, double r, int n, Color a, Color b, float size) {
        for (int i = 0; i < n; i++) {
            double t = i * Math.PI * 2 / n;
            dust(w, c.clone().add(Math.cos(t) * r, 0, Math.sin(t) * r), a, b, size);
        }
    }

    // ================================================================= 스킬
    public static void cast(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Style st = style(Jobs.line(d));
        p.swingMainHand();
        World w = p.getWorld();
        w.playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 0.6f, 1.2f);
        w.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.35f, 1.8f);
        Fx.repeat(1, 8, step -> {
            if (!p.isOnline()) return;
            double rot = step * 0.35;
            Location c = p.getLocation().add(0, 0.08, 0);
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI * 2 / 32 + rot;
                dust(w, c.clone().add(Math.cos(a) * 1.8, 0, Math.sin(a) * 1.8), st.main(), st.sub(), 1.0f);
            }
            for (int i = 0; i < 22; i++) {
                double a = i * Math.PI * 2 / 22 - rot * 1.4;
                dust(w, c.clone().add(Math.cos(a) * 1.15, 0, Math.sin(a) * 1.15), st.sub(), st.main(), 0.9f);
            }
            if (step % 2 == 0) {
                for (int k = 0; k < 6; k++) {   // 육망성
                    double a1 = k * Math.PI / 3 + rot, a2 = (k + 2) * Math.PI / 3 + rot;
                    for (int i = 0; i <= 7; i++) {
                        double t = i / 7.0;
                        double x = (Math.cos(a1) * (1 - t) + Math.cos(a2) * t) * 1.15, z = (Math.sin(a1) * (1 - t) + Math.sin(a2) * t) * 1.15;
                        dust(w, c.clone().add(x, 0.02, z), Color.WHITE, st.main(), 0.7f);
                    }
                }
            }
            w.spawnParticle(st.spark(), c.clone().add(0, 0.2 + step * 0.15, 0), 4, 0.9, 0.1, 0.9, 0.01);
            w.spawnParticle(Particle.ENCHANT, c.clone().add(0, 1.2, 0), 8, 0.6, 0.6, 0.6, 1.0);
        });
        Fx.later(8, () -> {
            if (!p.isOnline()) return;
            Location c = p.getLocation();
            for (double y = 0; y < 3.2; y += 0.18) {   // 나선 빛기둥
                double a = y * 3;
                dust(w, c.clone().add(Math.cos(a) * 0.5, y, Math.sin(a) * 0.5), Color.WHITE, st.main(), 1.1f);
                dust(w, c.clone().add(-Math.cos(a) * 0.5, y, -Math.sin(a) * 0.5), st.main(), st.sub(), 1.1f);
            }
            Fx.repeat(1, 4, s -> ring(w, c.clone().add(0, 0.2, 0), 0.8 + s * 0.6, 24 + s * 6, st.main(), Color.WHITE, 1.3f - s * 0.2f));
            w.spawnParticle(Particle.FLASH, c.clone().add(0, 1, 0), 1, 0, 0, 0, 0, st.sub());
            w.spawnParticle(Particle.GUST, c.clone().add(0, 0.3, 0), 1, 0, 0, 0, 0);
            w.playSound(c, Sound.ENTITY_EVOKER_CAST_SPELL, 0.6f, 1.5f);
        });
    }
}
