package kr.jobrpg;

import org.bukkit.Material;

/** 8가지 스탯. perPoint = 스탯 포인트 1 투자 시 오르는 양 */
public enum Stat {
    AP("주문력", "&b", Material.AMETHYST_SHARD, 3.0, "마법 스킬 피해·회복량이 늘어남"),
    AD("물리피해", "&6", Material.IRON_SWORD, 2.0, "무기 공격·물리 스킬 피해가 늘어남"),
    SPEED("이동속도", "&f", Material.FEATHER, 1.0, "이동속도 % 증가 (최대 +80%)"),
    HP("체력", "&c", Material.RED_DYE, 5.0, "최대 체력 증가"),
    REGEN("체력재생", "&a", Material.GLISTERING_MELON_SLICE, 0.2, "초당 체력 회복량 증가"),
    MP("마나", "&9", Material.LAPIS_LAZULI, 6.0, "최대 마나 증가 (스킬을 쓸 때 마나 소모)"),
    DEF("물리방어", "&7", Material.IRON_CHESTPLATE, 2.0, "받는 물리 피해 감소 (100 = 절반)"),
    MR("마법방어", "&d", Material.AMETHYST_CLUSTER, 2.0, "받는 마법 피해 감소 (100 = 절반)");

    public final String label;
    public final String color;
    public final Material icon;
    public final double perPoint;
    public final String desc;

    Stat(String label, String color, Material icon, double perPoint, String desc) {
        this.label = label;
        this.color = color;
        this.icon = icon;
        this.perPoint = perPoint;
        this.desc = desc;
    }

    public String unit() {
        return this == SPEED ? "%" : this == REGEN ? "/초" : "";
    }
}
