package kr.jobrpg;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** 색코드(&a 등) 문자열을 Adventure 컴포넌트로 바꾸는 도우미 */
public final class C {
    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private C() {}

    public static Component t(String s) {
        return AMP.deserialize(s == null ? "" : s).decoration(TextDecoration.ITALIC, false);
    }

    /** 컴포넌트 → 색 없는 글자 */
    public static String plain(Component c) {
        return c == null ? "" : strip(AMP.serialize(c));
    }

    public static String strip(String s) {
        return s == null ? "" : s.replaceAll("&[0-9a-fk-orA-FK-OR]", "");
    }

    public static ItemStack item(Material mat, String name, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(t(name));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(t(s));
        m.lore(l);
        it.setItemMeta(m);
        return it;
    }

    public static String num(double v) {
        if (Math.abs(v - Math.round(v)) < 0.05) return String.valueOf(Math.round(v));
        return String.format("%.1f", v);
    }
}
