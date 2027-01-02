package kr.jobrpg;

import net.kyori.adventure.title.Title;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 스킬 습득표. 직업마다 스킬 6개:
 *   Lv.1  기본 스킬 (자동)            Lv.10 두 번째 스킬 (자동)
 *   퀘스트 "스승의 시험" (Lv.15~)      Lv.40 + 2차 전직: 갈래 스킬 (자동)
 *   퀘스트 "전설의 시련" (Lv.60~, 2차)  Lv.70 + 3차 전직: 최종 직업 스킬 (자동)
 * 배운 스킬은 메뉴 → 스킬에서 키 4칸(Q, F, 웅크리기+Q, 웅크리기+F)에 넣어 씁니다.
 */
public final class SkillBook {
    private SkillBook() {}

    public static final String[] KEYS = {"Q", "F", "웅크리기+Q", "웅크리기+F"};

    /** skill 이 null 이면 아직 갈래를 안 골라서 정해지지 않은 칸 */
    public record Entry(String skill, boolean quest, int level, int tier, String questId, String label) {}

    public static List<Entry> entries(PlayerData d) {
        List<Entry> l = new ArrayList<>();
        String line = Jobs.line(d);
        if (line == null) return l;
        List<Jobs.JobDef> chain = Jobs.chain(d.job);
        l.add(new Entry(line, false, 1, 1, null, "Lv.1 달성"));
        l.add(new Entry(line + "_l2", false, 10, 1, null, "Lv.10 달성"));
        l.add(new Entry(line + "_q1", true, 15, 1, "trial_" + line, "메인 퀘스트: 스승의 시험 (Lv.15~, 대장장이)"));
        l.add(new Entry(chain.size() >= 2 ? chain.get(1).id() : null, false, 40, 2, null, "2차 전직 + Lv.40"));
        l.add(new Entry(line + "_q2", true, 60, 2, "legend2_" + line, "메인 퀘스트: 전설의 시련 II (Lv.60~, 대장장이)"));
        l.add(new Entry(chain.size() >= 3 ? chain.get(2).id() : null, false, 70, 3, null, "3차 전직 + Lv.70"));
        return l;
    }

    /** 레벨·전직 조건을 채운 자동 습득 스킬을 배움 */
    public static void checkAuto(Player p) {
        PlayerData d = JobRPG.get().data(p);
        int tier = Jobs.tier(d);
        for (Entry e : entries(d)) {
            if (e.quest || e.skill == null || d.skills.contains(e.skill)) continue;
            if (d.level >= e.level && tier >= e.tier) learn(p, e.skill);
        }
    }

    public static void learn(Player p, String skillId) {
        PlayerData d = JobRPG.get().data(p);
        Skills.Skill s = Skills.get(skillId);
        if (s == null || !d.skills.add(skillId)) return;
        int slot = -1;
        for (int i = 0; i < 4; i++) if (d.slots[i] == null) { d.slots[i] = skillId; slot = i; break; }
        p.showTitle(Title.title(C.t("&b&l새 스킬 습득!"), C.t("&f" + s.name() + (slot >= 0 ? " &7→ [" + Keys.label(p, JobRPG.get().data(p), slot) + "]" : " &7(메뉴 → 스킬에서 키에 넣으세요)")),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(500))));
        p.sendMessage(C.t("&b[스킬] &f" + s.name() + " &8- " + s.desc()));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.6f);
        Fx.particle(p.getLocation().add(0, 1, 0), Particle.ENCHANT, 60, 0.6, 0.5);
    }

    /** 직업이 바뀌거나 초기화되면 키 정리 */
    public static void cleanup(PlayerData d) {
        List<String> valid = new ArrayList<>();
        for (Entry e : entries(d)) if (e.skill != null) valid.add(e.skill);
        d.skills.retainAll(valid);
        for (int i = 0; i < 4; i++) if (d.slots[i] != null && !d.skills.contains(d.slots[i])) d.slots[i] = null;
    }
}
