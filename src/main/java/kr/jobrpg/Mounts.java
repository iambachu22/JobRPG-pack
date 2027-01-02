package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Horse;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 탈것: 모으고, 골라서, 키(기본: 웅크리기 두 번) 또는 /탈것 으로 부르기.
 * 내리면 사라짐. 다른 사람은 탈 수 없음. 다치지 않음.
 */
public class Mounts implements InventoryHolder {

    public enum Type {
        BROWN("갈색 말", EntityType.HORSE, Horse.Color.CHESTNUT, null, 0.27, 0.75, 0, 0, Material.LEATHER_HORSE_ARMOR, "처음 직업을 얻으면 받아요"),
        BLACK("흑마", EntityType.HORSE, Horse.Color.BLACK, null, 0.31, 0.85, 2500, 0, Material.IRON_HORSE_ARMOR, "상인에게서 구매"),
        WHITE("백마", EntityType.HORSE, Horse.Color.WHITE, null, 0.33, 0.9, 7000, 0, Material.GOLDEN_HORSE_ARMOR, "상인에게서 구매"),
        SKELETON("해골마", EntityType.SKELETON_HORSE, null, null, 0.35, 0.95, 9000, 8, Material.BONE, "영혼석 + 골드"),
        FROST_WOLF("서리 늑대", EntityType.HORSE, Horse.Color.WHITE, "frost_wolf", 0.38, 1.05, 12000, 20, Material.PACKED_ICE, "영혼석 + 골드 · 리소스팩 모델"),
        FLAME_LION("화염 사자", EntityType.HORSE, Horse.Color.CHESTNUT, "flame_lion", 0.41, 1.15, 25000, 40, Material.BLAZE_POWDER, "영혼석 + 골드 · 리소스팩 모델");

        public final String name;
        public final EntityType base;
        public final Horse.Color color;
        public final String model;
        public final double speed, jump;
        public final int gold, souls;
        public final Material icon;
        public final String how;

        Type(String name, EntityType base, Horse.Color color, String model, double speed, double jump, int gold, int souls, Material icon, String how) {
            this.name = name; this.base = base; this.color = color; this.model = model; this.speed = speed; this.jump = jump;
            this.gold = gold; this.souls = souls; this.icon = icon; this.how = how;
        }
    }

    private static NamespacedKey key() { return new NamespacedKey(JobRPG.get(), "mount"); }

    /** 탄 사람 → 탈것, 모델 */
    private static final Map<UUID, Entity> ACTIVE = new HashMap<>();
    private static final Map<UUID, ItemDisplay> MODEL = new HashMap<>();

    public static void start(JobRPG pl) {
        // 모델 방향을 탈것 방향에 맞춤
        Bukkit.getScheduler().runTaskTimer(pl, () -> {
            for (Map.Entry<UUID, ItemDisplay> en : MODEL.entrySet()) {
                Entity m = ACTIVE.get(en.getKey());
                ItemDisplay d = en.getValue();
                if (m == null || !m.isValid() || !d.isValid()) continue;
                d.setRotation(m.getLocation().getYaw() + 180, 0);
            }
        }, 1, 1);
    }

    public static void unlock(Player p, Type t) {
        PlayerData d = JobRPG.get().data(p);
        if (d.mounts.add(t.name())) {
            if (d.mount == null) d.mount = t.name();
            p.sendMessage(C.t("&6[탈것] &f" + t.name + " &7을(를) 얻었어요! &8(키 설정의 탈것 키 · /탈것)"));
            p.playSound(p.getLocation(), Sound.ENTITY_HORSE_AMBIENT, 1f, 1.2f);
        }
    }

    /** 타고 있으면 내리고, 아니면 고른 탈것 부르기 */
    public static void toggle(Player p) {
        if (ACTIVE.containsKey(p.getUniqueId())) { dismiss(p); return; }
        PlayerData d = JobRPG.get().data(p);
        if (d.mounts.isEmpty()) { Fx.bar(p, "&7탈것이 없어요 &8(직업을 얻거나 상인에게서 구매)"); return; }
        Type t;
        try { t = Type.valueOf(d.mount); } catch (Exception ex) { t = Type.valueOf(d.mounts.iterator().next()); }
        summon(p, t);
    }

    public static void summon(Player p, Type t) {
        PlayerData d = JobRPG.get().data(p);
        long now = System.currentTimeMillis();
        if (now - d.mountAt < 2000) { Fx.bar(p, "&7잠시 뒤에 다시 부를 수 있어요"); return; }
        if (p.isInsideVehicle()) { Fx.bar(p, "&7이미 무언가를 타고 있어요"); return; }
        if (now - d.hurtAt < 3000) { Fx.bar(p, "&c싸우는 중에는 부를 수 없어요"); return; }
        d.mountAt = now;
        dismiss(p);
        Location l = p.getLocation();
        Entity e = l.getWorld().spawnEntity(l, t.base);
        if (!(e instanceof AbstractHorse h)) { e.remove(); return; }
        h.setTamed(true);
        h.setOwner(p);
        h.setAdult();
        h.setAgeLock(true);
        h.setInvulnerable(true);
        h.setPersistent(false);
        h.setRemoveWhenFarAway(false);
        h.getInventory().setSaddle(new ItemStack(Material.SADDLE));
        if (h instanceof Horse hh && t.color != null) { hh.setColor(t.color); hh.setStyle(Horse.Style.NONE); }
        attr(h, Attribute.MOVEMENT_SPEED, t.speed);
        attr(h, Attribute.JUMP_STRENGTH, t.jump);
        attr(h, Attribute.MAX_HEALTH, 40);
        h.customName(C.t("&7" + p.getName() + "의 &f" + t.name));
        h.setCustomNameVisible(false);
        h.getPersistentDataContainer().set(key(), PersistentDataType.STRING, p.getUniqueId().toString());
        h.addPassenger(p);
        ACTIVE.put(p.getUniqueId(), h);
        if (t.model != null) {
            h.setInvisible(true);
            float sc = 1.5f;
            ItemDisplay disp = l.getWorld().spawn(l, ItemDisplay.class, dd -> {
                ItemStack it = new ItemStack(Material.PAPER);
                var m = it.getItemMeta();
                m.setItemModel(NamespacedKey.fromString("jobrpg:mount/" + t.model));
                it.setItemMeta(m);
                dd.setItemStack(it);
                dd.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                dd.setBillboard(Display.Billboard.FIXED);
                dd.setTransformation(new Transformation(new Vector3f(0, 0.5f * sc - 1.05f, 0.1f), new Quaternionf(), new Vector3f(sc, sc, sc), new Quaternionf()));
                dd.setPersistent(false);
                dd.setTeleportDuration(1);
                dd.getPersistentDataContainer().set(key(), PersistentDataType.STRING, "model");
            });
            h.addPassenger(disp);
            MODEL.put(p.getUniqueId(), disp);
        }
        Fx.particle(l.clone().add(0, 1, 0), Particle.CLOUD, 20, 0.6, 0.05);
        p.playSound(l, Sound.ENTITY_HORSE_SADDLE, 1f, 1f);
        Fx.bar(p, "&6" + t.name + " &7소환 &8(내리면 사라져요)");
    }

    public static void dismiss(Player p) {
        Entity m = ACTIVE.remove(p.getUniqueId());
        ItemDisplay d = MODEL.remove(p.getUniqueId());
        if (d != null && d.isValid()) d.remove();
        if (m != null && m.isValid()) {
            Fx.particle(m.getLocation().add(0, 1, 0), Particle.CLOUD, 15, 0.5, 0.05);
            m.eject();
            m.remove();
        }
    }

    public static void removeAll() {
        for (UUID u : new ArrayList<>(ACTIVE.keySet())) { Player p = Bukkit.getPlayer(u); if (p != null) dismiss(p); }
        ACTIVE.clear(); MODEL.clear();
    }

    private static void attr(org.bukkit.entity.LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    private static boolean isMount(Entity e) { return e.getPersistentDataContainer().has(key(), PersistentDataType.STRING); }

    // ============================================================ 창: 내 탈것 / 상점
    private final boolean shop;
    private final Map<Integer, Type> slots = new HashMap<>();
    private Inventory inv;

    private Mounts(boolean shop) { this.shop = shop; }

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p, boolean shop) {
        PlayerData d = JobRPG.get().data(p);
        Mounts g = new Mounts(shop);
        g.inv = Bukkit.createInventory(g, 27, C.t(shop ? "&8탈것 상점 &7(" + d.gold + "G · 영혼석 " + d.souls + ")" : "&8내 탈것 — 골라서 타기"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));
        int[] pos = {10, 11, 12, 14, 15, 16};
        Type[] ts = Type.values();
        for (int i = 0; i < ts.length; i++) {
            Type t = ts[i];
            boolean has = d.mounts.contains(t.name());
            List<String> l = new ArrayList<>();
            l.add("&7속도 &f" + "■".repeat((int) Math.round((t.speed - 0.2) * 40)) + " &8(" + Math.round(t.speed * 100) + ")");
            l.add("&7점프 &f" + "■".repeat((int) Math.round(t.jump * 5)));
            l.add("&8" + t.how);
            l.add("");
            if (shop) {
                if (has) l.add("&a이미 가지고 있어요");
                else if (t.gold == 0 && t.souls == 0) l.add("&7살 수 없어요");
                else {
                    l.add("&6가격: " + t.gold + "G" + (t.souls > 0 ? " &d+ 영혼석 " + t.souls : ""));
                    l.add("&e클릭: 구매");
                }
            } else {
                if (!has) l.add("&8아직 없어요");
                else { l.add(t.name().equals(d.mount) ? "&a✔ 키로 부르는 탈것" : "&e클릭: 이걸로 정하고 타기"); }
            }
            ItemStack it = C.item(has || shop ? t.icon : Material.GRAY_DYE, (has ? "&6&l" : "&7") + t.name, l);
            g.inv.setItem(pos[i], it);
            g.slots.put(pos[i], t);
        }
        if (!shop) g.inv.setItem(22, C.item(Material.LEAD, "&f탈것 키: &b" + Keys.label(p, d, Keys.MOUNT), List.of("&7키 설정에서 바꿀 수 있어요", "&e클릭: 키 설정")));
        p.openInventory(g.inv);
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Mounts g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            PlayerData d = JobRPG.get().data(p);
            if (!g.shop && e.getRawSlot() == 22) { Keys.open(p); return; }
            Type t = g.slots.get(e.getRawSlot());
            if (t == null) return;
            boolean has = d.mounts.contains(t.name());
            if (g.shop) {
                if (has || (t.gold == 0 && t.souls == 0)) return;
                if (d.gold < t.gold || d.souls < t.souls) { Fx.bar(p, "&c골드나 영혼석이 부족해요"); p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f); return; }
                d.gold -= t.gold;
                d.souls -= t.souls;
                unlock(p, t);
                open(p, true);
            } else {
                if (!has) return;
                d.mount = t.name();
                p.closeInventory();
                summon(p, t);
            }
        }

        @EventHandler
        public void onDismount(EntityDismountEvent e) {
            if (!(e.getEntity() instanceof Player p)) return;
            if (!isMount(e.getDismounted())) return;
            Fx.later(1, () -> dismiss(p));
        }

        @EventHandler(ignoreCancelled = true)
        public void onMount(EntityMountEvent e) {
            if (!isMount(e.getMount()) || !(e.getEntity() instanceof Player p)) return;
            String owner = e.getMount().getPersistentDataContainer().get(key(), PersistentDataType.STRING);
            if (!p.getUniqueId().toString().equals(owner)) e.setCancelled(true);
        }

        @EventHandler(ignoreCancelled = true)
        public void onOpen(InventoryOpenEvent e) {
            if (e.getInventory().getHolder() instanceof Entity en && isMount(en)) e.setCancelled(true);
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onHurt(EntityDamageEvent e) {
            if (e.getEntity() instanceof Player p) JobRPG.get().data(p).hurtAt = System.currentTimeMillis();
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent e) { dismiss(e.getPlayer()); }

        @EventHandler
        public void onDeath(PlayerDeathEvent e) { dismiss(e.getEntity()); }

        @EventHandler
        public void onLoad(EntitiesLoadEvent e) {
            for (Entity en : e.getEntities()) if (isMount(en) && !ACTIVE.containsValue(en) && !MODEL.containsValue(en)) en.remove();
        }
    }
}
