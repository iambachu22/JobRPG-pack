package kr.jobrpg;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 화면 오른쪽 정보판: 직업·레벨·골드·영혼석·지역·메인 퀘스트·반복 의뢰·길찾기.
 * 1초마다 새로 그림. 설정에서 끌 수 있음.
 */
public final class Sidebar {
    private Sidebar() {}

    private static final Map<UUID, Scoreboard> BOARDS = new HashMap<>();
    private static final String[] KEYS = new String[15];

    static {
        String hex = "0123456789abcdef";
        for (int i = 0; i < 15; i++) KEYS[i] = "§" + hex.charAt(i) + "§r";
    }

    public static void start(JobRPG pl) {
        Bukkit.getScheduler().runTaskTimer(pl, () -> { for (Player p : Bukkit.getOnlinePlayers()) update(p); }, 40, 20);
    }

    public static void remove(Player p) {
        BOARDS.remove(p.getUniqueId());
        p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    private static String cut(String s, int n) {
        String plain = C.strip(s);
        return plain.length() <= n ? s : plain.substring(0, n - 1) + "…";
    }

    public static void update(Player p) {
        JobRPG pl = JobRPG.get();
        PlayerData d = pl.data(p);
        if (!d.showSide) {
            if (BOARDS.containsKey(p.getUniqueId())) remove(p);
            return;
        }
        Scoreboard sb = BOARDS.get(p.getUniqueId());
        if (sb == null || p.getScoreboard() != sb) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective o = sb.registerNewObjective("jobrpg", Criteria.DUMMY, C.t("&6&l✦ JobRPG ✦"));
            o.setDisplaySlot(DisplaySlot.SIDEBAR);
            o.numberFormat(NumberFormat.blank());
            BOARDS.put(p.getUniqueId(), sb);
            p.setScoreboard(sb);
        }
        Objective o = sb.getObjective("jobrpg");
        if (o == null) return;

        List<String> lines = new ArrayList<>();
        Jobs.JobDef j = Jobs.get(d.job);
        int need = (int) PlayerData.xpNeed(d.level);
        int pct = d.level >= Jobs.MAX_LEVEL ? 100 : (int) Math.floor(d.xp * 100 / Math.max(1, need));
        lines.add("&7직업 " + (j == null ? "&8없음 (/직업)" : "&f" + j.name()));
        Titles.Title tt = Titles.of(d);
        if (tt != null) lines.add("&7칭호 " + tt.name());
        lines.add("&7레벨 &eLv." + d.level + " &8(" + pct + "%)");
        lines.add("&6골드 &f" + String.format("%,d", d.gold) + "G");
        lines.add("&d영혼석 &f" + d.souls);
        lines.add(" ");
        // 지역
        boolean safe = p.getWorld().equals(pl.mapWorld())
                && p.getLocation().distanceSquared(p.getWorld().getSpawnLocation()) < (VillageBuilder.RADIUS + 2) * (VillageBuilder.RADIUS + 2);
        MobManager.RegionDef reg = pl.mobs().regionAt(p.getLocation());
        lines.add("&7지역 " + (safe ? "&e시작 마을 &8(안전)" : reg == null ? "&8-" : reg.name() + " &8Lv." + reg.min() + "~" + reg.max()));
        lines.add("  ");
        // 퀘스트
        if (d.job == null && d.jobQuest != null) {
            Trainers.Trainer t = Trainers.ALL.get(d.jobQuest);
            Jobs.JobDef tj = Jobs.get(d.jobQuest);
            lines.add("&e▶ 입문 시험 &7(" + (tj == null ? "" : tj.name()) + ")");
            lines.add(t != null && d.jobProg >= t.target() ? "&a스승에게 돌아가기!" : "&f몬스터 " + d.jobProg + " / " + (t == null ? "?" : t.target()));
        }
        Village.Main mq = Village.current(d);
        lines.add("&6▶ 메인 &f" + (mq == null ? "완료!" : cut(mq.title(), 12)));
        if (mq != null) lines.add(cut("&7" + C.strip(Village.progress(p, d)), 20));
        if (!d.quests.isEmpty()) {
            Map.Entry<String, Integer> first = d.quests.entrySet().iterator().next();
            Quests.Quest q = Quests.ALL.get(first.getKey());
            lines.add("&b▶ 의뢰 " + d.quests.size() + "개");
            if (q != null) lines.add(cut("&7" + C.strip(q.name()), 12) + " &f" + Math.min(first.getValue(), q.target()) + "/" + q.target());
        }
        String nav = Nav.hudText(p, d);
        if (nav != null) { lines.add("   "); lines.add(cut(nav, 22)); }
        if (Wander.here() != null) lines.add("&d떠돌이 상인 방문 중!");
        Party.P party = Party.of(p);
        if (party != null) {
            lines.add("     ");
            lines.add("&a▶ 파티 " + party.members.size() + "명");
            for (Player pm : Party.online(party)) if (pm != p)
                lines.add(cut("&f" + pm.getName(), 10) + " &c" + (int) pm.getHealth() + "&8/" + (int) Fx.maxHp(pm));
        }
        lines.add("    ");
        lines.add("&8/메뉴 · /길찾기");

        int n = Math.min(15, lines.size());
        for (int i = 0; i < 15; i++) {
            if (i < n) {
                Score s = o.getScore(KEYS[i]);
                s.setScore(n - i);
                s.customName(C.t(lines.get(i)));
            } else sb.resetScores(KEYS[i]);
        }
    }
}
