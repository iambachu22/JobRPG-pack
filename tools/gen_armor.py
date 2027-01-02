"""JobRPG 갑옷 5세트: 입었을 때 모습(equipment) + 아이콘(32x32) + 아이템 모델.
id: jobrpg:armor_<등급>  (Items.java 와 같아야 함)"""
import json, math, os, random
from PIL import Image, ImageDraw

SETS = [  # 이름, 기본색, 어두운색, 밝은색, 장식색, 보석
    ("방랑자의", (140, 92, 54), (92, 58, 34), (186, 132, 84), (210, 190, 140), None),
    ("수비대", (150, 156, 166), (96, 102, 112), (206, 212, 220), (120, 90, 60), None),
    ("푸른 기사의", (70, 110, 190), (36, 62, 120), (140, 180, 240), (230, 190, 80), (120, 220, 255)),
    ("황혼의", (70, 44, 100), (36, 22, 54), (130, 90, 170), (200, 120, 255), (230, 140, 255)),
    ("용린", (230, 170, 50), (150, 90, 20), (255, 230, 140), (200, 40, 40), (255, 60, 50)),
]
SLOTS = ["helmet", "chestplate", "leggings", "boots"]


def fill(px, box, col, pat=None, g=0):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = col
            if pat:
                c = pat(x - x0, y - y0, x1 - x0, y1 - y0, g) or col
            px[x, y] = c + (255,)


def pattern(base, dark, hi, acc, gem):
    def f(x, y, w, h, g):
        if g == 0:   # 가죽: 바느질
            if (x + y) % 5 == 0 and y % 3 == 1: return acc
            if y == 0 or x == 0: return hi
            if y == h - 1 or x == w - 1: return dark
        elif g == 1:  # 사슬: 고리 무늬
            if (x % 2 == 0) ^ (y % 2 == 0): return dark
            if y == 0: return hi
        elif g == 2:  # 판금 + 금테
            if y == 0 or y == h - 1: return acc
            if x == 0: return hi
            if x == w - 1: return dark
        elif g == 3:  # 룬이 빛나는 어둠
            if y == 0 or y == h - 1: return dark
            if (x * 7 + y * 3) % 11 == 0: return acc
            if x == 0: return hi
        else:         # 용 비늘
            if ((x + (y // 2) % 2) % 2 == 0) and y % 2 == 0: return hi
            if y % 2 == 1 and x % 2 == 1: return dark
            if y == 0: return acc
        return None
    return f


def equip_layers(g):
    base, dark, hi, acc, gem = SETS[g][1:]
    pat = pattern(base, dark, hi, acc, gem)
    l1 = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    p = l1.load()
    # 투구 (머리 8x8x8, 약간 크게 그려짐)
    for box in [(8, 0, 16, 8), (16, 0, 24, 8), (0, 8, 8, 16), (8, 8, 16, 16), (16, 8, 24, 16), (24, 8, 32, 16)]:
        fill(p, box, base, pat, g)
    # 얼굴 구멍(눈 틈)
    for x in range(10, 14 + (0 if g >= 2 else 0)):
        p[x, 11] = (0, 0, 0, 0)
    if g < 2:
        for y in range(11, 16):
            for x in range(10, 14):
                p[x, y] = (0, 0, 0, 0)
    if gem:
        p[11, 9] = gem + (255,); p[12, 9] = gem + (255,)
    # 투구 장식 (영웅: 뿔 느낌, 전설: 왕관 테)
    if g >= 3:
        for x in range(8, 16):
            p[x, 8] = acc + (255,)
    # 흉갑 몸통 + 팔
    for box in [(20, 16, 28, 20), (28, 16, 36, 20), (16, 20, 20, 32), (20, 20, 28, 32), (28, 20, 32, 32), (32, 20, 40, 32)]:
        fill(p, box, base, pat, g)
    for box in [(44, 16, 48, 20), (48, 16, 52, 20), (40, 20, 44, 32), (44, 20, 48, 32), (48, 20, 52, 32), (52, 20, 56, 32)]:
        fill(p, box, base, pat, g)
    # 가슴 문양
    if g >= 2:
        for y in range(22, 30):
            p[23, y] = acc + (255,); p[24, y] = acc + (255,)
        for x in range(21, 27):
            p[x, 24] = acc + (255,)
        if gem: p[23, 24] = gem + (255,); p[24, 24] = gem + (255,)
    else:
        for x in range(20, 28):
            p[x, 30] = dark + (255,)
    # 장화 (다리 아래쪽 4칸)
    for box in [(8, 16, 12, 20), (0, 28, 4, 32), (4, 28, 8, 32), (8, 28, 12, 32), (12, 28, 16, 32)]:
        fill(p, box, dark if g != 4 else base, pat, g)
    # 레이어 2: 각반 (몸통 아래 + 다리)
    l2 = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    q = l2.load()
    for box in [(20, 16, 28, 20), (28, 16, 36, 20), (16, 26, 20, 32), (20, 26, 28, 32), (28, 26, 32, 32), (32, 26, 40, 32)]:
        fill(q, box, dark, pat, g)
    for box in [(4, 16, 8, 20), (8, 16, 12, 20), (0, 20, 4, 30), (4, 20, 8, 30), (8, 20, 12, 30), (12, 20, 16, 30)]:
        fill(q, box, base, pat, g)
    if g >= 2:
        for y in range(21, 29):
            q[5, y] = acc + (255,)
    return l1, l2


def icon(g, slot):
    base, dark, hi, acc, gem = SETS[g][1:]
    im = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    def P(pts, c): d.polygon(pts, fill=c + (255,))
    if slot == "helmet":
        P([(24, 70), (24, 50), (40, 24), (64, 16), (88, 24), (104, 50), (104, 70), (92, 104), (36, 104)], base)
        P([(24, 50), (40, 24), (64, 16), (88, 24), (104, 50), (64, 44)], hi)
        d.rectangle([38, 60, 90, 70], fill=(20, 16, 24, 255))
        if g < 2: d.rectangle([52, 60, 76, 100], fill=(20, 16, 24, 255))
        if g >= 3: P([(58, 16), (64, 0), (70, 16)], acc)
        if g == 4:
            for x in (36, 92): P([(x - 8, 30), (x, 4), (x + 8, 30)], acc)
        if gem: d.ellipse([58, 30, 70, 42], fill=gem + (255,))
    elif slot == "chestplate":
        P([(20, 22), (46, 14), (64, 24), (82, 14), (108, 22), (118, 60), (100, 64), (96, 116), (32, 116), (28, 64), (10, 60)], base)
        P([(46, 14), (64, 24), (82, 14), (86, 40), (64, 50), (42, 40)], hi)
        d.line([(64, 30), (64, 112)], fill=dark + (255,), width=4)
        if g >= 2:
            d.rectangle([58, 44, 70, 100], fill=acc + (255,)); d.rectangle([44, 60, 84, 70], fill=acc + (255,))
        if gem: d.ellipse([56, 56, 72, 72], fill=gem + (255,))
        if g == 0:
            for y in range(40, 110, 12): d.line([(36, y), (44, y)], fill=acc + (255,), width=3)
    elif slot == "leggings":
        P([(28, 14), (100, 14), (104, 112), (74, 112), (64, 50), (54, 112), (24, 112)], base)
        d.rectangle([28, 14, 100, 30], fill=dark + (255,))
        if g >= 2: d.line([(40, 34), (40, 106)], fill=acc + (255,), width=5); d.line([(88, 34), (88, 106)], fill=acc + (255,), width=5)
        if gem: d.ellipse([58, 16, 70, 28], fill=gem + (255,))
    else:
        P([(18, 40), (50, 40), (50, 92), (60, 112), (14, 112), (14, 92)], base)
        P([(78, 40), (110, 40), (114, 92), (114, 112), (68, 112), (78, 92)], base)
        d.rectangle([18, 40, 50, 52], fill=hi + (255,)); d.rectangle([78, 40, 110, 52], fill=hi + (255,))
        if g >= 2:
            d.rectangle([14, 100, 60, 112], fill=acc + (255,)); d.rectangle([68, 100, 114, 112], fill=acc + (255,))
        if gem: d.ellipse([28, 60, 40, 72], fill=gem + (255,)); d.ellipse([88, 60, 100, 72], fill=gem + (255,))
    small = im.resize((32, 32), Image.BOX)
    px = small.load()
    for y in range(32):
        for x in range(32):
            r, gg, b, a = px[x, y]
            px[x, y] = (0, 0, 0, 0) if a < 110 else (min(255, int(r * 255 / a)), min(255, int(gg * 255 / a)), min(255, int(b * 255 / a)), 255)
    out = small.copy()
    op = out.load()
    for y in range(32):
        for x in range(32):
            if px[x, y][3] == 0 and any(0 <= x + dx < 32 and 0 <= y + dy < 32 and px[x + dx, y + dy][3] > 0
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                op[x, y] = (24, 18, 26, 255)
    return out


def build(assets_root):
    A = os.path.join(assets_root, "jobrpg")
    for sub in ("equipment", "textures/entity/equipment/humanoid", "textures/entity/equipment/humanoid_leggings",
                "textures/item/armor", "models/item/armor", "items/armor"):
        os.makedirs(os.path.join(A, sub), exist_ok=True)
    icons = {}
    for g in range(5):
        aid = f"armor_{g}"
        l1, l2 = equip_layers(g)
        l1.save(os.path.join(A, f"textures/entity/equipment/humanoid/{aid}.png"))
        l2.save(os.path.join(A, f"textures/entity/equipment/humanoid_leggings/{aid}.png"))
        json.dump({"layers": {"humanoid": [{"texture": f"jobrpg:{aid}"}], "humanoid_leggings": [{"texture": f"jobrpg:{aid}"}]}},
                  open(os.path.join(A, f"equipment/{aid}.json"), "w"))
        for s in SLOTS:
            nm = f"{g}_{s}"
            im = icon(g, s)
            icons[nm] = im
            im.save(os.path.join(A, f"textures/item/armor/{nm}.png"))
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"jobrpg:item/armor/{nm}"}},
                      open(os.path.join(A, f"models/item/armor/{nm}.json"), "w"))
            json.dump({"model": {"type": "minecraft:model", "model": f"jobrpg:item/armor/{nm}"}},
                      open(os.path.join(A, f"items/armor/{nm}.json"), "w"))
    return icons


def preview(icons, out):
    from PIL import ImageFont
    F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
    font = ImageFont.truetype(F, 15); title = ImageFont.truetype(F, 22)
    names = ["투구", "흉갑", "각반", "장화"]
    rgb = [(230, 230, 230), (120, 220, 120), (100, 160, 255), (190, 110, 255), (255, 190, 60)]
    W, H = 760, 90 + 5 * 130
    im = Image.new("RGB", (W, H), (30, 28, 36))
    d = ImageDraw.Draw(im)
    d.text((20, 18), "JobRPG 갑옷 세트 (몬스터 드롭 · 모든 직업 착용)", font=title, fill=(255, 230, 160))
    for g in range(5):
        y0 = 70 + g * 130
        d.text((20, y0 + 50), SETS[g][0] + " 세트", font=font, fill=rgb[g])
        for i, s in enumerate(SLOTS):
            x0 = 170 + i * 145
            d.rounded_rectangle((x0, y0, x0 + 130, y0 + 120), 10, fill=(44, 42, 52), outline=rgb[g], width=2)
            big = icons[f"{g}_{s}"].resize((80, 80), Image.NEAREST)
            im.paste(big, (x0 + 25, y0 + 6), big)
            d.text((x0 + 65, y0 + 102), SETS[g][0] + " " + names[i], font=ImageFont.truetype(F, 12), fill=rgb[g], anchor="mm")
    im.save(out)


if __name__ == "__main__":
    import sys
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    ic = build(os.path.join(root, "pack", "JobRPG-pack", "assets"))
    preview(ic, sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "armor-designs.png"))
