package kr.jobrpg;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.entity.Trident;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

/** 스킬 입력: Q(버리기)=1차, F(손 바꾸기)=2차, 웅크리기+F=3차. 직업 무기를 들고 있을 때만 */
public class InputListener implements Listener {
    private final JobRPG pl;

    public InputListener(JobRPG pl) { this.pl = pl; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        pl.load(p);
        pl.apply(p);
        PlayerData d = pl.data(p);
        Gui.giveMenuItem(p);
        Fx.later(2, () -> { if (p.isOnline()) pl.sendToMapWorld(p); });
        SkillBook.cleanup(d);
        SkillBook.checkAuto(p);
        Fx.later(40, () -> { if (p.isOnline()) Trainers.giveTrialWeapon(p); });
        if (!d.starterGiven) {
            d.starterGiven = true;
            Fx.later(30, () -> {
                if (!p.isOnline()) return;
                p.getInventory().addItem(Items.starterSword()).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
                p.sendMessage(C.t("&6[JobRPG] &f처음 오셨네요! &e초보자의 목검&f을 드렸어요. 직업 스승을 찾아가 진짜 무기를 얻으세요 &7(/직업)"));
            });
        }
        if (d.job != null && d.mounts.isEmpty()) Fx.later(60, () -> { if (p.isOnline()) Mounts.unlock(p, Mounts.Type.BROWN); });
        if (d.job == null) {
            p.sendMessage(C.t("&6&l[JobRPG] &e오픈월드에 오신 걸 환영합니다! &f나침반(RPG 메뉴)&e을 우클릭해서 직업을 고르세요."));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { Sidebar.remove(e.getPlayer()); pl.unload(e.getPlayer()); }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        org.bukkit.World mw = pl.mapWorld();
        if (mw != null && !e.getRespawnLocation().getWorld().equals(mw)) e.setRespawnLocation(mw.getSpawnLocation().add(0.5, 0, 0.5));
        Fx.later(1, () -> { if (p.isOnline()) { pl.apply(p); p.setHealth(Fx.maxHp(p)); Gui.giveMenuItem(p); } });
    }

    /** 인벤토리 창에서 버린 건 스킬로 치지 않음 */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvDrop(InventoryClickEvent e) {
        InventoryAction a = e.getAction();
        if (a == InventoryAction.DROP_ALL_SLOT || a == InventoryAction.DROP_ONE_SLOT || a == InventoryAction.DROP_ALL_CURSOR || a == InventoryAction.DROP_ONE_CURSOR) {
            if (e.getWhoClicked() instanceof Player p) pl.data(p).invDropTick = p.getWorld().getFullTime();
        }
    }

    /** 메뉴 나침반 우클릭 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!Gui.isMenuItem(e.getItem())) return;
        e.setCancelled(true);
        Gui.openMain(e.getPlayer());
    }

    /** 다른 직업의 활·일반 활은 쏠 수 없음 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        ItemStack bow = e.getBow();
        if (Items.canUse(p, bow)) return;
        e.setCancelled(true);
        Fx.bar(p, Items.isWeapon(bow) ? "&c저격수 전용 활입니다" : "&c일반 활은 쓸 수 없습니다. 몬스터가 떨어뜨린 직업 무기를 쓰세요");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onThrow(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof Trident) || !(e.getEntity().getShooter() instanceof Player p)) return;
        if (Items.canUse(p, p.getInventory().getItemInMainHand())) return;
        e.setCancelled(true);
        Fx.bar(p, "&c창술사 전용 창만 던질 수 있습니다");
    }

    /** 다른 직업 무기를 들면 알려줌 */
    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        ItemStack it = p.getInventory().getItem(e.getNewSlot());
        if (Items.isWeapon(it) && !Items.levelOk(p, it)) { Fx.bar(p, "&c이 무기는 Lv." + Items.reqLevel(it) + " 부터 쓸 수 있어요"); return; }
        if (Items.isWeapon(it) && !Items.canUse(p, it)) {
            Items.WType t = Items.wtype(it);
            Fx.bar(p, "&c" + Jobs.get(t.line).name() + " 전용 " + t.label + " &7- 들고 있어도 스탯·공격·스킬이 적용되지 않아요");
        }
    }

    /** 죽어도 메뉴 나침반은 떨어뜨리지 않음 (부활하면 다시 받음) */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(Gui::isMenuItem);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        ItemStack it = e.getItemDrop().getItemStack();
        if (Gui.isMenuItem(it)) { e.setCancelled(true); return; }
        PlayerData pd = pl.data(p);
        if (pd.binds[Keys.MOUNT].equals(p.isSneaking() ? "SQ" : "Q") && pd.invDropTick != p.getWorld().getFullTime()) {
            e.setCancelled(true);
            Mounts.toggle(p);
            return;
        }
        if (!pl.isJobWeapon(p, it)) return;
        e.setCancelled(true);   // 직업 무기는 버려지지 않음
        PlayerData d = pl.data(p);
        if (d.invDropTick == p.getWorld().getFullTime()) return;
        Keys.fire(p, p.isSneaking() ? "SQ" : "Q");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (Keys.fire(p, p.isSneaking() ? "SF" : "F")) { e.setCancelled(true); return; }
        if (pl.isJobWeapon(p, p.getInventory().getItemInMainHand())) e.setCancelled(true);
    }
}
