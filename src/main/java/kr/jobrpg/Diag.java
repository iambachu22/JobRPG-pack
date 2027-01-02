package kr.jobrpg;

import org.bukkit.Difficulty;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 리소스팩 적용 상태를 기억하고 알려 줌 (무기·몹 모양이 안 보일 때 원인 찾기용). */
public class Diag implements Listener {
    public static final Map<UUID, String> PACK = new HashMap<>();
    private final JobRPG pl;

    public Diag(JobRPG pl) { this.pl = pl; }

    @EventHandler
    public void onPack(PlayerResourcePackStatusEvent e) {
        Player p = e.getPlayer();
        String s = switch (e.getStatus()) {
            case SUCCESSFULLY_LOADED -> "&a적용 완료";
            case ACCEPTED -> "&e받는 중";
            case DOWNLOADED -> "&e다운로드 완료, 적용 중";
            case DECLINED -> "&c거절함 (서버 목록 > 서버 편집 > 서버 리소스팩: 사용)";
            case FAILED_DOWNLOAD -> "&c다운로드 실패 (인터넷/주소 문제)";
            case INVALID_URL -> "&c주소가 잘못됨 (server.properties 의 resource-pack)";
            case FAILED_RELOAD -> "&c적용 실패 (팩 파일 오류)";
            case DISCARDED -> "&7버려짐";
        };
        PACK.put(p.getUniqueId(), s);
        pl.getLogger().info("[리소스팩] " + p.getName() + " : " + C.strip(s));
        if (e.getStatus() != PlayerResourcePackStatusEvent.Status.ACCEPTED && e.getStatus() != PlayerResourcePackStatusEvent.Status.DOWNLOADED)
            p.sendMessage(C.t("&6[JobRPG] &f리소스팩: " + s));
    }

    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        // 플러그인 파일에 들어 있는 최신 팩 주소를 씀 (예전 config.yml 이 남아 있어도 최신 팩을 받게)
        org.bukkit.configuration.Configuration def = pl.getConfig().getDefaults();
        boolean custom = pl.getConfig().getBoolean("resource-pack.custom", false);
        String url = custom || def == null ? pl.getConfig().getString("resource-pack.url") : def.getString("resource-pack.url");
        String sha = custom || def == null ? pl.getConfig().getString("resource-pack.sha1") : def.getString("resource-pack.sha1");
        if (url == null || url.isBlank()) return;
        Player p = e.getPlayer();
        byte[] hash = hex(sha);
        Fx.later(20, () -> {
            if (!p.isOnline()) return;
            PACK.put(p.getUniqueId(), "&e보냄, 응답 기다리는 중");
            p.setResourcePack(url, hash, C.t("&6JobRPG 무기·몬스터 모양 팩 &7(꼭 받아야 접속 가능)"), true);
        });
    }

    private static byte[] hex(String s) {
        if (s == null || s.length() != 40) return null;
        byte[] b = new byte[20];
        for (int i = 0; i < 20; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return b;
    }

    public static void report(JobRPG pl, Player p) {
        MobManager mm = pl.mobs();
        MobManager.RegionDef reg = mm.regionAt(p.getLocation());
        int near = mm.countNear(p.getLocation(), 56);
        p.sendMessage(C.t("&6&l===== JobRPG 진단 ====="));
        p.sendMessage(C.t("&f월드: &e" + p.getWorld().getName() + (pl.mapWorld() != null && p.getWorld().equals(pl.mapWorld()) ? " &a(지도 월드 맞음)" : " &c(지도 월드 아님!)")));
        p.sendMessage(C.t("&f위치: &e" + p.getLocation().getBlockX() + ", " + p.getLocation().getBlockY() + ", " + p.getLocation().getBlockZ()
                + " &7· 지역 " + (reg == null ? "&c없음" : reg.name())));
        Difficulty df = p.getWorld().getDifficulty();
        p.sendMessage(C.t("&f난이도: " + (df == Difficulty.PEACEFUL ? "&c평화로움 (몹이 바로 사라짐! /difficulty normal)" : "&a" + df.name())));
        p.sendMessage(C.t("&f리소스팩: " + PACK.getOrDefault(p.getUniqueId(), "&c소식 없음 (팩을 못 받았을 수 있음)")));
        p.sendMessage(C.t("&f커스텀 몹: 전체 &e" + mm.activeCount() + " &7· 내 주변 &e" + near + " &7· 스폰 성공 " + mm.spawnOk + " / 실패 " + mm.spawnFail));
        p.sendMessage(C.t("&f마지막 스폰 시도: &7" + mm.lastSpawn));
    }
}
