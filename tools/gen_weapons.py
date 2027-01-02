#!/usr/bin/env python3
"""직업 무기 30종(6종류 x 5등급) + 강화석 3종 픽셀 아트(32x32)와 아이템 모델 생성."""
import json, math, os
from PIL import Image, ImageDraw, ImageFont

TYPES = ["bow", "staff", "spear", "dagger", "axe", "tome", "sword", "hammer"]
NAMES = {
    "bow": ["사냥꾼의 활", "참나무 장궁", "질풍의 활", "매의 눈 장궁", "천공궁 아스트라"],
    "staff": ["견습 지팡이", "은빛 성장", "빛의 홀", "대천사의 지팡이", "신성 지팡이 루미나"],
    "spear": ["병사의 창", "강철 장창", "뇌명의 창", "용아창", "천룡창 게이볼그"],
    "dagger": ["녹슨 단검", "흑철 단검", "핏빛 단검", "밤의 송곳니", "진조의 단검 크림슨"],
    "axe": ["나무꾼의 도끼", "강철 전투도끼", "수호자의 도끼", "성채 파괴자", "거신의 도끼 타이탄"],
    "tome": ["낡은 기도서", "은장 기도서", "성자의 기도서", "예언의 성전", "기적의 성전 에덴"],
    "sword": ["견습 장검", "기사의 장검", "바람가르기", "용살검 발뭉", "검신의 검 엑스칼리버"],
    "hammer": ["나무 망치", "강철 전투망치", "대지의 망치", "거인의 철퇴", "천둥신의 망치 묠니르"],
}
GRADES = ["일반", "고급", "희귀", "영웅", "전설"]
GRADE_RGB = [(230, 230, 230), (120, 220, 120), (100, 160, 255), (190, 110, 255), (255, 190, 60)]

# 등급별 색: 금속, 금속 밝은부분, 장식, 손잡이, 보석
PAL = [
    dict(metal=(150, 158, 168), hi=(200, 206, 212), acc=(120, 84, 50), grip=(96, 64, 38), gem=None),
    dict(metal=(196, 204, 212), hi=(236, 240, 244), acc=(60, 150, 70), grip=(80, 56, 36), gem=(110, 230, 120)),
    dict(metal=(160, 196, 238), hi=(220, 236, 255), acc=(40, 90, 190), grip=(50, 50, 80), gem=(90, 190, 255)),
    dict(metal=(196, 178, 236), hi=(236, 226, 255), acc=(110, 45, 180), grip=(40, 24, 60), gem=(220, 110, 255)),
    dict(metal=(255, 214, 110), hi=(255, 244, 190), acc=(200, 100, 30), grip=(110, 30, 30), gem=(255, 80, 60)),
]
SPECIAL = {  # 종류별 포인트 색 (희귀 이상)
    "dagger": (170, 20, 40), "bow": (120, 200, 255), "spear": (120, 220, 255),
    "axe": (210, 160, 60), "staff": (255, 240, 170), "tome": (255, 220, 120),
    "sword": (140, 220, 255), "hammer": (255, 230, 90),
}

N = 32


class Canvas:
    def __init__(self):
        self.px = {}

    def set(self, x, y, c):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < N and 0 <= y < N and c is not None:
            self.px[(x, y)] = c

    def line(self, x0, y0, x1, y1, c, w=1):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
        for i in range(n + 1):
            t = i / n
            x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t
            for dx in range(w):
                for dy in range(w):
                    self.set(x + dx - (w - 1) / 2, y + dy - (w - 1) / 2, c)

    def rect(self, x0, y0, x1, y1, c):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                self.set(x, y, c)

    def disc(self, cx, cy, r, c):
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            for y in range(int(cy - r - 1), int(cy + r + 2)):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r + 0.3:
                    self.set(x, y, c)

    def poly(self, pts, c):
        xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
        for x in range(int(min(xs)), int(max(xs)) + 1):
            for y in range(int(min(ys)), int(max(ys)) + 1):
                inside = False
                j = len(pts) - 1
                for i in range(len(pts)):
                    xi, yi = pts[i]; xj, yj = pts[j]
                    if ((yi > y + .5) != (yj > y + .5)) and (x + .5 < (xj - xi) * (y + .5 - yi) / (yj - yi + 1e-9) + xi):
                        inside = not inside
                    j = i
                if inside:
                    self.set(x, y, c)

    def image(self, outline=(28, 22, 26), sparkle=None):
        im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
        for (x, y), c in self.px.items():
            im.putpixel((x, y), (*c, 255))
        # 바깥 테두리
        out = im.copy()
        for x in range(N):
            for y in range(N):
                if im.getpixel((x, y))[3] == 0:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, ny = x + dx, y + dy
                        if 0 <= nx < N and 0 <= ny < N and im.getpixel((nx, ny))[3] > 0:
                            out.putpixel((x, y), (*outline, 255))
                            break
        if sparkle:
            for (x, y) in sparkle:
                out.putpixel((x, y), (255, 255, 230, 255))
        return out


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def draw(kind, g, pulling=False):
    p = PAL[g]
    cv = Canvas()
    gem = p["gem"]
    sp = SPECIAL[kind] if g >= 2 else p["acc"]
    if kind == "dagger":
        L = 14 + g  # 칼날 길이
        cv.line(6, 26, 10, 22, p["grip"], 2)
        cv.line(12, 20, 12 + L * 0.7, 20 - L * 0.7, p["metal"], 3)
        cv.line(13, 19, 12 + L * 0.7, 20 - L * 0.7, p["hi"], 1)
        if g >= 2: cv.line(13, 21, 11 + L * 0.7, 21 - L * 0.7, sp, 1)
        cv.line(7, 17, 15, 25, p["acc"], 2)
        if g >= 3:
            cv.set(7, 17, gem); cv.set(15, 25, gem)
        cv.disc(5, 27, 1.5, gem or p["acc"])
    elif kind == "axe":
        cv.line(5, 28, 21, 12, p["grip"], 2)
        head = [(17, 6), (27, 4), (29, 13), (24, 16), (20, 12)]
        if g >= 3: head = [(15, 4), (27, 2), (30, 14), (23, 18), (19, 12)]
        cv.poly(head, p["metal"])
        cv.line(27, 4, 29, 13, p["hi"], 1)
        cv.line(18, 9, 22, 13, p["acc"], 2)
        if g >= 1: cv.line(8, 24, 11, 21, p["acc"], 2)
        if g >= 2: cv.disc(22, 9, 1.4, gem)
        if g == 4: cv.poly([(14, 10), (17, 7), (18, 11)], p["metal"])
    elif kind == "spear":
        cv.line(4, 28, 22, 10, p["grip"] if g < 2 else p["acc"], 2)
        cv.poly([(21, 8), (28, 2), (26, 11), (23, 11)], p["metal"])
        cv.line(22, 9, 27, 3, p["hi"], 1)
        cv.line(19, 10, 23, 14, p["acc"], 2)
        if g >= 1: cv.line(17, 15, 16, 19, sp, 1); cv.line(18, 15, 18, 19, sp, 1)
        if g >= 3: cv.poly([(18, 7), (21, 6), (20, 10)], p["metal"]); cv.poly([(24, 13), (25, 10), (28, 12)], p["metal"])
        if gem: cv.set(21, 12, gem)
        if g == 4: cv.line(8, 24, 10, 22, gem, 2)
    elif kind == "staff":
        cv.line(4, 29, 21, 12, p["grip"], 2)
        cv.line(6, 27, 8, 25, p["acc"], 2)
        r = 3 + (1 if g >= 3 else 0)
        cx, cy = 25, 7
        cv.line(21, 12, 22, 9, p["metal"], 1); cv.line(21, 12, 24, 11, p["metal"], 1)
        cv.disc(cx, cy, r, gem or p["metal"])
        cv.disc(cx - 1, cy - 1, 1, p["hi"])
        if g >= 2:
            for a in range(0, 360, 90 if g < 4 else 45):
                x = cx + math.cos(math.radians(a)) * (r + 2); y = cy + math.sin(math.radians(a)) * (r + 2)
                cv.set(x, y, p["metal"])
        if g >= 3: cv.line(16, 17, 19, 14, p["acc"], 2)
    elif kind == "bow":
        cx, cy, R = 28, 28, 21
        for i in range(0, 91):
            a = math.radians(180 + i)
            x, y = cx + math.cos(a) * R, cy + math.sin(a) * R
            col = p["grip"] if g == 0 else p["acc"]
            if i < 8 or i > 82: col = p["metal"]
            cv.set(x, y, col); cv.set(x + 0.7, y + 0.7, shade(col, 0.8))
        sx0, sy0, sx1, sy1 = 7, 28, 28, 7
        if pulling:
            mx, my = 15, 15
            cv.line(sx0, sy0, mx, my, (235, 235, 225), 1); cv.line(mx, my, sx1, sy1, (235, 235, 225), 1)
            cv.line(mx, my, 25, 25 - 20, (140, 100, 60), 1)
            cv.line(mx + 0.5, my + 0.5, 22, 22, (140, 100, 60), 1)
            cv.set(22, 22, p["metal"]); cv.set(23, 23, p["metal"])
        else:
            cv.line(sx0, sy0, sx1, sy1, (235, 235, 225), 1)
        cv.line(12, 13, 14, 11, p["metal"] if g < 2 else sp, 2)
        if gem: cv.disc(13, 12, 1, gem)
        if g >= 3:
            cv.line(6, 24, 4, 21, sp, 1); cv.line(24, 6, 21, 4, sp, 1)
    elif kind == "sword":
        L = 19 + g
        cv.line(5, 27, 9, 23, p["grip"], 2)
        cv.line(11, 21, 11 + L * 0.72, 21 - L * 0.72, p["metal"], 3)
        cv.line(12, 20, 11 + L * 0.72, 21 - L * 0.72, p["hi"], 1)
        if g >= 2: cv.line(12, 21, 10 + L * 0.72, 22 - L * 0.72, sp, 1)
        cv.line(5, 17, 15, 27, p["acc"], 2)
        if g >= 3: cv.disc(10, 22, 1.3, gem)
        cv.disc(4, 28, 1.4, gem or p["acc"])
    elif kind == "hammer":
        cv.line(5, 28, 19, 14, p["grip"], 2)
        if g >= 1: cv.line(7, 26, 9, 24, p["acc"], 2)
        head = [(14, 9), (21, 2), (30, 11), (23, 18)]
        cv.poly(head, p["metal"])
        cv.line(21, 2, 30, 11, p["hi"], 1)
        cv.poly([(17, 11), (21, 7), (25, 11), (21, 15)], shade(p["metal"], 0.8))
        if gem: cv.disc(21, 11, 1.5, gem)
        if g == 4:
            cv.line(25, 18, 27, 22, (255, 255, 160), 1); cv.line(27, 22, 25, 24, (255, 255, 160), 1)
    elif kind == "tome":
        cover = p["acc"] if g > 0 else (120, 70, 50)
        cv.rect(8, 5, 25, 27, cover)
        cv.rect(8, 5, 10, 27, shade(cover, 0.65))
        cv.rect(24, 7, 25, 26, (240, 232, 210))
        cv.line(15, 11, 15, 21, p["metal"], 2)
        cv.line(12, 14, 19, 14, p["metal"], 2)
        for (x, y) in ((11, 6), (23, 6), (11, 26), (23, 26)):
            cv.rect(x - 1, y - 1, x, y, p["metal"])
        if gem: cv.disc(15.5, 14.5, 1.2, gem)
        if g >= 3: cv.rect(12, 23, 21, 24, p["metal"])
        if g == 4:
            cv.line(26, 10, 29, 10, p["gem"], 1); cv.line(26, 18, 29, 18, p["gem"], 1)
    sparkle = [(27, 2), (3, 20), (20, 3)] if g == 4 else None
    return cv.image(sparkle=sparkle)


def stone(tier):
    cols = {1: ((150, 165, 185), (210, 220, 235)), 2: ((180, 90, 220), (235, 190, 255)), 3: ((255, 190, 50), (255, 240, 170))}
    base, hi = cols[tier]
    cv = Canvas()
    cv.poly([(16, 4), (26, 12), (22, 27), (10, 27), (6, 12)], base)
    cv.poly([(16, 4), (20, 12), (16, 24), (12, 12)], hi)
    cv.line(6, 12, 26, 12, shade(base, 0.8), 1)
    if tier >= 2: cv.set(14, 9, (255, 255, 255)); cv.set(19, 16, (255, 255, 255))
    return cv.image(sparkle=[(26, 5), (5, 24)] if tier == 3 else None)


def build(assets):
    os.makedirs(os.path.join(assets, "textures/item/weapon"), exist_ok=True)
    os.makedirs(os.path.join(assets, "textures/item/stone"), exist_ok=True)
    os.makedirs(os.path.join(assets, "models/item/weapon"), exist_ok=True)
    os.makedirs(os.path.join(assets, "models/item/stone"), exist_ok=True)
    os.makedirs(os.path.join(assets, "items/weapon"), exist_ok=True)
    os.makedirs(os.path.join(assets, "items/stone"), exist_ok=True)
    sprites = {}
    for kind in TYPES:
        for g in range(5):
            nm = f"{kind}_{g}"
            im = draw(kind, g)
            sprites[nm] = im
            im.save(os.path.join(assets, f"textures/item/weapon/{nm}.png"))
            parent = "minecraft:item/bow" if kind == "bow" else ("minecraft:item/generated" if kind == "tome" else "minecraft:item/handheld")
            json.dump({"parent": parent, "textures": {"layer0": f"jobrpg:item/weapon/{nm}"}},
                      open(os.path.join(assets, f"models/item/weapon/{nm}.json"), "w"))
            if kind == "bow":
                draw(kind, g, pulling=True).save(os.path.join(assets, f"textures/item/weapon/{nm}_pull.png"))
                json.dump({"parent": "minecraft:item/bow", "textures": {"layer0": f"jobrpg:item/weapon/{nm}_pull"}},
                          open(os.path.join(assets, f"models/item/weapon/{nm}_pull.json"), "w"))
                item = {"model": {"type": "minecraft:condition", "property": "minecraft:using_item",
                                  "on_false": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}"},
                                  "on_true": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}_pull"}}}
            else:
                item = {"model": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}"}}
            json.dump(item, open(os.path.join(assets, f"items/weapon/{nm}.json"), "w"))
    for t in (1, 2, 3):
        im = stone(t)
        sprites[f"stone_{t}"] = im
        im.save(os.path.join(assets, f"textures/item/stone/tier{t}.png"))
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"jobrpg:item/stone/tier{t}"}},
                  open(os.path.join(assets, f"models/item/stone/tier{t}.json"), "w"))
        json.dump({"model": {"type": "minecraft:model", "model": f"jobrpg:item/stone/tier{t}"}},
                  open(os.path.join(assets, f"items/stone/tier{t}.json"), "w"))
    return sprites


def preview(sprites, out):
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 15)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 13)
    title = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    cw, ch, top, left = 190, 150, 90, 120
    W, H = left + cw * 5 + 20, top + ch * len(TYPES) + 150
    im = Image.new("RGB", (W, H), (30, 28, 36))
    d = ImageDraw.Draw(im)
    d.text((20, 18), "JobRPG 직업 무기 (몬스터 드롭) · 8종류 x 5등급", font=title, fill=(255, 230, 160))
    labels = {"bow": "활\n저격수", "staff": "지팡이\n성직자", "spear": "창\n창술사", "dagger": "단검\n뱀파이어", "axe": "도끼\n탱커", "tome": "기도서\n기도술사", "sword": "장검\n검사", "hammer": "망치\n전사"}
    for g in range(5):
        d.text((left + g * cw + cw // 2, top - 20), GRADES[g], font=font, fill=GRADE_RGB[g], anchor="mm")
    for r, kind in enumerate(TYPES):
        y0 = top + r * ch
        d.multiline_text((20, y0 + 45), labels[kind], font=font, fill=(230, 230, 230), spacing=6)
        for g in range(5):
            x0 = left + g * cw
            d.rounded_rectangle((x0 + 8, y0 + 4, x0 + cw - 8, y0 + ch - 8), 10, fill=(44, 42, 52), outline=GRADE_RGB[g], width=2)
            big = sprites[f"{kind}_{g}"].resize((96, 96), Image.NEAREST)
            im.paste(big, (x0 + cw // 2 - 48, y0 + 10), big)
            d.text((x0 + cw // 2, y0 + ch - 24), NAMES[kind][g], font=small, fill=GRADE_RGB[g], anchor="mm")
    y0 = top + len(TYPES) * ch + 20
    d.text((20, y0 + 40), "강화석", font=font, fill=(230, 230, 230))
    for i, (t, nm) in enumerate(((1, "강화석 (+0→+5)"), (2, "상급 강화석 (+5→+10)"), (3, "전설 강화석 (+10→+15)"))):
        x0 = left + i * 260
        big = sprites[f"stone_{t}"].resize((80, 80), Image.NEAREST)
        im.paste(big, (x0, y0 + 10), big)
        d.text((x0 + 90, y0 + 50), nm, font=small, fill=(230, 230, 230), anchor="lm")
    im.save(out)


if __name__ == "__main__":
    import sys
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    assets = os.path.join(root, "pack", "JobRPG-pack", "assets", "jobrpg")
    s = build(assets)
    preview(s, sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "weapon-designs.png"))
