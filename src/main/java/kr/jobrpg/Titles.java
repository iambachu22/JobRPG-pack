package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * 칭호: 업적을 달성하면 열리고, /칭호 에서 하나를 골라 달 수 있음.
 * 단 칭호는 채팅·탭 목록·오른쪽 사이드바에 보이고, 칭호마다 작은 보너스가 있음.
 */
public class Titles implements InventoryHolder {

    public record Title(String id, String name, String how, Material icon, String bonusText, Predicate<PlayerData> cond) {}

    public static final Map<String, Title> ALL = new LinkedHashMap<>();

    private static void t(String id, String name, String how, Material icon, String bonus, Predicate<PlayerData> c) {
        ALL.put(id, new Title(id, name, how, icon, bonus, c));
    }

    static {
        t("novice", "&7[새내기 모험가]", "처음 접속", Material.WOODEN_SWORD, "", d -> true);
        t("hunter", "&a[사냥꾼]", "몬스터 100마리 처치", Material.IRON_SWORD, "경험치 +2%", d -> d.kills >= 100);
        t("slayer", "&2[학살자]", "몬스터 1,000마리 처치", Material.DIAMOND_SWORD, "경험치 +4%", d -> d.kills >= 1000);
        t("bloodlord", "&4&l[피의 군주]", "몬스터 5,000마리 처치", Material.NETHERITE_SWORD, "경험치 +7%", d -> d.kills >= 5000);
        t("bosshunter", "&6[보스 사냥꾼]", "보스 1마리 처치", Material.TRIAL_KEY, "보스에게 주는 피해 +3%", d -> d.bossKills >= 1);
        t("sealbreaker", "&c[봉인 해제자]", "보스 10마리 처치", Material.OMINOUS_TRIAL_KEY, "보스에게 주는 피해 +6%", d -> d.bossKills >= 10);
        t("explorer", "&5[던전 탐험가]", "던전 1번 클리어", Material.MOSSY_COBBLESTONE, "골드 +3%", d -> d.dungeonClears >= 1);
        t("abysswalker", "&d&l[심연을 걷는 자]", "던전 10번 클리어", Material.SCULK, "골드 +6%", d -> d.dungeonClears >= 10);
        t("skilled", "&e[숙련자]", "Lv.30 달성", Material.EXPERIENCE_BOTTLE, "", d -> d.level >= 30);
        t("hero", "&6[영웅]", "Lv.60 달성", Material.GOLDEN_HELMET, "", d -> d.level >= 60);
        t("legend", "&c&l[전설]", "Lv.80 달성", Material.NETHER_STAR, "", d -> d.level >= 80);
        t("rich", "&6[부자]", "골드 100,000G 모으기", Material.GOLD_INGOT, "", d -> d.gold >= 100_000);
        t("tycoon", "&e&l[재벌]", "골드 1,000,000G 모으기", Material.GOLD_BLOCK, "", d -> d.gold >= 1_000_000);
        t("gladiator", "&4[검투사]", "PvP 10승", Material.IRON_HELMET, "", d -> d.pvpWins >= 10);
        t("champion", "&4&l[투기장의 챔피언]", "PvP 50승", Material.NETHERITE_HELMET, "", d -> d.pvpWins >= 50);
        t("artisan", "&b[장인의 손]", "장비 +10 강화 성공", Material.ANVIL, "", d -> d.maxEnh >= 10);
        t("enhgod", "&b&l[강화의 신]", "장비 +15 강화 성공", Material.BEACON, "", d -> d.maxEnh >= 15);
        t("trader", "&a[거래의 달인]", "거래소에서 10번 판매", Material.EMERALD, "", d -> d.marketSales >= 10);
        t("transcend", "&d[초월자]", "3차 전직", Material.END_CRYSTAL, "", d -> Jobs.tier(d) >= 3);
        t("savior", "&6&l[마을의 구원자]", "메인 퀘스트 모두 완료", Material.TOTEM_OF_UNDYING, "모든 피해 +3%", d -> d.mainStep >= Village.MAIN.size());
    }

    public static Title of(PlayerData d) { return d.title == null ? null : ALL.get(d.title); }

    /** 칭호 보너스 */
    public static double xpMult(PlayerData d) {
        if (d.title == null) return 1;
        return switch (d.title) { case "hunter" -> 1.02; case "slayer" -> 1.04; case "bloodlord" -> 1.07; default -> 1; };
    }

    public static double goldMult(PlayerData d) {
        if (d.title == null) return 1;
        return switch (d.title) { case "explorer" -> 1.03; case "abysswalker" -> 1.06; default -> 1; };
    }

    public static double dmgMult(PlayerData d, boolean vsBoss) {
        if (d.title == null) return 1;
        return switch (d.title) {
            case "bosshunter" -> vsBoss ? 1.03 : 1;
            case "sealbreaker" -> vsBoss ? 1.06 : 1;
            case "savior" -> 1.03;
            default -> 1;
        };
    }

    /** 새로 달성한 칭호 열기 (5초마다 + 이벤트 때) */
    public static void check(Player p) {
        PlayerData d = JobRPG.get().data(p);
        for (Title t : ALL.values()) {
            if (d.titles.contains(t.id()) || !t.cond().test(d)) continue;
            d.titles.add(t.id());
            if (!t.id().equals("novice")) {
                p.showTitle(net.kyori.adventure.title.Title.title(C.t("&6칭호 획득!"), C.t(t.name())));
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.3f);
                p.sendMessage(C.t("&6[칭호] " + t.name() + " &7칭호를 얻었어요! &e/칭호 &7에서 달 수 있어요"));
                Bukkit.broadcast(C.t("&6[칭호] &f" + p.getName() + " &7님이 " + t.name() + " &7칭호를 얻었어요!"));
            }
            if (d.title == null) d.title = t.id();
        }
        apply(p);
    }

    /** 채팅·탭 이름에 칭호 붙이기 */
    public static void apply(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Title t = of(d);
        String pre = t == null ? "" : t.name() + " ";
        String want = pre + "&f" + p.getName();
        if (want.equals(d.appliedName)) return;
        d.appliedName = want;
        p.displayName(C.t(want));
        p.playerListName(C.t(want));
    }

    // ------------------------------------------------------------ 창
    private Inventory inv;
    private final Map<Integer, String> slots = new HashMap<>();

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p) {
        check(p);
        PlayerData d = JobRPG.get().data(p);
        Titles g = new Titles();
        g.inv = Bukkit.createInventory(g, 54, C.t("&8칭호 &7(" + d.titles.size() + "/" + ALL.size() + ")"));
        int i = 0;
        for (Title t : ALL.values()) {
            boolean have = d.titles.contains(t.id()), on = t.id().equals(d.title);
            List<String> l = new ArrayList<>();
            l.add("&7얻는 법: &f" + t.how());
            if (!t.bonusText().isEmpty()) l.add("&7보너스: &a" + t.bonusText());
            l.add("");
            l.add(on ? "&a▶ 지금 달고 있는 칭호" : have ? "&e클릭: 달기" : "&8아직 못 얻었어요");
            var it = C.item(have ? t.icon() : Material.GRAY_DYE, have ? t.name() : "&8??? " + C.strip(t.name()), l);
            if (on) { var m = it.getItemMeta(); m.setEnchantmentGlintOverride(true); it.setItemMeta(m); }
            g.inv.setItem(i, it);
            g.slots.put(i, t.id());
            i++;
        }
        g.inv.setItem(49, C.item(Material.BARRIER, "&c칭호 떼기", List.of("&7아무 칭호도 안 달아요")));
        g.slots.put(49, "-");
        g.inv.setItem(45, C.item(Material.BOOK, "&e내 기록", List.of("&7처치한 몬스터: &f" + d.kills, "&7처치한 보스: &f" + d.bossKills,
                "&7던전 클리어: &f" + d.dungeonClears, "&7PvP: &a" + d.pvpWins + "승 &c" + d.pvpLosses + "패", "&7최고 강화: &f+" + d.maxEnh, "&7거래소 판매: &f" + d.marketSales)));
        p.openInventory(g.inv);
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Titles g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            String id = g.slots.get(e.getRawSlot());
            if (id == null) return;
            PlayerData d = JobRPG.get().data(p);
            if (id.equals("-")) { d.title = "-"; }
            else if (d.titles.contains(id)) { d.title = id; p.sendMessage(C.t("&6[칭호] " + ALL.get(id).name() + " &7칭호를 달았어요")); }
            else return;
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.3f);
            apply(p);
            open(p);
        }
    }
}
