package kr.jobrpg;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 파티 (최대 5명): /파티 초대 · 수락 · 거절 · 나가기 · 추방 · 목록 · 채팅
 * - 파티원끼리는 서로 공격 안 됨
 * - 몬스터를 잡으면 40칸 안 파티원도 경험치 60% 를 받음
 * - 던전은 파티 전체가 함께 들어감
 */
public final class Party {
    private Party() {}

    public static final int MAX = 5;

    public static final class P {
        public UUID leader;
        public final Set<UUID> members = new LinkedHashSet<>();
    }

    private static final Map<UUID, P> BY_PLAYER = new HashMap<>();
    private static final Map<UUID, UUID> INVITE = new HashMap<>();   // 받은 사람 → 보낸 사람
    private static final Map<UUID, Long> INVITE_AT = new HashMap<>();

    public static P of(Player p) { return BY_PLAYER.get(p.getUniqueId()); }

    public static boolean same(Player a, Player b) {
        P pa = BY_PLAYER.get(a.getUniqueId());
        return pa != null && pa == BY_PLAYER.get(b.getUniqueId());
    }

    public static List<Player> online(P party) {
        List<Player> out = new ArrayList<>();
        for (UUID u : party.members) { Player p = Bukkit.getPlayer(u); if (p != null) out.add(p); }
        return out;
    }

    /** 나 포함, 가까운 파티원 */
    public static List<Player> near(Player p, double r) {
        List<Player> out = new ArrayList<>();
        P party = of(p);
        if (party == null) { out.add(p); return out; }
        for (Player o : online(party))
            if (o.getWorld() == p.getWorld() && o.getLocation().distanceSquared(p.getLocation()) <= r * r) out.add(o);
        return out;
    }

    private static void msg(P party, String m) { for (Player o : online(party)) o.sendMessage(C.t("&a[파티] &f" + m)); }

    public static void command(Player p, String[] a) {
        if (a.length == 0) { help(p); return; }
        switch (a[0]) {
            case "초대", "invite" -> {
                if (a.length < 2) { p.sendMessage(C.t("&c/파티 초대 닉네임")); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null || t == p) { p.sendMessage(C.t("&c접속 중인 다른 플레이어를 적어 주세요")); return; }
                if (of(t) != null) { p.sendMessage(C.t("&c" + t.getName() + " 님은 이미 파티에 있어요")); return; }
                P party = of(p);
                if (party == null) {
                    party = new P();
                    party.leader = p.getUniqueId();
                    party.members.add(p.getUniqueId());
                    BY_PLAYER.put(p.getUniqueId(), party);
                }
                if (!party.leader.equals(p.getUniqueId())) { p.sendMessage(C.t("&c파티장만 초대할 수 있어요")); return; }
                if (party.members.size() >= MAX) { p.sendMessage(C.t("&c파티는 " + MAX + "명까지예요")); return; }
                INVITE.put(t.getUniqueId(), p.getUniqueId());
                INVITE_AT.put(t.getUniqueId(), System.currentTimeMillis());
                p.sendMessage(C.t("&a[파티] &f" + t.getName() + " &7님을 초대했어요"));
                t.sendMessage(C.t("&a[파티] &f" + p.getName() + " &7님이 파티에 초대했어요. &e/파티 수락 &7또는 &c/파티 거절 &8(60초)"));
            }
            case "수락", "accept" -> {
                UUID from = INVITE.remove(p.getUniqueId());
                Long at = INVITE_AT.remove(p.getUniqueId());
                Player l = from == null ? null : Bukkit.getPlayer(from);
                if (l == null || at == null || System.currentTimeMillis() - at > 60000) { p.sendMessage(C.t("&c받은 초대가 없어요")); return; }
                P party = of(l);
                if (party == null || party.members.size() >= MAX) { p.sendMessage(C.t("&c그 파티에 들어갈 수 없어요")); return; }
                party.members.add(p.getUniqueId());
                BY_PLAYER.put(p.getUniqueId(), party);
                msg(party, p.getName() + " &7님이 파티에 들어왔어요 (" + party.members.size() + "/" + MAX + ")");
            }
            case "거절", "deny" -> {
                UUID from = INVITE.remove(p.getUniqueId());
                INVITE_AT.remove(p.getUniqueId());
                Player l = from == null ? null : Bukkit.getPlayer(from);
                if (l != null) l.sendMessage(C.t("&7[파티] " + p.getName() + " 님이 초대를 거절했어요"));
                p.sendMessage(C.t("&7초대를 거절했어요"));
            }
            case "나가기", "leave" -> leave(p);
            case "추방", "kick" -> {
                P party = of(p);
                if (party == null || !party.leader.equals(p.getUniqueId()) || a.length < 2) { p.sendMessage(C.t("&c파티장만 /파티 추방 닉네임")); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null || !party.members.contains(t.getUniqueId()) || t == p) { p.sendMessage(C.t("&c파티원이 아니에요")); return; }
                leave(t);
                t.sendMessage(C.t("&c파티에서 추방되었어요"));
            }
            case "목록", "list" -> {
                P party = of(p);
                if (party == null) { p.sendMessage(C.t("&7파티에 없어요. &f/파티 초대 닉네임")); return; }
                p.sendMessage(C.t("&a&l===== 파티 (" + party.members.size() + "/" + MAX + ") ====="));
                for (UUID u : party.members) {
                    Player o = Bukkit.getPlayer(u);
                    PlayerData d = o == null ? null : JobRPG.get().data(o);
                    Jobs.JobDef j = d == null ? null : Jobs.get(d.job);
                    p.sendMessage(C.t((u.equals(party.leader) ? "&6★ " : "&7- ") + (o == null ? "&8(접속 안 함)" : "&f" + o.getName() + " &7Lv." + d.level + " " + (j == null ? "" : j.name())
                            + " &c❤ " + (int) o.getHealth() + "/" + (int) Fx.maxHp(o))));
                }
            }
            case "채팅", "chat", "c" -> {
                P party = of(p);
                if (party == null || a.length < 2) { p.sendMessage(C.t("&c/파티 채팅 할 말")); return; }
                String m = String.join(" ", java.util.Arrays.copyOfRange(a, 1, a.length));
                for (Player o : online(party)) o.sendMessage(C.t("&a[파티] &f" + p.getName() + "&7: &f").append(net.kyori.adventure.text.Component.text(m)));
            }
            default -> help(p);
        }
    }

    public static void leave(Player p) {
        P party = BY_PLAYER.remove(p.getUniqueId());
        if (party == null) { p.sendMessage(C.t("&7파티에 없어요")); return; }
        party.members.remove(p.getUniqueId());
        p.sendMessage(C.t("&7파티에서 나왔어요"));
        if (party.members.isEmpty()) return;
        if (party.leader.equals(p.getUniqueId())) party.leader = party.members.iterator().next();
        if (party.members.size() == 1) {
            Player last = Bukkit.getPlayer(party.members.iterator().next());
            BY_PLAYER.remove(party.members.iterator().next());
            if (last != null) last.sendMessage(C.t("&7[파티] 혼자 남아 파티가 해산되었어요"));
            return;
        }
        Player nl = Bukkit.getPlayer(party.leader);
        msg(party, p.getName() + " &7님이 나갔어요" + (nl != null ? " &8(파티장: " + nl.getName() + ")" : ""));
    }

    private static void help(Player p) {
        p.sendMessage(C.t("&a&l===== 파티 ====="));
        p.sendMessage(C.t("&f/파티 초대 닉네임 &7· &f/파티 수락 &7· &f/파티 거절"));
        p.sendMessage(C.t("&f/파티 나가기 &7· &f/파티 추방 닉네임 &7· &f/파티 목록 &7· &f/파티 채팅 할말"));
        p.sendMessage(C.t("&8파티원끼리는 공격이 안 되고, 근처 파티원은 경험치를 나눠 받아요. 던전도 함께 들어가요"));
    }

    /** 경험치 나눔: 잡은 사람 외 40칸 안 파티원에게 60% */
    public static void shareXp(Player killer, double xp) {
        P party = of(killer);
        if (party == null) return;
        for (Player o : near(killer, 40)) if (o != killer) JobRPG.get().giveXp(o, xp * 0.6);
    }
}
