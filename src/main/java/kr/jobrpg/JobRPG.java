package kr.jobrpg;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class JobRPG extends JavaPlugin {
    private static JobRPG inst;
    private final Map<UUID, PlayerData> data = new HashMap<>();
    private MobManager mobs;
    public NamespacedKey WEAPON_KEY, MENU_KEY;
    private boolean pvp;

    public static JobRPG get() { return inst; }
    public MobManager mobs() { return mobs; }
    public boolean pvp() { return pvp; }

    @Override
    public void onEnable() {
        inst = this;
        saveDefaultConfig();
        worldMap();
        pvp = getConfig().getBoolean("pvp", false);
        WEAPON_KEY = new NamespacedKey(this, "weapon");
        MENU_KEY = new NamespacedKey(this, "menu");
        new File(getDataFolder(), "players").mkdirs();
        mobs = new MobManager(this);
        mobs.load();
        mobs.start();
        Quests.load(mobs);

        getServer().getPluginManager().registerEvents(new Quests.Listen(), this);
        getServer().getPluginManager().registerEvents(new VillageBuilder.Protect(), this);
        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new InputListener(this), this);
        getServer().getPluginManager().registerEvents(new MobListener(this), this);
        getServer().getPluginManager().registerEvents(new Diag(this), this);
        getServer().getPluginManager().registerEvents(new Village.Listen(), this);
        getServer().getPluginManager().registerEvents(new Trainers.Listen(), this);
        getServer().getPluginManager().registerEvents(new Nav.Listen(), this);
        getServer().getPluginManager().registerEvents(new Menu.Listen(), this);
        getServer().getPluginManager().registerEvents(new Keys.Listen(this), this);
        getServer().getPluginManager().registerEvents(new Keys.Gui(), this);
        getServer().getPluginManager().registerEvents(new Status.Listen(), this);
        Wander.start(this);
        Sidebar.start(this);
        Mounts.start(this);
        getServer().getPluginManager().registerEvents(new Mounts.Listen(), this);
        getServer().getPluginManager().registerEvents(new Gui.Listen(this), this);
        getServer().getPluginManager().registerEvents(new BossRooms.Listen(), this);
        getServer().getPluginManager().registerEvents(new Dungeons.Listen(), this);
        getServer().getPluginManager().registerEvents(new Arena.Listen(), this);
        getServer().getPluginManager().registerEvents(new Market.Listen(), this);
        getServer().getPluginManager().registerEvents(new Titles.Listen(), this);
        getServer().getScheduler().runTaskTimer(this, () -> { for (Player p : Bukkit.getOnlinePlayers()) Titles.check(p); }, 60, 100);
        Market.load(this);
        getServer().getScheduler().runTaskTimer(this, Dungeons::tick, 40, 20);

        Commands cmd = new Commands(this);
        for (String c : new String[]{"메뉴", "직업", "전직", "스탯", "스킬", "길찾기", "상태창", "지갑", "송금", "키설정", "탈것", "파티", "결투", "거래소", "칭호", "rpg"}) {
            PluginCommand pc = getCommand(c);
            if (pc != null) { pc.setExecutor(cmd); pc.setTabCompleter(cmd); }
        }

        for (Player p : Bukkit.getOnlinePlayers()) { load(p); apply(p); Gui.giveMenuItem(p); }
        // HUD·재생·신앙심 (0.5초마다)
        getServer().getScheduler().runTaskTimer(this, this::hudTick, 20, 10);
        getServer().getScheduler().runTaskTimer(this, () -> { for (Player p : Bukkit.getOnlinePlayers()) render(p, data(p)); }, 25, 5);
        getServer().getScheduler().runTaskTimer(this, () -> { for (Player p : Bukkit.getOnlinePlayers()) save(p); }, 6000, 6000);
        // 처음 켤 때 스폰(시작 마을)에 NPC 2명 자동 배치
        getServer().getScheduler().runTaskLater(this, this::setupWorld, 40);
        getLogger().info("JobRPG 오픈월드 켜짐");
    }

    // ============================================================ 오픈월드 지도
    private WorldMap worldMap;

    public WorldMap worldMap() {
        if (worldMap == null) {
            try (java.io.InputStream in = getResource("worldmap.png")) {
                worldMap = new WorldMap(in);
            } catch (Exception e) {
                getLogger().severe("worldmap.png 를 읽지 못했습니다: " + e);
            }
        }
        return worldMap;
    }

    /** bukkit.yml 의 worlds.world.generator: JobRPG 로 지도 월드(이어진 땅)를 만듦 */
    @Override
    public org.bukkit.generator.ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return new MapGenerator(worldMap());
    }

    @Override
    public org.bukkit.generator.BiomeProvider getDefaultBiomeProvider(String worldName, String id) {
        return worldMap();
    }

    /** 오픈월드 (플러그인이 만든 이어진 땅 월드). 준비 전에는 null */
    private org.bukkit.World mapWorld;

    public org.bukkit.World mapWorld() { return mapWorld; }

    /** 오픈월드를 찾거나 새로 만들고, 처음이면 시작 마을·월드 경계·NPC 준비 */
    private void setupWorld() {
        NamespacedKey worldKey = new NamespacedKey(this, "openworld2");
        org.bukkit.World w = Bukkit.getWorld(worldKey);
        if (w == null) {
            getLogger().info("오픈월드를 만드는 중... (처음 한 번은 시간이 걸립니다)");
            org.bukkit.WorldCreator wc = org.bukkit.WorldCreator.ofKey(worldKey)
                    .generator(new MapGenerator(worldMap())).biomeProvider(worldMap())
                    .environment(org.bukkit.World.Environment.NORMAL);
            w = wc.createWorld();
        }
        if (w == null) { getLogger().severe("오픈월드를 만들지 못했습니다"); return; }
        mapWorld = w;
        NamespacedKey key = new NamespacedKey(this, "setup");
        if (!w.getPersistentDataContainer().has(key, org.bukkit.persistence.PersistentDataType.BYTE)) {
            getLogger().info("시작 마을을 짓는 중...");
            org.bukkit.Location[] npc = VillageBuilder.build(w);
            w.setSpawnLocation(0, MapGenerator.VILLAGE_Y + 1, 7);
            w.getWorldBorder().setCenter(0, 0);
            w.getWorldBorder().setSize(WorldMap.HALF * 2);
            Quests.spawnNpc(npc[0], "blacksmith");
            Quests.spawnNpc(npc[1], "merchant");
            w.getPersistentDataContainer().set(key, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            w.getPersistentDataContainer().set(new NamespacedKey(this, "setup2"), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            getLogger().info("시작 마을 (0,0) · 월드 크기 " + (WorldMap.HALF * 2) + "칸 · NPC 2명 준비 완료");
        }
        NamespacedKey key2 = new NamespacedKey(this, "setup2");
        if (!w.getPersistentDataContainer().has(key2, org.bukkit.persistence.PersistentDataType.BYTE)) {
            // 예전 마을(직업 스승·의뢰인) → 대장장이·상인으로 교체
            final org.bukkit.World fw = w;
            w.getChunkAt(0, -1).addPluginChunkTicket(this);
            w.getChunkAt(-1, -1).addPluginChunkTicket(this);
            Bukkit.getScheduler().runTaskLater(this, () -> {
                Quests.removeNpcNear(new org.bukkit.Location(fw, 0, MapGenerator.VILLAGE_Y + 1, -9), 20);
                org.bukkit.Location[] st = VillageBuilder.stands(fw);
                Quests.spawnNpc(st[0], "blacksmith");
                Quests.spawnNpc(st[1], "merchant");
                fw.getChunkAt(0, -1).removePluginChunkTicket(this);
                fw.getChunkAt(-1, -1).removePluginChunkTicket(this);
                fw.getPersistentDataContainer().set(key2, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                getLogger().info("마을 NPC 를 대장장이·상인으로 바꿨습니다");
            }, 40L);
        }
        NamespacedKey key4 = new NamespacedKey(this, "setup4");
        if (!w.getPersistentDataContainer().has(key4, org.bukkit.persistence.PersistentDataType.BYTE)
                && w.getPersistentDataContainer().has(new NamespacedKey(this, "setup3"), org.bukkit.persistence.PersistentDataType.BYTE)) {
            // NPC 를 리소스팩 모델로 바꿈 (마을 + 스승 캠프 다시 세우기)
            final org.bukkit.World fw = w;
            w.getChunkAt(0, -1).addPluginChunkTicket(this);
            w.getChunkAt(-1, -1).addPluginChunkTicket(this);
            Bukkit.getScheduler().runTaskLater(this, () -> {
                Quests.removeNpcNear(new org.bukkit.Location(fw, 0, MapGenerator.VILLAGE_Y + 1, -9), 20);
                org.bukkit.Location[] st = VillageBuilder.stands(fw);
                Quests.spawnNpc(st[0], "blacksmith");
                Quests.spawnNpc(st[1], "merchant");
                Trainers.buildAll(fw);
                fw.getChunkAt(0, -1).removePluginChunkTicket(this);
                fw.getChunkAt(-1, -1).removePluginChunkTicket(this);
                fw.getPersistentDataContainer().set(key4, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                getLogger().info("NPC 를 새 모델로 바꿨습니다");
            }, 80L);
        }
        NamespacedKey key5 = new NamespacedKey(this, "setup5");
        if (!w.getPersistentDataContainer().has(key5, org.bukkit.persistence.PersistentDataType.BYTE)) {
            final org.bukkit.World fw = w;
            Bukkit.getScheduler().runTaskLater(this, () -> {
                org.bukkit.Location[] sp = VillageBuilder.buildExtra(fw);
                for (int i = 0; i < sp.length; i++) {
                    Quests.removeNpcNear(sp[i], 1.5);
                    Quests.spawnNpc(sp[i], (String) VillageBuilder.EXTRA[i][0]);
                }
                VillageBuilder.stands(fw);   // 대장장이·상인 간판 새로 쓰기
                BossRooms.buildAll(fw);
                Arena.build(fw);
                Dungeons.buildAll(fw);
                fw.getPersistentDataContainer().set(key5, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                getLogger().info("새 마을 NPC·보스방·투기장·던전을 지었습니다");
            }, 120L);
        }
        NamespacedKey key3 = new NamespacedKey(this, "setup3");
        if (!w.getPersistentDataContainer().has(key3, org.bukkit.persistence.PersistentDataType.BYTE)) {
            final org.bukkit.World fw = w;
            Bukkit.getScheduler().runTaskLater(this, () -> {
                Trainers.buildAll(fw);
                fw.getPersistentDataContainer().set(key3, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                fw.getPersistentDataContainer().set(key4, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            }, 60L);
        }
        try { WorldMaps.init(this); } catch (Exception ex) { getLogger().warning("지도 아이템 준비 실패: " + ex); }
        getLogger().info("오픈월드 지도 월드 준비 완료: " + w.getName());
        for (Player p : Bukkit.getOnlinePlayers()) sendToMapWorld(p);
    }

    /** 오픈월드가 아닌 곳에 있으면 시작 마을로 보냄 */
    public void sendToMapWorld(Player p) {
        if (mapWorld == null || p.getWorld().equals(mapWorld)) return;
        p.teleport(mapWorld.getSpawnLocation().add(0.5, 0, 0.5));
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) save(p);
        if (mobs != null) { mobs.stop(); mobs.removeAll(); }
        Mounts.removeAll();
    }

    public void reload() {
        reloadConfig();
        pvp = getConfig().getBoolean("pvp", false);
        mobs.stop();
        mobs.removeAll();
        mobs.load();
        mobs.start();
        Quests.load(mobs);
    }

    // ============================================================ 데이터
    public PlayerData data(Player p) { return data.computeIfAbsent(p.getUniqueId(), PlayerData::new); }

    private File file(UUID u) { return new File(getDataFolder(), "players/" + u + ".yml"); }

    public void load(Player p) {
        PlayerData d = new PlayerData(p.getUniqueId());
        File f = file(p.getUniqueId());
        if (f.exists()) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            d.job = y.getString("job");
            if (Jobs.get(d.job) == null) d.job = null;
            d.level = Math.max(1, y.getInt("level", 1));
            d.xp = y.getDouble("xp");
            d.points = y.getInt("points");
            for (Stat s : Stat.values()) d.alloc[s.ordinal()] = y.getInt("stats." + s.name());
            d.faith = y.getDouble("faith");
            d.gold = y.getLong("gold");
            d.souls = y.getLong("souls");
            d.pvpWins = y.getInt("pvp-wins");
            d.pvpLosses = y.getInt("pvp-losses");
            d.kills = y.getInt("rec.kills"); d.bossKills = y.getInt("rec.boss"); d.dungeonClears = y.getInt("rec.dungeon");
            d.maxEnh = y.getInt("rec.enh"); d.marketSales = y.getInt("rec.market");
            d.titles.addAll(y.getStringList("titles")); d.title = y.getString("title");
            d.freeResetUsed = y.getBoolean("free-reset-used");
            d.mainStep = y.getInt("main.step");
            d.mainProg = y.getInt("main.prog");
            d.jobQuest = y.getString("job-quest.line");
            d.jobProg = y.getInt("job-quest.prog");
            d.keyMode = Math.max(0, Math.min(2, y.getInt("settings.keys", 0)));
            d.mounts.addAll(y.getStringList("mounts.owned"));
            d.starterGiven = y.getBoolean("starter-given", false);
            d.mount = y.getString("mounts.selected");
            List<String> bl = y.getStringList("settings.binds");
            if (bl.size() == 5) { for (int i = 0; i < 5; i++) d.binds[i] = Keys.TRIG.containsKey(bl.get(i)) ? bl.get(i) : "NONE"; }
            else Keys.preset(d, d.keyMode);
            d.showHud = y.getBoolean("settings.hud", true);
            d.showDamage = y.getBoolean("settings.damage", true);
            d.showSide = y.getBoolean("settings.sidebar", true);
            d.skills.addAll(y.getStringList("skills"));
            List<String> sl = y.getStringList("slots");
            for (int i = 0; i < 4 && i < sl.size(); i++) d.slots[i] = sl.get(i).isEmpty() ? null : sl.get(i);
            org.bukkit.configuration.ConfigurationSection qs = y.getConfigurationSection("quests");
            if (qs != null) for (String k : qs.getKeys(false)) d.quests.put(k, qs.getInt(k));
            org.bukkit.configuration.ConfigurationSection qd = y.getConfigurationSection("quests-done");
            if (qd != null) for (String k : qd.getKeys(false)) d.questsDone.put(k, qd.getInt(k));
        }
        data.put(p.getUniqueId(), d);
    }

    public void save(Player p) {
        PlayerData d = data.get(p.getUniqueId());
        if (d == null) return;
        YamlConfiguration y = new YamlConfiguration();
        y.set("name", p.getName());
        y.set("job", d.job);
        y.set("level", d.level);
        y.set("xp", d.xp);
        y.set("points", d.points);
        for (Stat s : Stat.values()) y.set("stats." + s.name(), d.alloc[s.ordinal()]);
        y.set("faith", d.faith);
        y.set("gold", d.gold);
        y.set("souls", d.souls);
        y.set("pvp-wins", d.pvpWins);
        y.set("pvp-losses", d.pvpLosses);
        y.set("rec.kills", d.kills); y.set("rec.boss", d.bossKills); y.set("rec.dungeon", d.dungeonClears);
        y.set("rec.enh", d.maxEnh); y.set("rec.market", d.marketSales);
        y.set("titles", new ArrayList<>(d.titles)); y.set("title", d.title);
        y.set("free-reset-used", d.freeResetUsed);
        y.set("main.step", d.mainStep);
        y.set("main.prog", d.mainProg);
        y.set("job-quest.line", d.jobQuest);
        y.set("job-quest.prog", d.jobProg);
        y.set("settings.keys", d.keyMode);
        y.set("settings.binds", java.util.Arrays.asList(d.binds));
        y.set("mounts.owned", new ArrayList<>(d.mounts));
        y.set("starter-given", d.starterGiven);
        y.set("mounts.selected", d.mount);
        y.set("settings.hud", d.showHud);
        y.set("settings.damage", d.showDamage);
        y.set("settings.sidebar", d.showSide);
        y.set("skills", new ArrayList<>(d.skills));
        List<String> sl = new ArrayList<>();
        for (String s : d.slots) sl.add(s == null ? "" : s);
        y.set("slots", sl);
        for (Map.Entry<String, Integer> en : d.quests.entrySet()) y.set("quests." + en.getKey(), en.getValue());
        for (Map.Entry<String, Integer> en : d.questsDone.entrySet()) y.set("quests-done." + en.getKey(), en.getValue());
        try { y.save(file(p.getUniqueId())); } catch (IOException e) { getLogger().warning("저장 실패: " + p.getName()); }
    }

    public void unload(Player p) { save(p); data.remove(p.getUniqueId()); }

    // ============================================================ 스탯
    public static double baseStat(Stat s) {
        return switch (s) {
            case HP -> 20;
            case REGEN -> 0.3;
            case MP -> 50;
            default -> 0;
        };
    }

    public double stat(PlayerData d, Stat s) {
        double v = baseStat(s) + d.alloc[s.ordinal()] * s.perPoint;
        for (Jobs.JobDef j : Jobs.chain(d.job)) v += j.bonus(s);
        String line = Jobs.line(d);
        int tier = Jobs.tier(d);
        Jobs.JobDef jd = Jobs.get(d.job);
        switch (s) {
            case MP -> v += d.level * 2 + (jd != null && jd.type() == DmgType.MAGIC ? 30 * tier : 10 * tier);
            case DEF -> v += d.level * 0.5 + tier * switch (line == null ? "" : line) {
                case "tank" -> 14; case "warrior" -> 9; case "lancer" -> 6; case "vampire", "prayer" -> 4; default -> 2; };
            case MR -> v += d.level * 0.4 + tier * switch (line == null ? "" : line) {
                case "tank", "cleric", "prayer" -> 10; case "mage", "vampire" -> 6; case "warrior" -> 5; default -> 2; };
            default -> {}
        }
        if (s == Stat.SPEED) v = Math.min(80, v);
        return v;
    }

    /** 장비 포함 최종 스탯 */
    public double stat(Player p, Stat s) {
        PlayerData d = data(p);
        long tick = p.getWorld().getFullTime();
        if (d.equip == null || d.equipTick != tick) { d.equip = Items.equipBonus(p); d.equipTick = tick; }
        double v = stat(d, s) + d.equip[s.ordinal()];
        return s == Stat.SPEED ? Math.min(80, v) : v;
    }

    /** 스탯을 실제 능력치(최대체력·이동속도·사거리)에 반영 */
    public void apply(Player p) {
        PlayerData d = data(p);
        setBase(p, Attribute.MAX_HEALTH, stat(p, Stat.HP));
        setBase(p, Attribute.MOVEMENT_SPEED, 0.1 * (1 + stat(p, Stat.SPEED) / 100.0) * (Village.buff(d, "speed") ? 1.2 : 1.0));
        setBase(p, Attribute.ENTITY_INTERACTION_RANGE, "lancer".equals(Jobs.line(d)) ? 4.0 : 3.0);
        p.setHealthScaled(true);
        p.setHealthScale(20);
        AttributeInstance mh = p.getAttribute(Attribute.MAX_HEALTH);
        if (mh != null && p.getHealth() > mh.getValue()) p.setHealth(mh.getValue());
    }

    private static void setBase(Player p, Attribute a, double v) {
        AttributeInstance i = p.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    // ============================================================ 경험치
    public void giveXp(Player p, double amount) {
        PlayerData d = data(p);
        if (d.level >= Jobs.MAX_LEVEL) return;
        if (Village.buff(d, "exp")) amount *= 1.25;
        amount *= Titles.xpMult(d);
        d.xp += amount;
        Fx.bar(p, "&b+" + C.num(amount) + " EXP");
        boolean up = false;
        while (d.level < Jobs.MAX_LEVEL && d.xp >= PlayerData.xpNeed(d.level)) {
            d.xp -= PlayerData.xpNeed(d.level);
            d.level++;
            d.points += 3;
            up = true;
        }
        if (d.level >= Jobs.MAX_LEVEL) d.xp = 0;
        if (up) {
            apply(p);
            SkillBook.checkAuto(p);
            p.setHealth(Fx.maxHp(p));
            p.showTitle(Title.title(C.t("&6&lLEVEL UP!"), C.t("&eLv." + d.level + " &7· 스탯 포인트 +3 (/스탯)"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(500))));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
            Fx.particle(p.getLocation().add(0, 1, 0), Particle.TOTEM_OF_UNDYING, 30, 0.5, 0.2);
            int t = Jobs.tier(d);
            if ((t == 1 && d.level >= Jobs.TIER2_LEVEL) || (t == 2 && d.level >= Jobs.TIER3_LEVEL))
                p.sendMessage(C.t("&6[전직] &e" + Jobs.tierName(t + 1) + " 전직이 가능합니다! &f/전직"));
            if (t == 0) p.sendMessage(C.t("&6[직업] &e아직 직업이 없습니다. &f/직업 &e으로 선택하세요"));
        }
    }

    // ============================================================ 직업 무기
    public boolean isJobWeapon(Player p, ItemStack it) { return Items.canUse(p, it); }

    /** 처음 직업을 고르면 주는 기본 무기 (일반 등급) */
    public void giveWeapon(Player p) {
        PlayerData d = data(p);
        Items.WType t = Items.WType.ofLine(Jobs.line(d));
        if (t == null) return;
        p.getInventory().addItem(Items.weapon(t, 0, Math.max(1, d.level))).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
        if (t == Items.WType.BOW || t == Items.WType.SHORTBOW) p.getInventory().addItem(new ItemStack(Material.ARROW));
        if (t == Items.WType.AXE && p.getInventory().getItemInOffHand().getType() == Material.AIR)
            p.getInventory().setItemInOffHand(new ItemStack(Material.SHIELD));
    }

    public void setJob(Player p, String jobId) {
        PlayerData d = data(p);
        boolean first = d.job == null;
        d.job = jobId;
        d.cooldowns.clear();
        apply(p);
        p.setHealth(Fx.maxHp(p));
        Jobs.JobDef j = Jobs.get(jobId);
        if (first) {
            boolean has = false;
            for (ItemStack it : p.getInventory().getContents()) if (Items.canUse(p, it)) { has = true; break; }
            if (!has) giveWeapon(p);
            Mounts.unlock(p, Mounts.Type.BROWN);
        }
        p.showTitle(Title.title(C.t("&6&l" + j.name()), C.t("&e" + Jobs.tierName(j.tier()) + (first ? " 직업 선택" : " 전직 완료")),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2500), Duration.ofMillis(600))));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        Fx.particle(p.getLocation().add(0, 1, 0), Particle.END_ROD, 60, 0.8, 0.1);
        SkillBook.cleanup(d);
        SkillBook.checkAuto(p);
        int nextLv = j.tier() == 2 ? 40 : j.tier() == 3 ? 70 : 0;
        Skills.Skill s = Skills.get(jobId);
        if (s != null && nextLv > 0 && !d.skills.contains(jobId))
            p.sendMessage(C.t("&7" + j.name() + " 스킬 &f" + s.name() + " &7은(는) Lv." + nextLv + "에 배웁니다"));
        if (!first) Bukkit.broadcast(C.t("&6[전직] &f" + p.getName() + " &7님이 &e" + j.name() + " &7(으)로 전직했습니다!"));
    }

    // ============================================================ HUD
    private void hudTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data(p);
            if (p.isDead()) continue;
            // 체력재생 (0.5초마다 절반)
            // 장비가 바뀌면 최대체력·이동속도 다시 반영
            double[] eq = Items.equipBonus(p);
            int sig = java.util.Arrays.hashCode(eq);
            if (sig != d.equipSig) { d.equipSig = sig; d.equip = eq; d.equipTick = p.getWorld().getFullTime(); apply(p); }
            boolean sb = Village.buff(d, "speed");
            if (sb != d.speedBuffOn) { d.speedBuffOn = sb; apply(p); }
            // 레벨이 모자라는 갑옷은 벗김
            ItemStack[] arm = p.getInventory().getArmorContents();
            boolean changed = false;
            for (int ai = 0; ai < arm.length; ai++) {
                ItemStack a = arm[ai];
                if (a != null && Items.isGear(a) && !Items.isWeapon(a) && !Items.levelOk(p, a)) {
                    p.getInventory().addItem(a).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
                    arm[ai] = null; changed = true;
                    Fx.bar(p, "&c이 갑옷은 Lv." + Items.reqLevel(a) + " 부터 입을 수 있어요");
                }
            }
            if (changed) p.getInventory().setArmorContents(arm);
            double maxMp = stat(p, Stat.MP);
            d.mana = Math.min(maxMp, d.mana + (2 + maxMp * 0.02) * 0.5);
            double regen = stat(p, Stat.REGEN) * 0.5;
            if (p.getHealth() < Fx.maxHp(p)) p.setHealth(Math.min(Fx.maxHp(p), p.getHealth() + regen));
            // 기도술사 신앙심
            if ("prayer".equals(Jobs.line(d))) {
                double gain = 1.0;
                double dx = p.getLocation().getX() - d.lastX, dz = p.getLocation().getZ() - d.lastZ;
                boolean still = dx * dx + dz * dz < 0.01;
                if (p.isSneaking() && still && !d.channeling) {
                    gain = 9;
                    Fx.dust(p.getLocation().add(0, 2.2, 0), Color.fromRGB(255, 240, 180), 1f, 3, 0.25);
                }
                d.faith = Math.min(100, d.faith + gain);
            }
            // 지역이 바뀌면 알림
            MobManager.RegionDef reg = mobs.regionAt(p.getLocation());
            boolean safe = p.getWorld().getEnvironment() == org.bukkit.World.Environment.NORMAL
                    && p.getLocation().distanceSquared(p.getWorld().getSpawnLocation()) < (VillageBuilder.RADIUS + 2) * (VillageBuilder.RADIUS + 2);
            String regKey = safe ? "village" : reg == null ? "" : reg.id();
            if (!regKey.equals(d.lastRegion)) {
                if (d.lastRegion != null) p.showTitle(Title.title(C.t(""),
                        C.t(safe ? "&e시작 마을 &7(안전지대)" : reg == null ? "" : reg.name() + " &7Lv." + reg.min() + "~" + reg.max()),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1500), Duration.ofMillis(400))));
                d.lastRegion = regKey;
            }
            Nav.tick(p, d);
            d.lastX = p.getLocation().getX();
            d.lastZ = p.getLocation().getZ();
            render(p, d);
        }
    }

    /** 체력·마나 바와 경험치 바를 그림 (0.25초마다) */
    public void render(Player p, PlayerData d) {
        if (p.isDead()) return;
        int need = (int) PlayerData.xpNeed(d.level);
        p.setLevel(d.level);
        p.setExp((float) Math.max(0, Math.min(0.999, d.level >= Jobs.MAX_LEVEL ? 0.999 : d.xp / need)));
        if (!d.showHud || d.channeling || d.homing) return;
        String line;
        if (d.hudMsg != null && d.hudMuteUntil > Fx.now()) line = d.hudMsg;
        else {
            StringBuilder sb = new StringBuilder();
            Jobs.JobDef j = Jobs.get(d.job);
            if (j != null) {
                if ("prayer".equals(j.line())) sb.append("&e+").append((int) d.faith).append(" ");
                for (int i = 0; i < 4; i++) {
                    if (d.slots[i] == null) continue;
                    long left = d.cooldowns.getOrDefault(d.slots[i], 0L) - Fx.now();
                    Skills.Skill sk = Skills.get(d.slots[i]);
                    boolean noMana = sk != null && d.mana < Skills.manaCost(sk);
                    sb.append("&8[&f").append(Keys.shortLabel(p, d, i)).append("&8]").append(left > 0 ? "&c" + (left / 1000 + 1) + "s" : noMana ? "&9MP" : "&aOK").append(" ");
                }
            } else sb.append("&7/job");
            if (d.points > 0) sb.append("&6*").append(d.points);
            line = sb.toString().trim();
            String nav = Nav.hudText(p, d);
            if (nav != null) line = nav + "  " + line;
        }
        Hud.send(p, d, line);
    }
}
