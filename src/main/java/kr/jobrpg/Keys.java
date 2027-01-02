package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 스킬 키 방식 (플레이어마다 고름)
 *  0 = Q · F · 웅크리기+Q · 웅크리기+F
 *  1 = 숫자키: 무기를 든 칸 다음 4칸 (무기가 1번 칸이면 2·3·4·5번)
 *  2 = 클릭 콤보: 우클릭으로 시작하는 3번 클릭 (우좌우 · 우우우 · 우좌좌 · 우우좌)
 */
public class Keys implements InventoryHolder {

    public static final String[] MODE_NAME = {"Q · F 키", "숫자키", "클릭 콤보"};
    public static final String[][] MODE_DESC = {
            {"&fQ &7= 1번 칸", "&fF &7= 2번 칸", "&f웅크리기+Q &7= 3번 칸", "&f웅크리기+F &7= 4번 칸"},
            {"&7무기를 든 칸 &f다음 4칸&7의 숫자를 누르면 발동", "&7무기가 1번 칸이면 &f2 · 3 · 4 · 5", "&7손에 든 무기는 그대로 (칸이 안 바뀜)", "&8Q·F 는 원래대로"},
            {"&7직업 무기를 들고 &f우클릭&7으로 시작", "&f우 좌 우 &7= 1번  ·  &f우 우 우 &7= 2번", "&f우 좌 좌 &7= 3번  ·  &f우 우 좌 &7= 4번", "&8활 직업은 Q·F 나 숫자키를 추천"}};
    private static final String[] COMBO = {"RLR", "RRR", "RLL", "RRL"};

    /** 칸 i 를 누르는 키 이름 */
    public static String label(Player p, PlayerData d, int i) {
        return switch (d.keyMode) {
            case 1 -> {
                int base = p == null ? 0 : p.getInventory().getHeldItemSlot();
                int k = base + i + 1;
                yield k <= 8 ? String.valueOf(k + 1) : "+" + (i + 1);
            }
            case 2 -> COMBO[i].replace("R", "우").replace("L", "좌");
            default -> new String[]{"Q", "F", "웅크리기+Q", "웅크리기+F"}[i];
        };
    }

    /** HUD 용 짧은 이름 */
    public static String shortLabel(Player p, PlayerData d, int i) {
        return switch (d.keyMode) {
            case 1 -> label(p, d, i);
            case 2 -> COMBO[i];
            default -> new String[]{"Q", "F", "sQ", "sF"}[i];
        };
    }

    // ============================================================ 입력
    public static class Listen implements Listener {
        private final JobRPG pl;

        public Listen(JobRPG pl) { this.pl = pl; }

        /** 숫자키 방식 */
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHeld(PlayerItemHeldEvent e) {
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            if (d.keyMode != 1) return;
            ItemStack prev = p.getInventory().getItem(e.getPreviousSlot());
            if (!pl.isJobWeapon(p, prev)) return;
            int k = e.getNewSlot() - e.getPreviousSlot();
            if (k < 1 || k > 4) return;
            e.setCancelled(true);
            Skills.cast(p, d, k - 1);
        }

        /** 클릭 콤보: 우클릭 */
        @EventHandler(priority = EventPriority.LOW)
        public void onRight(PlayerInteractEvent e) {
            if (e.getHand() != EquipmentSlot.HAND) return;
            if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            if (d.keyMode != 2 || !pl.isJobWeapon(p, p.getInventory().getItemInMainHand())) return;
            d.rightTick = p.getWorld().getFullTime();
            press(p, d, 'R');
        }

        /** 클릭 콤보: 좌클릭 (팔 휘두르기) */
        @EventHandler(priority = EventPriority.MONITOR)
        public void onSwing(PlayerAnimationEvent e) {
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            if (d.keyMode != 2 || d.combo.isEmpty()) return;
            if (p.getWorld().getFullTime() - d.rightTick <= 1) return;   // 우클릭 때 생긴 휘두르기
            if (!pl.isJobWeapon(p, p.getInventory().getItemInMainHand())) return;
            press(p, d, 'L');
        }

        private void press(Player p, PlayerData d, char c) {
            long now = System.currentTimeMillis();
            if (now - d.comboAt > 1200) d.combo.setLength(0);
            if (d.combo.isEmpty() && c != 'R') return;
            d.combo.append(c);
            d.comboAt = now;
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, c == 'R' ? 1.6f : 1.2f);
            if (d.combo.length() < 3) {
                String s = d.combo.toString().replace("R", "우 ").replace("L", "좌 ");
                Fx.bar(p, "&e" + s + "&8" + "_ ".repeat(3 - d.combo.length()));
                return;
            }
            String code = d.combo.toString();
            d.combo.setLength(0);
            for (int i = 0; i < 4; i++) if (COMBO[i].equals(code)) { Skills.cast(p, d, i); return; }
        }
    }

    // ============================================================ 설정 창
    private Inventory inv;

    @Override
    public Inventory getInventory() { return inv; }

    public static void open(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Keys g = new Keys();
        g.inv = Bukkit.createInventory(g, 27, C.t("&8스킬 키 설정"));
        for (int i = 0; i < 27; i++) g.inv.setItem(i, C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()));
        Material[] icons = {Material.FEATHER, Material.CLOCK, Material.LEAD};
        for (int m = 0; m < 3; m++) {
            List<String> l = new ArrayList<>();
            for (String s : MODE_DESC[m]) l.add(s);
            l.add("");
            l.add(d.keyMode == m ? "&a&l✔ 사용 중" : "&e클릭: 이 방식으로 바꾸기");
            ItemStack it = C.item(icons[m], (d.keyMode == m ? "&a&l" : "&f&l") + MODE_NAME[m], l);
            if (d.keyMode == m) {
                var meta = it.getItemMeta(); meta.setEnchantmentGlintOverride(true); it.setItemMeta(meta);
            }
            g.inv.setItem(11 + m * 2, it);
        }
        g.inv.setItem(22, C.item(Material.ENCHANTED_BOOK, "&d스킬을 어느 칸에 넣을지", List.of("&7메뉴 → 스킬 에서 칸마다 스킬을 바꿀 수 있어요", "&e클릭")));
        p.openInventory(g.inv);
    }

    public static class Gui implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Keys g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            PlayerData d = JobRPG.get().data(p);
            int s = e.getRawSlot();
            if (s == 22) { kr.jobrpg.Gui.openSkills(p); return; }
            if (s == 11 || s == 13 || s == 15) {
                d.keyMode = (s - 11) / 2;
                d.combo.setLength(0);
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.3f);
                p.sendMessage(C.t("&b[키 설정] &f" + MODE_NAME[d.keyMode] + " &7방식으로 바꿨어요"));
                open(p);
            }
        }
    }
}
