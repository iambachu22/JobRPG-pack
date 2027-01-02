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
    ("사막 유목민의", (214, 180, 120), (150, 110, 64), (240, 218, 170), (60, 110, 180), None),
    ("늪지 사냥꾼의", (84, 110, 64), (46, 66, 36), (130, 160, 96), (140, 100, 60), (160, 230, 90)),
    ("서리 감시자의", (190, 220, 240), (110, 150, 190), (240, 250, 255), (90, 130, 200), (140, 230, 255)),
    ("화염 기사의", (90, 40, 30), (46, 18, 14), (150, 70, 50), (255, 130, 30), (255, 200, 60)),
    ("천공의", (240, 240, 250), (170, 180, 210), (255, 255, 255), (255, 210, 90), (90, 220, 255)),
]
# 세트별: (등급, 무늬 스타일) — 스타일 0 가죽, 1 사슬, 2 판금, 3 룬, 4 비늘
SET_GRADE = [0, 1, 2, 3, 4, 1, 2, 3, 4, 5]
SET_STYLE = [0, 1, 2, 3, 4, 0, 1, 2, 3, 4]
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


K = 2   # 해상도 배수 (128x64)

FACES = {  # 64x32 기준 상자 면 (x0, y0, x1, y1)
    "head": {"top": (8, 0, 16, 8), "bottom": (16, 0, 24, 8), "right": (0, 8, 8, 16), "front": (8, 8, 16, 16), "left": (16, 8, 24, 16), "back": (24, 8, 32, 16)},
    "body": {"top": (20, 16, 28, 20), "bottom": (28, 16, 36, 20), "right": (16, 20, 20, 32), "front": (20, 20, 28, 32), "left": (28, 20, 32, 32), "back": (32, 20, 40, 32)},
    "arm": {"top": (44, 16, 48, 20), "bottom": (48, 16, 52, 20), "right": (40, 20, 44, 32), "front": (44, 20, 48, 32), "left": (48, 20, 52, 32), "back": (52, 20, 56, 32)},
    "leg": {"top": (4, 16, 8, 20), "bottom": (8, 16, 12, 20), "right": (0, 20, 4, 32), "front": (4, 20, 8, 32), "left": (8, 20, 12, 32), "back": (12, 20, 16, 32)},
}


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Painter:
    def __init__(self):
        self.im = Image.new("RGBA", (64 * K, 32 * K), (0, 0, 0, 0))
        self.p = self.im.load()

    def px(self, x, y, c):
        if 0 <= x < 64 * K and 0 <= y < 32 * K:
            self.p[x, y] = tuple(c[:3]) + (255,)

    def clear(self, x, y):
        self.p[x, y] = (0, 0, 0, 0)

    def plate(self, box, base, dark, hi, y_from=0, y_to=None, grad=True):
        x0, y0, x1, y1 = [v * K for v in box]
        yy0 = y0 + y_from * K
        yy1 = y1 if y_to is None else y0 + y_to * K
        h = max(1, yy1 - yy0)
        for y in range(yy0, yy1):
            t = (y - yy0) / h
            c = lerp(hi, dark, t * 0.8) if grad else base
            c = lerp(c, base, 0.5)
            for x in range(x0, x1):
                self.px(x, y, c)
        for x in range(x0, x1):
            self.px(x, yy0, hi); self.px(x, yy1 - 1, lerp(dark, (0, 0, 0), 0.3))
        for y in range(yy0, yy1):
            self.px(x0, y, lerp(hi, base, 0.3)); self.px(x1 - 1, y, dark)
        return x0, yy0, x1, yy1

    def hline(self, box, yrow, c, thick=1):
        x0, y0, x1, y1 = [v * K for v in box]
        for k in range(thick):
            for x in range(x0, x1):
                self.px(x, y0 + yrow + k, c)

    def vline(self, box, xcol, c, y_from=0, y_to=None):
        x0, y0, x1, y1 = [v * K for v in box]
        for y in range(y0 + y_from, y1 if y_to is None else y0 + y_to):
            self.px(x0 + xcol, y, c)

    def rivets(self, box, c, rows):
        x0, y0, x1, y1 = [v * K for v in box]
        for yy in rows:
            self.px(x0 + 1, y0 + yy, c); self.px(x1 - 2, y0 + yy, c)

    def pattern(self, box, fn, y_from=0, y_to=None):
        x0, y0, x1, y1 = [v * K for v in box]
        for y in range(y0 + y_from * K, y1 if y_to is None else y0 + y_to * K):
            for x in range(x0, x1):
                c = fn(x - x0, y - y0, x1 - x0, y1 - y0)
                if c: self.px(x, y, c)


def equip_layers(si):
    name, base, dark, hi, acc, gem = SETS[si]
    g = SET_STYLE[si]
    gem = gem or acc
    L1, L2 = Painter(), Painter()

    def surface(pt, box, y_from=0, y_to=None):
        x0, y0, x1, y1 = pt.plate(box, base, dark, hi, y_from, y_to)
        if g == 0:   # 가죽: 바느질 + 얼룩
            pt.pattern(box, lambda x, y, w, h: acc if (x == 2 or x == w - 3) and y % 4 == 1 and 1 < y < h - 2 else (lerp(base, dark, 0.25) if (x * 7 + y * 5) % 41 == 0 else None), y_from, y_to)
        elif g == 1:  # 사슬: 고리
            pt.pattern(box, lambda x, y, w, h: (lerp(dark, base, 0.3) if (x + (y // 2) % 2) % 2 == 0 and y % 2 == 0 else None) if 0 < x < w - 1 and 0 < y < h - 1 else None, y_from, y_to)
        elif g == 2:  # 판금: 가운데 능선 하이라이트
            pt.pattern(box, lambda x, y, w, h: lerp(hi, (255, 255, 255), 0.3) if x == w // 2 - 1 and 0 < y < h - 1 else None, y_from, y_to)
        elif g == 3:  # 황혼: 빛나는 룬 줄
            pt.pattern(box, lambda x, y, w, h: acc if ((x + y) % 9 == 0 and 1 < y < h - 2 and 1 < x < w - 2) else None, y_from, y_to)
        else:         # 용린: 비늘
            def sc(x, y, w, h):
                r = y % 4; ox = (y // 4) % 2 * 2
                if r == 3 and (x + ox) % 4 in (0, 3): return lerp(dark, (0, 0, 0), 0.2)
                if r == 0 and (x + ox) % 4 in (1, 2): return hi
                return None
            pt.pattern(box, sc, y_from, y_to)

    # ---------------- 투구
    for fname, box in FACES["head"].items():
        surface(L1, box)
    hf = FACES["head"]["front"]
    fx, fy = hf[0] * K, hf[1] * K
    if g == 0:        # 가죽 두건: 얼굴 열림
        for y in range(fy + 5, fy + 16):
            for x in range(fx + 3, fx + 13):
                L1.clear(x, y)
    elif g == 1:      # 코 가리개 투구
        for y in range(fy + 6, fy + 16):
            for x in range(fx + 3, fx + 13):
                if not (7 <= x - fx <= 8): L1.clear(x, y)
        L1.vline(hf, 7, hi, 4, 14); L1.vline(hf, 8, dark, 4, 14)
    elif g == 2:      # T자 얼굴 가리개
        for x in range(fx + 2, fx + 14): L1.px(x, fy + 7, (10, 10, 16)); L1.px(x, fy + 8, (10, 10, 16))
        for y in range(fy + 7, fy + 14): L1.px(fx + 7, y, (10, 10, 16)); L1.px(fx + 8, y, (10, 10, 16))
        for y in range(fy, fy + 6): L1.px(fx + 7, y, acc); L1.px(fx + 8, y, acc)
        L1.hline(hf, 15, acc)
        for b in FACES["head"].values(): L1.hline(b, 0, acc)
    elif g == 3:      # 빛나는 눈
        for x in range(fx + 2, fx + 14): L1.px(x, fy + 7, (10, 6, 16)); L1.px(x, fy + 8, (10, 6, 16))
        for x in (fx + 4, fx + 5, fx + 10, fx + 11): L1.px(x, fy + 7, gem); L1.px(x, fy + 8, lerp(gem, (255, 255, 255), 0.4))
        for k in range(4):   # 가시 모양 이마
            L1.px(fx + 7, fy + k, acc); L1.px(fx + 8, fy + k, acc)
        for b in FACES["head"].values(): L1.hline(b, 0, lerp(acc, dark, 0.3))
    else:             # 용의 왕관 투구
        for x in range(fx + 2, fx + 14): L1.px(x, fy + 8, (30, 10, 10)); L1.px(x, fy + 9, (30, 10, 10))
        for x in range(fx + 1, fx + 15):
            if (x - fx) % 3 == 0:
                for k in range(3): L1.px(x, fy + k, acc)
        L1.px(fx + 7, fy + 4, gem); L1.px(fx + 8, fy + 4, gem); L1.px(fx + 7, fy + 5, gem); L1.px(fx + 8, fy + 5, gem)
        for b in FACES["head"].values(): L1.hline(b, 2, acc)

    # ---------------- 흉갑 (몸통 + 팔)
    for fname, box in FACES["body"].items():
        surface(L1, box)
    for fname, box in FACES["arm"].items():
        surface(L1, box)
    bf = FACES["body"]["front"]
    bx, by = bf[0] * K, bf[1] * K
    if g == 0:   # 가죽 끈 (대각선)
        for i in range(16):
            L1.px(bx + i, by + i + 2, dark); L1.px(bx + i, by + i + 3, lerp(dark, base, 0.4))
        L1.hline(bf, 20, dark, 2); L1.px(bx + 7, by + 20, acc); L1.px(bx + 8, by + 20, acc)
    elif g == 1:  # 가슴 판 + 허리띠
        for y in range(by + 2, by + 14):
            for x in range(bx + 3, bx + 13): L1.px(x, y, lerp(base, hi, 0.2 if y < by + 8 else 0))
        L1.hline(bf, 2, hi); L1.hline(bf, 20, acc, 2)
        L1.rivets(bf, hi, [4, 12])
    elif g == 2:  # 금 십자 문장
        for y in range(by + 4, by + 18): L1.px(bx + 7, y, acc); L1.px(bx + 8, y, acc)
        for x in range(bx + 3, bx + 13): L1.px(x, by + 8, acc); L1.px(x, by + 9, acc)
        L1.px(bx + 7, by + 8, gem); L1.px(bx + 8, by + 9, gem)
        L1.hline(bf, 0, acc); L1.hline(bf, 21, acc, 2)
        L1.rivets(bf, acc, [2, 14])
    elif g == 3:  # 빛나는 문양 + 갈비뼈 판
        for k in range(3):
            L1.hline(bf, 12 + k * 3, lerp(dark, (0, 0, 0), 0.3))
        for (x, y) in [(7, 3), (8, 3), (6, 4), (9, 4), (7, 5), (8, 5), (7, 6), (8, 6), (7, 7), (8, 7)]:
            L1.px(bx + x, by + y, gem)
        L1.hline(bf, 21, acc, 2)
    else:         # 용 심장 보석 + 금테
        for y in range(by + 3, by + 11):
            w = 5 - abs(y - by - 7)
            for x in range(bx + 8 - w, bx + 8 + w): L1.px(x, y, acc)
        for (x, y) in [(7, 6), (8, 6), (7, 7), (8, 7)]: L1.px(bx + x, by + y, gem)
        L1.hline(bf, 0, acc); L1.hline(bf, 21, acc, 2)
    # 어깨 갑옷 (팔 윗부분)
    for fname in ("right", "front", "left", "back"):
        ab = FACES["arm"][fname]
        if g >= 1:
            L1.plate(ab, lerp(base, hi, 0.2), dark, hi, 0, 4)
            L1.hline(ab, 7, acc if g >= 2 else dark)
        if g == 3:
            ax, ay = ab[0] * K, ab[1] * K
            L1.px(ax + 3, ay, acc); L1.px(ax + 4, ay, acc); L1.px(ax + 3, ay + 1, acc)
        if g >= 2:
            L1.hline(ab, 22, acc)   # 팔찌
    L1.plate(FACES["arm"]["top"], lerp(base, hi, 0.3), dark, hi)

    # ---------------- 장화 (레이어1 다리 아래)
    for fname in ("right", "front", "left", "back"):
        lb = FACES["leg"][fname]
        L1.plate(lb, lerp(base, dark, 0.3), dark, hi, 8, 12)
        L1.hline(lb, 16, acc if g >= 2 else hi)
    L1.plate(FACES["leg"]["bottom"], dark, dark, base)
    lf = FACES["leg"]["front"]
    if g >= 2:
        L1.px(lf[0] * K + 3, lf[1] * K + 20, gem); L1.px(lf[0] * K + 4, lf[1] * K + 20, gem)

    # ---------------- 각반 (레이어2)
    for fname, box in FACES["leg"].items():
        surface(L2, box, 0, 10 if fname not in ("top", "bottom") else None)
    for fname in ("top", "bottom", "right", "front", "left", "back"):
        box = FACES["body"][fname]
        if fname in ("top", "bottom"):
            surface(L2, box)
        else:
            surface(L2, box, 6, 12)
            L2.hline(box, 12, acc if g >= 1 else dark, 2)   # 허리띠
    # 무릎 보호대
    if g >= 1:
        kx, ky = lf[0] * K, lf[1] * K
        for y in range(ky + 8, ky + 12):
            for x in range(kx + 1, kx + 7): L2.px(x, y, lerp(hi, base, 0.3))
        L2.px(kx + 3, ky + 9, acc if g >= 2 else dark); L2.px(kx + 4, ky + 9, acc if g >= 2 else dark)
    bbx, bby = FACES["body"]["front"][0] * K, FACES["body"]["front"][1] * K
    if g >= 2:
        L2.px(bbx + 7, bby + 12, gem); L2.px(bbx + 8, bby + 12, gem)
    if g == 3 or g == 4:   # 허리 천 (앞)
        for y in range(bby + 14, bby + 24):
            for x in range(bbx + 5, bbx + 11): L2.px(x, y, lerp(acc, (0, 0, 0), 0.35))
    # ---------------- 세트만의 장식
    if si == 5:   # 사막 유목민: 터번 + 얼굴 가리개 천
        for fname, box in FACES["head"].items():
            L1.plate(box, acc, lerp(acc, (0, 0, 0), 0.4), lerp(acc, (255, 255, 255), 0.4), 0, 4 if fname != "top" else None)
        for y in range(fy + 10, fy + 16):
            for x in range(fx + 1, fx + 15): L1.px(x, y, lerp(base, hi, 0.3))
        for x in range(fx + 3, fx + 13): L1.px(x, fy + 8, (20, 14, 10)); L1.px(x, fy + 9, (20, 14, 10))
    elif si == 6:  # 늪지 사냥꾼: 이끼 망토 조각
        import random as _r
        rr = _r.Random(6)
        for fname in ("front", "back", "right", "left"):
            for box in (FACES["body"][fname], FACES["arm"][fname]):
                x0, y0, x1, y1 = [v * K for v in box]
                for _ in range((x1 - x0) * 2):
                    L1.px(rr.randrange(x0, x1), rr.randrange(y0, y0 + 8), rr.choice([(70, 120, 50), (100, 150, 60), gem]))
    elif si == 7:  # 서리 감시자: 털 목깃 + 털 장화
        for fname in ("front", "back", "right", "left"):
            L1.plate(FACES["body"][fname], (245, 245, 250), (200, 205, 215), (255, 255, 255), 0, 2)
            L1.plate(FACES["leg"][fname], (245, 245, 250), (200, 205, 215), (255, 255, 255), 8, 9)
        L1.plate(FACES["body"]["top"], (245, 245, 250), (200, 205, 215), (255, 255, 255))
    elif si == 8:  # 화염 기사: 아래에서 타오르는 불꽃 + 뿔
        import random as _r
        rr = _r.Random(8)
        for fname in ("front", "back", "right", "left"):
            for pt, box, yr in ((L1, FACES["body"][fname], 8), (L2, FACES["leg"][fname], 6)):
                x0, y0, x1, y1 = [v * K for v in box]
                for x in range(x0, x1):
                    h = rr.randint(2, yr)
                    for k in range(h):
                        t = k / max(1, h)
                        pt.px(x, y1 - 1 - k - (0 if pt is L1 else 4 * K), lerp((255, 220, 80), acc, t) if k < h - 1 else (255, 90, 20))
        for x in (fx + 1, fx + 2, fx + 13, fx + 14):
            for k in range(3): L1.px(x, fy + k, (40, 20, 16))
    elif si == 9:  # 천공: 금빛 날개 문장 + 하늘빛 선
        for i in range(7):
            L1.px(bx + 7 - i, by + 5 + i // 2, acc); L1.px(bx + 8 + i, by + 5 + i // 2, acc)
            L1.px(bx + 7 - i, by + 6 + i // 2, lerp(acc, (255, 255, 255), 0.4)); L1.px(bx + 8 + i, by + 6 + i // 2, lerp(acc, (255, 255, 255), 0.4))
        for fname in ("front", "back", "right", "left"):
            L1.hline(FACES["arm"][fname], 12, gem)
            L2.vline(FACES["leg"][fname], 3, gem, 2, 18)
        for x in range(fx, fx + 16): L1.px(x, fy, gem)
    return L1.im, L2.im


def worn_preview(g):
    """앞모습 미리보기 (머리·몸·팔·다리 앞면)"""
    l1, l2 = equip_layers(g)
    def crop(im, box): return im.crop(tuple(v * K for v in box))
    skin = Image.new("RGBA", (16 * K, 32 * K), (0, 0, 0, 0))
    # 사람 실루엣 (살색)
    d = ImageDraw.Draw(skin)
    d.rectangle([4 * K, 0, 12 * K - 1, 8 * K - 1], fill=(220, 180, 140, 255))
    d.rectangle([4 * K, 8 * K, 12 * K - 1, 20 * K - 1], fill=(60, 90, 160, 255))
    d.rectangle([0, 8 * K, 4 * K - 1, 20 * K - 1], fill=(220, 180, 140, 255)); d.rectangle([12 * K, 8 * K, 16 * K - 1, 20 * K - 1], fill=(220, 180, 140, 255))
    d.rectangle([4 * K, 20 * K, 12 * K - 1, 32 * K - 1], fill=(50, 50, 90, 255))
    out = skin.copy()
    out.alpha_composite(crop(l2, FACES["body"]["front"]), (4 * K, 8 * K))
    out.alpha_composite(crop(l2, FACES["leg"]["front"]), (4 * K, 20 * K))
    out.alpha_composite(crop(l2, FACES["leg"]["front"]).transpose(Image.FLIP_LEFT_RIGHT), (8 * K, 20 * K))
    out.alpha_composite(crop(l1, FACES["head"]["front"]), (4 * K, 0))
    out.alpha_composite(crop(l1, FACES["body"]["front"]), (4 * K, 8 * K))
    out.alpha_composite(crop(l1, FACES["arm"]["front"]), (0, 8 * K))
    out.alpha_composite(crop(l1, FACES["arm"]["front"]).transpose(Image.FLIP_LEFT_RIGHT), (12 * K, 8 * K))
    bt = crop(l1, FACES["leg"]["front"])
    out.alpha_composite(bt, (4 * K, 20 * K)); out.alpha_composite(bt.transpose(Image.FLIP_LEFT_RIGHT), (8 * K, 20 * K))
    return out


def icon(si, slot):
    base, dark, hi, acc, gem = SETS[si][1:]
    g = SET_STYLE[si]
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
    for g in range(len(SETS)):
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
    grgb = [(230, 230, 230), (120, 220, 120), (100, 160, 255), (190, 110, 255), (255, 190, 60), (255, 80, 90)]
    rgb = [grgb[SET_GRADE[i]] for i in range(len(SETS))]
    gname = ["일반", "고급", "희귀", "영웅", "전설", "신화"]
    W, H = 900, 90 + len(SETS) * 130
    im = Image.new("RGB", (W, H), (30, 28, 36))
    d = ImageDraw.Draw(im)
    d.text((20, 18), "JobRPG 갑옷 세트 (몬스터 드롭 · 모든 직업 착용) · 오른쪽 = 입은 모습", font=title, fill=(255, 230, 160))
    for g in range(len(SETS)):
        y0 = 70 + g * 130
        d.text((20, y0 + 40), SETS[g][0], font=font, fill=rgb[g])
        d.text((20, y0 + 62), gname[SET_GRADE[g]] + " 세트", font=ImageFont.truetype(F, 13), fill=rgb[g])
        wp = worn_preview(g).resize((16 * 4, 32 * 4), Image.NEAREST)
        im.paste(wp, (760, y0 - 4), wp)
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
