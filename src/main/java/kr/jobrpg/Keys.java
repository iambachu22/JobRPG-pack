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
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 키 설정: 스킬 4칸 + 탈것 소환, 모두 원하는 입력으로 정할 수 있음.
 * 서버가 알 수 있는 입력만 고를 수 있음 (Q, F, 숫자 1~9, 클릭, 웅크리기 조합, 클릭 콤보 등).
 * 스킬 키는 직업 무기를 들고 있을 때만, 탈것 키는 언제나.
 */
public class Keys implements InventoryHolder {

    /** 입력 id → (긴 이름, 짧은 이름) */
    public static final Map<String, String[]> TRIG = new LinkedHashMap<>();
    static {
        t("Q", "Q", "Q"); t("F", "F", "F"); t("SQ", "웅크리기+Q", "sQ"); t("SF", "웅크리기+F", "sF");
        for (int i = 1; i <= 9; i++) t("N" + i, "숫자 " + i, String.valueOf(i));
        t("R", "우클릭", "R"); t("SR", "웅크리기+우클릭", "sR"); t("L", "좌클릭 (공격할 때마다)", "L"); t("SL", "웅크리기+좌클릭", "sL");
        t("SJ", "웅크리기+점프", "sJ"); t("DS", "웅크리기 두 번", "2S");
        t("C_RLR", "콤보 우좌우", "RLR"); t("C_RRR", "콤보 우우우", "RRR"); t("C_RLL", "콤보 우좌좌", "RLL"); t("C_RRL", "콤보 우우좌", "RRL");
        t("NONE", "없음", "-");
    }
    private static void t(String id, String name, String shortName) { TRIG.put(id, new String[]{name, shortName}); }

    /** 행동: 0~3 = 스킬 칸, 4 = 탈것 */
    public static final String[] ACTION = {"스킬 1번 칸", "스킬 2번 칸", "스킬 3번 칸", "스킬 4번 칸", "탈것 부르기"};
    public static final int MOUNT = 4;

    public static final String[] PRESET_NAME = {"Q · F 키", "숫자키", "클릭 콤보"};
    public static final String[][] PRESET = {
            {"Q", "F", "SQ", "SF", "DS"},
            {"N2", "N3", "N4", "N5", "DS"},
            {"C_RLR", "C_RRR", "C_RLL", "C_RRL", "DS"}};

    public static void preset(PlayerData d, int i) {
        System.arraycopy(PRESET[i], 0, d.binds, 0, 5);
        d.keyMode = i;
    }

    public static String label(Player p, PlayerData d, int i) {
        String[] t = TRIG.get(d.binds[i]);
        return t == null ? "-" : t[0].replace(" (공격할 때마다)", "");
    }

    public static String shortLabel(Player p, PlayerData d, int i) {
        String[] t = TRIG.get(d.binds[i]);
        return t == null ? "-" : t[1];
    }

    /** 이 입력에 정해진 행동 (없으면 -1) */
    private static int actionOf(PlayerData d, String trig) {
        for (int i = 0; i < 5; i++) if (trig.equals(d.binds[i])) return i;
        return -1;
    }

    private static boolean hasCombo(PlayerData d) {
        for (String b : d.binds) if (b != null && b.startsWith("C_")) return true;
        return false;
    }

    /**
     * 입력이 들어왔을 때. 처리했으면 true (원래 동작을 막아야 함).
     */
    public static boolean fire(Player p, String trig) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        int a = actionOf(d, trig);
        if (a < 0) return false;
        if (a == MOUNT) { Mounts.toggle(p); return true; }
        if (!pl.isJobWeapon(p, p.getInventory().getItemInMainHand())) return false;
        Skills.cast(p, d, a);
        return true;
    }

    // ============================================================ 입력 감지
    public static class Listen implements Listener {
        private final JobRPG pl;

        public Listen(JobRPG pl) { this.pl = pl; }

        /** 숫자 키 (들고 있는 칸이 바뀌려 할 때) */
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onHeld(PlayerItemHeldEvent e) {
            Player p = e.getPlayer();
            String trig = "N" + (e.getNewSlot() + 1);
            PlayerData d = pl.data(p);
            int a = actionOf(d, trig);
            if (a < 0) return;
            // 스킬 키는 무기를 든 상태에서만 (그 칸으로 옮기지 않고 스킬 발동)
            if (a != MOUNT && !pl.isJobWeapon(p, p.getInventory().getItem(e.getPreviousSlot()))) return;
            e.setCancelled(true);
            fire(p, trig);
        }

        @EventHandler(priority = EventPriority.LOW)
        public void onInteract(PlayerInteractEvent e) {
            if (e.getHand() != EquipmentSlot.HAND) return;
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            if (kr.jobrpg.Gui.isMenuItem(e.getItem())) return;
            boolean right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
            if (!right) return;
            d.rightTick = p.getWorld().getFullTime();
            if (hasCombo(d) && press(p, d, 'R')) { e.setCancelled(true); return; }
            if (!d.combo.isEmpty()) return;
            if (fire(p, p.isSneaking() ? "SR" : "R")) e.setCancelled(true);
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onSwing(PlayerAnimationEvent e) {
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            if (p.getWorld().getFullTime() - d.rightTick <= 1) return;   // 우클릭 때 생긴 휘두르기
            if (hasCombo(d) && !d.combo.isEmpty()) { press(p, d, 'L'); return; }
            fire(p, p.isSneaking() ? "SL" : "L");
        }

        @EventHandler
        public void onSneak(PlayerToggleSneakEvent e) {
            if (!e.isSneaking()) return;
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            long now = System.currentTimeMillis();
            if (now - d.lastSneakAt < 350) { d.lastSneakAt = 0; fire(p, "DS"); }
            else d.lastSneakAt = now;
        }

        @EventHandler
        public void onInput(PlayerInputEvent e) {
            Player p = e.getPlayer();
            PlayerData d = pl.data(p);
            boolean jump = e.getInput().isJump();
            if (jump && !d.lastJump && e.getInput().isSneak()) fire(p, "SJ");
            d.lastJump = jump;
        }

        /** 콤보 입력. 콤보를 진행 중이면 true */
        private boolean press(Player p, PlayerData d, char c) {
            long now = System.currentTimeMillis();
            if (now - d.comboAt > 1200) d.combo.setLength(0);
            if (d.combo.isEmpty() && c != 'R') return false;
            if (d.combo.isEmpty() && !pl.isJobWeapon(p, p.getInventory().getItemInMainHand())) return false;
            d.combo.append(c);
            d.comboAt = now;
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, c == 'R' ? 1.6f : 1.2f);
            if (d.combo.length() < 3) {
                String s = d.combo.toString().replace("R", "우 ").replace("L", "좌 ");
                Fx.bar(p, "&e" + s + "&8" + "_ ".repeat(3 - d.combo.length()));
                return true;
            }
            String code = "C_" + d.combo;
            d.combo.setLength(0);
            fire(p, code);
            return true;
        }
    }

    // ============================================================ 설정 창
    private int picking = -1;     // 고르는 중인 행동 (-1 = 목록 화면)
    private final Map<Integer, String> slots = new java.util.HashMap<>();
    private Inventory inv;

    @Override
    public Inventory getInventory() { return inv; }

    private static ItemStack pane() { return C.item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of()); }

    public static void open(Player p) {
        PlayerData d = JobRPG.get().data(p);
        Keys g = new Keys();
        g.inv = Bukkit.createInventory(g, 36, C.t("&8키 설정 — 칸을 눌러 키를 바꾸세요"));
        for (int i = 0; i < 36; i++) g.inv.setItem(i, pane());
        Material[] icons = {Material.IRON_SWORD, Material.GOLDEN_SWORD, Material.DIAMOND_SWORD, Material.NETHERITE_SWORD, Material.SADDLE};
        int[] pos = {10, 11, 12, 13, 15};
        for (int i = 0; i < 5; i++) {
            List<String> l = new ArrayList<>();
            l.add("&f지금 키: &b" + label(p, d, i));
            if (i < 4) {
                Skills.Skill sk = d.slots[i] == null ? null : Skills.get(d.slots[i]);
                l.add("&7이 칸의 스킬: " + (sk == null ? "&8없음" : "&f" + sk.name()));
                l.add("&8(직업 무기를 들고 있을 때만 발동)");
            } else l.add("&7언제든 탈것을 부르고 / 내리기");
            l.add("");
            l.add("&e클릭: 키 바꾸기");
            g.inv.setItem(pos[i], C.item(icons[i], "&6&l" + ACTION[i], l));
            g.slots.put(pos[i], "act:" + i);
        }
        for (int i = 0; i < 3; i++) {
            g.inv.setItem(28 + i * 2, C.item(Material.BOOK, "&f추천 설정: &b" + PRESET_NAME[i],
                    List.of("&7" + String.join(" · ", presetText(i)), "", "&e클릭: 한 번에 적용")));
            g.slots.put(28 + i * 2, "preset:" + i);
        }
        g.inv.setItem(34, C.item(Material.ENCHANTED_BOOK, "&d칸마다 어떤 스킬?", List.of("&7메뉴 → 스킬 에서 칸의 스킬을 바꿔요", "&e클릭")));
        g.slots.put(34, "skills");
        p.openInventory(g.inv);
    }

    private static List<String> presetText(int i) {
        List<String> out = new ArrayList<>();
        for (int k = 0; k < 4; k++) out.add(TRIG.get(PRESET[i][k])[1]);
        return out;
    }

    private static void openPicker(Player p, int action) {
        PlayerData d = JobRPG.get().data(p);
        Keys g = new Keys();
        g.picking = action;
        g.inv = Bukkit.createInventory(g, 36, C.t("&8[" + ACTION[action] + "] 키 고르기"));
        for (int i = 0; i < 36; i++) g.inv.setItem(i, pane());
        int slot = 0;
        for (Map.Entry<String, String[]> en : TRIG.entrySet()) {
            String id = en.getKey();
            int used = -1;
            for (int i = 0; i < 5; i++) if (i != action && id.equals(d.binds[i]) && !id.equals("NONE")) used = i;
            boolean cur = id.equals(d.binds[action]);
            List<String> l = new ArrayList<>();
            if (cur) l.add("&a✔ 지금 이 키");
            if (used >= 0) l.add("&c" + ACTION[used] + "에 쓰는 중 &7(고르면 서로 바뀜)");
            if (id.startsWith("N")) l.add("&7무기를 든 채로 이 숫자를 누르면 발동 (칸은 안 바뀜)");
            if (id.equals("L")) l.add("&c좌클릭으로 공격할 때마다 발동돼요");
            if (id.startsWith("C_")) l.add("&7직업 무기를 들고 빠르게 3번 클릭");
            Material m = cur ? Material.LIME_STAINED_GLASS_PANE : used >= 0 ? Material.ORANGE_STAINED_GLASS_PANE
                    : id.startsWith("N") ? Material.PAPER : id.startsWith("C_") ? Material.LEAD : id.equals("NONE") ? Material.BARRIER : Material.STONE_BUTTON;
            g.inv.setItem(slot, C.item(m, (cur ? "&a&l" : "&f") + en.getValue()[0], l));
            g.slots.put(slot, "pick:" + id);
            slot++;
        }
        g.inv.setItem(35, C.item(Material.ARROW, "&f← 돌아가기", List.of()));
        g.slots.put(35, "back");
        p.openInventory(g.inv);
    }

    public static class Gui implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Keys g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            PlayerData d = JobRPG.get().data(p);
            String a = g.slots.get(e.getRawSlot());
            if (a == null) return;
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.3f);
            if (a.equals("skills")) { kr.jobrpg.Gui.openSkills(p); return; }
            if (a.equals("back")) { open(p); return; }
            if (a.startsWith("act:")) { openPicker(p, Integer.parseInt(a.substring(4))); return; }
            if (a.startsWith("preset:")) {
                preset(d, Integer.parseInt(a.substring(7)));
                p.sendMessage(C.t("&b[키 설정] &f" + PRESET_NAME[d.keyMode] + " &7추천 설정을 적용했어요"));
                open(p);
                return;
            }
            if (a.startsWith("pick:")) {
                String id = a.substring(5);
                int act = g.picking;
                if (!id.equals("NONE")) for (int i = 0; i < 5; i++) if (i != act && id.equals(d.binds[i])) d.binds[i] = d.binds[act];   // 서로 바꾸기
                d.binds[act] = id;
                d.combo.setLength(0);
                p.sendMessage(C.t("&b[키 설정] &f" + ACTION[act] + " &7→ &b" + TRIG.get(id)[0]));
                open(p);
            }
        }
    }
}
