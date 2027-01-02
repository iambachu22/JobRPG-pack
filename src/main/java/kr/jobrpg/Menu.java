package kr.jobrpg;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 그림으로 된 RPG 메뉴 (리소스팩 글꼴 jobrpg:gui 로 상자 창 위에 배경을 덮음).
 * 칸 위에는 보이지 않는 아이템을 깔아서 마우스를 올리면 설명이 뜨고, 누르면 동작.
 * 칸 배치는 tools/gen_menu.py 의 PAGES 와 같아야 함.
 */
public class Menu implements InventoryHolder {

    record Tile(String id, int c, int r, int w, int h) {}

    private static final List<List<Tile>> PAGES = List.of(
            List.of(new Tile("close", 8, 0, 1, 1),
                    new Tile("status", 0, 1, 2, 2), new Tile("job", 2, 1, 2, 2), new Tile("skill", 4, 1, 2, 2), new Tile("stat", 6, 1, 2, 2),
                    new Tile("enhance", 0, 3, 2, 2), new Tile("journal", 2, 3, 2, 2), new Tile("nav", 4, 3, 2, 2), new Tile("map", 6, 3, 2, 2),
                    new Tile("advance", 0, 5, 3, 1), new Tile("keys", 3, 5, 3, 1), new Tile("help", 6, 5, 3, 1),
                    new Tile("tab0", 8, 1, 1, 2), new Tile("tab1", 8, 3, 1, 2)),
            List.of(new Tile("close", 8, 0, 1, 1),
                    new Tile("region", 0, 1, 2, 2), new Tile("boss", 2, 1, 2, 2), new Tile("rank", 4, 1, 2, 2), new Tile("wander", 6, 1, 2, 2),
                    new Tile("story", 0, 3, 2, 2), new Tile("mount", 2, 3, 2, 2), new Tile("wallet", 4, 3, 2, 2), new Tile("settings", 6, 3, 2, 2),
                    new Tile("journal", 0, 5, 3, 1), new Tile("skill", 3, 5, 3, 1), new Tile("enhance", 6, 5, 3, 1),
                    new Tile("tab0", 8, 1, 1, 2), new Tile("tab1", 8, 3, 1, 2)));

    private static final Key GUI = Key.key("jobrpg", "gui");
    private static final Key HUD = Key.key("jobrpg", "hud");

    private final int page;
    private final Map<Integer, String> act = new HashMap<>();
    private Inventory inv;

    private Menu(int page) { this.page = page; }

    @Override
    public Inventory getInventory() { return inv; }

    private static Component title(int page) {
        return Component.empty()
                .append(Component.text(Hud.space(-8)).font(HUD))
                .append(Hud.screen(page));
    }

    /** 보이지 않는 칸 아이템 (설명만) */
    private static ItemStack ghost(String name, List<String> lore) {
        ItemStack it = C.item(Material.PAPER, name, lore);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(NamespacedKey.fromString("jobrpg:empty"));
        it.setItemMeta(m);
        return it;
    }

    public static void open(Player p, int page) {
        page = Math.max(0, Math.min(PAGES.size() - 1, page));
        Menu g = new Menu(page);
        g.inv = Bukkit.createInventory(g, 54, title(page));
        for (Tile t : PAGES.get(page)) {
            ItemStack it = icon(p, t.id());
            for (int r = t.r(); r < t.r() + t.h(); r++)
                for (int c = t.c(); c < t.c() + t.w(); c++) {
                    int slot = r * 9 + c;
                    g.inv.setItem(slot, it);
                    g.act.put(slot, t.id());
                }
        }
        p.openInventory(g.inv);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
    }

    private static ItemStack icon(Player p, String id) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        Jobs.JobDef j = Jobs.get(d.job);
        switch (id) {
            case "info" -> {
                List<String> l = new ArrayList<>();
                StringBuilder path = new StringBuilder();
                for (Jobs.JobDef c : Jobs.chain(d.job)) path.append(path.length() == 0 ? "&e" : " &7→ &e").append(c.name());
                l.add("&f직업: " + (path.length() == 0 ? "&8없음" : path));
                l.add("&fLv." + d.level + " &7(" + C.num(d.xp) + " / " + C.num(PlayerData.xpNeed(d.level)) + ")");
                l.add("&6골드 " + d.gold + "G");
                l.add("");
                for (Stat s : Stat.values()) l.add(s.color + s.label + " &f" + C.num(pl.stat(p, s)) + s.unit());
                MobManager.RegionDef reg = pl.mobs().regionAt(p.getLocation());
                l.add("");
                l.add("&f현재 지역: " + (reg == null ? "&8-" : reg.name() + " &7(Lv." + reg.min() + "~" + reg.max() + ")"));
                return ghost("&6&l" + p.getName(), l);
            }
            case "close" -> { return ghost("&c닫기", List.of()); }
            case "tab0" -> { return ghost("&c캐릭터", List.of("&7상태창 · 직업 · 스킬 · 스탯 · 장비")); }
            case "tab1" -> { return ghost("&b세계", List.of("&7사냥터 · 보스 · 랭킹 · 상인 · 지갑")); }
            case "status" -> { return ghost("&9&l상태창", List.of("&7능력치와 장비를 한눈에", "", "&e클릭")); }
            case "keys" -> {
                List<String> l = new ArrayList<>();
                for (int i = 0; i < 5; i++) l.add("&7" + Keys.ACTION[i] + ": &f" + Keys.label(p, d, i));
                l.add(""); l.add("&e클릭: 키를 마음대로 바꾸기");
                return ghost("&e&l키 설정", l);
            }
            case "wallet" -> { return ghost("&6&l지갑", List.of("&6골드 &f" + String.format("%,d", d.gold) + "G", "&d영혼석 &f" + d.souls + "개", "",
                    "&7골드: 몬스터·퀘스트·판매", "&7영혼석: 보스·강한 몬스터 (대장장이 신화 제작)", "&7친구에게 보내기: &f/송금 닉네임 금액")); }
            case "job" -> {
                if (j == null) return ghost("&6&l직업", List.of("&7아직 직업이 없어요", "&7마을 밖 직업 스승을 찾아가 시험을 통과하세요", "", "&e클릭: 직업 스승 목록"));
                return ghost("&6&l직업 · " + j.name(), List.of("&7" + Jobs.tierName(j.tier()) + " 직업", "&7직업은 바꿀 수 없어요", "", "&e클릭: 전직 창"));
            }
            case "skill" -> { return ghost("&d&l스킬", List.of("&7배운 스킬 " + d.skills.size() + "개", "&7스킬을 Q·F 키에 넣기", "", "&e클릭")); }
            case "stat" -> { return ghost("&b&l스탯", List.of("&7남은 포인트: " + (d.points > 0 ? "&6" : "&f") + d.points, "", "&e클릭: 스탯 올리기")); }
            case "journal" -> {
                Village.Main q = Village.current(d);
                return ghost("&a&l퀘스트", List.of("&6메인: &f" + (q == null ? "완료" : q.title()), "&7" + C.strip(Village.progress(p, d)),
                        "&7반복 의뢰 " + d.quests.size() + "개 진행 중", "", "&e클릭: 퀘스트 일지 (우클릭으로 포기)"));
            }
            case "enhance" -> { return ghost("&5&l장비 · 강화", List.of("&7손에 든 장비를 강화석으로 강화", "&7+15까지 · 단계마다 스탯 +8%", "", "&e클릭")); }
            case "nav" -> {
                String now = d.navName == null ? "&8없음" : "&b" + d.navName;
                return ghost("&b&l길찾기", List.of("&7지금 안내 중: " + now, "&7메인 퀘스트·스승·사냥터로 안내", "", "&e클릭"));
            }
            case "advance" -> {
                if (j == null) return ghost("&e&l전직", List.of("&7직업을 먼저 얻으세요"));
                int t = j.tier(), need = t == 1 ? Jobs.TIER2_LEVEL : Jobs.TIER3_LEVEL;
                String s = t >= 3 ? "&a최종 전직 완료!" : d.level >= need ? "&a" + Jobs.tierName(t + 1) + " 전직 가능!" : "&7" + Jobs.tierName(t + 1) + " 전직: Lv." + need;
                return ghost("&e&l전직", List.of(s, "", "&e클릭"));
            }
            case "map" -> { return ghost("&6&l지도", List.of("&7세계 지도 + 스승 지도 아이템 받기", "&7(지역 이름·적정 레벨·직업 스승 표시)", "", "&e클릭")); }
            case "settings" -> { return ghost("&7&l설정", List.of("&7화면 표시 · 피해 숫자 켜고 끄기")); }
            case "help" -> { return ghost("&d&l도움말", List.of("&7조작법과 처음 할 일", "", "&e클릭")); }
            case "region" -> { return ghost("&a&l사냥터", List.of("&7지역별 적정 레벨 · 몬스터 · 보스", "", "&e클릭")); }
            case "boss" -> {
                List<String> l = new ArrayList<>();
                for (MobManager.RegionDef r : pl.mobs().regions.values()) {
                    MobManager.MobDef b = r.boss() == null ? null : pl.mobs().mobs.get(r.boss());
                    if (b != null) l.add(b.display() + " &7- " + C.strip(r.name()) + " Lv." + r.max());
                }
                l.add("");
                l.add("&7보스는 그 지역에서 가끔 나타나요");
                return ghost("&4&l보스", l);
            }
            case "rank" -> {
                List<String> l = new ArrayList<>(ranking(8));
                l.add("");
                l.add("&e클릭: 채팅에 순위 보기");
                return ghost("&b&l랭킹 &7(레벨)", l);
            }
            case "wander" -> {
                List<String> l = new ArrayList<>();
                l.add(Wander.here() != null ? "&a지금 시작 마을 광장에 있어요!" : "&7지금은 없어요");
                l.add("&7" + Wander.leftText());
                l.add("&730분마다 와서 10분 동안 귀한 장비를 팔아요");
                if (Wander.here() != null) { l.add(""); l.add("&e클릭: 길찾기"); }
                return ghost("&6&l떠돌이 상인", l);
            }
            case "story" -> {
                List<String> l = new ArrayList<>();
                Village.Main q = Village.current(d);
                if (q == null) l.add("&a모든 이야기를 끝냈어요!");
                else {
                    l.add("&f[" + (d.mainStep + 1) + "/" + Village.MAIN.size() + "] " + q.title());
                    l.addAll(Gui.wrap("&7" + q.story(), 30));
                    l.add("");
                    l.add("&f목표: " + Village.progress(p, d));
                    l.add("&e클릭: 목적지로 길찾기");
                }
                return ghost("&c&l메인 스토리", l);
            }
            case "mount" -> {
                List<String> l = new ArrayList<>();
                l.add("&7가진 탈것 " + d.mounts.size() + "개 / " + Mounts.Type.values().length);
                l.add("&7부르는 키: &f" + Keys.label(p, d, Keys.MOUNT));
                l.add(""); l.add("&e클릭: 탈것 고르기");
                return ghost("&6&l탈것", l);
            }
            case "weapon" -> { return ghost("&f&l직업 무기 받기", List.of("&7내 직업 기본 무기를 잃어버렸을 때", "&7(쓸 수 있는 무기가 없을 때만)", "", "&e클릭")); }
            default -> { return ghost(id, List.of()); }
        }
    }

    /** 레벨 순위 (저장된 플레이어 파일 + 접속 중) */
    public static List<String> ranking(int n) {
        JobRPG pl = JobRPG.get();
        Map<String, int[]> all = new HashMap<>();
        File dir = new File(pl.getDataFolder(), "players");
        File[] fs = dir.listFiles((x, name) -> name.endsWith(".yml"));
        if (fs != null) for (File f : fs) {
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f);
            String nm = y.getString("name");
            if (nm != null) all.put(nm, new int[]{y.getInt("level", 1), (int) y.getDouble("xp")});
        }
        for (Player o : Bukkit.getOnlinePlayers()) { PlayerData d = pl.data(o); all.put(o.getName(), new int[]{d.level, (int) d.xp}); }
        List<Map.Entry<String, int[]>> list = new ArrayList<>(all.entrySet());
        list.sort((a, b) -> a.getValue()[0] != b.getValue()[0] ? b.getValue()[0] - a.getValue()[0] : b.getValue()[1] - a.getValue()[1]);
        List<String> out = new ArrayList<>();
        String[] medal = {"&6&l1위", "&f&l2위", "&c&l3위"};
        for (int i = 0; i < Math.min(n, list.size()); i++)
            out.add((i < 3 ? medal[i] : "&7" + (i + 1) + "위") + " &f" + list.get(i).getKey() + " &eLv." + list.get(i).getValue()[0]);
        if (out.isEmpty()) out.add("&7아직 기록이 없어요");
        return out;
    }

    private static void help(Player p) {
        p.sendMessage(C.t("&6&l===== JobRPG 도움말 ====="));
        p.sendMessage(C.t("&e1. &f마을 대장장이에게 말을 걸어 메인 퀘스트를 시작하세요"));
        p.sendMessage(C.t("&e2. &f/직업 → 마을 밖 직업 스승을 찾아가 입문 시험 → 직업 얻기 &7(한 번 정하면 못 바꿔요)"));
        p.sendMessage(C.t("&e3. &f스킬 키: &eQ &7· &eF &7· &e웅크리기+Q &7· &e웅크리기+F &8(직업 무기를 들고 있어야 함)"));
        p.sendMessage(C.t("&e4. &f몬스터를 잡으면 경험치·골드·장비가 나와요. 상인에게 전리품을 팔 수 있어요"));
        p.sendMessage(C.t("&e5. &f/길찾기 로 어디든 안내 · 메뉴 → 지도 로 지도 받기"));
        p.sendMessage(C.t("&e6. &f기도술사: 웅크리고 가만히 있으면 신앙심이 차요"));
        p.sendMessage(C.t("&e7. &f탈것: 웅크리기 두 번(기본) 또는 /탈것 · 키는 메뉴 → 키 설정에서 마음대로"));
        p.sendMessage(C.t("&e8. &f직업 무기를 잃어버리면 /직업 무기"));
    }

    public static class Listen implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof Menu g)) return;
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != g.inv) return;
            String a = g.act.get(e.getRawSlot());
            if (a == null) return;
            PlayerData d = JobRPG.get().data(p);
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.6f);
            switch (a) {
                case "close" -> p.closeInventory();
                case "tab0" -> open(p, 0);
                case "tab1" -> open(p, 1);
                case "status" -> Status.open(p);
                case "keys" -> Keys.open(p);
                case "wallet" -> { p.closeInventory(); Commands.wallet(p); }
                case "job" -> { if (d.job == null) Gui.openJob(p); else Gui.openAdvance(p); }
                case "advance" -> { if (d.job == null) Gui.openJob(p); else Gui.openAdvance(p); }
                case "skill" -> Gui.openSkills(p);
                case "stat" -> Gui.openStat(p);
                case "journal" -> Gui.openJournal(p);
                case "enhance" -> Gui.openEnhance(p);
                case "nav", "story" -> Nav.open(p);
                case "map" -> { p.closeInventory(); WorldMaps.give(p); }
                case "settings" -> Gui.openSettings(p);
                case "help" -> { p.closeInventory(); help(p); }
                case "region" -> Gui.openRegions(p);
                case "rank" -> { p.closeInventory(); p.sendMessage(C.t("&b&l===== 레벨 랭킹 =====")); for (String s : ranking(10)) p.sendMessage(C.t(s)); }
                case "wander" -> { if (Wander.here() != null) { p.closeInventory(); Nav.set(p, Wander.here(), "떠돌이 상인"); } }
                case "weapon" -> { p.closeInventory(); p.performCommand("직업 무기"); }
                case "mount" -> Mounts.open(p, false);
                default -> {}
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
        }
    }
}
