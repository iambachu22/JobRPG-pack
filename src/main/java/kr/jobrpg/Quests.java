package kr.jobrpg;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * NPC 퀘스트.
 * - 직업 스승(master): 스킬을 주는 퀘스트 (스승의 시험 Lv.15, 전설의 시련 Lv.60 2단계)
 * - 의뢰인(board): 지역 소탕·보스 토벌 반복 퀘스트 (경험치·강화석)
 * NPC 는 관리자가 /rpg npc 스승 | 의뢰인 으로 원하는 자리에 세웁니다.
 */
public final class Quests {
    private Quests() {}

    public record Quest(String id, String npc, String line, String name, String desc, int minLevel, int minTier,
                        String requires, int target, int minMobLevel, boolean boss, String region,
                        String skill, double xp, int stoneTier, int stoneCount, boolean repeatable) {}

    public static final Map<String, Quest> ALL = new LinkedHashMap<>();
    public static final int MAX_ACTIVE = 5;

    private static NamespacedKey npcKey() { return new NamespacedKey(JobRPG.get(), "npc"); }

    /** 설정(지역)을 읽은 뒤 호출 */
    public static void load(MobManager mm) {
        ALL.clear();
        for (MobManager.RegionDef r : mm.regions.values()) {
            String nm = C.strip(r.name());
            add(new Quest("hunt_" + r.id(), "board", null, nm + " 소탕", nm + "에서 몬스터 25마리 처치",
                    Math.max(1, r.min() - 3), 0, null, 25, 0, false, r.id(), null, 30 + r.min() * 15, r.min() >= 20 ? 2 : 1, r.min() >= 20 ? 1 : 2, true));
            MobManager.MobDef boss = r.boss() == null ? null : mm.mobs.get(r.boss());
            if (boss != null)
                add(new Quest("boss_" + r.id(), "board", null, C.strip(boss.name()) + " 토벌", nm + "의 보스 " + C.strip(boss.name()) + " 처치",
                        r.max(), 0, null, 1, 0, true, r.id(), null, 200 + r.max() * 40, r.max() >= 50 ? 3 : 2, 1, true));
        }
    }

    private static void add(Quest q) { ALL.put(q.id(), q); }

    public static List<Quest> forNpc(String npc, PlayerData d) {
        List<Quest> out = new ArrayList<>();
        String line = Jobs.line(d);
        for (Quest q : ALL.values()) {
            if (!q.npc().equals(npc)) continue;
            if (q.line() != null && !q.line().equals(line)) continue;
            out.add(q);
        }
        return out;
    }

    public enum State { LOCKED, AVAILABLE, ACTIVE, READY, DONE }

    public static State state(PlayerData d, Quest q) {
        if (d.quests.containsKey(q.id())) return d.quests.get(q.id()) >= q.target() ? State.READY : State.ACTIVE;
        if (!q.repeatable() && d.questsDone.containsKey(q.id())) return State.DONE;
        if (d.level < q.minLevel() || Jobs.tier(d) < q.minTier()) return State.LOCKED;
        if (q.requires() != null && !d.questsDone.containsKey(q.requires())) return State.LOCKED;
        return State.AVAILABLE;
    }

    public static String lockReason(PlayerData d, Quest q) {
        if (d.level < q.minLevel()) return "Lv." + q.minLevel() + " 이상";
        if (Jobs.tier(d) < q.minTier()) return Jobs.tierName(q.minTier()) + " 전직 필요";
        if (q.requires() != null && !d.questsDone.containsKey(q.requires())) return "이전 퀘스트 먼저: " + ALL.get(q.requires()).name();
        return "";
    }

    public static String reward(Quest q) {
        StringBuilder b = new StringBuilder("&b경험치 " + C.num(q.xp()));
        if (q.stoneCount() > 0) b.append(" &7· ").append(Items.STONE_NAME[q.stoneTier()]).append(" ").append(q.stoneCount()).append("개");
        if (q.skill() != null) { Skills.Skill s = Skills.get(q.skill()); if (s != null) b.append(" &7· &d스킬 ").append(s.name()); }
        return b.toString();
    }

    public static ItemStack icon(PlayerData d, Quest q) {
        State st = state(d, q);
        List<String> l = new ArrayList<>();
        l.add("&7" + q.desc());
        l.add("");
        l.add("&f보상: " + reward(q));
        if (q.repeatable()) l.add("&8반복 가능 · 완료 " + d.questsDone.getOrDefault(q.id(), 0) + "회");
        l.add("");
        Material m;
        switch (st) {
            case LOCKED -> { m = Material.GRAY_DYE; l.add("&c잠김: " + lockReason(d, q)); }
            case AVAILABLE -> { m = Material.WRITABLE_BOOK; l.add("&e클릭해서 수락"); }
            case ACTIVE -> { m = Material.BOOK; l.add("&f진행: &e" + d.quests.get(q.id()) + " / " + q.target()); l.add("&c우클릭: 퀘스트 포기"); }
            case READY -> { m = Material.ENCHANTED_BOOK; l.add("&a&l목표 달성! 클릭해서 보상 받기"); }
            default -> { m = Material.LIME_DYE; l.add("&a완료한 퀘스트"); }
        }
        return C.item(m, (st == State.READY ? "&a" : st == State.LOCKED || st == State.DONE ? "&7" : "&e") + q.name(), l);
    }

    /** 퀘스트 창에서 클릭 */
    public static void click(Player p, String questId, boolean shift, boolean atNpc) {
        PlayerData d = JobRPG.get().data(p);
        Quest q = ALL.get(questId);
        if (q == null) return;
        switch (state(d, q)) {
            case AVAILABLE -> {
                if (!atNpc) { Fx.bar(p, "&7퀘스트는 NPC에게 받을 수 있어요"); return; }
                if (d.quests.size() >= MAX_ACTIVE) { Fx.bar(p, "&c퀘스트는 동시에 " + MAX_ACTIVE + "개까지 받을 수 있어요"); return; }
                d.quests.put(q.id(), 0);
                p.sendMessage(C.t("&6[퀘스트 수락] &f" + q.name() + " &7- " + q.desc()));
                p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
            }
            case ACTIVE -> {
                if (shift) { d.quests.remove(q.id()); p.sendMessage(C.t("&7[퀘스트 포기] " + q.name() + " &8(언제든 다시 받을 수 있어요)")); p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.6f); }
                else Fx.bar(p, "&7진행 중: " + d.quests.get(q.id()) + " / " + q.target());
            }
            case READY -> {
                if (!atNpc) { Fx.bar(p, "&e퀘스트를 준 NPC에게 가서 보고하세요"); return; }
                complete(p, q);
            }
            default -> {}
        }
    }

    private static void complete(Player p, Quest q) {
        PlayerData d = JobRPG.get().data(p);
        d.quests.remove(q.id());
        d.questsDone.merge(q.id(), 1, Integer::sum);
        p.sendMessage(C.t("&a&l[퀘스트 완료] &f" + q.name() + " &7보상: " + reward(q)));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
        if (q.stoneCount() > 0)
            p.getInventory().addItem(Items.stone(q.stoneTier(), q.stoneCount())).values().forEach(it -> p.getWorld().dropItem(p.getLocation(), it));
        JobRPG.get().giveXp(p, q.xp());
        if (q.skill() != null) SkillBook.learn(p, q.skill());
    }

    /** 커스텀 몹을 잡으면 진행도 올림 */
    public static void onKill(Player p, ActiveMob am) {
        PlayerData d = JobRPG.get().data(p);
        for (Map.Entry<String, Integer> en : d.quests.entrySet()) {
            Quest q = ALL.get(en.getKey());
            if (q == null || en.getValue() >= q.target()) continue;
            if (am.level < q.minMobLevel()) continue;
            if (q.boss() && !am.def.boss()) continue;
            if (q.region() != null && !q.region().equals(am.regionId)) continue;
            int v = en.getValue() + 1;
            en.setValue(v);
            if (v >= q.target()) {
                p.sendMessage(C.t("&a[퀘스트] &f" + q.name() + " &a목표 달성! &7NPC에게 보고하세요"));
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.7f);
            } else if (v % 5 == 0 || q.target() <= 5) {
                Fx.bar(p, "&e" + q.name() + " &f" + v + " / " + q.target());
            }
        }
    }

    // ============================================================ NPC
    public static String npcName(String type) {
        return switch (type) {
            case "blacksmith" -> "&6&l대장장이 브론 &7[강화·장비·메인 퀘스트]";
            case "merchant" -> "&b&l상인 롤프 &7[상점·반복 의뢰]";
            case "board" -> "&8반복 의뢰 (서브 퀘스트)";
            case "elder" -> "&e&l촌장 할란 &7[메인 퀘스트]";
            case "dungeon" -> "&c&l던전 문지기 &7[던전]";
            case "arena" -> "&4&l투기장 관리인 &7[PvP]";
            case "gambler" -> "&6&l도박사 &7[장비 상자]";
            case "alchemist" -> "&b&l연금술사 &7[물약·주문서]";
            case "guard" -> "&7경비병";
            default -> "&7NPC";
        };
    }

    public static void spawnNpc(Location l, String type) {
        Villager npc = l.getWorld().spawn(l, Villager.class, v -> {
            v.getPersistentDataContainer().set(npcKey(), PersistentDataType.STRING, type);
            v.setProfession(type.equals("blacksmith") ? Villager.Profession.WEAPONSMITH : Villager.Profession.CARTOGRAPHER);
            v.setRotation(l.getYaw(), 0);
            v.setAI(false);
            v.setInvulnerable(true);
            v.setSilent(true);
            v.setPersistent(true);
            v.setRemoveWhenFarAway(false);
            v.customName(C.t(npcName(type)));
            v.setCustomNameVisible(true);
        });
        dress(npc, type, npcName(type).replace(" &7[", "\n&7["));
    }

    /** NPC 를 리소스팩 모델로 꾸밈: 바탕 주민은 투명, 그 자리에 모델 + 이름표 */
    public static void dress(org.bukkit.entity.LivingEntity base, String model, String name) {
        base.setInvisible(true);
        base.setCustomNameVisible(false);
        Location l = base.getLocation();
        float yaw = l.getYaw();
        float sc = 1.15f;
        Location dl = l.clone();
        dl.setYaw(yaw + 180);
        dl.setPitch(0);
        l.getWorld().spawn(dl, org.bukkit.entity.ItemDisplay.class, d -> {
            ItemStack it = new ItemStack(Material.PAPER);
            var m = it.getItemMeta();
            m.setItemModel(NamespacedKey.fromString("jobrpg:npc/" + model));
            it.setItemMeta(m);
            d.setItemStack(it);
            d.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(0, 0.5f * sc, 0), new org.joml.Quaternionf(),
                    new org.joml.Vector3f(sc, sc, sc), new org.joml.Quaternionf()));
            d.setPersistent(true);
            d.getPersistentDataContainer().set(npcKey(), PersistentDataType.STRING, "part");
        });
        l.getWorld().spawn(l.clone().add(0, 2.15, 0), org.bukkit.entity.TextDisplay.class, t -> {
            t.text(C.t(name));
            t.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setBackgroundColor(org.bukkit.Color.fromARGB(90, 0, 0, 0));
            t.setPersistent(true);
            t.getPersistentDataContainer().set(npcKey(), PersistentDataType.STRING, "part");
        });
    }

    public static String npcType(Entity e) {
        return e == null ? null : e.getPersistentDataContainer().get(npcKey(), PersistentDataType.STRING);
    }

    public static int removeNpcNear(Location l, double r) {
        int n = 0;
        for (Entity e : l.getWorld().getNearbyEntities(l, r, r, r)) if (npcType(e) != null) { e.remove(); n++; }
        return n;
    }

    public static class Listen implements Listener {
        @EventHandler(priority = EventPriority.HIGH)
        public void onInteract(PlayerInteractEntityEvent e) {
            String type = npcType(e.getRightClicked());
            if (type == null) return;
            e.setCancelled(true);
            if (type.startsWith("trainer:")) { Trainers.open(e.getPlayer(), type.substring(8)); return; }
            if (type.equals("wander")) { Village.openWander(e.getPlayer()); return; }
            switch (type) {
                case "dungeon" -> { Dungeons.open(e.getPlayer()); return; }
                case "arena" -> { Arena.open(e.getPlayer()); return; }
                case "gambler" -> { Village.openGamblePublic(e.getPlayer()); return; }
                case "alchemist" -> { Village.openAlchemyPublic(e.getPlayer()); return; }
                case "guard" -> {
                    String[] tips = {"마을 안으로는 몬스터가 못 들어와요.", "보스방 열쇠는 그 지역 몬스터가 가끔 떨어뜨려요.", "던전 열쇠는 상인이나 떠돌이 상인에게서 살 수 있어요.",
                            "/파티 초대 닉네임 으로 친구와 함께 다니세요.", "/길찾기 로 보스방과 사냥터를 찾을 수 있어요."};
                    e.getPlayer().sendMessage(C.t("&7[경비병] &f" + tips[java.util.concurrent.ThreadLocalRandom.current().nextInt(tips.length)]));
                    return;
                }
                default -> {}
            }
            String t = type.equals("master") ? "blacksmith" : type.equals("board") ? "merchant" : type;
            Village.open(e.getPlayer(), t);
        }

        /** 예전 NPC(직업 스승·의뢰인)가 다시 불러와지면 지움 */
        @EventHandler
        public void onLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
            for (Entity en : e.getEntities()) {
                String t = npcType(en);
                if ("master".equals(t) || "board".equals(t)) en.remove();
                else if ("part".equals(t) && Wander.here() == null && Math.abs(en.getLocation().getX() - 0.5) < 2 && Math.abs(en.getLocation().getZ() - 13.5) < 2) en.remove();
                else Wander.cleanup(en);
            }
        }

        @EventHandler(ignoreCancelled = true)
        public void onDamage(EntityDamageEvent e) {
            if (npcType(e.getEntity()) != null) e.setCancelled(true);
        }
    }
}
