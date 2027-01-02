package kr.jobrpg;

/** 피해 종류. PHYSICAL=물리피해(방어력으로 감소), MAGIC=주문력 피해(마법저항으로 감소), HOLY=기도(신성, 방어 무시) */
public enum DmgType {
    PHYSICAL("물리", "&6"),
    MAGIC("마법", "&9"),
    HOLY("신성", "&e");

    public final String label;
    public final String color;

    DmgType(String label, String color) {
        this.label = label;
        this.color = color;
    }
}
