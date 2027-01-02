package kr.jobrpg;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * 화면 아래 체력·마나 바 (리소스팩 글꼴 jobrpg:hud).
 * 하트·배고픔 자리에 그려지고, 경험치는 바닐라 경험치 바(리소스팩으로 모양 변경)에 표시.
 *
 * 글꼴 규칙 (gen_hud.py 와 같아야 함)
 *  - 체력 바 41단계: U+E000 ~ U+E028, 마나 바: U+E100 ~ U+E128, 그림 폭 80px (글자 간격 81)
 *  - 빈칸: U+F801.. = -1,-2,-4,..,-128 / U+F821.. = +1,+2,..,+128
 *  - jobrpg:hudnum = 바 위에 쓰는 숫자 (바닐라 ascii 를 아래로 내린 것)
 */
public final class Hud {
    private Hud() {}

    private static final Key HUD = Key.key("jobrpg", "hud");
    private static final Key NUM = Key.key("jobrpg", "hudnum");
    private static final int BAR_W = 80, STEPS = 40;

    /** 바닐라 기본 글꼴 글자 폭(다음 글자까지 간격) 대략값 */
    public static int width(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            w += switch (c) {
                case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
                case 'l', '`' -> 3;
                case 't', 'I', '[', ']', '(', ')', ' ', '"', '*', '{', '}' -> 4;
                case 'f', 'k', '<', '>' -> 5;
                case '@', '~' -> 7;
                default -> c < 128 ? 6 : 9;
            };
        }
        return w;
    }

    /** n 픽셀만큼 옮기는 빈칸 글자들 (음수 = 왼쪽) */
    public static String space(int n) {
        StringBuilder b = new StringBuilder();
        int base = n < 0 ? 0xF801 : 0xF821;
        int v = Math.abs(n);
        for (int bit = 7; bit >= 0; bit--) {
            int amt = 1 << bit;
            while (v >= amt) { b.append((char) (base + bit)); v -= amt; }
        }
        return b.toString();
    }

    private static final Key GUI = Key.key("jobrpg", "gui");

    /**
     * 창 배경 그림 (조각 4x3, 각 44x42). 창 왼쪽(x=0)에서 시작해 x=176 에서 끝남.
     * si: 0,1 = 메뉴 쪽, 2 = 상태창 (gen_menu.py 와 같음)
     */
    public static Component screen(int si) {
        StringBuilder t = new StringBuilder();
        for (int r = 0; r < 3; r++) {
            for (int col = 0; col < 4; col++) t.append((char) (0xE500 + si * 16 + r * 4 + col)).append('\uF801');   // 44+1-1 = 44
            if (r < 2) t.append(space(-176));
        }
        return Component.text(t.toString()).font(GUI).color(net.kyori.adventure.text.format.NamedTextColor.WHITE);
    }

    private static Component bar(int base, double ratio, String text) {
        int step = (int) Math.round(Math.max(0, Math.min(1, ratio)) * STEPS);
        int w = width(text) - 1;
        int adv = BAR_W + 1;
        int before = (BAR_W - w) / 2 - adv;
        int after = adv - ((BAR_W - w) / 2) - (w + 1);
        return Component.text(String.valueOf((char) (base + step)) + space(before)).font(HUD)
                .append(Component.text(text).font(NUM))
                .append(Component.text(space(after)).font(HUD));
    }

    private static final Key DEFAULT = Key.key("minecraft", "default");

    /** 액션바 전체: 체력·마나 바 + 가운데 글줄(스킬 쿨타임이나 알림) */
    public static Component build(double hp, double maxHp, double mp, double maxMp, String line) {
        final int gap = 15;   // 왼쪽 바 c-88~c-8, 오른쪽 바 c+8~c+88
        int t = width(C.strip(line));
        int a = 88 - t / 2;
        int b = 89 + t / 2;
        return Component.empty()
                .append(Component.text(space(-a)).font(HUD))
                .append(bar(0xE000, hp / Math.max(1, maxHp), (int) Math.ceil(hp) + "/" + (int) Math.round(maxHp)))
                .append(Component.text(space(gap)).font(HUD))
                .append(bar(0xE100, mp / Math.max(1, maxMp), (int) mp + "/" + (int) Math.round(maxMp)))
                .append(Component.text(space(-b)).font(HUD))
                .append(C.t(line).font(DEFAULT));
    }

    public static void send(Player p, PlayerData d, String line) {
        JobRPG pl = JobRPG.get();
        p.sendActionBar(build(p.getHealth(), Fx.maxHp(p), d.mana, pl.stat(p, Stat.MP), line));
    }
}
