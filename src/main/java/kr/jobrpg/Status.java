package kr.jobrpg;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;

/**
 * 상태창: 배경 그림(리소스팩) 위에 숫자를 직접 씀 (글꼴 jobrpg:st0~st9, sth).
 * 왼쪽엔 지금 입고 든 장비가 실제 아이템으로 보임.
 * 줄 위치는 tools/gen_menu.py 의 STAT_Y0 / STAT_DY 와 같아야 함.
 */
public class Status implements InventoryHolder {
    private static final Key HUD = Key.key("jobrpg", "hud");
    private static final Key GUI = Key.key("jobrpg", "gui");
    private static final int RIGHT_EDGE = 166;   // 숫자 오른쪽 끝 (GUI 픽셀)

    private Inventory inv;

    @Override
    public Inventory getInventory() { return inv; }

    /** 제목 글줄 만들기: 지금 x 위치를 따라가며 글자를 놓음 */
    private static final class Line {
        Component c = Component.empty();
        int x;           // 창 왼쪽 기준 GUI 픽셀
        Line(int startX) { x = startX; }

        void moveTo(int nx) {
            if (nx != x) c = c.append(Component.text(Hud.space(nx - x)).font(HUD));
            x = nx;
        }

        void text(String s, Key font, NamedTextColor col) {
            c = c.append(Component.text(s).font(font).color(col));
            x += Hud.width(s);
        }

        void glyph(char ch, Key font, int adv) {
            c = c.append(Component.text(String.valueOf(ch)).font(font).color(NamedTextColor.WHITE));
            x += adv;
        }
    }

    private static Component title(Player p) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        Line l = new Line(8);                       // 제목은 x=8 부터 시작
        l.moveTo(0);
        l.c = l.c.append(Hud.screen(2));            // 배경 (x 0 → 176)
        l.x = 176;
        // 머리띠: 이름 Lv
        l.moveTo(8);
        l.text(p.getName() + "  Lv." + d.level, Key.key("jobrpg", "sth"), NamedTextColor.WHITE);
        int nameEnd = l.x;
        // 스탯 숫자
        double hp = p.getHealth(), maxHp = Fx.maxHp(p);
        String[] vals = {
                (int) Math.ceil(hp) + "/" + (int) Math.round(maxHp),
                (int) d.mana + "/" + (int) Math.round(pl.stat(p, Stat.MP)),
                C.num(pl.stat(p, Stat.AP)),
                C.num(pl.stat(p, Stat.AD)),
                C.num(pl.stat(p, Stat.DEF)),
                C.num(pl.stat(p, Stat.MR)),
                C.num(pl.stat(p, Stat.SPEED)) + "%",
                C.num(pl.stat(p, Stat.REGEN)) + "/s",
                String.format("%,d", d.gold),
                String.valueOf(d.souls)};
        for (int i = 0; i < vals.length; i++) {
            int w = Hud.width(vals[i]);
            l.moveTo(RIGHT_EDGE - w);
            l.text(vals[i], Key.key("jobrpg", "st" + i), NamedTextColor.WHITE);
        }
        // 직업 이름 (그림 글자)
        Jobs.JobDef j = Jobs.get(d.job);
        int idx = j == null ? -1 : Jobs.ids().indexOf(j.id());
        if (idx >= 0) {
            l.moveTo(nameEnd + 8);
            l.glyph((char) (0xE400 + idx), GUI, 0);
        }
        return l.c;
    }

    /** 장비 칸 (행*9 + 열) — gen_menu.py 의 EQUIP_SLOTS 와 같음 */
    private static final int[] SLOTS = {1 * 9 + 1, 2 * 9 + 1, 3 * 9 + 1, 4 * 9 + 1, 2 * 9, 2 * 9 + 2};

    public static void open(Player p) {
        Status s = new Status();
        s.inv = Bukkit.createInventory(s, 54, title(p));
        PlayerInventory pi = p.getInventory();
        ItemStack[] items = {pi.getHelmet(), pi.getChestplate(), pi.getLeggings(), pi.getBoots(), pi.getItemInMainHand(), pi.getItemInOffHand()};
        String[] empty = {"&7투구 없음", "&7흉갑 없음", "&7각반 없음", "&7장화 없음", "&7손에 든 것 없음", "&7보조손 없음"};
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack it = items[i];
            if (it == null || it.getType() == Material.AIR) {
                it = C.item(Material.PAPER, empty[i], List.of());
                var m = it.getItemMeta();
                m.setItemModel(org.bukkit.NamespacedKey.fromString("jobrpg:empty"));
                it.setItemMeta(m);
            } else it = it.clone();
            s.inv.setItem(SLOTS[i], it);
        }
        // 닫기 칸 (보이지 않는 아이템)
        ItemStack close = C.item(Material.PAPER, "&c닫기 · 메뉴로", List.of());
        var m = close.getItemMeta();
        m.setItemModel(org.bukkit.NamespacedKey.fromString("jobrpg:empty"));
        close.setItemMeta(m);
        s.inv.setItem(8, close);
        p.openInventory(s.inv);
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Status s)) return;
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player p && e.getClickedInventory() == s.inv && e.getRawSlot() == 8) Menu.open(p, 0);
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof Status) e.setCancelled(true);
        }
    }
}
