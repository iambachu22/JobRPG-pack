package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 지역별 커스텀 몹: 설정 읽기, 스폰, 모델(리소스팩) 표시, 보스 패턴 */
public class MobManager {

    public record Drop(Material mat, double chance, String name) {}

    public record MobDef(String id, String name, String color, EntityType base, String model, double scale, double modelScale,
                         double hp, double atk, double armor, double mr, double xp, Double speed, boolean boss, boolean glow,
                         String sound, List<String> abilities, List<String> bossSkills, List<Drop> drops) {
        public String display() { return color + name; }
    }

    public record RegionDef(String id, String name, int min, int max, List<String> mobs, String boss, Set<String> biomes) {}

    public record Area(String region, String world, int x1, int z1, int x2, int z2) {
        boolean contains(Location l) {
            return l.getWorld().getName().equals(world) && l.getBlockX() >= Math.min(x1, x2) && l.getBlockX() <= Math.max(x1, x2)
                    && l.getBlockZ() >= Math.min(z1, z2) && l.getBlockZ() <= Math.max(z1, z2);
        }
    }

    private final JobRPG pl;
    public final NamespacedKey MOB_KEY;
    public final NamespacedKey MODEL_KEY;
    public final Map<String, MobDef> mobs = new LinkedHashMap<>();
    public final Map<String, RegionDef> regions = new LinkedHashMap<>();
    private final Map<String, String> biomeToRegion = new HashMap<>();
    private final List<Area> areas = new ArrayList<>();
    private final Map<UUID, ActiveMob> active = new HashMap<>();

    // 설정
    private Set<String> worlds = new HashSet<>();
    private boolean replaceVanilla = true;
    private int interval = 8, perPlayer = 7, safeZone = 48;
    private double minDist = 18, maxDist = 38, bossChance = 0.015;
    private String defaultRegion = "plains";
    private float yawOffset = 0;

    private final List<BukkitRunnable> tasks = new ArrayList<>();

    public MobManager(JobRPG pl) {
        this.pl = pl;
        MOB_KEY = new NamespacedKey(pl, "mob");
        MODEL_KEY = new NamespacedKey(pl, "model");
    }

    // ============================================================ 설정
    public void load() {
        mobs.clear(); regions.clear(); biomeToRegion.clear(); areas.clear();
        File mf = new File(pl.getDataFolder(), "mobs.yml");
        File rf = new File(pl.getDataFolder(), "regions.yml");
        upgrade(mf, "mobs.yml");
        upgrade(rf, "regions.yml");
        YamlConfiguration my = YamlConfiguration.loadConfiguration(mf);
        YamlConfiguration ry = YamlConfiguration.loadConfiguration(rf);

        ConfigurationSection ms = my.getConfigurationSection("mobs");
        if (ms != null) for (String id : ms.getKeys(false)) {
            ConfigurationSection s = ms.getConfigurationSection(id);
            if (s == null) continue;
            EntityType base;
            try { base = EntityType.valueOf(s.getString("base", "ZOMBIE").toUpperCase()); }
            catch (IllegalArgumentException ex) { pl.getLogger().warning("몹 " + id + ": base 타입 오류"); continue; }
            List<Drop> drops = new ArrayList<>();
            for (String line : s.getStringList("drops")) {
                String[] sp = line.split(":", 3);
                Material m = Material.matchMaterial(sp[0]);
                if (m == null) continue;
                drops.add(new Drop(m, sp.length > 1 ? Double.parseDouble(sp[1]) : 1.0, sp.length > 2 ? sp[2] : null));
            }
            double scale = s.getDouble("scale", 1.0);
            double defMul = switch (base) {
                case SLIME -> 1.0;
                case HOGLIN -> 1.4;
                case VEX -> 1.2;
                case BLAZE -> 1.5;
                default -> 1.35;
            };
            mobs.put(id, new MobDef(id, s.getString("name", id), s.getString("color", "&f"), base,
                    s.getString("model", "jobrpg:mob/" + id), scale, s.getDouble("model-scale", scale * defMul),
                    s.getDouble("hp", 30), s.getDouble("atk", 4), s.getDouble("armor", 5), s.getDouble("mr", 5),
                    s.getDouble("xp", 10), s.contains("speed") ? s.getDouble("speed") : null, s.getBoolean("boss"),
                    s.getBoolean("glow"), s.getString("sound", "entity.zombie.ambient"), s.getStringList("abilities"),
                    s.getStringList("boss-skills"), drops));
        }

        ConfigurationSection st = ry.getConfigurationSection("settings");
        if (st != null) {
            worlds = new HashSet<>(st.getStringList("worlds"));
            replaceVanilla = st.getBoolean("replace-vanilla-monsters", true);
            interval = Math.max(2, Math.min(5, st.getInt("spawn-interval-seconds", 4)));
            perPlayer = Math.max(10, st.getInt("mobs-per-player", 10));
            minDist = Math.min(14, st.getDouble("spawn-min-distance", 14));
            maxDist = Math.min(32, st.getDouble("spawn-max-distance", 32));
            // 안전지대 = 시작 마을 크기 그대로 (마을 안에서만 안 나옴)
            safeZone = VillageBuilder.RADIUS + 2;
            bossChance = 0;   // 보스는 보스방에서 열쇠로만 소환
            defaultRegion = st.getString("default-region", "plains");
            yawOffset = (float) st.getDouble("model-yaw-offset", 0);
        }
        ConfigurationSection rs = ry.getConfigurationSection("regions");
        if (rs != null) for (String id : rs.getKeys(false)) {
            ConfigurationSection s = rs.getConfigurationSection(id);
            if (s == null) continue;
            Set<String> bs = new HashSet<>();
            for (String b : s.getStringList("biomes")) { bs.add(b.toLowerCase()); biomeToRegion.put(b.toLowerCase(), id); }
            regions.put(id, new RegionDef(id, s.getString("name", id), s.getInt("min-level", 1), s.getInt("max-level", 10),
                    s.getStringList("mobs"), s.getString("boss"), bs));
        }
        for (Map<?, ?> m : ry.getMapList("areas")) {
            try {
                areas.add(new Area(String.valueOf(m.get("region")), String.valueOf(m.get("world")),
                        ((Number) m.get("x1")).intValue(), ((Number) m.get("z1")).intValue(),
                        ((Number) m.get("x2")).intValue(), ((Number) m.get("z2")).intValue()));
            } catch (Exception ex) { pl.getLogger().warning("areas 항목 오류: " + m); }
        }
        pl.getLogger().info("커스텀 몹 " + mobs.size() + "종, 지역 " + regions.size() + "개 로드");
    }

    /** 플러그인에 든 설정이 더 새 버전이면 서버 파일을 새로 씀 (옛 파일은 .old 로 보관) */
    private void upgrade(File f, String name) {
        if (!f.exists()) { pl.saveResource(name, false); return; }
        try (java.io.InputStream in = pl.getResource(name)) {
            if (in == null) return;
            int want = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getInt("data-version", 0);
            int have = YamlConfiguration.loadConfiguration(f).getInt("data-version", 0);
            if (want > have) {
                File old = new File(f.getParentFile(), name + ".old");
                if (old.exists()) old.delete();
                f.renameTo(old);
                pl.saveResource(name, true);
                pl.getLogger().info(name + " 를 새 버전(" + want + ")으로 바꿨습니다 (예전 파일: " + name + ".old)");
            }
        } catch (Exception ex) { pl.getLogger().warning(name + " 버전 확인 실패: " + ex); }
    }

    public boolean worldEnabled(World w) { return worlds.isEmpty() || worlds.contains(w.getName()); }
    public boolean replaceVanilla() { return replaceVanilla; }

    @SuppressWarnings("deprecation")
    public RegionDef regionAt(Location l) {
        for (Area a : areas) if (a.contains(l)) return regions.get(a.region);
        // 지도 월드에서는 바이옴 대신 지도 그림 색으로 바로 지역을 정함 (바이옴 이름이 빠져 있어도 안전)
        if (pl.mapWorld() != null && l.getWorld() != null && l.getWorld().equals(pl.mapWorld()) && pl.worldMap() != null) {
            String rid = l.getY() < -32 ? "abyss" : pl.worldMap().regionAt(l.getBlockX(), l.getBlockZ());
            RegionDef rd = regions.get(rid);
            if (rd != null) return rd;
        }
        String biome = l.getBlock().getBiome().getKey().getKey();
        String id = biomeToRegion.get(biome);
        if (id == null) id = defaultRegion;
        return regions.get(id);
    }

    // ============================================================ 조회
    public ActiveMob get(Entity e) { return e == null ? null : active.get(e.getUniqueId()); }

    public boolean isCustom(Entity e) {
        return e != null && (active.containsKey(e.getUniqueId()) || e.getPersistentDataContainer().has(MOB_KEY, PersistentDataType.STRING));
    }

    public boolean isModel(Entity e) { return e.getPersistentDataContainer().has(MODEL_KEY, PersistentDataType.BYTE); }

    public int activeCount() { return active.size(); }

    private static boolean nearBossRoom(Location l) {
        for (BossRooms.Room rm : BossRooms.ROOMS.values()) {
            double dx = l.getX() - rm.x(), dz = l.getZ() - rm.z();
            if (dx * dx + dz * dz < (BossRooms.R + 6) * (BossRooms.R + 6)) return true;
        }
        return false;
    }

    /** 시작 마을 안인가 (지도 월드) */
    public static boolean inVillage(Location l) {
        JobRPG pl = JobRPG.get();
        if (pl.mapWorld() == null || l.getWorld() != pl.mapWorld()) return false;
        double r = VillageBuilder.RADIUS + 3;
        Location s = l.getWorld().getSpawnLocation();
        double dx = l.getX() - s.getX(), dz = l.getZ() - s.getZ();
        return dx * dx + dz * dz < r * r;
    }

    /** 마을에 들어온 몹은 밖으로 밀어내고, 깊이 들어오면 없앰 */
    private void guardVillage() {
        for (ActiveMob am : new ArrayList<>(active.values())) {
            LivingEntity e = am.entity;
            if (!e.isValid() || !inVillage(e.getLocation())) continue;
            Location s = e.getWorld().getSpawnLocation();
            double dx = e.getLocation().getX() - s.getX(), dz = e.getLocation().getZ() - s.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < VillageBuilder.RADIUS - 6) { remove(am, true); continue; }
            if (e instanceof Mob m) m.setTarget(null);
            e.setVelocity(new org.bukkit.util.Vector(dx / Math.max(1, dist), 0.15, dz / Math.max(1, dist)).multiply(0.9));
        }
    }

    /** 마법 공격을 하는 몹 (블레이즈·벡스 바탕, 또는 magic 능력) */
    public boolean isMagic(ActiveMob am) {
        EntityType b = am.def.base();
        return b == EntityType.BLAZE || b == EntityType.VEX || am.def.abilities().contains("magic");
    }

    public int countNear(Location l, double r) {
        int n = 0;
        for (ActiveMob am : active.values())
            if (am.entity.getWorld() == l.getWorld() && am.entity.getLocation().distanceSquared(l) < r * r) n++;
        return n;
    }

    // ============================================================ 스폰
    private static void attr(LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /** 레벨별 강함 배수: ~10레벨 그대로(초반은 약하게), 10~20 점점, 20부터 크게 강해짐 */
    public static double power(int lv) {
        if (lv <= 10) return 1.0;
        if (lv <= 20) return 1.0 + 0.06 * (lv - 10);
        return 1.6 + 0.035 * (lv - 20);
    }

    public ActiveMob spawn(MobDef def, Location loc, int level, String regionId) {
        Class<? extends Entity> cls = def.base().getEntityClass();
        if (cls == null || !LivingEntity.class.isAssignableFrom(cls)) return null;
        int lv = Math.max(1, level);
        double f = power(lv);
        double maxHp = def.hp() * (1 + 0.18 * (lv - 1)) * (def.boss() ? 8 : 1) * f * (lv > 10 ? 1.2 : 1.0);
        double atk = def.atk() * (1 + 0.10 * (lv - 1)) * (def.boss() ? 1.6 : 1) * f;
        double armor = def.armor() + 0.8 * lv + (lv > 20 ? (lv - 20) * 0.6 : 0);
        double mr = def.mr() + 0.8 * lv + (lv > 20 ? (lv - 20) * 0.6 : 0);
        double xp = def.xp() * (1 + 0.15 * (lv - 1)) * (def.boss() ? 15 : 1);
        double entScale = def.scale() * (def.base() == EntityType.VEX ? 2.0 : 1.0);

        Entity raw = loc.getWorld().spawn(loc, cls, ent -> {
            LivingEntity e = (LivingEntity) ent;
            e.getPersistentDataContainer().set(MOB_KEY, PersistentDataType.STRING, def.id());
            if (e instanceof Slime s) s.setSize(def.boss() ? 3 : 2);
            if (e instanceof Ageable a) a.setAdult();
            if (e instanceof Hoglin h) h.setImmuneToZombification(true);
            e.setCanPickupItems(false);
            EntityEquipment eq = e.getEquipment();
            if (eq != null) {
                eq.clear();
                if (def.base() == EntityType.SKELETON || def.base() == EntityType.STRAY || def.base() == EntityType.BOGGED) {
                    ItemStack bow = new ItemStack(Material.BOW);
                    ItemMeta bm = bow.getItemMeta();
                    bm.setItemModel(NamespacedKey.fromString("jobrpg:empty"));
                    bow.setItemMeta(bm);
                    eq.setItemInMainHand(bow);
                }
                eq.setItemInMainHandDropChance(0f);
                eq.setHelmetDropChance(0f);
            }
            attr(e, Attribute.MAX_HEALTH, maxHp);
            e.setHealth(maxHp);
            attr(e, Attribute.ATTACK_DAMAGE, atk);
            attr(e, Attribute.ARMOR, 0);
            attr(e, Attribute.ARMOR_TOUGHNESS, 0);
            attr(e, Attribute.SCALE, entScale);
            attr(e, Attribute.FOLLOW_RANGE, def.boss() ? 32 : 24);
            attr(e, Attribute.KNOCKBACK_RESISTANCE, def.boss() ? 0.85 : 0.1);
            attr(e, Attribute.SPAWN_REINFORCEMENTS, 0);
            if (def.speed() != null) attr(e, Attribute.MOVEMENT_SPEED, def.speed());
            e.setInvisible(true);
            e.setSilent(true);
            e.setPersistent(false);
            e.setRemoveWhenFarAway(true);
            e.setCustomNameVisible(false);
        });
        LivingEntity e = (LivingEntity) raw;
        float ms = (float) def.modelScale();
        ActiveMob am = new ActiveMob(def, lv, e, atk, armor, mr, maxHp, xp, ms, regionId);

        attachModel(am);
        attachLabel(am);
        active.put(e.getUniqueId(), am);
        if (def.boss()) {
            am.bar = Bukkit.createBossBar(C.strip(def.name()) + " Lv." + lv, BarColor.RED, BarStyle.SEGMENTED_10);
            am.nextSkill = Fx.now() + 4000;
        }
        updateName(am);
        return am;
    }

    /** 몹 모양(아이템 디스플레이)을 태움. 사라졌으면 다시 만들 때도 씀 */
    private void attachModel(ActiveMob am) {
        LivingEntity e = am.entity;
        MobDef def = am.def;
        float ms = am.modelScale;
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta im = it.getItemMeta();
        im.setItemModel(NamespacedKey.fromString(def.model()));
        it.setItemMeta(im);
        Location dl = e.getLocation();
        dl.setPitch(0);
        am.display = e.getWorld().spawn(dl, ItemDisplay.class, d -> {
            d.getPersistentDataContainer().set(MODEL_KEY, PersistentDataType.BYTE, (byte) 1);
            d.setItemStack(it);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setPersistent(false);
            d.setBillboard(Display.Billboard.FIXED);
            d.setViewRange(2f);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(4);
            d.setTransformation(transform(0.5f * ms - (float) e.getHeight(), ms, 0));
            if (def.glow()) d.setBrightness(new Display.Brightness(15, 15));
        });
        e.addPassenger(am.display);
        am.lastTy = -999;
        am.calibrateIn = Math.max(am.calibrateIn, 3);
    }

    /** 이름표(레벨·체력)를 태움 */
    private void attachLabel(ActiveMob am) {
        LivingEntity e = am.entity;
        float ms = am.modelScale;
        boolean boss = am.def.boss();
        Location dl = e.getLocation();
        dl.setPitch(0);
        am.label = e.getWorld().spawn(dl, org.bukkit.entity.TextDisplay.class, t -> {
            t.getPersistentDataContainer().set(MODEL_KEY, PersistentDataType.BYTE, (byte) 1);
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setViewRange(0.6f);
            t.setBackgroundColor(org.bukkit.Color.fromARGB(110, 0, 0, 0));
            t.setTransformation(new Transformation(new Vector3f(0, labelY(ms, am.offsetY > 0 ? am.offsetY : (float) e.getHeight()), 0), new Quaternionf(),
                    new Vector3f(boss ? 1.1f : 0.85f, boss ? 1.1f : 0.85f, 1f), new Quaternionf()));
            t.setBrightness(new Display.Brightness(15, 15));
        });
        e.addPassenger(am.label);
    }

    /** 이름표 높이: 모델 키(약 1.35칸 x 크기) 위 0.35칸, 탑승 위치 base 기준 */
    private static float labelY(float ms, float base) { return 1.35f * ms + 0.35f - base; }

    private static Transformation transform(float ty, float scale, float roll) {
        return new Transformation(new Vector3f(0, ty, 0), new Quaternionf(new AxisAngle4f(roll, 0, 0, 1)),
                new Vector3f(scale, scale, scale), new Quaternionf());
    }

    public void updateName(ActiveMob am) {
        LivingEntity e = am.entity;
        String hp = C.num(Math.max(0, e.getHealth())) + "/" + C.num(am.maxHp);
        String pre = am.def.boss() ? "&4&l☠ " : "";
        e.customName(C.t(pre + "&7[Lv." + am.level + "] " + am.def.display() + " &c❤ " + hp));
        if (am.label != null && am.label.isValid()) {
            double ratio = Math.max(0, Math.min(1, e.getHealth() / am.maxHp));
            int bars = (int) Math.round(ratio * 10);
            String col = ratio > 0.5 ? "&a" : ratio > 0.25 ? "&e" : "&c";
            am.label.text(C.t(pre + "&e[Lv." + am.level + "] " + am.def.display() + "\n" + col + "■".repeat(bars) + "&8" + "■".repeat(10 - bars)
                    + " &f" + C.num(Math.max(0, e.getHealth())) + "&7/" + C.num(am.maxHp)));
        }
        if (am.bar != null) am.bar.setProgress(Math.max(0, Math.min(1, e.getHealth() / am.maxHp)));
    }

    public void remove(ActiveMob am, boolean killEntity) {
        active.remove(am.entity.getUniqueId());
        if (am.display != null && am.display.isValid()) am.display.remove();
        if (am.label != null && am.label.isValid()) am.label.remove();
        if (am.bar != null) am.bar.removeAll();
        if (killEntity && am.entity.isValid()) am.entity.remove();
    }

    public void removeAll() {
        for (ActiveMob am : new ArrayList<>(active.values())) remove(am, true);
    }

    // ============================================================ 주기 작업
    public void start() {
        BukkitRunnable tick = new BukkitRunnable() {
            long t = 0;
            @Override public void run() { tickModels(t++); }
        };
        tick.runTaskTimer(pl, 1, 1);
        BukkitRunnable spawner = new BukkitRunnable() {
            @Override public void run() { spawnAround(); }
        };
        spawner.runTaskTimer(pl, 40, interval * 20L);
        BukkitRunnable boss = new BukkitRunnable() {
            @Override public void run() { bossTick(); }
        };
        boss.runTaskTimer(pl, 20, 10);
        tasks.add(tick); tasks.add(spawner); tasks.add(boss);
    }

    public void stop() {
        for (BukkitRunnable r : tasks) { try { r.cancel(); } catch (IllegalStateException ignored) {} }
        tasks.clear();
    }

    private void tickModels(long t) {
        if (t % 10 == 0) guardVillage();
        Iterator<ActiveMob> it = active.values().iterator();
        while (it.hasNext()) {
            ActiveMob am = it.next();
            LivingEntity e = am.entity;
            if (!e.isValid() || e.isDead()) {
                if (am.display != null && am.display.isValid()) am.display.remove();
                if (am.bar != null) am.bar.removeAll();
                it.remove();
                continue;
            }
            if (am.display == null || !am.display.isValid()) attachModel(am);
            if (am.label == null || !am.label.isValid()) { attachLabel(am); updateName(am); }
            ItemDisplay d = am.display;
            if (d == null || !d.isValid()) continue;
            if (!e.getPassengers().contains(d)) e.addPassenger(d);
            d.setRotation(e.getLocation().getYaw() + yawOffset, 0);

            if (am.calibrateIn > 0 && --am.calibrateIn == 0) {
                am.offsetY = (float) (d.getLocation().getY() - e.getLocation().getY());
                if (am.label != null && am.label.isValid()) {
                    float lsc = am.def.boss() ? 1.1f : 0.85f;
                    am.label.setTransformation(new Transformation(new Vector3f(0, labelY(am.modelScale, am.offsetY > 0 ? am.offsetY : (float) e.getHeight()), 0),
                            new Quaternionf(), new Vector3f(lsc, lsc, 1f), new Quaternionf()));
                }
            }
            if (t % 4 != 0) continue;
            Location cur = e.getLocation();
            boolean moving = am.last != null && am.last.getWorld() == cur.getWorld()
                    && (Math.abs(am.last.getX() - cur.getX()) + Math.abs(am.last.getZ() - cur.getZ())) > 0.08;
            am.last = cur;
            if (moving) am.walk++;
            float base = am.offsetY > 0 ? am.offsetY : (float) e.getHeight();
            float sc = am.modelScale * (am.hurt > 0 ? 0.88f : 1f);
            float bob = moving ? (float) Math.abs(Math.sin(am.walk * 0.9)) * 0.07f * am.modelScale : 0;
            float roll = moving ? (float) Math.sin(am.walk * 0.9) * 0.07f : 0;
            if (am.hurt > 0) am.hurt--;
            float ty = 0.5f * sc - base + bob;
            if (Math.abs(ty - am.lastTy) > 0.005f || Math.abs(sc - am.lastS) > 0.005f || Math.abs(roll - am.lastRoll) > 0.005f) {
                am.lastTy = ty; am.lastS = sc; am.lastRoll = roll;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(4);
                d.setTransformation(transform(ty, sc, roll));
            }
        }
    }

    // 진단용: 마지막 스폰 시도 결과
    public String lastSpawn = "아직 시도 안 함";
    public int spawnOk = 0, spawnFail = 0;
    private long lastErrLog = 0;

    private void spawnAround() {
        try { spawnAround0(); spawnAround0(); }
        catch (Throwable ex) {
            spawnFail++;
            lastSpawn = "오류: " + ex;
            if (System.currentTimeMillis() - lastErrLog > 60000) {
                lastErrLog = System.currentTimeMillis();
                pl.getLogger().log(java.util.logging.Level.WARNING, "몹 스폰 중 오류", ex);
            }
        }
    }

    private void spawnAround0() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR) continue;
            World w = p.getWorld();
            if (!worldEnabled(w)) { lastSpawn = "이 월드는 몹 스폰 꺼짐: " + w.getName(); continue; }
            if (safeZone > 0 && p.getLocation().distanceSquared(w.getSpawnLocation()) < (double) (safeZone - 25) * (safeZone - 25)) {
                lastSpawn = "마을 안전지대 안 (마을 중심에서 " + safeZone + "칸 밖으로 나가야 함)"; continue;
            }
            int near = 0;
            for (ActiveMob am : active.values()) {
                if (am.entity.getWorld() == w && am.entity.getLocation().distanceSquared(p.getLocation()) < 56 * 56) near++;
            }
            if (near >= perPlayer) continue;
            Location loc = findSpot(p, r);
            if (loc == null) { lastSpawn = "주변에 몹이 설 자리를 못 찾음"; continue; }
            if (Dungeons.inDungeon(loc) || Arena.inArena(loc) || nearBossRoom(loc)) { lastSpawn = "보스방·던전·투기장 안"; continue; }
            RegionDef reg = regionAt(loc);
            if (reg == null || reg.mobs().isEmpty()) { lastSpawn = "이 지역엔 몹이 없음"; continue; }
            MobDef def = null;
            if (reg.boss() != null && r.nextDouble() < bossChance && !bossNearby(reg.boss(), loc, 150)) def = mobs.get(reg.boss());
            if (def == null) def = mobs.get(reg.mobs().get(r.nextInt(reg.mobs().size())));
            if (def == null) continue;
            int lv = reg.min() + r.nextInt(Math.max(1, reg.max() - reg.min() + 1));
            ActiveMob am = spawn(def, loc, def.boss() ? reg.max() : lv, reg.id());
            if (am == null) { spawnFail++; lastSpawn = def.id() + " 소환 실패 (서버가 막음: 난이도 평화로움인지 확인)"; }
            else { spawnOk++; lastSpawn = reg.name() + " 에 " + def.display() + " 소환 성공"; }
            if (am != null && def.boss()) {
                for (Player o : w.getPlayers()) if (o.getLocation().distanceSquared(loc) < 120 * 120)
                    o.sendMessage(C.t("&4&l[보스] &r" + def.display() + " &7이(가) " + reg.name() + " &7에 나타났습니다!"));
            }
        }
    }

    private boolean bossNearby(String id, Location l, double r) {
        for (ActiveMob am : active.values())
            if (am.def.id().equals(id) && am.entity.getWorld() == l.getWorld() && am.entity.getLocation().distanceSquared(l) < r * r) return true;
        return false;
    }

    private Location findSpot(Player p, ThreadLocalRandom r) {
        World w = p.getWorld();
        Location pl0 = p.getLocation();
        for (int tries = 0; tries < 6; tries++) {
            double ang = r.nextDouble(Math.PI * 2), dist = r.nextDouble(minDist, maxDist);
            int x = (int) Math.floor(pl0.getX() + Math.cos(ang) * dist), z = (int) Math.floor(pl0.getZ() + Math.sin(ang) * dist);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            boolean under = w.getEnvironment() == World.Environment.NETHER
                    || pl0.getBlockY() < w.getHighestBlockYAt(pl0.getBlockX(), pl0.getBlockZ(), HeightMap.MOTION_BLOCKING_NO_LEAVES) - 6;
            Location found = null;
            if (!under) {
                int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                Block g = w.getBlockAt(x, y, z);
                if (g.isLiquid() || !g.getType().isSolid()) continue;
                if (!w.getBlockAt(x, y + 1, z).isPassable() || !w.getBlockAt(x, y + 2, z).isPassable()) continue;
                found = new Location(w, x + 0.5, y + 1, z + 0.5);
            } else {
                for (int dy = 8; dy >= -8 && found == null; dy--) {
                    int y = pl0.getBlockY() + dy;
                    Block g = w.getBlockAt(x, y, z), a1 = w.getBlockAt(x, y + 1, z), a2 = w.getBlockAt(x, y + 2, z);
                    if (g.getType().isSolid() && a1.isPassable() && !a1.isLiquid() && a2.isPassable() && !a2.isLiquid())
                        found = new Location(w, x + 0.5, y + 1, z + 0.5);
                }
            }
            if (found == null) continue;
            if (w.getEnvironment() == World.Environment.NORMAL && safeZone > 0
                    && found.distanceSquared(w.getSpawnLocation()) < (double) safeZone * safeZone) continue;
            found.setYaw((float) r.nextDouble(360));
            return found;
        }
        return null;
    }

    // ============================================================ 보스 패턴
    private void bossTick() {
        long now = Fx.now();
        for (ActiveMob am : new ArrayList<>(active.values())) {
            if (am.bar == null || !am.entity.isValid()) continue;
            LivingEntity b = am.entity;
            for (Player p : b.getWorld().getPlayers()) {
                boolean in = p.getLocation().distanceSquared(b.getLocation()) < 45 * 45;
                if (in && !am.bar.getPlayers().contains(p)) am.bar.addPlayer(p);
                if (!in && am.bar.getPlayers().contains(p)) am.bar.removePlayer(p);
            }
            for (Player p : new ArrayList<>(am.bar.getPlayers())) if (p.getWorld() != b.getWorld()) am.bar.removePlayer(p);
            if (now < am.nextSkill || am.def.bossSkills().isEmpty()) continue;
            Player target = null;
            if (b instanceof Mob m && m.getTarget() instanceof Player tp) target = tp;
            if (target == null) {
                double best = 20 * 20;
                for (Player p : b.getWorld().getPlayers()) {
                    if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) continue;
                    double ds = p.getLocation().distanceSquared(b.getLocation());
                    if (ds < best) { best = ds; target = p; }
                }
            }
            if (target == null) continue;
            am.nextSkill = now + 6000 + ThreadLocalRandom.current().nextInt(3000);
            List<String> sk = am.def.bossSkills();
            bossSkill(am, sk.get(ThreadLocalRandom.current().nextInt(sk.size())), target);
        }
    }

    private void hurtPlayer(ActiveMob am, Player p, double amt) {
        Fx.GUARD = true;
        try { p.damage(Fx.reduce(p, amt, DmgType.MAGIC), am.entity); } finally { Fx.GUARD = false; }
        applyAbilities(am, p, amt);
    }

    private List<Player> playersNear(Location c, double r) {
        List<Player> out = new ArrayList<>();
        for (Player p : c.getWorld().getPlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) continue;
            if (p.getLocation().distanceSquared(c) <= r * r) out.add(p);
        }
        return out;
    }

    private void bossSkill(ActiveMob am, String skill, Player target) {
        LivingEntity b = am.entity;
        String nm = am.def.display();
        switch (skill) {
            case "slam" -> {
                shout(b, nm + " &7이(가) 땅을 내려치려 한다!");
                Fx.repeat(5, 4, i -> Fx.ringDust(b.getLocation(), 5, Color.fromRGB(200, 40, 40)));
                Fx.later(20, () -> {
                    if (!b.isValid()) return;
                    Fx.particle(b.getLocation(), Particle.EXPLOSION, 4, 2, 0);
                    Fx.sound(b.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.7f);
                    for (Player p : playersNear(b.getLocation(), 5)) {
                        hurtPlayer(am, p, am.atk * 1.5);
                        p.setVelocity(p.getLocation().toVector().subtract(b.getLocation().toVector()).setY(0).normalize().multiply(0.8).setY(0.7));
                    }
                });
            }
            case "summon" -> {
                RegionDef reg = regions.get(am.regionId);
                if (reg == null || reg.mobs().isEmpty()) return;
                shout(b, nm + " &7이(가) 부하를 불렀다!");
                Fx.sound(b.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.5f, 0.8f);
                for (int i = 0; i < 2; i++) {
                    MobDef md = mobs.get(reg.mobs().get(ThreadLocalRandom.current().nextInt(reg.mobs().size())));
                    if (md == null) continue;
                    Location l = b.getLocation().add(ThreadLocalRandom.current().nextDouble(-3, 3), 0.2, ThreadLocalRandom.current().nextDouble(-3, 3));
                    if (!l.getBlock().isPassable()) l = b.getLocation();
                    Fx.particle(l, Particle.LARGE_SMOKE, 20, 0.5, 0.02);
                    ActiveMob m = spawn(md, l, Math.max(1, am.level - 3), am.regionId);
                    if (m != null && m.entity instanceof Mob mob) mob.setTarget(target);
                }
            }
            case "roar" -> {
                shout(b, nm + " &7이(가) 포효한다!");
                Fx.sound(b.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 2f, 0.6f);
                Fx.ring(b.getLocation(), 10, Particle.CLOUD);
                for (Player p : playersNear(b.getLocation(), 10)) {
                    Fx.effect(p, PotionEffectType.SLOWNESS, 100, 1);
                    Fx.effect(p, PotionEffectType.WEAKNESS, 100, 0);
                }
            }
            case "nova" -> {
                shout(b, nm + " &7이(가) 힘을 모은다!");
                Fx.sound(b.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1.5f, 0.8f);
                Fx.later(15, () -> {
                    if (!b.isValid()) return;
                    Location c = b.getLocation().add(0, 1, 0);
                    for (int k = 0; k < 14; k++) {
                        double a = Math.PI * 2 * k / 14;
                        Vector dir = new Vector(Math.cos(a), 0, Math.sin(a));
                        bossBolt(am, c.clone(), dir);
                    }
                });
            }
            case "charge" -> {
                shout(b, nm + " &7이(가) 돌진한다!");
                Vector v = target.getLocation().toVector().subtract(b.getLocation().toVector()).setY(0);
                if (v.lengthSquared() < 0.01) return;
                Fx.later(10, () -> {
                    if (!b.isValid()) return;
                    b.setVelocity(v.normalize().multiply(2.0).setY(0.3));
                    Fx.sound(b.getLocation(), Sound.ENTITY_HOGLIN_ATTACK, 1.5f, 0.6f);
                    Set<UUID> hit = new HashSet<>();
                    Fx.repeat(2, 8, i -> {
                        if (!b.isValid()) return;
                        Fx.particle(b.getLocation(), Particle.CLOUD, 5, 0.5, 0.02);
                        for (Player p : playersNear(b.getLocation(), 2.5)) {
                            if (!hit.add(p.getUniqueId())) continue;
                            hurtPlayer(am, p, am.atk * 1.3);
                            p.setVelocity(v.clone().normalize().multiply(1.2).setY(0.6));
                        }
                    });
                });
            }
            case "root" -> {
                shout(b, nm + " &7의 뿌리가 솟아오른다!");
                for (Player p : playersNear(b.getLocation(), 9)) {
                    Fx.effect(p, PotionEffectType.SLOWNESS, 50, 9);
                    Fx.particle(p.getLocation(), Particle.COMPOSTER, 30, 0.6, 0);
                    hurtPlayer(am, p, am.atk * 0.6);
                }
            }
            default -> {}
        }
    }

    private void bossBolt(ActiveMob am, Location start, Vector dir) {
        new BukkitRunnable() {
            final Location cur = start;
            int n = 0;
            @Override public void run() {
                if (n++ > 24 || !am.entity.isValid()) { cancel(); return; }
                cur.add(dir.clone().multiply(0.7));
                if (cur.getBlock().getType().isSolid()) { cancel(); return; }
                Fx.dust(cur, Color.fromRGB(230, 60, 200), 1.6f, 2, 0.05);
                for (Player p : playersNear(cur, 1.2)) { hurtPlayer(am, p, am.atk); cancel(); return; }
            }
        }.runTaskTimer(pl, 0, 1);
    }

    private void shout(LivingEntity b, String msg) {
        for (Player p : playersNear(b.getLocation(), 40)) Fx.bar(p, msg);
    }

    // ============================================================ 피격 효과
    public void applyAbilities(ActiveMob am, Player p, double dealt) {
        boolean strong = am.level >= 40;
        for (String a : am.def.abilities()) {
            switch (a) {
                case "poison" -> Fx.effect(p, PotionEffectType.POISON, 60, strong ? 1 : 0);
                case "slow" -> Fx.effect(p, PotionEffectType.SLOWNESS, 40, 1);
                case "burn" -> p.setFireTicks(Math.max(p.getFireTicks(), 60));
                case "wither" -> Fx.effect(p, PotionEffectType.WITHER, 60, strong ? 1 : 0);
                case "freeze" -> { p.setFreezeTicks(Math.min(p.getMaxFreezeTicks() + 60, p.getFreezeTicks() + 80)); Fx.effect(p, PotionEffectType.SLOWNESS, 40, 2); }
                case "blind" -> Fx.effect(p, PotionEffectType.BLINDNESS, 40, 0);
                case "weakness" -> Fx.effect(p, PotionEffectType.WEAKNESS, 80, 0);
                case "knockback" -> p.setVelocity(p.getLocation().toVector().subtract(am.entity.getLocation().toVector()).setY(0).normalize().multiply(0.9).setY(0.4));
                case "lifesteal" -> { if (am.entity.isValid()) am.entity.setHealth(Math.min(am.maxHp, am.entity.getHealth() + dealt * 0.3)); }
                case "bleed" -> Fx.repeat(10, 4, i -> {
                    if (i == 0 || !p.isOnline() || p.isDead()) return;
                    Fx.GUARD = true;
                    try { p.damage(Math.max(0.5, am.atk * 0.08)); } finally { Fx.GUARD = false; }
                    Fx.dust(p.getLocation().add(0, 1, 0), Color.fromRGB(150, 0, 0), 1.2f, 6, 0.3);
                });
                default -> {}
            }
        }
    }

    public void playSound(ActiveMob am) {
        try { am.entity.getWorld().playSound(am.entity.getLocation(), am.def.sound(), 0.8f, am.def.boss() ? 0.7f : 1.1f); }
        catch (Exception ignored) {}
    }

    public int bossBarsCleanup() {
        int n = 0;
        for (ActiveMob am : active.values()) if (am.bar != null) { am.bar.removeAll(); n++; }
        return n;
    }
}
