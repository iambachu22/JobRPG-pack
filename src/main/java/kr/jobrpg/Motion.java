package kr.jobrpg;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** 평타 베기 궤적 + 스킬 시전 마법진 (파티클 모션) */
public final class Motion {
    private Motion() {}

    private static Color jobColor(String line) {
        if (line == null) return Color.fromRGB(220, 220, 220);
        return switch (line) {
            case "warrior" -> Color.fromRGB(230, 70, 40);
            case "swordsman" -> Color.fromRGB(120, 200, 255);
            case "lancer" -> Color.fromRGB(255, 200, 60);
            case "tank" -> Color.fromRGB(170, 170, 190);
            case "assassin" -> Color.fromRGB(150, 60, 220);
            case "vampire" -> Color.fromRGB(170, 0, 30);
            case "archer" -> Color.fromRGB(100, 220, 90);
            case "sniper" -> Color.fromRGB(60, 160, 120);
            case "mage" -> Color.fromRGB(90, 110, 255);
            case "cleric" -> Color.fromRGB(255, 240, 150);
            case "prayer" -> Color.fromRGB(255, 180, 90);
            default -> Color.WHITE;
        };
    }

    /** 근접 평타: 무기 종류마다 다른 궤적 */
    public static void swing(Player p, LivingEntity target, Items.WType wt, boolean crit) {
        PlayerData d = JobRPG.get().data(p);
        Color c = jobColor(Jobs.line(d));
        Location eye = p.getEyeLocation();
        Vector f = eye.getDirection().setY(0);
        if (f.lengthSquared() < 1e-4) f = new Vector(0, 0, 1);
        f.normalize();
        Vector right = new Vector(-f.getZ(), 0, f.getX());
        Location base = eye.clone().add(f.clone().multiply(1.1)).add(0, -0.35, 0);
        World w = p.getWorld();
        String kind = wt == null ? "sword" : wt.name();
        float size = crit ? 1.3f : 0.9f;
        Particle.DustOptions dust = new Particle.DustOptions(c, size);
        switch (kind) {
            case "SPEAR" -> {   // 찌르기: 앞으로 뻗는 선
                for (int i = 0; i < 12; i++) w.spawnParticle(Particle.DUST, base.clone().add(f.clone().multiply(i * 0.22)), 1, 0, 0, 0, 0, dust);
                w.spawnParticle(Particle.CRIT, base.clone().add(f.clone().multiply(2.6)), 6, 0.1, 0.1, 0.1, 0.2);
            }
            case "DAGGER" -> {   // X자 베기
                for (int i = -5; i <= 5; i++) {
                    double t = i / 5.0;
                    w.spawnParticle(Particle.DUST, base.clone().add(right.clone().multiply(t * 0.7)).add(0, t * 0.7, 0), 1, 0, 0, 0, 0, dust);
                    w.spawnParticle(Particle.DUST, base.clone().add(right.clone().multiply(t * 0.7)).add(0, -t * 0.7, 0), 1, 0, 0, 0, 0, dust);
                }
            }
            case "AXE", "HAMMER", "SCYTHE" -> {   // 내려찍기: 세로 호 + 땅 충격
                for (int i = 0; i <= 12; i++) {
                    double a = Math.PI * 0.5 - i * Math.PI / 12;
                    Location l = base.clone().add(f.clone().multiply(Math.cos(a) * 1.0)).add(0, Math.sin(a) * 1.0, 0);
                    w.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, dust);
                }
                w.spawnParticle(Particle.BLOCK, target.getLocation(), 12, 0.4, 0.05, 0.4, 0, target.getLocation().clone().add(0, -1, 0).getBlock().getBlockData());
            }
            default -> {   // 검: 가로 초승달
                boolean flip = (d.swingN & 1) == 1;
                for (int i = 0; i <= 14; i++) {
                    double a = -Math.PI / 2.2 + i * Math.PI / 14 / 1.1;
                    double tilt = (flip ? -1 : 1) * (i - 7) * 0.05;
                    Location l = eye.clone().add(f.clone().multiply(Math.cos(a) * 1.5)).add(right.clone().multiply(Math.sin(a) * 1.5 * (flip ? -1 : 1))).add(0, -0.35 + tilt, 0);
                    w.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, dust);
                }
                w.spawnParticle(Particle.SWEEP_ATTACK, base, 1, 0, 0, 0, 0);
            }
        }
        if (crit) {
            w.spawnParticle(Particle.FLASH, target.getLocation().add(0, target.getHeight() * 0.6, 0), 1, 0, 0, 0, 0, Color.WHITE);
            w.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.8f, 1.1f);
        }
        d.swingN++;
    }

    /** 스킬 시전: 발밑 룬 마법진 + 손 흔들기 + 소리 */
    public static void cast(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Color c = jobColor(Jobs.line(d));
        p.swingMainHand();
        Location o = p.getLocation().add(0, 0.1, 0);
        World w = p.getWorld();
        Particle.DustOptions dust = new Particle.DustOptions(c, 1.0f);
        for (int ring = 0; ring < 2; ring++) {
            double r = ring == 0 ? 1.4 : 0.9;
            for (int i = 0; i < 28; i++) {
                double a = i * Math.PI * 2 / 28;
                w.spawnParticle(Particle.DUST, o.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0, 0, 0, 0, dust);
            }
        }
        for (int k = 0; k < 5; k++) {   // 별 모양
            double a1 = k * Math.PI * 2 / 5, a2 = (k + 2) * Math.PI * 2 / 5;
            for (int i = 0; i <= 6; i++) {
                double t = i / 6.0;
                double x = Math.cos(a1) * 1.4 * (1 - t) + Math.cos(a2) * 1.4 * t, z = Math.sin(a1) * 1.4 * (1 - t) + Math.sin(a2) * 1.4 * t;
                w.spawnParticle(Particle.DUST, o.clone().add(x, 0, z), 1, 0, 0, 0, 0, dust);
            }
        }
        w.spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.2, 0), 25, 0.5, 0.6, 0.5, 0.8);
        w.playSound(p.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 0.5f, 1.3f);
    }
}
