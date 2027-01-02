package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 플레이어 거래소 (/거래소, 상인 메뉴)
 *  - 손에 든 물건을 /거래소 등록 가격 으로 올림 (1인 최대 8개, 판매 수수료 5%)
 *  - 다른 사람이 사면 판 사람에게 골드가 들어감 (접속 안 해 있으면 다음 접속 때)
 *  - 내 물건을 클릭하면 등록 취소 (물건 돌려받음)
 * + 직업 변경권 (상인 500,000G)
 */
public class Market implements InventoryHolder {
    public static final int MAX_PER_PLAYER = 8;
    public static final double FEE = 0.05;
    public static final long MAX_PRICE = 100_000_000L;

    public record Listing(String id, UUID seller, String sellerName, ItemStack item, long price, long at) {}

    private static final Map<String, Listing> LIST = new LinkedHashMap<>();
    private static final Map<UUID, Long> EARN = new HashMap<>();
    private static File file;

    // ------------------------------------------------------------ 저장
    public static void load(JobRPG pl) {
        file = new File(pl.getDataFolder(), "market.yml");
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection ls = y.getConfigurationSection("listings");
        if (ls != null) for (String id : ls.getKeys(false)) {
            ConfigurationSection s = ls.getConfigurationSection(id);
            ItemStack it = s == null ? null : s.getItemStack("item");
            if (it == null) continue;
            LIST.put(id, new Listing(id, UUID.fromString(s.getString("seller")), s.getString("name", "?"), it, s.getLong("price"), s.getLong("at")));
        }
        ConfigurationSection es = y.getConfigurationSection("earnings");
        if (es != null) for (String u : es.getKeys(false)) EARN.put(UUID.fromString(u), es.getLong(u));
    }

    public static void save() {
        if (file == null) return;
        YamlConfiguration y = new YamlConfiguration();
        for (Listing l : LIST.values()) {
            String b = "listings." + l.id() + ".";
            y.set(b + "seller", l.seller().toString());
            y.set(b + "name", l.sellerName());
            y.set(b + "item", l.item());
            y.set(b + "price", l.price());
            y.set(b + "at", l.at());
        }
        for (Map.Entry<UUID, Long> e : EARN.entrySet()) y.set("earnings." + e.getKey(), e.getValue());
        try { y.save(file); } catch (Exception ex) { JobRPG.get().getLogger().warning("market.yml 저장 실패: " + ex); }
    }

    private static int count(UUID u) { int n = 0; for (Listing l : LIST.values()) if (l.seller().equals(u)) n++; return n; }

    private static String money(long g) { return String.format("%,d", g); }

    // ------------------------------------------------------------ 명령어
    public static void command(Player p, String[] a) {
        if (a.length == 0) { open(p, 0, false); return; }
        if (a[0].equals("등록") || a[0].equals("sell")) {
            if (a.length < 2) { p.sendMessage(C.t("&c/거래소 등록 가격 &7(손에 든 물건을 올려요)")); return; }
            long price;
            try { price = Long.parseLong(a[1].replace(",", "")); } catch (NumberFormatException e) { p.sendMessage(C.t("&c가격은 숫자로 적어 주세요")); return; }
            if (price < 1 || price > MAX_PRICE) { p.sendMessage(C.t("&c가격은 1 ~ " + money(MAX_PRICE) + "G 사이로 정해 주세요")); return; }
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) { p.sendMessage(C.t("&c올릴 물건을 손에 들어 주세요")); return; }
            if (Gui.isMenuItem(hand)) { p.sendMessage(C.t("&c메뉴는 팔 수 없어요")); return; }
            if (hand.hasItemMeta() && "starter".equals(hand.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(JobRPG.get(), "gear"), PersistentDataType.STRING))) {
                p.sendMessage(C.t("&c초보자의 목검은 팔 수 없어요")); return;
            }
            if (count(p.getUniqueId()) >= MAX_PER_PLAYER) { p.sendMessage(C.t("&c거래소에는 한 사람당 " + MAX_PER_PLAYER + "개까지 올릴 수 있어요")); return; }
            String id = Long.toString(System.currentTimeMillis(), 36) + Integer.toString((int) (Math.random() * 1296), 36);
            LIST.put(id, new Listing(id, p.getUniqueId(), p.getName(), hand.clone(), price, System.currentTimeMillis()));
            p.getInventory().setItemInMainHand(null);
            save();
            p.sendMessage(C.t("&a[거래소] &f" + name(hand) + " &7을(를) &6" + money(price) + "G &7에 올렸어요 &8(팔리면 수수료 5% 빼고 받아요)"));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.6f);
            return;
        }
        if (a[0].equals("내물건") || a[0].equals("my")) { open(p, 0, true); return; }
        p.sendMessage(C.t("&e/거래소 &7열기 · &e/거래소 등록 가격 &7손에 든 물건 올리기 · &e/거래소 내물건"));
    }

    private static String name(ItemStack it) {
        ItemMeta m = it.getItemMeta();
        String n = m != null && m.hasDisplayName() ? C.plain(m.displayName()) : it.getType().name().toLowerCase().replace('_', ' ');
        return n + (it.getAmount() > 1 ? " x" + it.getAmount() : "");
    }

    // ------------------------------------------------------------ 화면
    private Inventory inv;
    private int page;
    private boolean mine;
    private final Map<Integer, String> slots = new HashMap<>();

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p, int page, boolean mine) {
        payout(p);
        PlayerData d = JobRPG.get().data(p);
        List<Listing> ls = new ArrayList<>();
        for (Listing l : LIST.values()) if (!mine || l.seller().equals(p.getUniqueId())) ls.add(l);
        java.util.Collections.reverse(ls);   // 최신 순
        int pages = Math.max(1, (ls.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        Market g = new Market();
        g.page = page; g.mine = mine;
        g.inv = Bukkit.createInventory(g, 54, C.t((mine ? "&8내 거래소 물건" : "&8거래소") + " &7(" + (page + 1) + "/" + pages + ") &6" + money(d.gold) + "G"));
        for (int i = 0; i < 45 && page * 45 + i < ls.size(); i++) {
            Listing l = ls.get(page * 45 + i);
            ItemStack show = l.item().clone();
            ItemMeta m = show.getItemMeta();
            List<net.kyori.adventure.text.Component> lore = m.lore() == null ? new ArrayList<>() : new ArrayList<>(m.lore());
            lore.add(C.t("&8────────────"));
            lore.add(C.t((d.gold >= l.price() ? "&6" : "&c") + "가격: " + money(l.price()) + "G"));
            lore.add(C.t("&7판매자: &f" + l.sellerName()));
            lore.add(C.t(l.seller().equals(p.getUniqueId()) ? "&c클릭: 등록 취소 (돌려받기)" : "&e클릭: 사기"));
            m.lore(lore);
            show.setItemMeta(m);
            g.inv.setItem(i, show);
            g.slots.put(i, l.id());
        }
        ItemStack pane = C.item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 45; i < 54; i++) g.inv.setItem(i, pane);
        if (page > 0) { g.inv.setItem(45, C.item(Material.ARROW, "&f← 이전 쪽", List.of())); g.slots.put(45, "prev"); }
        if (page < pages - 1) { g.inv.setItem(53, C.item(Material.ARROW, "&f다음 쪽 →", List.of())); g.slots.put(53, "next"); }
        g.inv.setItem(48, C.item(Material.WRITABLE_BOOK, "&e물건 올리는 법", List.of("&7팔 물건을 손에 들고", "&f/거래소 등록 가격", "&7예) /거래소 등록 5000", "", "&7한 사람당 " + MAX_PER_PLAYER + "개 · 팔리면 수수료 5%")));
        g.inv.setItem(49, C.item(mine ? Material.COMPASS : Material.CHEST, mine ? "&b전체 물건 보기" : "&b내 물건 보기 &7(" + count(p.getUniqueId()) + "/" + MAX_PER_PLAYER + ")", List.of("&e클릭")));
        g.slots.put(49, "toggle");
        g.inv.setItem(50, C.item(Material.GOLD_INGOT, "&6내 골드: " + money(d.gold) + "G", List.of("&7팔린 돈은 자동으로 들어와요")));
        p.openInventory(g.inv);
    }

    private static void payout(Player p) {
        Long e = EARN.remove(p.getUniqueId());
        if (e == null || e <= 0) return;
        JobRPG.get().data(p).gold += e;
        save();
        p.sendMessage(C.t("&6[거래소] &f접속하지 않은 동안 팔린 물건 값 &6+" + money(e) + "G &7이 들어왔어요"));
    }

    private static void buy(Player p, Listing l, Market g) {
        PlayerData d = JobRPG.get().data(p);
        if (!LIST.containsKey(l.id())) { Fx.bar(p, "&7이미 팔렸거나 취소된 물건이에요"); open(p, g.page, g.mine); return; }
        if (l.seller().equals(p.getUniqueId())) {
            LIST.remove(l.id());
            save();
            p.getInventory().addItem(l.item()).values().forEach(left -> p.getWorld().dropItem(p.getLocation(), left));
            p.sendMessage(C.t("&7[거래소] 등록을 취소하고 " + name(l.item()) + " 을(를) 돌려받았어요"));
            open(p, g.page, g.mine);
            return;
        }
        if (d.gold < l.price()) { Fx.bar(p, "&c골드가 부족해요 (" + money(l.price()) + "G)"); return; }
        if (p.getInventory().firstEmpty() < 0) { Fx.bar(p, "&c가방에 빈 칸이 없어요"); return; }
        LIST.remove(l.id());
        d.gold -= l.price();
        long get = l.price() - (long) Math.ceil(l.price() * FEE);
        p.getInventory().addItem(l.item());
        Player s = Bukkit.getPlayer(l.seller());
        if (s != null) {
            JobRPG.get().data(s).gold += get;
            JobRPG.get().data(s).marketSales++;
            s.sendMessage(C.t("&6[거래소] &f" + p.getName() + " &7님이 &f" + name(l.item()) + " &7을(를) 샀어요! &6+" + money(get) + "G &8(수수료 5%)"));
            s.playSound(s.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        } else EARN.merge(l.seller(), get, Long::sum);
        save();
        p.sendMessage(C.t("&a[거래소] &f" + name(l.item()) + " &7을(를) &6" + money(l.price()) + "G &7에 샀어요"));
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.8f, 1.2f);
        open(p, g.page, g.mine);
    }

    // ------------------------------------------------------------ 직업 변경권
    public static final long JOB_TICKET_PRICE = 500_000L;

    private static NamespacedKey ticketKey() { return new NamespacedKey(JobRPG.get(), "jobticket"); }

    public static ItemStack jobTicket() {
        ItemStack it = new ItemStack(Material.MOJANG_BANNER_PATTERN);
        ItemMeta m = it.getItemMeta();
        m.displayName(C.t("&d&l직업 변경권"));
        m.lore(List.of(C.t("&7우클릭하면 지금 직업을 내려놓아요"), C.t("&7(레벨·스탯·장비·골드는 그대로)"),
                C.t("&7그다음 원하는 직업 스승에게 가서"), C.t("&7입문 시험을 다시 보면 돼요"), C.t(""), C.t("&c배운 스킬과 전직 단계는 사라져요")));
        m.getPersistentDataContainer().set(ticketKey(), PersistentDataType.BYTE, (byte) 1);
        m.setEnchantmentGlintOverride(true);
        it.setItemMeta(m);
        return it;
    }

    public static boolean isTicket(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(ticketKey(), PersistentDataType.BYTE);
    }

    private static final Map<UUID, Long> CONFIRM = new HashMap<>();

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Market g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            String k = g.slots.get(e.getRawSlot());
            if (k == null) return;
            switch (k) {
                case "prev" -> open(p, g.page - 1, g.mine);
                case "next" -> open(p, g.page + 1, g.mine);
                case "toggle" -> open(p, 0, !g.mine);
                default -> { Listing l = LIST.get(k); if (l != null) buy(p, l, g); else open(p, g.page, g.mine); }
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) { if (e.getInventory().getHolder() instanceof Market) e.setCancelled(true); }

        @EventHandler
        public void onJoin(PlayerJoinEvent e) { Fx.later(60, () -> { if (e.getPlayer().isOnline()) payout(e.getPlayer()); }); }

        @EventHandler
        public void onTicket(PlayerInteractEvent e) {
            if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
            ItemStack it = e.getItem();
            if (!isTicket(it)) return;
            e.setCancelled(true);
            Player p = e.getPlayer();
            PlayerData d = JobRPG.get().data(p);
            if (d.job == null) { p.sendMessage(C.t("&7지금은 직업이 없어요. 스승에게 가서 바로 배우면 돼요 &8(/직업)")); return; }
            Long at = CONFIRM.get(p.getUniqueId());
            if (at == null || System.currentTimeMillis() - at > 5000) {
                CONFIRM.put(p.getUniqueId(), System.currentTimeMillis());
                Jobs.JobDef j = Jobs.get(d.job);
                p.sendMessage(C.t("&d[직업 변경권] &f" + (j == null ? d.job : j.name()) + " &7을(를) 내려놓을까요? &e5초 안에 한 번 더 우클릭&7하면 사용돼요"));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 1f);
                return;
            }
            CONFIRM.remove(p.getUniqueId());
            it.setAmount(it.getAmount() - 1);
            Jobs.JobDef old = Jobs.get(d.job);
            d.job = null;
            d.jobQuest = null;
            d.jobProg = 0;
            d.skills.clear();
            java.util.Arrays.fill(d.slots, null);
            JobRPG.get().apply(p);
            p.showTitle(net.kyori.adventure.title.Title.title(C.t("&d&l직업을 내려놓았어요"), C.t("&7원하는 직업 스승을 찾아가세요 &8(/직업)")));
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1.2f);
            Fx.particle(p.getLocation().add(0, 1, 0), org.bukkit.Particle.REVERSE_PORTAL, 60, 0.6, 0.1);
            Bukkit.broadcast(C.t("&d[직업 변경] &f" + p.getName() + " &7님이 " + (old == null ? "" : old.name() + " ") + "직업을 내려놓았어요"));
            JobRPG.get().save(p);
        }
    }

    @SuppressWarnings("unused")
    private static OfflinePlayer off(UUID u) { return Bukkit.getOfflinePlayer(u); }
}
