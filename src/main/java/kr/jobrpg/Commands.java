package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Commands implements TabExecutor {
    private final JobRPG pl;

    public Commands(JobRPG pl) { this.pl = pl; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String n = cmd.getName();
        if (n.equals("rpg")) return admin(s, a);
        if (!(s instanceof Player p)) { s.sendMessage("플레이어만 사용할 수 있습니다."); return true; }
        PlayerData d = pl.data(p);
        switch (n) {
            case "직업" -> {
                if (a.length > 0 && a[0].equals("무기")) {
                    if (d.job == null) { p.sendMessage(C.t("&c직업이 없습니다.")); return true; }
                    for (org.bukkit.inventory.ItemStack it : p.getInventory().getContents())
                        if (Items.canUse(p, it)) { p.sendMessage(C.t("&7이미 쓸 수 있는 무기를 갖고 있습니다.")); return true; }
                    pl.giveWeapon(p);
                    p.sendMessage(C.t("&a기본 무기를 받았습니다."));
                    return true;
                }
                if (d.job == null) { Gui.openJob(p); return true; }
                info(p, d);
            }
            case "메뉴" -> Gui.openMain(p);
            case "길찾기" -> Nav.open(p);
            case "상태창" -> Status.open(p);
            case "키설정" -> Keys.open(p);
            case "탈것" -> { if (a.length > 0 && (a[0].equals("타기") || a[0].equals("소환"))) Mounts.toggle(p); else Mounts.open(p, false); }
            case "지갑" -> wallet(p);
            case "송금" -> pay(p, d, a);
            case "파티" -> Party.command(p, a);
            case "거래소" -> Market.command(p, a);
            case "칭호" -> Titles.open(p);
            case "결투" -> Arena.duelCommand(p, a);
            case "전직" -> Gui.openAdvance(p);
            case "스탯" -> {
                if (a.length > 0 && a[0].equals("초기화")) {
                    if (System.currentTimeMillis() - d.resetAskAt > 10000) {
                        d.resetAskAt = System.currentTimeMillis();
                        int rc = Village.statResetCost(d);
                        p.sendMessage(C.t("&d[스탯 초기화] &7비용 " + (rc == 0 ? "&a무료 (첫 번째)" : "&6" + rc + "G") + "&7. 정말 하려면 10초 안에 &e/스탯 초기화 &7를 한 번 더 쳐 주세요"));
                    } else { d.resetAskAt = 0; Village.statReset(p); }
                } else Gui.openStat(p);
            }
            case "스킬" -> skills(p, d);
            default -> { return false; }
        }
        return true;
    }

    /** 지갑 보기 */
    public static void wallet(Player p) {
        PlayerData d = JobRPG.get().data(p);
        p.sendMessage(C.t("&6&l===== 지갑 ====="));
        p.sendMessage(C.t("&6골드 &f" + String.format("%,d", d.gold) + "G &8(몬스터·퀘스트·전리품 판매)"));
        p.sendMessage(C.t("&d영혼석 &f" + d.souls + "개 &8(보스·Lv.20 이상 몬스터 → 대장장이 신화 제작)"));
        p.sendMessage(C.t("&7친구에게 골드 보내기: &f/송금 닉네임 금액"));
    }

    /** 골드 보내기 */
    private void pay(Player p, PlayerData d, String[] a) {
        if (a.length < 2) { p.sendMessage(C.t("&c사용법: /송금 닉네임 금액")); return; }
        Player to = org.bukkit.Bukkit.getPlayerExact(a[0]);
        if (to == null) { p.sendMessage(C.t("&c접속 중인 플레이어만 받을 수 있어요: " + a[0])); return; }
        if (to == p) { p.sendMessage(C.t("&c자신에게는 보낼 수 없어요")); return; }
        long amt;
        try { amt = Long.parseLong(a[1].replace(",", "")); } catch (NumberFormatException ex) { p.sendMessage(C.t("&c금액은 숫자로 써 주세요")); return; }
        if (amt <= 0) { p.sendMessage(C.t("&c1G 이상 보내야 해요")); return; }
        if (d.gold < amt) { p.sendMessage(C.t("&c골드가 부족해요 (가진 골드 " + String.format("%,d", d.gold) + "G)")); return; }
        d.gold -= amt;
        pl.data(to).gold += amt;
        p.sendMessage(C.t("&6[송금] &f" + to.getName() + "&7님에게 &6" + String.format("%,d", amt) + "G &7보냈어요 (남은 골드 " + String.format("%,d", d.gold) + "G)"));
        to.sendMessage(C.t("&6[송금] &f" + p.getName() + "&7님이 &6" + String.format("%,d", amt) + "G &7를 보냈어요!"));
        to.playSound(to.getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
    }

    private void info(Player p, PlayerData d) {
        p.sendMessage(C.t("&6&m          &r &6&l내 정보 &6&m          "));
        List<Jobs.JobDef> chain = Jobs.chain(d.job);
        StringBuilder path = new StringBuilder();
        for (Jobs.JobDef j : chain) path.append(path.length() == 0 ? "" : " &7→ ").append("&e").append(j.name());
        p.sendMessage(C.t("&f직업: " + path));
        p.sendMessage(C.t("&fLv." + d.level + " &7(" + C.num(d.xp) + "/" + C.num(PlayerData.xpNeed(d.level)) + ")  &6남은 포인트 " + d.points));
        StringBuilder st = new StringBuilder();
        for (Stat s : Stat.values()) st.append(s.color).append(s.label).append(" ").append(C.num(pl.stat(p, s))).append(s.unit()).append("  ");
        p.sendMessage(C.t(st.toString()));
        int t = Jobs.tier(d);
        if (t < 3) p.sendMessage(C.t("&7다음 전직: Lv." + (t == 1 ? Jobs.TIER2_LEVEL : Jobs.TIER3_LEVEL) + " &8(/전직)"));
        p.sendMessage(C.t("&8/스탯 · /스킬 · /직업 무기"));
    }

    private void skills(Player p, PlayerData d) {
        if (d.job == null) { p.sendMessage(C.t("&c직업이 없습니다. /직업")); return; }
        p.sendMessage(C.t("&6&m        &r &6&l스킬 &6&m        &r &7(직업 무기를 들고 사용 · 키 설정은 메뉴 → 스킬)"));
        for (int i = 0; i < 4; i++) {
            Skills.Skill sk = d.slots[i] == null ? null : Skills.get(d.slots[i]);
            p.sendMessage(C.t("&a[" + Keys.label(p, d, i) + "] " + (sk == null ? "&8빈 칸" : "&f" + sk.name() + " &8(재사용 " + sk.cooldown() + "초)")));
        }
        p.sendMessage(C.t("&7습득 현황:"));
        for (SkillBook.Entry e : SkillBook.entries(d)) {
            Skills.Skill sk = e.skill() == null ? null : Skills.get(e.skill());
            boolean have = e.skill() != null && d.skills.contains(e.skill());
            p.sendMessage(C.t((have ? " &a✔ " : " &8✘ ") + (sk == null ? "&8???" : "&f" + sk.name()) + " &8- " + e.label()));
        }
    }

    private boolean admin(CommandSender s, String[] a) {
        if (!s.hasPermission("jobrpg.admin")) { s.sendMessage(C.t("&c권한이 없습니다.")); return true; }
        if (a.length == 0) {
            s.sendMessage(C.t("&6/rpg 레벨 <플레이어> <레벨> &7· &6/rpg 경험치 <플레이어> <양>"));
            s.sendMessage(C.t("&6/rpg 초기화 <플레이어> &7(직업·레벨·스탯 모두 초기화)"));
            s.sendMessage(C.t("&6/rpg 소환 <몹id> [레벨] &7· &6/rpg 지역 &7· &6/rpg 정리 &7· &6/rpg 리로드"));
            s.sendMessage(C.t("&6/rpg 장비 <종류> [등급] [레벨] &7(테스트용 장비·강화석 지급)"));
            s.sendMessage(C.t("&6/rpg npc <대장장이|상인|삭제> &7(내 자리에 퀘스트 NPC 세우기)"));
            return true;
        }
        switch (a[0]) {
            case "레벨", "경험치", "초기화" -> {
                if (a.length < 2) { s.sendMessage(C.t("&c플레이어 이름을 적어주세요.")); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { s.sendMessage(C.t("&c접속 중인 플레이어가 아닙니다.")); return true; }
                PlayerData d = pl.data(t);
                if (a[0].equals("초기화")) {
                    d.job = null; d.level = 1; d.xp = 0; d.points = 0; d.faith = 0;
                    d.skills.clear(); Arrays.fill(d.slots, null); d.quests.clear(); d.questsDone.clear();
                    Arrays.fill(d.alloc, 0);
                    pl.apply(t);
                    s.sendMessage(C.t("&a" + t.getName() + " 초기화 완료"));
                } else if (a.length >= 3) {
                    try {
                        if (a[0].equals("레벨")) {
                            int lv = Math.max(1, Math.min(Jobs.MAX_LEVEL, Integer.parseInt(a[2])));
                            int spent = 0;
                            for (int v : d.alloc) spent += v;
                            d.level = lv; d.xp = 0;
                            d.points = Math.max(0, (lv - 1) * 3 - spent);
                            pl.apply(t);
                            SkillBook.checkAuto(t);
                            s.sendMessage(C.t("&a" + t.getName() + " → Lv." + lv));
                        } else {
                            pl.giveXp(t, Double.parseDouble(a[2]));
                        }
                    } catch (NumberFormatException ex) { s.sendMessage(C.t("&c숫자를 적어주세요.")); }
                }
            }
            case "소환" -> {
                if (!(s instanceof Player p) || a.length < 2) { s.sendMessage(C.t("&c/rpg 소환 <몹id> [레벨]")); return true; }
                MobManager.MobDef def = pl.mobs().mobs.get(a[1]);
                if (def == null) { s.sendMessage(C.t("&c없는 몹입니다.")); return true; }
                int lv = 1;
                if (a.length > 2) try { lv = Integer.parseInt(a[2]); } catch (NumberFormatException ignored) {}
                MobManager.RegionDef reg = pl.mobs().regionAt(p.getLocation());
                pl.mobs().spawn(def, p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3)), lv, reg == null ? null : reg.id());
                s.sendMessage(C.t("&a" + def.display() + " &aLv." + lv + " 소환"));
            }
            case "골드", "영혼석" -> {
                if (!(s instanceof Player p) || a.length < 2) { s.sendMessage(C.t("&c/rpg " + a[0] + " <수량>")); return true; }
                long n = parse(a[1], 0);
                if (a[0].equals("골드")) pl.data(p).gold += n; else pl.data(p).souls += n;
                s.sendMessage(C.t("&a" + a[0] + " +" + n));
            }
            case "떠돌이" -> { Wander.arrive(); s.sendMessage(C.t("&d떠돌이 상인을 불렀습니다")); }
            case "스승캠프" -> { if (pl.mapWorld() != null) Trainers.buildAll(pl.mapWorld()); s.sendMessage(C.t("&a직업 스승 캠프를 다시 지었습니다")); }
            case "진단" -> {
                if (s instanceof Player p) {
                    Diag.report(pl, p);
                    ActiveMob near = null; double best = 1e9;
                    for (org.bukkit.entity.Entity en : p.getNearbyEntities(16, 16, 16)) {
                        ActiveMob am = pl.mobs().get(en);
                        if (am != null && en.getLocation().distanceSquared(p.getLocation()) < best) { best = en.getLocation().distanceSquared(p.getLocation()); near = am; }
                    }
                    if (near == null) s.sendMessage(C.t("&7근처 16칸 안에 커스텀 몹 없음"));
                    else {
                        org.bukkit.entity.ItemDisplay dd = near.display;
                        s.sendMessage(C.t("&e가까운 몹: &f" + near.def.id() + " &7모양=" + (dd != null && dd.isValid() ? "&a있음" : "&c없음")
                                + " &7모델=" + (dd == null ? "-" : String.valueOf(dd.getItemStack().getItemMeta().getItemModel()))
                                + " &7탑승=" + near.entity.getPassengers().size() + " &7높이보정=" + String.format("%.2f", near.offsetY)));
                    }
                }
            }
            case "지역" -> {
                if (!(s instanceof Player p)) return true;
                MobManager.RegionDef reg = pl.mobs().regionAt(p.getLocation());
                @SuppressWarnings("deprecation")
                String biome = p.getLocation().getBlock().getBiome().getKey().getKey();
                s.sendMessage(C.t("&f현재 지역: " + (reg == null ? "&7없음" : reg.name() + " &7(Lv." + reg.min() + "~" + reg.max() + ")") + " &8바이옴 " + biome));
                s.sendMessage(C.t("&7살아있는 커스텀 몹: " + pl.mobs().activeCount()));
            }
            case "장비" -> {
                if (!(s instanceof Player p) || a.length < 2) { s.sendMessage(C.t("&c/rpg 장비 <bow|staff|spear|dagger|axe|tome|hammer|shortbow|wand|scythe|armor|stone> [등급0~5 / 갑옷 세트0~9 / 강화석1~3] [레벨]")); return true; }
                int g = a.length > 2 ? parse(a[2], 0) : 0;
                int lv = a.length > 3 ? parse(a[3], 1) : pl.data(p).level;
                org.bukkit.inventory.ItemStack it;
                if (a[1].equalsIgnoreCase("stone")) it = Items.stone(Math.max(1, Math.min(3, g == 0 ? 1 : g)), 16);
                else if (a[1].equalsIgnoreCase("armor")) it = Items.armorSet(Items.Slot.values()[java.util.concurrent.ThreadLocalRandom.current().nextInt(4)], Math.max(0, Math.min(9, g)), lv);
                else {
                    Items.WType t;
                    try { t = Items.WType.valueOf(a[1].toUpperCase()); } catch (IllegalArgumentException ex) { s.sendMessage(C.t("&c종류 오류")); return true; }
                    it = Items.weapon(t, Math.max(0, Math.min(5, g)), lv);
                }
                p.getInventory().addItem(it);
                s.sendMessage(C.t("&a지급 완료"));
            }
            case "npc" -> {
                if (!(s instanceof Player p) || a.length < 2) { s.sendMessage(C.t("&c/rpg npc <대장장이|상인|삭제>")); return true; }
                switch (a[1]) {
                    case "대장장이" -> { Quests.spawnNpc(p.getLocation(), "blacksmith"); s.sendMessage(C.t("&a대장장이 NPC를 세웠습니다.")); }
                    case "상인" -> { Quests.spawnNpc(p.getLocation(), "merchant"); s.sendMessage(C.t("&a상인 NPC를 세웠습니다.")); }
                    case "삭제" -> s.sendMessage(C.t("&a근처 NPC " + Quests.removeNpcNear(p.getLocation(), 3) + "명을 지웠습니다."));
                    default -> s.sendMessage(C.t("&c/rpg npc <대장장이|상인|삭제>"));
                }
            }
            case "정리" -> {
                pl.mobs().removeAll();
                s.sendMessage(C.t("&a커스텀 몹을 모두 지웠습니다."));
            }
            case "리로드" -> {
                pl.reload();
                s.sendMessage(C.t("&a설정(config·mobs·regions)을 다시 불러왔습니다."));
            }
            default -> s.sendMessage(C.t("&c알 수 없는 명령. /rpg"));
        }
        return true;
    }

    private static int parse(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (cmd.getName().equals("직업") && a.length == 1) out.add("무기");
        if (cmd.getName().equals("스탯") && a.length == 1) out.add("초기화");
        if (cmd.getName().equals("거래소") && a.length == 1) out.addAll(java.util.List.of("등록", "내물건"));
        if (cmd.getName().equals("파티") && a.length == 1) out.addAll(java.util.List.of("초대", "수락", "거절", "나가기", "추방", "목록", "채팅"));
        if ((cmd.getName().equals("결투") || (cmd.getName().equals("파티") && a.length == 2)) && a.length <= 2) for (org.bukkit.entity.Player o : org.bukkit.Bukkit.getOnlinePlayers()) out.add(o.getName());
        if (cmd.getName().equals("결투") && a.length == 1) out.addAll(java.util.List.of("수락", "거절"));
        if (cmd.getName().equals("송금") && a.length == 1) for (org.bukkit.entity.Player o : org.bukkit.Bukkit.getOnlinePlayers()) out.add(o.getName());
        if (!cmd.getName().equals("rpg")) return out;
        if (a.length == 1) out.addAll(List.of("레벨", "경험치", "초기화", "소환", "장비", "npc", "지역", "진단", "떠돌이", "스승캠프", "골드", "영혼석", "정리", "리로드"));
        else if (a.length == 2 && a[0].equals("npc")) out.addAll(List.of("대장장이", "상인", "삭제"));
        else if (a.length == 2 && a[0].equals("장비")) out.addAll(List.of("bow", "staff", "spear", "dagger", "axe", "tome", "hammer", "shortbow", "wand", "scythe", "armor", "stone"));
        else if (a.length == 2 && a[0].equals("소환")) out.addAll(pl.mobs().mobs.keySet());
        else if (a.length == 2) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        String last = a.length == 0 ? "" : a[a.length - 1];
        out.removeIf(x -> !x.startsWith(last));
        return out;
    }
}
