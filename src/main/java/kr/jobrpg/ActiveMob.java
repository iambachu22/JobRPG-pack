package kr.jobrpg;

import org.bukkit.Location;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;

/** 월드에 살아 있는 커스텀 몹 1마리 */
public class ActiveMob {
    public final MobManager.MobDef def;
    public final int level;
    public final LivingEntity entity;
    public ItemDisplay display;
    /** 머리 위 이름표 (레벨·이름·체력) */
    public org.bukkit.entity.TextDisplay label;
    public final double atk, armor, mr, maxHp, xp;
    public final float modelScale;
    public final String regionId;

    public float offsetY = -1;
    public int calibrateIn = 3;
    public Location last;
    public int walk;
    public int hurt;
    public float lastTy = -999f, lastS = -999f, lastRoll = -999f;
    public long nextSkill;
    public BossBar bar;

    public ActiveMob(MobManager.MobDef def, int level, LivingEntity entity, double atk, double armor, double mr,
                     double maxHp, double xp, float modelScale, String regionId) {
        this.def = def;
        this.level = level;
        this.entity = entity;
        this.atk = atk;
        this.armor = armor;
        this.mr = mr;
        this.maxHp = maxHp;
        this.xp = xp;
        this.modelScale = modelScale;
        this.regionId = regionId;
    }
}
