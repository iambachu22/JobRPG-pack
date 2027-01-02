package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.concurrent.ThreadLocalRandom;

public class MobListener implements Listener {
    private final JobRPG pl;

    public MobListener(JobRPG pl) { this.pl = pl; }

    /** 바닐라 몬스터 자연 스폰 막기 (지역 몹이 대신 나옴) */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        MobManager mm = pl.mobs();
        if (!mm.replaceVanilla() || !mm.worldEnabled(e.getLocation().getWorld())) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (!(e.getEntity() instanceof Enemy)) return;
        if (r == CreatureSpawnEvent.SpawnReason.NATURAL || r == CreatureSpawnEvent.SpawnReason.REINFORCEMENTS
                || r == CreatureSpawnEvent.SpawnReason.PATROL || r == CreatureSpawnEvent.SpawnReason.JOCKEY
                || r == CreatureSpawnEvent.SpawnReason.MOUNT || r == CreatureSpawnEvent.SpawnReason.SLIME_SPLIT) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent e) {
        if (pl.mobs().isCustom(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        if (pl.mobs().isCustom(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSplit(SlimeSplitEvent e) {
        if (pl.mobs().isCustom(e.getEntity())) e.setCancelled(true);
    }

    /** 커스텀 몹은 플레이어만 노림 */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (pl.mobs().isCustom(e.getEntity()) && e.getTarget() != null && !(e.getTarget() instanceof Player)) e.setCancelled(true);
        // 마을 안 플레이어는 쫓지 않음
        if (e.getTarget() instanceof Player tp && pl.mobs().isCustom(e.getEntity()) && MobManager.inVillage(tp.getLocation())) e.setCancelled(true);
    }

    /** 돼지·소·닭 같은 동물은 자연히 생기지 않음 (탈것 등 플러그인이 만든 건 허용) */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnimal(CreatureSpawnEvent e) {
        if (!(e.getEntity() instanceof org.bukkit.entity.Animals)) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r == CreatureSpawnEvent.SpawnReason.CUSTOM || r == CreatureSpawnEvent.SpawnReason.COMMAND || r == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) return;
        e.setCancelled(true);
    }

    /** 모델이 몹에서 떨어지지 않게 */
    @EventHandler(ignoreCancelled = true)
    public void onDismount(EntityDismountEvent e) {
        if (pl.mobs().isModel(e.getEntity()) && e.getDismounted().isValid() && !e.getDismounted().isDead()) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        ActiveMob am = pl.mobs().get(e.getEntity());
        if (am == null) return;
        am.hurt = 2;
        Fx.later(1, () -> { if (am.entity.isValid()) pl.mobs().updateName(am); });
        if (ThreadLocalRandom.current().nextInt(3) == 0) pl.mobs().playSound(am);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent e) {
        LivingEntity ent = e.getEntity();
        ActiveMob am = pl.mobs().get(ent);
        if (am == null) {
            if (pl.mobs().isCustom(ent)) e.getDrops().clear();
            return;
        }
        e.getDrops().clear();
        e.setDroppedExp(0);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (MobManager.Drop d : am.def.drops()) {
            double chance = d.chance() * (am.def.boss() ? 1.0 : 1.0);
            if (r.nextDouble() >= chance) continue;
            ItemStack it = new ItemStack(d.mat(), am.def.boss() ? 1 + r.nextInt(3) : 1);
            ItemMeta m = it.getItemMeta();
            if (d.name() != null) m.displayName(C.t(d.name()));
            m.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(pl, "loot"), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            it.setItemMeta(m);
            e.getDrops().add(it);
        }
        e.getDrops().addAll(Items.rollDrops(am.level, am.def.boss(), am.regionId));
        // 봉인 열쇠 (보스방), 던전 열쇠
        if (!am.def.boss() && BossRooms.ROOMS.containsKey(am.regionId) && r.nextDouble() < 0.015) e.getDrops().add(BossRooms.keyItem(am.regionId));
        if (!am.def.boss() && r.nextDouble() < 0.004) e.getDrops().add(Dungeons.keyItem(am.level >= 60 ? 2 : am.level >= 30 ? 1 : 0));
        Player lk = ent.getKiller();
        if (lk != null && Village.buff(pl.data(lk), "luck") && r.nextBoolean()) e.getDrops().addAll(Items.rollDrops(am.level, am.def.boss(), am.regionId));
        Fx.particle(ent.getLocation().add(0, ent.getHeight() / 2, 0), Particle.POOF, 20, 0.4, 0.05);
        Player killer = ent.getKiller();
        if (killer != null) {
            pl.giveXp(killer, am.xp);
            Party.shareXp(killer, am.xp);
            pl.data(killer).kills++;
            if (am.def.boss()) pl.data(killer).bossKills++;
            long g = Math.round((2 + am.level * 1.5) * (0.8 + r.nextDouble() * 0.4) * (am.def.boss() ? 15 : 1) * Titles.goldMult(pl.data(killer)));
            pl.data(killer).gold += g;
            long soul = am.def.boss() ? 5 + r.nextInt(6) + am.level / 10 : (am.level >= 20 && r.nextDouble() < 0.02 + am.level * 0.0003 ? 1 : 0);
            pl.data(killer).souls += soul;
            Fx.bar(killer, "&b+" + C.num(am.xp) + " EXP  &6+" + g + "G" + (soul > 0 ? "  &d+" + soul + " 영혼석" : ""));
            if (soul > 0 && !am.def.boss()) killer.playSound(killer.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
            Quests.onKill(killer, am);
            Village.onKill(killer, am);
            Trainers.onKill(killer, am);
            if (am.def.boss()) Bukkit.broadcast(C.t("&6&l[보스 처치] &f" + killer.getName() + " &7님이 " + am.def.display() + " &7을(를) 쓰러뜨렸습니다!"));
        }
        pl.mobs().remove(am, false);
    }

    /** 서버 재시작 등으로 남은 모델/몹 정리 */
    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (en instanceof Item) continue;
            if (pl.mobs().isModel(en) || (pl.mobs().isCustom(en) && pl.mobs().get(en) == null)) en.remove();
            else if (en instanceof org.bukkit.entity.Animals && en.getPersistentDataContainer().getKeys().isEmpty() && en.getCustomName() == null) en.remove();
        }
    }
}
